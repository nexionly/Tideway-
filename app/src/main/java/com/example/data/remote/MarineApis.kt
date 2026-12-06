package com.example.data.remote

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query
import java.util.concurrent.TimeUnit

// ---- Fisheries and Oceans Canada (DFO IWLS) ----

@JsonClass(generateAdapter = true)
data class IwlsTimeSeriesDto(
    @Json(name = "code") val code: String? = null,
)

@JsonClass(generateAdapter = true)
data class IwlsStationDto(
    @Json(name = "id") val id: String,
    @Json(name = "code") val code: String,
    @Json(name = "officialName") val officialName: String? = null,
    @Json(name = "latitude") val latitude: Double? = null,
    @Json(name = "longitude") val longitude: Double? = null,
    @Json(name = "operating") val operating: Boolean? = null,
    @Json(name = "isTidal") val isTidal: Boolean? = null,
    @Json(name = "timeSeries") val timeSeries: List<IwlsTimeSeriesDto>? = null,
)

@JsonClass(generateAdapter = true)
data class IwlsDataPointDto(
    @Json(name = "eventDate") val eventDate: String,
    @Json(name = "value") val value: Double,
    @Json(name = "qcFlagCode") val qcFlagCode: String? = null,
)

interface DfoIwlsApi {
    @GET("api/v1/stations")
    suspend fun getAllStations(): List<IwlsStationDto>

    @GET("api/v1/stations")
    suspend fun findStations(
        @Query("code") code: String,
    ): List<IwlsStationDto>

    @GET("api/v1/stations/{stationId}/data")
    suspend fun getStationData(
        @Path("stationId") stationId: String,
        @Query("time-series-code") timeSeriesCode: String,
        @Query("from") fromUtcIso: String,
        @Query("to") toUtcIso: String,
    ): List<IwlsDataPointDto>
}

// ---- NOAA CO-OPS (United States Tides & Currents) ----

