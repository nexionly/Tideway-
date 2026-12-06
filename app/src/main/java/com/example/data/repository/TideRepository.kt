package com.example.data.repository

import com.example.data.local.MarineContextEntity
import com.example.data.local.SyncMetadataDao
import com.example.data.local.SyncMetadataEntity
import com.example.data.local.TideDao
import com.example.data.local.TideExtremeEntity
import com.example.data.local.TidePointEntity
import com.example.data.local.TideStationMetaEntity
import com.example.data.prefs.UserPreferencesRepository
import com.example.data.remote.DfoIwlsApi
import com.example.data.remote.IwlsStationDto
import com.example.data.remote.NoaaCoOpsDataApi
import com.example.data.remote.NoaaCoOpsMetaApi
import com.example.data.remote.NoaaStationDto
import com.example.data.remote.OpenMeteoMarineApi
import com.example.util.GeoMath
import com.example.util.MarineLocation
import com.example.util.VancouverTime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.util.TimeZone
import kotlin.math.abs

data class TideSnapshot(
    val stationLabel: String,
    val providerLabel: String,
    val datumLabel: String,
    val currentHeightMeters: Double,
    val isRising: Boolean,
    val nextExtreme: TideExtremeEntity?,
    val nextHigh: TideExtremeEntity?,
    val nextLow: TideExtremeEntity?,
    val todayMinMeters: Double?,
    val todayMaxMeters: Double?,
    val chartPoints: List<TidePointEntity>,
    val chartExtremes: List<TideExtremeEntity>,
)

