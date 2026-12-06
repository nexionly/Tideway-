package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "tide_points")
data class TidePointEntity(
    @PrimaryKey val epochMs: Long,
    val heightMeters: Double,
)

@Entity(tableName = "tide_extremes")
data class TideExtremeEntity(
    @PrimaryKey val epochMs: Long,
    val heightMeters: Double,
    val isHigh: Boolean,
)

@Entity(tableName = "tide_station_meta")
data class TideStationMetaEntity(
    @PrimaryKey val id: Int = 1,
    val stationLabel: String,
    val providerLabel: String,
    val datumLabel: String,
    val isInlandNoTides: Boolean,
    val updatedAtMs: Long,
)

@Entity(tableName = "marine_context")
data class MarineContextEntity(
    @PrimaryKey val id: Int = 1,
    val windSpeedKmh: Double,
    val windDirectionDeg: Int,
    val airTempC: Double,
    val sunriseIso: String,
    val sunsetIso: String,
    val timezoneId: String,
    val seaSurfaceTempC: Double? = null,
    val waveHeightM: Double? = null,
    val wavePeriodSec: Double? = null,
    val waveDirectionDeg: Int? = null,
    val swellHeightM: Double? = null,
    val swellPeriodSec: Double? = null,
    val swellDirectionDeg: Int? = null,
    val waterTempSource: String? = null,
    val updatedAtMs: Long,
)

@Entity(tableName = "uv_hourly")
data class UvHourlyEntity(
    @PrimaryKey val epochMs: Long,
    val uvIndex: Double,
    val clearSkyUvIndex: Double,
    val cloudCoverPct: Int,
)

@Entity(tableName = "weather_current")
data class WeatherCurrentEntity(
    @PrimaryKey val id: Int = 1,
    val tempC: Double,
    val feelsLikeC: Double,
    val humidityPct: Int,
    val precipitationMm: Double,
    val weatherCode: Int,
    val cloudCoverPct: Int,
    val pressureHpa: Double,
    val windSpeedKmh: Double,
    val windDirectionDeg: Int,
    val windGustsKmh: Double,
    val isDay: Boolean,
    val timezoneId: String,
    val updatedAtMs: Long,
)

@Entity(tableName = "weather_hourly")
data class WeatherHourlyEntity(
    @PrimaryKey val epochMs: Long,
    val tempC: Double,
    val precipProbPct: Int,
    val weatherCode: Int,
    val isDay: Boolean,
)

@Entity(tableName = "weather_daily")
data class WeatherDailyEntity(
    @PrimaryKey val dayIndex: Int,
    val dateIso: String,
    val weatherCode: Int,
    val tempMaxC: Double,
    val tempMinC: Double,
    val sunriseIso: String,
    val sunsetIso: String,
    val daylightDurationSec: Double,
    val precipProbMaxPct: Int,
    val windMaxKmh: Double,
)

@Entity(tableName = "beach_water_quality")
data class BeachWaterEntity(
    @PrimaryKey val id: String,
    val name: String,
    val area: String,
    val latitude: Double,
    val longitude: Double,
    val vchStationCodes: String,
    val vchReportUrl: String,
    val status: String, // SAFE, ADVISORY, CLOSED, OFF_SEASON
    val ecoliGeoMean: Int?,
    val waterTempC: Double?,
    val salinityPsu: Double?,
    val waveHeightM: Double?,
    val sampledDateIso: String?,
    val isSeasonalOff: Boolean,
    val statusNote: String,
    val isFavorite: Boolean,
    val updatedAtMs: Long,
)

@Entity(tableName = "sync_metadata")
data class SyncMetadataEntity(
    @PrimaryKey val streamKey: String,
    val lastSyncedAtMs: Long,
)
