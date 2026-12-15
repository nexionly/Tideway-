package com.example.widget

import android.content.Context
import com.example.data.local.BeachWaterEntity
import com.example.data.local.MarineContextEntity
import com.example.data.local.TideStationMetaEntity
import com.example.data.prefs.UserPreferences
import com.example.data.remote.MarineNetworkModule
import com.example.data.remote.NdbcBuoyFetcher
import com.example.data.repository.TideSnapshot
import com.example.data.repository.UvSnapshot
import com.example.data.repository.WeatherSnapshot
import com.example.ui.viewmodel.AppContainer
import com.example.util.LunarAstronomy
import com.example.util.LunarSnapshot
import com.example.util.MarineLocation
import com.example.util.VancouverTime
import com.example.util.WeatherCodeMapper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

data class FavoriteSpotWidgetSummary(
    val location: MarineLocation,
    val airTempC: Double?,
    val conditionLabel: String,
    val waterTempC: Double?,
    val waveHeightM: Double?,
)

data class TidewayWidgetData(
    val preferences: UserPreferences,
    val nowMs: Long,
    val tideSnapshot: TideSnapshot?,
    val tideStationMeta: TideStationMetaEntity?,
    val marineContext: MarineContextEntity?,
    val weatherSnapshot: WeatherSnapshot?,
    val uvSnapshot: UvSnapshot?,
    val lunarSnapshot: LunarSnapshot,
    val selectedBeach: BeachWaterEntity?,
) {
    val activeLocation: MarineLocation
        get() = preferences.location

    val isInlandNoTides: Boolean
        get() = tideStationMeta?.isInlandNoTides == true
}

/**
 * Loads live and Room-cached coastal telemetry for all Tideway home screen widgets.
 */
object WidgetDataLoader {
    private const val PREFS_FAV_CACHE = "tideway_widget_fav_cache"
    private const val KEY_FAV_CACHE_TIME = "cached_at_ms"
    private const val FAV_CACHE_TTL_MS = 20 * 60_000L

    suspend fun loadSnapshot(
        context: Context,
        forceNetworkRefresh: Boolean = false,
    ): TidewayWidgetData = withContext(Dispatchers.IO) {
        val container = AppContainer(context.applicationContext)
        val prefs = container.prefsRepository.preferencesFlow.first()
        val loc = prefs.location

        if (forceNetworkRefresh) {
            coroutineScope {
                val tideJob = async { runCatching { container.tideRepository.refreshTides(loc) } }
                val uvJob = async { runCatching { container.uvRepository.refreshUvAndMarineWeather(loc) } }
                val waterJob = async {
                    if (loc.isVancouverArea) {
                        runCatching {
                            container.waterQualityRepository.ensureSeeded()
                            container.waterQualityRepository.refreshBeaches()
                        }
                    }
                }
                tideJob.await()
                uvJob.await()
                waterJob.await()
            }
        } else if (loc.isVancouverArea) {
            runCatching { container.waterQualityRepository.ensureSeeded() }
        }

        val nowMs = VancouverTime.nowMillis()
        val tidePoints = container.tideRepository.tidePointsFlow.first()
        val tideExtremes = container.tideRepository.tideExtremesFlow.first()
        val tideMeta = container.tideRepository.tideStationMetaFlow.first()
        val marineContext = container.tideRepository.marineContextFlow.first()
        val uvHourly = container.uvRepository.uvHourlyFlow.first()
        val weatherCurrent = container.uvRepository.weatherCurrentFlow.first()
        val weatherHourly = container.uvRepository.weatherHourlyFlow.first()
        val weatherDaily = container.uvRepository.weatherDailyFlow.first()
        val beaches = container.waterQualityRepository.beachesFlow.first()

        // If database is completely empty on first widget placement, trigger a one-shot sync
        if (!forceNetworkRefresh && tidePoints.isEmpty() && weatherCurrent == null) {
            return@withContext loadSnapshot(context, forceNetworkRefresh = true)
        }

        val targetZone = loc.timeZone
        val tideSnapshot = container.tideRepository.computeSnapshot(
            points = tidePoints,
            extremes = tideExtremes,
            meta = tideMeta,
            targetZone = targetZone,
            fallbackLocationLabel = loc.shortLabel,
            nowMs = nowMs,
        )
        val uvSnapshot = container.uvRepository.computeSnapshot(
            hourly = uvHourly,
            marineContext = marineContext,
            targetZone = targetZone,
            nowMs = nowMs,
        )
        val weatherSnapshot = container.uvRepository.computeWeatherSnapshot(
            current = weatherCurrent,
            hourly = weatherHourly,
            daily = weatherDaily,
            targetZone = targetZone,
            nowMs = nowMs,
        )
        val lunarSnapshot = LunarAstronomy.compute(
            epochMs = nowMs,
            latitudeDeg = loc.latitude,
            longitudeDeg = loc.longitude,
            targetZone = targetZone,
        )
        val selectedBeach = beaches.firstOrNull { it.id == prefs.selectedBeachId }
            ?: beaches.firstOrNull { it.isFavorite }
            ?: beaches.firstOrNull()

        TidewayWidgetData(
            preferences = prefs,
            nowMs = nowMs,
            tideSnapshot = tideSnapshot,
            tideStationMeta = tideMeta,
            marineContext = marineContext,
            weatherSnapshot = weatherSnapshot,
            uvSnapshot = uvSnapshot,
            lunarSnapshot = lunarSnapshot,
            selectedBeach = selectedBeach,
        )
    }

