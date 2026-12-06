package com.example.data.repository

import com.example.data.local.MarineContextEntity
import com.example.data.local.SyncMetadataDao
import com.example.data.local.SyncMetadataEntity
import com.example.data.local.TideDao
import com.example.data.local.UvDao
import com.example.data.local.UvHourlyEntity
import com.example.data.local.WeatherCurrentEntity
import com.example.data.local.WeatherDailyEntity
import com.example.data.local.WeatherDao
import com.example.data.local.WeatherHourlyEntity
import com.example.data.remote.NdbcBuoyFetcher
import com.example.data.remote.OpenMeteoForecastApi
import com.example.data.remote.OpenMeteoMarineApi
import com.example.util.MarineLocation
import com.example.util.UnitFormatters
import com.example.util.UvCategory
import com.example.util.VancouverTime
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import java.util.TimeZone
import kotlin.math.abs
import kotlin.math.roundToInt

data class UvSnapshot(
    val currentUv: Double,
    val currentClearSkyUv: Double,
    val cloudCoverPct: Int,
    val attenuationPct: Int,
    val category: UvCategory,
    val peakUvToday: Double,
    val peakTimeEpochMs: Long?,
    val sunriseEpochMs: Long?,
    val sunsetEpochMs: Long?,
    val daylightCurve: List<UvHourlyEntity>,
)

data class WeatherSnapshot(
    val current: WeatherCurrentEntity,
    val todayHighC: Double?,
    val todayLowC: Double?,
    val todayPrecipProbPct: Int?,
    val sunriseEpochMs: Long?,
    val sunsetEpochMs: Long?,
    val nextSunriseEpochMs: Long?,
    val daylightDurationSec: Double?,
    val next24Hours: List<WeatherHourlyEntity>,
    val dailyForecast: List<WeatherDailyEntity>,
)

