package com.example.data.remote

import com.example.util.GeoMath
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import kotlin.math.roundToInt

data class NdbcBuoyObservation(
    val stationId: String,
    val latitude: Double,
    val longitude: Double,
    val waterTempC: Double?,
    val waveHeightM: Double?,
    val wavePeriodSec: Double?,
    val waveDirectionDeg: Int?,
    val distanceKm: Double = 0.0,
)

/**
 * Fetches live physical buoy readings (NOAA NDBC + Environment Canada Pacific/Atlantic buoys)
 * from the public 5-minute `latest_obs.txt` feed (zero API keys required).
 */
class NdbcBuoyFetcher(
    private val okHttpClient: OkHttpClient,
) {
    companion object {
        const val LATEST_OBS_URL = "https://www.ndbc.noaa.gov/data/latest_obs/latest_obs.txt"
        private const val CACHE_TTL_MS = 10 * 60_000L

        /**
         * Pure parser for NDBC `latest_obs.txt` space-delimited rows:
         * `#STN LAT LON YYYY MM DD hh mm WDIR WSPD GST WVHT DPD APD MWD PRES PTDY ATMP WTMP DEWP VIS TIDE`
         */
        fun parseLatestObs(rawText: String): List<NdbcBuoyObservation> {
            val result = mutableListOf<NdbcBuoyObservation>()
            for (line in rawText.lineSequence()) {
                val trimmed = line.trim()
                if (trimmed.isEmpty() || trimmed.startsWith("#")) continue
                val cols = trimmed.split(Regex("\\s+"))
                if (cols.size < 19) continue

                val stn = cols[0]
                val lat = cols[1].toDoubleOrNull() ?: continue
                val lon = cols[2].toDoubleOrNull() ?: continue
                val wvht = parseMetric(cols[11])
                val dpd = parseMetric(cols[12])
                val mwd = parseMetric(cols[14])?.roundToInt()
                val wtmp = parseMetric(cols[18])

                if (wtmp == null && wvht == null) continue
                result.add(
                    NdbcBuoyObservation(
                        stationId = stn,
                        latitude = lat,
                        longitude = lon,
                        waterTempC = wtmp,
                        waveHeightM = wvht,
                        wavePeriodSec = dpd,
                        waveDirectionDeg = mwd,
                    ),
                )
            }
            return result
        }

        private fun parseMetric(token: String): Double? {
            if (token == "MM" || token.isBlank()) return null
            return token.toDoubleOrNull()
        }
    }

    @Volatile
    private var cachedObs: List<NdbcBuoyObservation> = emptyList()

    @Volatile
    private var cachedAtMs: Long = 0L

    suspend fun findNearestWaterTempBuoy(
        latitude: Double,
        longitude: Double,
        maxDistanceKm: Double = 95.0,
    ): NdbcBuoyObservation? = withContext(Dispatchers.IO) {
        val observations = getOrFetchObservations()
        if (observations.isEmpty()) return@withContext null

        var best: NdbcBuoyObservation? = null
        var bestDist = maxDistanceKm
        for (obs in observations) {
            if (obs.waterTempC == null) continue
            val d = GeoMath.distanceKm(latitude, longitude, obs.latitude, obs.longitude)
            if (d <= bestDist) {
                bestDist = d
                best = obs.copy(distanceKm = d)
            }
        }
        best
    }

    private fun getOrFetchObservations(): List<NdbcBuoyObservation> {
        val now = System.currentTimeMillis()
        if (cachedObs.isNotEmpty() && now - cachedAtMs < CACHE_TTL_MS) {
            return cachedObs
        }
        return runCatching {
            val req = Request.Builder().url(LATEST_OBS_URL).get().build()
            okHttpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@runCatching cachedObs
                val body = resp.body?.string().orEmpty()
                val parsed = parseLatestObs(body)
                if (parsed.isNotEmpty()) {
                    cachedObs = parsed
                    cachedAtMs = now
                }
                parsed
            }
        }.getOrDefault(cachedObs)
    }
}