    /**
     * Picks up to 3 favorite locations (filling from active location & popular presets if fewer than 3 are saved)
     * and loads live air temp + water temp summaries with a lightweight 20-minute SharedPreferences cache.
     */
    suspend fun loadFavoriteSummaries(
        context: Context,
        data: TidewayWidgetData,
        forceNetworkRefresh: Boolean = false,
    ): List<FavoriteSpotWidgetSummary> = withContext(Dispatchers.IO) {
        val spots = resolveFavoriteStripLocations(
            favorites = data.preferences.favoriteLocations,
            activeLocation = data.activeLocation,
        )

        val cachePrefs = context.applicationContext.getSharedPreferences(PREFS_FAV_CACHE, Context.MODE_PRIVATE)
        val nowMs = System.currentTimeMillis()
        val cachedAt = cachePrefs.getLong(KEY_FAV_CACHE_TIME, 0L)
        val canUseCache = !forceNetworkRefresh && (nowMs - cachedAt) < FAV_CACHE_TTL_MS

        val ndbcFetcher = NdbcBuoyFetcher(MarineNetworkModule.okHttpClient)

        val summaries = coroutineScope {
            spots.map { spot ->
                async {
                    val key = spotCacheKey(spot)
                    // Fast path: if this spot is the active location, use fresh Room data directly!
                    if (spot.sameLocationAs(data.activeLocation) && data.weatherSnapshot != null) {
                        val cur = data.weatherSnapshot.current
                        val summary = FavoriteSpotWidgetSummary(
                            location = spot,
                            airTempC = cur.tempC,
                            conditionLabel = WeatherCodeMapper.describe(cur.weatherCode, cur.isDay).label,
                            waterTempC = data.marineContext?.seaSurfaceTempC,
                            waveHeightM = data.marineContext?.swellHeightM ?: data.marineContext?.waveHeightM,
                        )
                        saveSpotCache(cachePrefs, key, summary)
                        return@async summary
                    }

                    if (canUseCache) {
                        readSpotCache(cachePrefs, key, spot)?.let { return@async it }
                    }

                    val forecast = runCatching {
                        MarineNetworkModule.openMeteoForecastApi.getForecast(
                            latitude = spot.latitude,
                            longitude = spot.longitude,
                            timezone = spot.timezoneId.ifBlank { "auto" },
                            forecastDays = 1,
                        ).current
                    }.getOrNull()

                    val marine = runCatching {
                        MarineNetworkModule.openMeteoMarineApi.getMarineCurrent(
                            latitude = spot.latitude,
                            longitude = spot.longitude,
                            timezone = spot.timezoneId.ifBlank { "auto" },
                            cellSelection = "sea",
                        ).current
                    }.getOrNull()

                    val buoy = runCatching {
                        ndbcFetcher.findNearestWaterTempBuoy(spot.latitude, spot.longitude)
                    }.getOrNull()

                    val airTemp = forecast?.temperature2m
                    val cond = forecast?.let {
                        WeatherCodeMapper.describe(it.weatherCode ?: 0, (it.isDay ?: 1) == 1).label
                    } ?: "Tap to load"
                    val waterTemp = buoy?.waterTempC ?: marine?.seaSurfaceTemperature
                    val waveH = marine?.swellWaveHeight ?: marine?.waveHeight ?: buoy?.waveHeightM

                    val summary = FavoriteSpotWidgetSummary(
                        location = spot,
                        airTempC = airTemp,
                        conditionLabel = cond,
                        waterTempC = waterTemp,
                        waveHeightM = waveH,
                    )
                    if (airTemp != null || waterTemp != null) {
                        saveSpotCache(cachePrefs, key, summary)
                        summary
                    } else {
                        readSpotCache(cachePrefs, key, spot) ?: summary
                    }
                }
            }.awaitAll()
        }

        cachePrefs.edit().putLong(KEY_FAV_CACHE_TIME, nowMs).apply()
        summaries
    }

    /**
     * Pure deterministic selection of up to 3 spots for the Favorite Locations Strip widget.
     */
    fun resolveFavoriteStripLocations(
        favorites: List<MarineLocation>,
        activeLocation: MarineLocation,
        limit: Int = 3,
    ): List<MarineLocation> {
        val result = mutableListOf<MarineLocation>()
        for (fav in favorites) {
            if (result.size >= limit) break
            if (result.none { it.sameLocationAs(fav) }) result.add(fav)
        }
        if (result.size < limit && result.none { it.sameLocationAs(activeLocation) }) {
            result.add(activeLocation)
        }
        for (preset in MarineLocation.POPULAR_PRESETS) {
            if (result.size >= limit) break
            if (result.none { it.sameLocationAs(preset) }) result.add(preset)
        }
        return result.take(limit)
    }

    private fun spotCacheKey(loc: MarineLocation): String =
        "spot_${(loc.latitude * 100).toInt()}_${(loc.longitude * 100).toInt()}"

    private fun saveSpotCache(
        prefs: android.content.SharedPreferences,
        key: String,
        summary: FavoriteSpotWidgetSummary,
    ) {
        val encoded = listOf(
            summary.airTempC?.toString().orEmpty(),
            summary.conditionLabel.replace("|", " "),
            summary.waterTempC?.toString().orEmpty(),
            summary.waveHeightM?.toString().orEmpty(),
        ).joinToString("|")
        prefs.edit().putString(key, encoded).apply()
    }

    private fun readSpotCache(
        prefs: android.content.SharedPreferences,
        key: String,
        location: MarineLocation,
    ): FavoriteSpotWidgetSummary? {
        val raw = prefs.getString(key, null) ?: return null
        val parts = raw.split("|")
        if (parts.size < 4) return null
        return FavoriteSpotWidgetSummary(
            location = location,
            airTempC = parts[0].toDoubleOrNull(),
            conditionLabel = parts[1].ifBlank { "Coastal" },
            waterTempC = parts[2].toDoubleOrNull(),
            waveHeightM = parts[3].toDoubleOrNull(),
        )
    }
}
