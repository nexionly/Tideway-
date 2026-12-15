package com.example.ui.viewmodel

import android.content.Context
import android.location.Geocoder
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.local.BeachWaterEntity
import com.example.data.local.MarineContextEntity
import com.example.data.local.TideStationMetaEntity
import com.example.data.local.TidewayDatabase
import com.example.data.prefs.UserPreferences
import com.example.data.prefs.UserPreferencesRepository
import com.example.data.remote.MarineNetworkModule
import com.example.data.remote.NdbcBuoyFetcher
import com.example.data.remote.VchPortalFetcher
import com.example.data.repository.LocationSearchRepository
import com.example.data.repository.TideRepository
import com.example.data.repository.TideSnapshot
import com.example.data.repository.UvRepository
import com.example.data.repository.UvSnapshot
import com.example.data.repository.WaterQualityRepository
import com.example.data.repository.WeatherSnapshot
import com.example.util.FitzpatrickSkinType
import com.example.util.MarineLocation
import com.example.util.NavSection
import com.example.util.ThemePreference
import com.example.util.UnitSystem
import com.example.util.VancouverTime
import com.example.widget.TidewayWidgetUpdater
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import java.util.TimeZone

class AppContainer(context: Context) {
    val appContext: Context = context.applicationContext
    val database: TidewayDatabase = TidewayDatabase.getInstance(appContext)
    val prefsRepository: UserPreferencesRepository = UserPreferencesRepository(appContext)
    val locationSearchRepository: LocationSearchRepository = LocationSearchRepository(
        geocodingApi = MarineNetworkModule.openMeteoGeocodingApi,
    )

    val tideRepository: TideRepository = TideRepository(
        dfoIwlsApi = MarineNetworkModule.dfoIwlsApi,
        noaaMetaApi = MarineNetworkModule.noaaCoOpsMetaApi,
        noaaDataApi = MarineNetworkModule.noaaCoOpsDataApi,
        openMeteoMarineApi = MarineNetworkModule.openMeteoMarineApi,
        tideDao = database.tideDao(),
        syncMetadataDao = database.syncMetadataDao(),
        prefsRepo = prefsRepository,
    )

    val uvRepository: UvRepository = UvRepository(
        openMeteoForecastApi = MarineNetworkModule.openMeteoForecastApi,
        openMeteoMarineApi = MarineNetworkModule.openMeteoMarineApi,
        ndbcBuoyFetcher = NdbcBuoyFetcher(MarineNetworkModule.okHttpClient),
        uvDao = database.uvDao(),
        weatherDao = database.weatherDao(),
        tideDao = database.tideDao(),
        syncMetadataDao = database.syncMetadataDao(),
    )

    val waterQualityRepository: WaterQualityRepository = WaterQualityRepository(
        openMeteoMarineApi = MarineNetworkModule.openMeteoMarineApi,
        vchPortalFetcher = VchPortalFetcher(MarineNetworkModule.okHttpClient),
        beachWaterDao = database.beachWaterDao(),
        syncMetadataDao = database.syncMetadataDao(),
    )
}