@JsonClass(generateAdapter = true)
data class NoaaStationsResponse(
    @Json(name = "stations") val stations: List<NoaaStationDto> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class NoaaStationDto(
    @Json(name = "id") val id: String,
    @Json(name = "name") val name: String,
    @Json(name = "lat") val lat: Double? = null,
    @Json(name = "lng") val lng: Double? = null,
    @Json(name = "state") val state: String? = null,
)

@JsonClass(generateAdapter = true)
data class NoaaPredictionsResponse(
    @Json(name = "predictions") val predictions: List<NoaaPredictionDto>? = null,
)

@JsonClass(generateAdapter = true)
data class NoaaPredictionDto(
    @Json(name = "t") val t: String,
    @Json(name = "v") val v: String,
    @Json(name = "type") val type: String? = null,
)

interface NoaaCoOpsMetaApi {
    @GET("mdapi/prod/webapi/stations.json")
    suspend fun getTidePredictionStations(
        @Query("type") type: String = "tidepredictions",
    ): NoaaStationsResponse
}

interface NoaaCoOpsDataApi {
    @GET("api/prod/datagetter")
    suspend fun getPredictions(
        @Query("station") stationId: String,
        @Query("begin_date") beginDateUtc: String,
        @Query("end_date") endDateUtc: String,
        @Query("product") product: String = "predictions",
        @Query("datum") datum: String = "MLLW",
        @Query("units") units: String = "metric",
        @Query("time_zone") timeZone: String = "gmt",
        @Query("interval") interval: String = "15",
        @Query("format") format: String = "json",
    ): NoaaPredictionsResponse
}

// ---- Open-Meteo Forecast (Global Weather, Sunrise/Sunset, UV, Cloud, Wind) ----

@JsonClass(generateAdapter = true)
data class OpenMeteoForecastResponse(
    @Json(name = "timezone") val timezone: String? = null,
    @Json(name = "current") val current: OpenMeteoCurrentDto? = null,
    @Json(name = "hourly") val hourly: OpenMeteoHourlyDto? = null,
    @Json(name = "daily") val daily: OpenMeteoDailyDto? = null,
)

@JsonClass(generateAdapter = true)
data class OpenMeteoCurrentDto(
    @Json(name = "time") val time: String? = null,
    @Json(name = "temperature_2m") val temperature2m: Double? = null,
    @Json(name = "relative_humidity_2m") val relativeHumidity2m: Int? = null,
    @Json(name = "apparent_temperature") val apparentTemperature: Double? = null,
    @Json(name = "precipitation") val precipitation: Double? = null,
    @Json(name = "weather_code") val weatherCode: Int? = null,
    @Json(name = "cloud_cover") val cloudCover: Int? = null,
    @Json(name = "pressure_msl") val pressureMsl: Double? = null,
    @Json(name = "wind_speed_10m") val windSpeed10m: Double? = null,
    @Json(name = "wind_direction_10m") val windDirection10m: Int? = null,
    @Json(name = "wind_gusts_10m") val windGusts10m: Double? = null,
    @Json(name = "is_day") val isDay: Int? = null,
)

@JsonClass(generateAdapter = true)
data class OpenMeteoHourlyDto(
    @Json(name = "time") val time: List<String> = emptyList(),
    @Json(name = "uv_index") val uvIndex: List<Double?> = emptyList(),
    @Json(name = "uv_index_clear_sky") val uvIndexClearSky: List<Double?> = emptyList(),
    @Json(name = "cloud_cover") val cloudCover: List<Int?> = emptyList(),
    @Json(name = "wind_speed_10m") val windSpeed10m: List<Double?> = emptyList(),
    @Json(name = "wind_direction_10m") val windDirection10m: List<Int?> = emptyList(),
    @Json(name = "temperature_2m") val temperature2m: List<Double?> = emptyList(),
    @Json(name = "precipitation_probability") val precipitationProbability: List<Int?> = emptyList(),
    @Json(name = "weather_code") val weatherCode: List<Int?> = emptyList(),
    @Json(name = "is_day") val isDay: List<Int?> = emptyList(),
)

@JsonClass(generateAdapter = true)
data class OpenMeteoDailyDto(
    @Json(name = "time") val time: List<String> = emptyList(),
    @Json(name = "weather_code") val weatherCode: List<Int?> = emptyList(),
    @Json(name = "temperature_2m_max") val temperature2mMax: List<Double?> = emptyList(),
    @Json(name = "temperature_2m_min") val temperature2mMin: List<Double?> = emptyList(),
    @Json(name = "sunrise") val sunrise: List<String> = emptyList(),
    @Json(name = "sunset") val sunset: List<String> = emptyList(),
    @Json(name = "daylight_duration") val daylightDuration: List<Double?> = emptyList(),
    @Json(name = "uv_index_max") val uvIndexMax: List<Double?> = emptyList(),
    @Json(name = "precipitation_probability_max") val precipitationProbabilityMax: List<Int?> = emptyList(),
    @Json(name = "wind_speed_10m_max") val windSpeed10mMax: List<Double?> = emptyList(),
)

interface OpenMeteoForecastApi {
    @GET("v1/forecast")
    suspend fun getForecast(
        @Query("latitude") latitude: Double,
        @Query("longitude") longitude: Double,
        @Query("current") current: String = "temperature_2m,relative_humidity_2m,apparent_temperature,precipitation,weather_code,cloud_cover,pressure_msl,wind_speed_10m,wind_direction_10m,wind_gusts_10m,is_day",
        @Query("hourly") hourly: String = "uv_index,uv_index_clear_sky,cloud_cover,wind_speed_10m,wind_direction_10m,temperature_2m,precipitation_probability,weather_code,is_day",
        @Query("daily") daily: String = "weather_code,temperature_2m_max,temperature_2m_min,sunrise,sunset,daylight_duration,uv_index_max,precipitation_probability_max,wind_speed_10m_max",
        @Query("timezone") timezone: String = "auto",
        @Query("forecast_days") forecastDays: Int = 7,
    ): OpenMeteoForecastResponse
}

// ---- Open-Meteo Marine (Global Sea Level MSL, SST & Wave Height) ----

@JsonClass(generateAdapter = true)
data class OpenMeteoMarineResponse(
    @Json(name = "current") val current: OpenMeteoMarineCurrentDto? = null,
    @Json(name = "hourly") val hourly: OpenMeteoMarineHourlyDto? = null,
)

@JsonClass(generateAdapter = true)
data class OpenMeteoMarineCurrentDto(
    @Json(name = "sea_surface_temperature") val seaSurfaceTemperature: Double? = null,
    @Json(name = "wave_height") val waveHeight: Double? = null,
    @Json(name = "wave_direction") val waveDirection: Int? = null,
    @Json(name = "wave_period") val wavePeriod: Double? = null,
    @Json(name = "swell_wave_height") val swellWaveHeight: Double? = null,
    @Json(name = "swell_wave_direction") val swellWaveDirection: Int? = null,
    @Json(name = "swell_wave_period") val swellWavePeriod: Double? = null,
)

@JsonClass(generateAdapter = true)
data class OpenMeteoMarineHourlyDto(
    @Json(name = "time") val time: List<String> = emptyList(),
    @Json(name = "sea_level_height_msl") val seaLevelHeightMsl: List<Double?> = emptyList(),
)

interface OpenMeteoMarineApi {
    @GET("v1/marine")
    suspend fun getMarineCurrent(
        @Query("latitude") latitude: Double,
        @Query("longitude") longitude: Double,
        @Query("current") current: String = "sea_surface_temperature,wave_height,wave_direction,wave_period,swell_wave_height,swell_wave_direction,swell_wave_period",
        @Query("cell_selection") cellSelection: String = "sea",
        @Query("timezone") timezone: String = "auto",
    ): OpenMeteoMarineResponse

    @GET("v1/marine")
    suspend fun getGlobalSeaLevel(
        @Query("latitude") latitude: Double,
        @Query("longitude") longitude: Double,
        @Query("hourly") hourly: String = "sea_level_height_msl",
        @Query("timezone") timezone: String = "GMT",
        @Query("past_days") pastDays: Int = 1,
        @Query("forecast_days") forecastDays: Int = 3,
    ): OpenMeteoMarineResponse
}

// ---- Open-Meteo Geocoding (Global Location Search) ----

@JsonClass(generateAdapter = true)
data class OpenMeteoGeocodingResponse(
    @Json(name = "results") val results: List<GeocodingResultDto>? = null,
)

@JsonClass(generateAdapter = true)
data class GeocodingResultDto(
    @Json(name = "id") val id: Long = 0L,
    @Json(name = "name") val name: String,
    @Json(name = "latitude") val latitude: Double,
    @Json(name = "longitude") val longitude: Double,
    @Json(name = "country_code") val countryCode: String? = null,
    @Json(name = "country") val country: String? = null,
    @Json(name = "admin1") val admin1: String? = null,
    @Json(name = "timezone") val timezone: String? = null,
)

interface OpenMeteoGeocodingApi {
    @GET("v1/search")
    suspend fun searchLocations(
        @Query("name") query: String,
        @Query("count") count: Int = 10,
        @Query("language") language: String = "en",
        @Query("format") format: String = "json",
    ): OpenMeteoGeocodingResponse
}

object MarineNetworkModule {
    val okHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(12, TimeUnit.SECONDS)
            .readTimeout(18, TimeUnit.SECONDS)
            .writeTimeout(12, TimeUnit.SECONDS)
            .addInterceptor { chain ->
                val request = chain.request().newBuilder()
                    .header("User-Agent", "TidewayAndroid/1.1")
                    .header("Accept", "application/json, text/html;q=0.9")
                    .build()
                chain.proceed(request)
            }
            .build()
    }

    private val moshi: Moshi by lazy {
        Moshi.Builder()
            .addLast(KotlinJsonAdapterFactory())
            .build()
    }

    val dfoIwlsApi: DfoIwlsApi by lazy {
        Retrofit.Builder()
            .baseUrl("https://api-iwls.dfo-mpo.gc.ca/")
            .client(okHttpClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(DfoIwlsApi::class.java)
    }

    val noaaCoOpsMetaApi: NoaaCoOpsMetaApi by lazy {
        Retrofit.Builder()
            .baseUrl("https://api.tidesandcurrents.noaa.gov/")
            .client(okHttpClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(NoaaCoOpsMetaApi::class.java)
    }

    val noaaCoOpsDataApi: NoaaCoOpsDataApi by lazy {
        Retrofit.Builder()
            .baseUrl("https://api.tidesandcurrents.noaa.gov/")
            .client(okHttpClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(NoaaCoOpsDataApi::class.java)
    }

    val openMeteoForecastApi: OpenMeteoForecastApi by lazy {
        Retrofit.Builder()
            .baseUrl("https://api.open-meteo.com/")
            .client(okHttpClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(OpenMeteoForecastApi::class.java)
    }

    val openMeteoMarineApi: OpenMeteoMarineApi by lazy {
        Retrofit.Builder()
            .baseUrl("https://marine-api.open-meteo.com/")
            .client(okHttpClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(OpenMeteoMarineApi::class.java)
    }

    val openMeteoGeocodingApi: OpenMeteoGeocodingApi by lazy {
        Retrofit.Builder()
            .baseUrl("https://geocoding-api.open-meteo.com/")
            .client(okHttpClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(OpenMeteoGeocodingApi::class.java)
    }
}