class TideRepository(
    private val dfoIwlsApi: DfoIwlsApi,
    private val noaaMetaApi: NoaaCoOpsMetaApi,
    private val noaaDataApi: NoaaCoOpsDataApi,
    private val openMeteoMarineApi: OpenMeteoMarineApi,
    private val tideDao: TideDao,
    private val syncMetadataDao: SyncMetadataDao,
    private val prefsRepo: UserPreferencesRepository,
) {
    companion object {
        const val POINT_ATKINSON_CODE = "07795"
        const val STREAM_KEY = "tides_active"
        private const val MAX_STATION_DISTANCE_KM = 120.0
    }

    @Volatile
    private var cachedDfoStations: List<IwlsStationDto>? = null

    @Volatile
    private var cachedNoaaStations: List<NoaaStationDto>? = null

    val tidePointsFlow: Flow<List<TidePointEntity>> = tideDao.observeTidePoints()
    val tideExtremesFlow: Flow<List<TideExtremeEntity>> = tideDao.observeTideExtremes()
    val tideStationMetaFlow: Flow<TideStationMetaEntity?> = tideDao.observeTideStationMeta()
    val marineContextFlow: Flow<MarineContextEntity?> = tideDao.observeMarineContext()
    val lastSyncedFlow: Flow<Long?> = syncMetadataDao.observeLastSynced(STREAM_KEY)

    private data class ResolvedTidePayload(
        val points: List<TidePointEntity>,
        val extremes: List<TideExtremeEntity>,
        val meta: TideStationMetaEntity,
    )

    suspend fun refreshTides(location: MarineLocation): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val nowMs = VancouverTime.nowMillis()

            val payload: ResolvedTidePayload? = when {
                // 1. Vancouver area -> direct DFO Point Atkinson (07795)
                location.isVancouverArea -> {
                    runCatching { fetchDfoPointAtkinson(nowMs) }.getOrNull()
                        ?: runCatching { fetchOpenMeteoGlobalTide(location, nowMs) }.getOrNull()
                }

                // 2. Elsewhere in Canada -> nearest DFO IWLS station, fallback to NOAA (border coasts) or Open-Meteo Marine
                location.countryCode.equals("CA", ignoreCase = true) -> {
                    runCatching { fetchNearestDfoStation(location, nowMs) }.getOrNull()
                        ?: runCatching { fetchNearestNoaaStation(location, nowMs) }.getOrNull()
                        ?: runCatching { fetchOpenMeteoGlobalTide(location, nowMs) }.getOrNull()
                }

                // 3. United States -> nearest NOAA CO-OPS station, fallback to DFO (border) or Open-Meteo Marine
                location.countryCode.equals("US", ignoreCase = true) -> {
                    runCatching { fetchNearestNoaaStation(location, nowMs) }.getOrNull()
                        ?: runCatching { fetchNearestDfoStation(location, nowMs) }.getOrNull()
                        ?: runCatching { fetchOpenMeteoGlobalTide(location, nowMs) }.getOrNull()
                }

                // 4. Worldwide -> Open-Meteo Marine sea_level_height_msl (or nearby NOAA/DFO if close)
                else -> {
                    runCatching { fetchOpenMeteoGlobalTide(location, nowMs) }.getOrNull()
                }
            }

            if (payload != null) {
                tideDao.replaceTideData(
                    points = payload.points,
                    extremes = payload.extremes,
                    meta = payload.meta,
                )
            } else {
                // Inland location with no marine tide data
                tideDao.replaceTideData(
                    points = emptyList(),
                    extremes = emptyList(),
                    meta = TideStationMetaEntity(
                        id = 1,
                        stationLabel = location.shortLabel,
                        providerLabel = "Inland Location",
                        datumLabel = "",
                        isInlandNoTides = true,
                        updatedAtMs = nowMs,
                    ),
                )
            }
            syncMetadataDao.upsertSync(SyncMetadataEntity(STREAM_KEY, nowMs))
        }
    }

    private suspend fun fetchDfoPointAtkinson(nowMs: Long): ResolvedTidePayload {
        val uuid = resolvePointAtkinsonUuid()
        return fetchDfoStationById(
            stationUuid = uuid,
            stationLabel = "Point Atkinson · $POINT_ATKINSON_CODE",
            nowMs = nowMs,
        )
    }

    private suspend fun resolvePointAtkinsonUuid(): String {
        prefsRepo.getCachedStationUuid()?.takeIf { it.isNotBlank() }?.let { return it }
        val stations = dfoIwlsApi.findStations(code = POINT_ATKINSON_CODE)
        val match = stations.firstOrNull { it.code == POINT_ATKINSON_CODE }
            ?: stations.firstOrNull()
            ?: throw IllegalStateException("Point Atkinson station 07795 not found on DFO IWLS.")
        prefsRepo.saveStationUuid(match.id)
        return match.id
    }

    private suspend fun fetchNearestDfoStation(location: MarineLocation, nowMs: Long): ResolvedTidePayload? {
        val stations = cachedDfoStations ?: dfoIwlsApi.getAllStations().also { cachedDfoStations = it }
        val candidates = stations
            .filter { st ->
                val lat = st.latitude
                val lon = st.longitude
                val hasWlp = st.timeSeries?.any { it.code == "wlp" } ?: (st.isTidal == true)
                lat != null && lon != null && (st.operating != false) && hasWlp
            }
            .map { st ->
                st to GeoMath.distanceKm(location.latitude, location.longitude, st.latitude!!, st.longitude!!)
            }
            .filter { it.second <= MAX_STATION_DISTANCE_KM }
            .sortedBy { it.second }
            .take(3)

        for ((station, _) in candidates) {
            val cleanName = station.officialName?.takeIf { it.isNotBlank() } ?: location.name
            val attempt = runCatching {
                fetchDfoStationById(
                    stationUuid = station.id,
                    stationLabel = "$cleanName · ${station.code}",
                    nowMs = nowMs,
                )
            }.getOrNull()
            if (attempt != null) return attempt
        }
        return null
    }

    private suspend fun fetchDfoStationById(
        stationUuid: String,
        stationLabel: String,
        nowMs: Long,
    ): ResolvedTidePayload {
        val fromWlp = VancouverTime.formatUtcIso(nowMs - 6 * 3_600_000L)
        val toWlp = VancouverTime.formatUtcIso(nowMs + 48 * 3_600_000L)
        val fromHiLo = VancouverTime.formatUtcIso(nowMs - 12 * 3_600_000L)
        val toHiLo = VancouverTime.formatUtcIso(nowMs + 54 * 3_600_000L)

        val (rawWlp, rawHiLo) = coroutineScope {
            val wlpDeferred = async {
                dfoIwlsApi.getStationData(
                    stationId = stationUuid,
                    timeSeriesCode = "wlp",
                    fromUtcIso = fromWlp,
                    toUtcIso = toWlp,
                )
            }
            val hiLoDeferred = async {
                runCatching {
                    dfoIwlsApi.getStationData(
                        stationId = stationUuid,
                        timeSeriesCode = "wlp-hilo",
                        fromUtcIso = fromHiLo,
                        toUtcIso = toHiLo,
                    )
                }.getOrDefault(emptyList())
            }
            wlpDeferred.await() to hiLoDeferred.await()
        }

        val parsedPoints = rawWlp.mapNotNull { dto ->
            VancouverTime.parseUtcIsoToEpoch(dto.eventDate)?.let { epoch ->
                TidePointEntity(epochMs = epoch, heightMeters = dto.value)
            }
        }.sortedBy { it.epochMs }

        if (parsedPoints.size < 2) {
            throw IllegalStateException("No tide prediction points returned by DFO IWLS.")
        }

        val sampledPoints = downsamplePoints(parsedPoints, minGapMs = 15 * 60_000L)
        val parsedHiLoRaw = rawHiLo.mapNotNull { dto ->
            VancouverTime.parseUtcIsoToEpoch(dto.eventDate)?.let { epoch ->
                epoch to dto.value
            }
        }.sortedBy { it.first }

        val extremes = if (parsedHiLoRaw.size >= 2) {
            classifyExtremes(parsedHiLoRaw)
        } else {
            deriveExtremesFromCurve(sampledPoints)
        }

        return ResolvedTidePayload(
            points = sampledPoints,
            extremes = extremes,
            meta = TideStationMetaEntity(
                id = 1,
                stationLabel = stationLabel,
                providerLabel = "DFO Canada",
                datumLabel = "Chart Datum",
                isInlandNoTides = false,
                updatedAtMs = nowMs,
            ),
        )
    }

    private suspend fun fetchNearestNoaaStation(location: MarineLocation, nowMs: Long): ResolvedTidePayload? {
        val stations = cachedNoaaStations ?: noaaMetaApi.getTidePredictionStations().stations.also {
            cachedNoaaStations = it
        }

        val candidates = stations
            .filter { it.lat != null && it.lng != null }
            .map { st ->
                st to GeoMath.distanceKm(location.latitude, location.longitude, st.lat!!, st.lng!!)
            }
            .filter { it.second <= MAX_STATION_DISTANCE_KM }
            .sortedBy { it.second }
            .take(3)

        val beginCurve = VancouverTime.formatNoaaUtcDate(nowMs - 6 * 3_600_000L)
        val endCurve = VancouverTime.formatNoaaUtcDate(nowMs + 48 * 3_600_000L)
        val beginHiLo = VancouverTime.formatNoaaUtcDate(nowMs - 12 * 3_600_000L)
        val endHiLo = VancouverTime.formatNoaaUtcDate(nowMs + 54 * 3_600_000L)

        for ((station, _) in candidates) {
            val attempt = runCatching {
                val (curveRes, hiloRes) = coroutineScope {
                    val curveDef = async {
                        noaaDataApi.getPredictions(
                            stationId = station.id,
                            beginDateUtc = beginCurve,
                            endDateUtc = endCurve,
                            interval = "15",
                        )
                    }
                    val hiloDef = async {
                        runCatching {
                            noaaDataApi.getPredictions(
                                stationId = station.id,
                                beginDateUtc = beginHiLo,
                                endDateUtc = endHiLo,
                                interval = "hilo",
                            )
                        }.getOrNull()
                    }
                    curveDef.await() to hiloDef.await()
                }

                val points = curveRes.predictions.orEmpty().mapNotNull { dto ->
                    val epoch = VancouverTime.parseUtcIsoToEpoch(dto.t)
                    val height = dto.v.toDoubleOrNull()
                    if (epoch != null && height != null) TidePointEntity(epoch, height) else null
                }.sortedBy { it.epochMs }

                if (points.size < 2) throw IllegalStateException("Empty NOAA predictions")

                val extremes = hiloRes?.predictions.orEmpty().mapNotNull { dto ->
                    val epoch = VancouverTime.parseUtcIsoToEpoch(dto.t)
                    val height = dto.v.toDoubleOrNull()
                    val isHigh = dto.type?.startsWith("H", ignoreCase = true) ?: false
                    if (epoch != null && height != null) TideExtremeEntity(epoch, height, isHigh) else null
                }.sortedBy { it.epochMs }.ifEmpty { deriveExtremesFromCurve(points) }

                ResolvedTidePayload(
                    points = points,
                    extremes = extremes,
                    meta = TideStationMetaEntity(
                        id = 1,
                        stationLabel = "${station.name} · ${station.id}",
                        providerLabel = "NOAA CO-OPS",
                        datumLabel = "MLLW",
                        isInlandNoTides = false,
                        updatedAtMs = nowMs,
                    ),
                )
            }.getOrNull()
            if (attempt != null) return attempt
        }
        return null
    }

    private suspend fun fetchOpenMeteoGlobalTide(
        location: MarineLocation,
        nowMs: Long,
    ): ResolvedTidePayload? {
        val response = openMeteoMarineApi.getGlobalSeaLevel(
            latitude = location.latitude,
            longitude = location.longitude,
        )
        val hourly = response.hourly ?: return null
        val windowStart = nowMs - 8 * 3_600_000L
        val windowEnd = nowMs + 50 * 3_600_000L

        val hourlyPoints = mutableListOf<TidePointEntity>()
        for (i in hourly.time.indices) {
            val h = hourly.seaLevelHeightMsl.getOrNull(i) ?: continue
            val epoch = VancouverTime.parseUtcIsoToEpoch(hourly.time[i]) ?: continue
            if (epoch in windowStart..windowEnd) {
                hourlyPoints.add(TidePointEntity(epochMs = epoch, heightMeters = h))
            }
        }
        if (hourlyPoints.size < 4) return null

        val sortedHourly = hourlyPoints.sortedBy { it.epochMs }
        // Smoothly interpolate hourly MSL samples to 15-min spacing via Catmull-Rom spline
        val smoothPoints = upsampleCatmullRom(sortedHourly, stepMs = 15 * 60_000L)
        val extremes = deriveExtremesFromCurve(smoothPoints)

        return ResolvedTidePayload(
            points = smoothPoints,
            extremes = extremes,
            meta = TideStationMetaEntity(
                id = 1,
                stationLabel = "${location.shortLabel} · Marine MSL",
                providerLabel = "Open-Meteo Marine",
                datumLabel = "MSL",
                isInlandNoTides = false,
                updatedAtMs = nowMs,
            ),
        )
    }

    private fun upsampleCatmullRom(
        hourly: List<TidePointEntity>,
        stepMs: Long,
    ): List<TidePointEntity> {
        if (hourly.size < 4) return hourly
        val result = ArrayList<TidePointEntity>(hourly.size * 4)
        for (i in 0 until hourly.lastIndex) {
            val p0 = hourly[(i - 1).coerceAtLeast(0)].heightMeters
            val p1 = hourly[i].heightMeters
            val p2 = hourly[i + 1].heightMeters
            val p3 = hourly[(i + 2).coerceAtMost(hourly.lastIndex)].heightMeters
            val tStart = hourly[i].epochMs
            val tEnd = hourly[i + 1].epochMs
            val span = (tEnd - tStart).coerceAtLeast(1L)
            val subdivisions = (span / stepMs).toInt().coerceIn(1, 8)

            for (s in 0 until subdivisions) {
                val u = s.toDouble() / subdivisions.toDouble()
                val u2 = u * u
                val u3 = u2 * u
                val h = 0.5 * (
                    (2.0 * p1) +
                        (-p0 + p2) * u +
                        (2.0 * p0 - 5.0 * p1 + 4.0 * p2 - p3) * u2 +
                        (-p0 + 3.0 * p1 - 3.0 * p2 + p3) * u3
                    )
                result.add(TidePointEntity(epochMs = tStart + (u * span).toLong(), heightMeters = h))
            }
        }
        result.add(hourly.last())
        return result
    }

    private fun downsamplePoints(
        points: List<TidePointEntity>,
        minGapMs: Long,
    ): List<TidePointEntity> {
        if (points.size <= 2) return points
        val out = ArrayList<TidePointEntity>(points.size / 4 + 2)
        var lastKept = Long.MIN_VALUE
        for ((index, p) in points.withIndex()) {
            if (index == 0 || index == points.lastIndex || p.epochMs - lastKept >= minGapMs) {
                out.add(p)
                lastKept = p.epochMs
            }
        }
        return out
    }

    private fun classifyExtremes(raw: List<Pair<Long, Double>>): List<TideExtremeEntity> {
        return raw.mapIndexed { idx, (epoch, height) ->
            val prev = raw.getOrNull(idx - 1)?.second
            val next = raw.getOrNull(idx + 1)?.second
            val isHigh = when {
                prev != null && next != null -> height >= prev && height >= next
                prev != null -> height > prev
                next != null -> height > next
                else -> height >= 0.0
            }
            TideExtremeEntity(epochMs = epoch, heightMeters = height, isHigh = isHigh)
        }
    }

    private fun deriveExtremesFromCurve(points: List<TidePointEntity>): List<TideExtremeEntity> {
        if (points.size < 3) return emptyList()
        val result = mutableListOf<TideExtremeEntity>()
        val minSpacingMs = 3 * 3_600_000L
        for (i in 1 until points.lastIndex) {
            val prev = points[i - 1].heightMeters
            val curr = points[i].heightMeters
            val next = points[i + 1].heightMeters
            val isPeak = curr >= prev && curr > next
            val isTrough = curr <= prev && curr < next
            if (isPeak || isTrough) {
                val last = result.lastOrNull()
                if (last == null || points[i].epochMs - last.epochMs >= minSpacingMs) {
                    result.add(TideExtremeEntity(points[i].epochMs, curr, isHigh = isPeak))
                } else if (last.isHigh == isPeak) {
                    val better = if (isPeak) curr > last.heightMeters else curr < last.heightMeters
                    if (better) {
                        result[result.lastIndex] = TideExtremeEntity(points[i].epochMs, curr, isHigh = isPeak)
                    }
                }
            }
        }
        return result
    }

    fun computeSnapshot(
        points: List<TidePointEntity>,
        extremes: List<TideExtremeEntity>,
        meta: TideStationMetaEntity?,
        targetZone: TimeZone,
        fallbackLocationLabel: String,
        nowMs: Long = VancouverTime.nowMillis(),
    ): TideSnapshot? {
        if (meta?.isInlandNoTides == true || points.size < 2) return null

        val currentHeight = interpolateHeight(points, nowMs)
        val futureHeight = interpolateHeight(points, nowMs + 15 * 60_000L)
        val pastHeight = interpolateHeight(points, nowMs - 15 * 60_000L)
        val isRising = futureHeight >= pastHeight

        val upcoming = extremes.filter { it.epochMs > nowMs }.sortedBy { it.epochMs }
        val nextExtreme = upcoming.firstOrNull()
        val nextHigh = upcoming.firstOrNull { it.isHigh }
        val nextLow = upcoming.firstOrNull { !it.isHigh }

        val todayPoints = points.filter { VancouverTime.isWithinToday(it.epochMs, nowMs, targetZone) }
        val todayMin = todayPoints.minOfOrNull { it.heightMeters }
        val todayMax = todayPoints.maxOfOrNull { it.heightMeters }

        val windowStart = nowMs - 4 * 3_600_000L
        val windowEnd = nowMs + 44 * 3_600_000L
        val chartPoints = points.filter { it.epochMs in windowStart..windowEnd }
            .ifEmpty { points }
        val chartExtremes = extremes.filter { it.epochMs in windowStart..windowEnd }

        return TideSnapshot(
            stationLabel = meta?.stationLabel ?: fallbackLocationLabel,
            providerLabel = meta?.providerLabel ?: "Coastal Tides",
            datumLabel = meta?.datumLabel.orEmpty(),
            currentHeightMeters = currentHeight,
            isRising = isRising,
            nextExtreme = nextExtreme,
            nextHigh = nextHigh,
            nextLow = nextLow,
            todayMinMeters = todayMin,
            todayMaxMeters = todayMax,
            chartPoints = chartPoints,
            chartExtremes = chartExtremes,
        )
    }

    fun interpolateHeight(points: List<TidePointEntity>, targetEpochMs: Long): Double {
        if (points.isEmpty()) return 0.0
        if (targetEpochMs <= points.first().epochMs) return points.first().heightMeters
        if (targetEpochMs >= points.last().epochMs) return points.last().heightMeters

        var low = 0
        var high = points.lastIndex
        while (low <= high) {
            val mid = (low + high) ushr 1
            val midTime = points[mid].epochMs
            when {
                midTime < targetEpochMs -> low = mid + 1
                midTime > targetEpochMs -> high = mid - 1
                else -> return points[mid].heightMeters
            }
        }
        val before = points[high.coerceAtLeast(0)]
        val after = points[low.coerceAtMost(points.lastIndex)]
        val span = (after.epochMs - before.epochMs).toDouble()
        if (abs(span) < 1.0) return before.heightMeters
        val fraction = (targetEpochMs - before.epochMs) / span
        return before.heightMeters + (after.heightMeters - before.heightMeters) * fraction
    }
}