class UvRepository(
    private val openMeteoForecastApi: OpenMeteoForecastApi,
    private val openMeteoMarineApi: OpenMeteoMarineApi,
    private val ndbcBuoyFetcher: NdbcBuoyFetcher,
    private val uvDao: UvDao,
    private val weatherDao: WeatherDao,
    private val tideDao: TideDao,
    private val syncMetadataDao: SyncMetadataDao,
) {
    companion object {
        const val STREAM_KEY = "uv_weather_active"
    }

    val uvHourlyFlow: Flow<List<UvHourlyEntity>> = uvDao.observeUvHourly()
    val weatherCurrentFlow: Flow<WeatherCurrentEntity?> = weatherDao.observeCurrentWeather()
    val weatherHourlyFlow: Flow<List<WeatherHourlyEntity>> = weatherDao.observeWeatherHourly()
    val weatherDailyFlow: Flow<List<WeatherDailyEntity>> = weatherDao.observeWeatherDaily()
    val marineContextFlow: Flow<MarineContextEntity?> = tideDao.observeMarineContext()
    val lastSyncedFlow: Flow<Long?> = syncMetadataDao.observeLastSynced(STREAM_KEY)

    suspend fun refreshUvAndMarineWeather(location: MarineLocation): Result<String?> = withContext(Dispatchers.IO) {
        runCatching {
            val response = openMeteoForecastApi.getForecast(
                latitude = location.latitude,
                longitude = location.longitude,
                timezone = location.timezoneId.ifBlank { "auto" },
            )
            val hourly = response.hourly ?: throw IllegalStateException("Missing hourly forecast payload")
            val resolvedTzId = response.timezone?.takeIf { it.isNotBlank() } ?: location.timezoneId.ifBlank { "UTC" }
            val targetZone = TimeZone.getTimeZone(resolvedTzId)
            val nowMs = VancouverTime.nowMillis()
            val maxHourlyHorizonMs = nowMs + 48 * 3_600_000L
            val minHourlyHorizonMs = nowMs - 6 * 3_600_000L

            val uvRows = mutableListOf<UvHourlyEntity>()
            val weatherHourlyRows = mutableListOf<WeatherHourlyEntity>()
            var closestIdx = 0
            var closestDiff = Long.MAX_VALUE

            for (i in hourly.time.indices) {
                val epochMs = VancouverTime.parseLocalIsoToEpoch(hourly.time[i], targetZone) ?: continue
                val diff = abs(epochMs - nowMs)
                if (diff < closestDiff) {
                    closestDiff = diff
                    closestIdx = i
                }
                if (epochMs !in minHourlyHorizonMs..maxHourlyHorizonMs) continue

                val uv = (hourly.uvIndex.getOrNull(i) ?: 0.0).coerceAtLeast(0.0)
                val clearUv = (hourly.uvIndexClearSky.getOrNull(i) ?: uv).coerceAtLeast(uv)
                val cloud = (hourly.cloudCover.getOrNull(i) ?: 0).coerceIn(0, 100)
                uvRows.add(
                    UvHourlyEntity(
                        epochMs = epochMs,
                        uvIndex = uv,
                        clearSkyUvIndex = clearUv,
                        cloudCoverPct = cloud,
                    ),
                )

                weatherHourlyRows.add(
                    WeatherHourlyEntity(
                        epochMs = epochMs,
                        tempC = hourly.temperature2m.getOrNull(i) ?: 10.0,
                        precipProbPct = (hourly.precipitationProbability.getOrNull(i) ?: 0).coerceIn(0, 100),
                        weatherCode = hourly.weatherCode.getOrNull(i) ?: 0,
                        isDay = (hourly.isDay.getOrNull(i) ?: 1) == 1,
                    ),
                )
            }

            if (uvRows.isEmpty()) {
                throw IllegalStateException("No hourly forecast data returned by Open-Meteo.")
            }

            val curDto = response.current
            val windSpeed = curDto?.windSpeed10m ?: hourly.windSpeed10m.getOrNull(closestIdx) ?: 0.0
            val windDir = curDto?.windDirection10m ?: hourly.windDirection10m.getOrNull(closestIdx) ?: 0
            val airTemp = curDto?.temperature2m ?: hourly.temperature2m.getOrNull(closestIdx) ?: 10.0
            val currentWeather = WeatherCurrentEntity(
                id = 1,
                tempC = airTemp,
                feelsLikeC = curDto?.apparentTemperature ?: airTemp,
                humidityPct = (curDto?.relativeHumidity2m ?: 70).coerceIn(0, 100),
                precipitationMm = (curDto?.precipitation ?: 0.0).coerceAtLeast(0.0),
                weatherCode = curDto?.weatherCode ?: hourly.weatherCode.getOrNull(closestIdx) ?: 0,
                cloudCoverPct = (curDto?.cloudCover ?: hourly.cloudCover.getOrNull(closestIdx) ?: 0).coerceIn(0, 100),
                pressureHpa = curDto?.pressureMsl ?: 1013.2,
                windSpeedKmh = windSpeed,
                windDirectionDeg = windDir,
                windGustsKmh = curDto?.windGusts10m ?: windSpeed,
                isDay = (curDto?.isDay ?: hourly.isDay.getOrNull(closestIdx) ?: 1) == 1,
                timezoneId = resolvedTzId,
                updatedAtMs = nowMs,
            )

            val dailyDto = response.daily
            val dailyRows = mutableListOf<WeatherDailyEntity>()
            if (dailyDto != null) {
                for (i in dailyDto.time.indices) {
                    dailyRows.add(
                        WeatherDailyEntity(
                            dayIndex = i,
                            dateIso = dailyDto.time[i],
                            weatherCode = dailyDto.weatherCode.getOrNull(i) ?: 0,
                            tempMaxC = dailyDto.temperature2mMax.getOrNull(i) ?: airTemp,
                            tempMinC = dailyDto.temperature2mMin.getOrNull(i) ?: airTemp,
                            sunriseIso = dailyDto.sunrise.getOrNull(i).orEmpty(),
                            sunsetIso = dailyDto.sunset.getOrNull(i).orEmpty(),
                            daylightDurationSec = dailyDto.daylightDuration.getOrNull(i) ?: 43200.0,
                            precipProbMaxPct = (dailyDto.precipitationProbabilityMax.getOrNull(i) ?: 0).coerceIn(0, 100),
                            windMaxKmh = dailyDto.windSpeed10mMax.getOrNull(i) ?: windSpeed,
                        ),
                    )
                }
            }

            uvDao.replaceUvHourly(uvRows)
            weatherDao.replaceWeatherForecast(
                current = currentWeather,
                hourly = weatherHourlyRows,
                daily = dailyRows,
            )

            val sunriseIso = dailyDto?.sunrise?.firstOrNull().orEmpty()
            val sunsetIso = dailyDto?.sunset?.firstOrNull().orEmpty()

            // Fetch live physical buoy water temp (NOAA NDBC / Environment Canada) and
            // Open-Meteo Marine sea-snapped conditions concurrently (gracefully null inland)
            val (marineCurrent, nearestBuoy) = coroutineScope {
                val marineDeferred = async {
                    val primary = runCatching {
                        openMeteoMarineApi.getMarineCurrent(
                            latitude = location.latitude,
                            longitude = location.longitude,
                            timezone = resolvedTzId,
                            cellSelection = "sea",
                        ).current
                    }.getOrNull()
                    if (primary?.seaSurfaceTemperature != null || !location.isVancouverArea) {
                        primary
                    } else {
                        // English Bay offshore fallback for sheltered inner-harbour Vancouver coordinates
                        runCatching {
                            openMeteoMarineApi.getMarineCurrent(
                                latitude = 49.295,
                                longitude = -123.225,
                                timezone = resolvedTzId,
                                cellSelection = "sea",
                            ).current
                        }.getOrNull() ?: primary
                    }
                }
                val buoyDeferred = async {
                    runCatching {
                        ndbcBuoyFetcher.findNearestWaterTempBuoy(
                            latitude = location.latitude,
                            longitude = location.longitude,
                        )
                    }.getOrNull()
                }
                marineDeferred.await() to buoyDeferred.await()
            }

            val resolvedWaterTempC = nearestBuoy?.waterTempC ?: marineCurrent?.seaSurfaceTemperature
            val resolvedWaterTempSource = when {
                nearestBuoy?.waterTempC != null -> "Buoy ${nearestBuoy.stationId}"
                marineCurrent?.seaSurfaceTemperature != null -> "Open-Meteo Marine"
                else -> null
            }

            tideDao.upsertMarineContext(
                MarineContextEntity(
                    id = 1,
                    windSpeedKmh = windSpeed,
                    windDirectionDeg = windDir,
                    airTempC = airTemp,
                    sunriseIso = sunriseIso,
                    sunsetIso = sunsetIso,
                    timezoneId = resolvedTzId,
                    seaSurfaceTempC = resolvedWaterTempC,
                    waterTempSource = resolvedWaterTempSource,
                    waveHeightM = marineCurrent?.waveHeight ?: nearestBuoy?.waveHeightM,
                    wavePeriodSec = marineCurrent?.wavePeriod ?: nearestBuoy?.wavePeriodSec,
                    waveDirectionDeg = marineCurrent?.waveDirection ?: nearestBuoy?.waveDirectionDeg,
                    swellHeightM = marineCurrent?.swellWaveHeight,
                    swellPeriodSec = marineCurrent?.swellWavePeriod,
                    swellDirectionDeg = marineCurrent?.swellWaveDirection,
                    updatedAtMs = nowMs,
                ),
            )
            syncMetadataDao.upsertSync(SyncMetadataEntity(STREAM_KEY, nowMs))
            resolvedTzId
        }
    }

    fun computeSnapshot(
        hourly: List<UvHourlyEntity>,
        marineContext: MarineContextEntity?,
        targetZone: TimeZone,
        nowMs: Long = VancouverTime.nowMillis(),
    ): UvSnapshot? {
        if (hourly.isEmpty()) return null

        val currentPoint = hourly.minByOrNull { abs(it.epochMs - nowMs) } ?: hourly.first()
        val todayPoints = hourly.filter { VancouverTime.isWithinToday(it.epochMs, nowMs, targetZone) }
            .ifEmpty { hourly.take(24) }

        val peakEntry = todayPoints.maxByOrNull { it.uvIndex }
        val peakUv = peakEntry?.uvIndex ?: 0.0

        val contextZone = marineContext?.timezoneId?.takeIf { it.isNotBlank() }
            ?.let { TimeZone.getTimeZone(it) } ?: targetZone

        val sunriseMs = marineContext?.sunriseIso?.takeIf { it.isNotBlank() }
            ?.let { VancouverTime.parseLocalIsoToEpoch(it, contextZone) }
        val sunsetMs = marineContext?.sunsetIso?.takeIf { it.isNotBlank() }
            ?.let { VancouverTime.parseLocalIsoToEpoch(it, contextZone) }

        val daylightPoints = if (sunriseMs != null && sunsetMs != null) {
            val padStart = sunriseMs - 3_600_000L
            val padEnd = sunsetMs + 3_600_000L
            todayPoints.filter { it.epochMs in padStart..padEnd }.ifEmpty { todayPoints }
        } else {
            todayPoints.filter { it.uvIndex > 0.0 || it.clearSkyUvIndex > 0.0 }.ifEmpty { todayPoints }
        }

        val attenuationPct = if (currentPoint.clearSkyUvIndex > 0.3) {
            (((currentPoint.clearSkyUvIndex - currentPoint.uvIndex) / currentPoint.clearSkyUvIndex) * 100.0)
                .roundToInt()
                .coerceIn(0, 100)
        } else {
            (currentPoint.cloudCoverPct * 0.65).roundToInt().coerceIn(0, 100)
        }

        return UvSnapshot(
            currentUv = currentPoint.uvIndex,
            currentClearSkyUv = currentPoint.clearSkyUvIndex,
            cloudCoverPct = currentPoint.cloudCoverPct,
            attenuationPct = attenuationPct,
            category = UnitFormatters.classifyUv(currentPoint.uvIndex),
            peakUvToday = peakUv,
            peakTimeEpochMs = peakEntry?.epochMs,
            sunriseEpochMs = sunriseMs,
            sunsetEpochMs = sunsetMs,
            daylightCurve = daylightPoints,
        )
    }

    fun computeWeatherSnapshot(
        current: WeatherCurrentEntity?,
        hourly: List<WeatherHourlyEntity>,
        daily: List<WeatherDailyEntity>,
        targetZone: TimeZone,
        nowMs: Long = VancouverTime.nowMillis(),
    ): WeatherSnapshot? {
        if (current == null) return null

        val tz = current.timezoneId.takeIf { it.isNotBlank() }
            ?.let { TimeZone.getTimeZone(it) } ?: targetZone

        val today = daily.firstOrNull()
        val tomorrow = daily.getOrNull(1)
        val sunriseMs = today?.sunriseIso?.takeIf { it.isNotBlank() }
            ?.let { VancouverTime.parseLocalIsoToEpoch(it, tz) }
        val sunsetMs = today?.sunsetIso?.takeIf { it.isNotBlank() }
            ?.let { VancouverTime.parseLocalIsoToEpoch(it, tz) }
        val nextSunriseMs = tomorrow?.sunriseIso?.takeIf { it.isNotBlank() }
            ?.let { VancouverTime.parseLocalIsoToEpoch(it, tz) }

        val upcomingHours = hourly
            .filter { it.epochMs >= nowMs - 45 * 60_000L }
            .take(24)
            .ifEmpty { hourly.take(24) }

        return WeatherSnapshot(
            current = current,
            todayHighC = today?.tempMaxC,
            todayLowC = today?.tempMinC,
            todayPrecipProbPct = today?.precipProbMaxPct,
            sunriseEpochMs = sunriseMs,
            sunsetEpochMs = sunsetMs,
            nextSunriseEpochMs = nextSunriseMs,
            daylightDurationSec = today?.daylightDurationSec,
            next24Hours = upcomingHours,
            dailyForecast = daily,
        )
    }
}