data class TidewayUiState(
    val preferences: UserPreferences = UserPreferences(),
    val nowEpochMs: Long = VancouverTime.nowMillis(),
    val tideSnapshot: TideSnapshot? = null,
    val tideStationMeta: TideStationMetaEntity? = null,
    val marineContext: MarineContextEntity? = null,
    val uvSnapshot: UvSnapshot? = null,
    val weatherSnapshot: WeatherSnapshot? = null,
    val beaches: List<BeachWaterEntity> = emptyList(),
    val selectedBeach: BeachWaterEntity? = null,
    val searchQuery: String = "",
    val locationSearchQuery: String = "",
    val locationSearchResults: List<MarineLocation> = emptyList(),
    val isSearchingLocations: Boolean = false,
    val locationSearchError: String? = null,
    val isRefreshingTides: Boolean = false,
    val isRefreshingUv: Boolean = false,
    val isRefreshingWater: Boolean = false,
    val tideLastSyncedMs: Long? = null,
    val uvLastSyncedMs: Long? = null,
    val waterLastSyncedMs: Long? = null,
    val tideError: String? = null,
    val uvError: String? = null,
    val waterError: String? = null,
) {
    val activeLocation: MarineLocation
        get() = preferences.location

    val favoriteLocations: List<MarineLocation>
        get() = preferences.favoriteLocations

    val isActiveLocationFavorite: Boolean
        get() = preferences.favoriteLocations.any { it.sameLocationAs(activeLocation) }

    val isWaterQualityAvailable: Boolean
        get() = activeLocation.isVancouverArea

    val isInlandNoTides: Boolean
        get() = tideStationMeta?.isInlandNoTides == true

    val isAnyRefreshing: Boolean
        get() = isRefreshingTides || isRefreshingUv || (isWaterQualityAvailable && isRefreshingWater)

    val filteredBeaches: List<BeachWaterEntity>
        get() {
            val q = searchQuery.trim().lowercase()
            if (q.isEmpty()) return beaches
            return beaches.filter {
                it.name.lowercase().contains(q) ||
                    it.area.lowercase().contains(q) ||
                    it.vchStationCodes.lowercase().contains(q)
            }
        }
}

