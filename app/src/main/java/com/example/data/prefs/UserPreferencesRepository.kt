package com.example.data.prefs

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.doublePreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.util.FitzpatrickSkinType
import com.example.util.MarineLocation
import com.example.util.NavSection
import com.example.util.ThemePreference
import com.example.util.UnitSystem
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.tidewayDataStore: DataStore<Preferences> by preferencesDataStore(name = "tideway_prefs")

data class UserPreferences(
    val unitSystem: UnitSystem = UnitSystem.METRIC,
    val themePreference: ThemePreference = ThemePreference.SYSTEM,
    val skinType: FitzpatrickSkinType = FitzpatrickSkinType.TYPE_2,
    val selectedBeachId: String = "kitsilano",
    val location: MarineLocation = MarineLocation.VANCOUVER_DEFAULT,
    val navOrder: List<NavSection> = NavSection.DEFAULT_ORDER,
    val favoriteLocations: List<MarineLocation> = emptyList(),
)

class UserPreferencesRepository(private val context: Context) {
    private object Keys {
        val UNIT_SYSTEM = stringPreferencesKey("unit_system")
        val THEME_PREFERENCE = stringPreferencesKey("theme_preference")
        val SKIN_TYPE = stringPreferencesKey("skin_type")
        val SELECTED_BEACH_ID = stringPreferencesKey("selected_beach_id")
        val NAV_ORDER = stringPreferencesKey("nav_order")
        val FAVORITE_LOCATIONS = stringPreferencesKey("favorite_locations")
        val DFO_STATION_UUID = stringPreferencesKey("dfo_station_uuid_07795")

        val LOC_NAME = stringPreferencesKey("loc_name")
        val LOC_REGION = stringPreferencesKey("loc_region")
        val LOC_COUNTRY = stringPreferencesKey("loc_country")
        val LOC_COUNTRY_CODE = stringPreferencesKey("loc_country_code")
        val LOC_LAT = doublePreferencesKey("loc_lat")
        val LOC_LON = doublePreferencesKey("loc_lon")
        val LOC_TIMEZONE = stringPreferencesKey("loc_timezone")
    }

    val preferencesFlow: Flow<UserPreferences> = context.tidewayDataStore.data.map { prefs ->
        val defaultLoc = MarineLocation.VANCOUVER_DEFAULT
        val savedName = prefs[Keys.LOC_NAME]
        val savedLat = prefs[Keys.LOC_LAT]
        val savedLon = prefs[Keys.LOC_LON]
        val location = if (savedName != null && savedLat != null && savedLon != null) {
            MarineLocation(
                name = savedName,
                region = prefs[Keys.LOC_REGION].orEmpty(),
                country = prefs[Keys.LOC_COUNTRY].orEmpty(),
                countryCode = prefs[Keys.LOC_COUNTRY_CODE].orEmpty(),
                latitude = savedLat,
                longitude = savedLon,
                timezoneId = prefs[Keys.LOC_TIMEZONE] ?: "UTC",
            )
        } else {
            defaultLoc
        }

        UserPreferences(
            unitSystem = prefs[Keys.UNIT_SYSTEM]?.let { runCatching { UnitSystem.valueOf(it) }.getOrNull() }
                ?: UnitSystem.METRIC,
            themePreference = prefs[Keys.THEME_PREFERENCE]?.let { runCatching { ThemePreference.valueOf(it) }.getOrNull() }
                ?: ThemePreference.SYSTEM,
            skinType = prefs[Keys.SKIN_TYPE]?.let { runCatching { FitzpatrickSkinType.valueOf(it) }.getOrNull() }
                ?: FitzpatrickSkinType.TYPE_2,
            selectedBeachId = prefs[Keys.SELECTED_BEACH_ID] ?: "kitsilano",
            location = location,
            navOrder = NavSection.parseOrder(prefs[Keys.NAV_ORDER]),
            favoriteLocations = MarineLocation.decodeFavorites(prefs[Keys.FAVORITE_LOCATIONS]),
        )
    }

    suspend fun setUnitSystem(unitSystem: UnitSystem) {
        context.tidewayDataStore.edit { it[Keys.UNIT_SYSTEM] = unitSystem.name }
    }

    suspend fun setThemePreference(theme: ThemePreference) {
        context.tidewayDataStore.edit { it[Keys.THEME_PREFERENCE] = theme.name }
    }

    suspend fun setSkinType(skinType: FitzpatrickSkinType) {
        context.tidewayDataStore.edit { it[Keys.SKIN_TYPE] = skinType.name }
    }

    suspend fun setSelectedBeachId(beachId: String) {
        context.tidewayDataStore.edit { it[Keys.SELECTED_BEACH_ID] = beachId }
    }

    suspend fun setNavOrder(order: List<NavSection>) {
        context.tidewayDataStore.edit { it[Keys.NAV_ORDER] = NavSection.serializeOrder(order) }
    }

    suspend fun toggleFavoriteLocation(location: MarineLocation) {
        context.tidewayDataStore.edit { prefs ->
            val current = MarineLocation.decodeFavorites(prefs[Keys.FAVORITE_LOCATIONS])
            val updated = MarineLocation.toggleFavorite(current, location)
            prefs[Keys.FAVORITE_LOCATIONS] = MarineLocation.encodeFavorites(updated)
        }
    }

    suspend fun setLocation(location: MarineLocation) {
        context.tidewayDataStore.edit {
            it[Keys.LOC_NAME] = location.name
            it[Keys.LOC_REGION] = location.region
            it[Keys.LOC_COUNTRY] = location.country
            it[Keys.LOC_COUNTRY_CODE] = location.countryCode
            it[Keys.LOC_LAT] = location.latitude
            it[Keys.LOC_LON] = location.longitude
            it[Keys.LOC_TIMEZONE] = location.timezoneId
        }
    }

    suspend fun getCachedStationUuid(): String? {
        return context.tidewayDataStore.data.first()[Keys.DFO_STATION_UUID]
    }

    suspend fun saveStationUuid(uuid: String) {
        context.tidewayDataStore.edit { it[Keys.DFO_STATION_UUID] = uuid }
    }
}