class TidewayViewModel(
    private val appContext: Context,
    private val prefsRepo: UserPreferencesRepository,
    private val locationSearchRepo: LocationSearchRepository,
    private val tideRepo: TideRepository,
    private val uvRepo: UvRepository,
    private val waterRepo: WaterQualityRepository,
) : ViewModel() {

    private val searchQueryFlow = MutableStateFlow("")
    private val locationSearchQueryFlow = MutableStateFlow("")
    private val locationSearchResultsFlow = MutableStateFlow<List<MarineLocation>>(emptyList())
    private val isSearchingLocationsFlow = MutableStateFlow(false)
    private val locationSearchErrorFlow = MutableStateFlow<String?>(null)

    private val refreshingTides = MutableStateFlow(false)
    private val refreshingUv = MutableStateFlow(false)
    private val refreshingWater = MutableStateFlow(false)
    private val tideError = MutableStateFlow<String?>(null)
    private val uvError = MutableStateFlow<String?>(null)
    private val waterError = MutableStateFlow<String?>(null)

    private var locationSearchJob: Job? = null
    private var tideRefreshJob: Job? = null
    private var uvRefreshJob: Job? = null

    private val clockFlow = flow {
        while (true) {
            emit(VancouverTime.nowMillis())
            delay(30_000L)
        }
    }

    private data class TideBundle(
        val snapshot: TideSnapshot?,
        val meta: TideStationMetaEntity?,
        val context: MarineContextEntity?,
        val lastSynced: Long?,
        val isRefreshing: Boolean,
        val error: String?,
    )

    private data class UvBundle(
        val snapshot: UvSnapshot?,
        val lastSynced: Long?,
        val isRefreshing: Boolean,
        val error: String?,
    )

    private data class WaterBundle(
        val beaches: List<BeachWaterEntity>,
        val lastSynced: Long?,
        val isRefreshing: Boolean,
        val error: String?,
        val query: String,
    )

    private data class LocationSearchBundle(
        val query: String,
        val results: List<MarineLocation>,
        val isSearching: Boolean,
        val error: String?,
    )

    private val tideDataFlow = combine(
        tideRepo.tidePointsFlow,
        tideRepo.tideExtremesFlow,
        tideRepo.tideStationMetaFlow,
        tideRepo.marineContextFlow,
        tideRepo.lastSyncedFlow,
    ) { points, extremes, meta, context, synced ->
        arrayOf<Any?>(points, extremes, meta, context, synced)
    }

    @Suppress("UNCHECKED_CAST")
    private val tideBundleFlow = combine(
        tideDataFlow,
        prefsRepo.preferencesFlow,
        clockFlow,
        refreshingTides,
        tideError,
    ) { raw, prefs, nowMs, loading, err ->
        val points = raw[0] as List<com.example.data.local.TidePointEntity>
        val extremes = raw[1] as List<com.example.data.local.TideExtremeEntity>
        val meta = raw[2] as TideStationMetaEntity?
        val context = raw[3] as MarineContextEntity?
        val synced = raw[4] as Long?
        val loc = prefs.location
        val snapshot = tideRepo.computeSnapshot(
            points = points,
            extremes = extremes,
            meta = meta,
            targetZone = loc.timeZone,
            fallbackLocationLabel = loc.shortLabel,
            nowMs = nowMs,
        )
        TideBundle(
            snapshot = snapshot,
            meta = meta,
            context = context,
            lastSynced = synced,
            isRefreshing = loading,
            error = err,
        )
    }

    private val uvDataFlow = combine(
        uvRepo.uvHourlyFlow,
        uvRepo.marineContextFlow,
        uvRepo.lastSyncedFlow,
        prefsRepo.preferencesFlow,
        clockFlow,
    ) { hourly, context, synced, prefs, nowMs ->
        uvRepo.computeSnapshot(hourly, context, prefs.location.timeZone, nowMs) to synced
    }

    private val weatherSnapshotFlow = combine(
        uvRepo.weatherCurrentFlow,
        uvRepo.weatherHourlyFlow,
        uvRepo.weatherDailyFlow,
        prefsRepo.preferencesFlow,
        clockFlow,
    ) { current, hourly, daily, prefs, nowMs ->
        uvRepo.computeWeatherSnapshot(current, hourly, daily, prefs.location.timeZone, nowMs)
    }

    private val uvBundleFlow = combine(
        uvDataFlow,
        refreshingUv,
        uvError,
    ) { (snap, synced), loading, err ->
        UvBundle(
            snapshot = snap,
            lastSynced = synced,
            isRefreshing = loading,
            error = err,
        )
    }

    private val waterBundleFlow = combine(
        waterRepo.beachesFlow,
        waterRepo.lastSyncedFlow,
        refreshingWater,
        waterError,
        searchQueryFlow,
    ) { beaches, synced, loading, err, query ->
        WaterBundle(
            beaches = beaches,
            lastSynced = synced,
            isRefreshing = loading,
            error = err,
            query = query,
        )
    }

    private val locationSearchBundleFlow = combine(
        locationSearchQueryFlow,
        locationSearchResultsFlow,
        isSearchingLocationsFlow,
        locationSearchErrorFlow,
    ) { q, results, searching, err ->
        LocationSearchBundle(q, results, searching, err)
    }

    val uiState: StateFlow<TidewayUiState> = combine(
        prefsRepo.preferencesFlow,
        clockFlow,
        tideBundleFlow,
        uvBundleFlow,
        waterBundleFlow,
    ) { prefs, nowMs, tides, uv, water ->
        val selected = water.beaches.firstOrNull { it.id == prefs.selectedBeachId }
            ?: water.beaches.firstOrNull { it.isFavorite }
            ?: water.beaches.firstOrNull()

        TidewayUiState(
            preferences = prefs,
            nowEpochMs = nowMs,
            tideSnapshot = tides.snapshot,
            tideStationMeta = tides.meta,
            marineContext = tides.context,
            uvSnapshot = uv.snapshot,
            beaches = water.beaches,
            selectedBeach = selected,
            searchQuery = water.query,
            isRefreshingTides = tides.isRefreshing,
            isRefreshingUv = uv.isRefreshing,
            isRefreshingWater = water.isRefreshing,
            tideLastSyncedMs = tides.lastSynced,
            uvLastSyncedMs = uv.lastSynced,
            waterLastSyncedMs = water.lastSynced,
            tideError = tides.error,
            uvError = uv.error,
            waterError = water.error,
        )
    }.combine(weatherSnapshotFlow) { state, weather ->
        state.copy(weatherSnapshot = weather)
    }.combine(locationSearchBundleFlow) { state, locSearch ->
        state.copy(
            locationSearchQuery = locSearch.query,
            locationSearchResults = locSearch.results,
            isSearchingLocations = locSearch.isSearching,
            locationSearchError = locSearch.error,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = TidewayUiState(),
    )

    init {
        viewModelScope.launch {
            val initialPrefs = prefsRepo.preferencesFlow.first()
            if (initialPrefs.location.isVancouverArea) {
                waterRepo.ensureSeeded()
            }
            refreshForLocation(initialPrefs.location)
        }
    }

    fun refreshAll() {
        refreshForLocation(uiState.value.activeLocation)
    }

    private fun refreshForLocation(location: MarineLocation) {
        refreshTides(location)
        refreshUv(location)
        if (location.isVancouverArea) {
            refreshWaterQuality()
        }
    }

    fun refreshTides(targetLocation: MarineLocation = uiState.value.activeLocation) {
        tideRefreshJob?.cancel()
        tideRefreshJob = viewModelScope.launch {
            refreshingTides.value = true
            tideError.value = null
            tideRepo.refreshTides(targetLocation)
                .onSuccess { TidewayWidgetUpdater.requestUpdateAll(appContext) }
                .onFailure { e ->
                    tideError.value = e.localizedMessage ?: "Unable to sync tide predictions."
                }
            refreshingTides.value = false
        }
    }

    fun refreshUv(targetLocation: MarineLocation = uiState.value.activeLocation) {
        uvRefreshJob?.cancel()
        uvRefreshJob = viewModelScope.launch {
            refreshingUv.value = true
            uvError.value = null
            uvRepo.refreshUvAndMarineWeather(targetLocation)
                .onSuccess { resolvedTzId ->
                    // If user detected GPS coordinates without a timezone, persist Open-Meteo's exact IANA timezone
                    if (!resolvedTzId.isNullOrBlank() && resolvedTzId != targetLocation.timezoneId && targetLocation.timezoneId == TimeZone.getDefault().id) {
                        prefsRepo.setLocation(targetLocation.copy(timezoneId = resolvedTzId))
                    }
                    TidewayWidgetUpdater.requestUpdateAll(appContext)
                }
                .onFailure { e ->
                    uvError.value = e.localizedMessage ?: "Unable to sync UV and weather forecast."
                }
            refreshingUv.value = false
        }
    }

    fun refreshWaterQuality() {
        if (!uiState.value.isWaterQualityAvailable) return
        if (refreshingWater.value) return
        viewModelScope.launch {
            refreshingWater.value = true
            waterError.value = null
            waterRepo.refreshBeaches()
                .onSuccess { TidewayWidgetUpdater.requestUpdateAll(appContext) }
                .onFailure { e ->
                    waterError.value = e.localizedMessage ?: "Unable to sync beach water quality."
                }
            refreshingWater.value = false
        }
    }

    fun updateLocationSearchQuery(query: String) {
        locationSearchQueryFlow.value = query
        locationSearchErrorFlow.value = null
        locationSearchJob?.cancel()
        if (query.trim().length < 2) {
            locationSearchResultsFlow.value = emptyList()
            isSearchingLocationsFlow.value = false
            return
        }
        locationSearchJob = viewModelScope.launch {
            isSearchingLocationsFlow.value = true
            delay(320L)
            locationSearchRepo.search(query)
                .onSuccess { results ->
                    locationSearchResultsFlow.value = results
                }
                .onFailure { e ->
                    locationSearchErrorFlow.value = e.localizedMessage ?: "Unable to search locations."
                }
            isSearchingLocationsFlow.value = false
        }
    }

    fun clearLocationSearch() {
        locationSearchJob?.cancel()
        locationSearchQueryFlow.value = ""
        locationSearchResultsFlow.value = emptyList()
        isSearchingLocationsFlow.value = false
        locationSearchErrorFlow.value = null
    }

    fun selectLocation(location: MarineLocation) {
        clearLocationSearch()
        viewModelScope.launch {
            prefsRepo.setLocation(location)
            if (location.isVancouverArea) {
                waterRepo.ensureSeeded()
            }
            refreshForLocation(location)
        }
    }

    fun toggleFavoriteLocation(location: MarineLocation = uiState.value.activeLocation) {
        viewModelScope.launch {
            prefsRepo.toggleFavoriteLocation(location)
            TidewayWidgetUpdater.requestUpdateAll(appContext)
        }
    }

    fun selectCoordinatesFromDevice(latitude: Double, longitude: Double) {
        viewModelScope.launch {
            val resolved = resolveLocationFromCoordinates(latitude, longitude)
            selectLocation(resolved)
        }
    }

    @Suppress("DEPRECATION")
    private suspend fun resolveLocationFromCoordinates(lat: Double, lon: Double): MarineLocation =
        withContext(Dispatchers.IO) {
            val fallbackTz = TimeZone.getDefault().id
            try {
                if (Geocoder.isPresent()) {
                    val geocoder = Geocoder(appContext, Locale.getDefault())
                    val addresses = geocoder.getFromLocation(lat, lon, 1)
                    val addr = addresses?.firstOrNull()
                    if (addr != null) {
                        val city = addr.locality
                            ?: addr.subAdminArea
                            ?: addr.adminArea
                            ?: String.format(Locale.US, "%.2f°, %.2f°", lat, lon)
                        return@withContext MarineLocation(
                            name = city,
                            region = addr.adminArea.orEmpty(),
                            country = addr.countryName.orEmpty(),
                            countryCode = addr.countryCode.orEmpty(),
                            latitude = lat,
                            longitude = lon,
                            timezoneId = fallbackTz,
                        )
                    }
                }
            } catch (_: Exception) {
                // Fallback to coordinates label
            }
            MarineLocation(
                name = String.format(Locale.US, "%.2f°, %.2f°", lat, lon),
                region = "",
                country = "Current Location",
                countryCode = "",
                latitude = lat,
                longitude = lon,
                timezoneId = fallbackTz,
            )
        }

    fun updateSearchQuery(query: String) {
        searchQueryFlow.value = query
    }

    fun selectBeach(beachId: String) {
        viewModelScope.launch {
            prefsRepo.setSelectedBeachId(beachId)
            TidewayWidgetUpdater.requestUpdateAll(appContext)
        }
    }

    fun toggleFavoriteBeach(beach: BeachWaterEntity) {
        viewModelScope.launch {
            waterRepo.toggleFavorite(beach.id, beach.isFavorite)
            TidewayWidgetUpdater.requestUpdateAll(appContext)
        }
    }

    fun setUnitSystem(unitSystem: UnitSystem) {
        viewModelScope.launch {
            prefsRepo.setUnitSystem(unitSystem)
            TidewayWidgetUpdater.requestUpdateAll(appContext)
        }
    }

    fun setThemePreference(theme: ThemePreference) {
        viewModelScope.launch {
            prefsRepo.setThemePreference(theme)
        }
    }

    fun setSkinType(skinType: FitzpatrickSkinType) {
        viewModelScope.launch {
            prefsRepo.setSkinType(skinType)
            TidewayWidgetUpdater.requestUpdateAll(appContext)
        }
    }

    fun moveNavSection(section: NavSection, delta: Int) {
        viewModelScope.launch {
            val state = uiState.value
            val visible = if (state.isWaterQualityAvailable) {
                NavSection.DEFAULT_ORDER.toSet()
            } else {
                NavSection.DEFAULT_ORDER.filterNot { it == NavSection.WATER }.toSet()
            }
            val updated = NavSection.moveSection(
                order = state.preferences.navOrder,
                section = section,
                delta = delta,
                visibleSections = visible,
            )
            prefsRepo.setNavOrder(updated)
        }
    }

    fun reorderVisibleNavSections(reorderedVisible: List<NavSection>) {
        viewModelScope.launch {
            val updated = NavSection.applyVisibleOrder(
                fullOrder = uiState.value.preferences.navOrder,
                reorderedVisible = reorderedVisible,
            )
            prefsRepo.setNavOrder(updated)
        }
    }

    fun resetNavOrder() {
        viewModelScope.launch {
            prefsRepo.setNavOrder(NavSection.DEFAULT_ORDER)
        }
    }

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return TidewayViewModel(
                appContext = container.appContext,
                prefsRepo = container.prefsRepository,
                locationSearchRepo = container.locationSearchRepository,
                tideRepo = container.tideRepository,
                uvRepo = container.uvRepository,
                waterRepo = container.waterQualityRepository,
            ) as T
        }
    }
}
