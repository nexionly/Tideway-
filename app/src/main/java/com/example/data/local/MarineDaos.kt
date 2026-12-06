package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface TideDao {
    @Query("SELECT * FROM tide_points ORDER BY epochMs ASC")
    fun observeTidePoints(): Flow<List<TidePointEntity>>

    @Query("SELECT * FROM tide_extremes ORDER BY epochMs ASC")
    fun observeTideExtremes(): Flow<List<TideExtremeEntity>>

    @Query("SELECT * FROM tide_station_meta WHERE id = 1")
    fun observeTideStationMeta(): Flow<TideStationMetaEntity?>

    @Query("SELECT * FROM marine_context WHERE id = 1")
    fun observeMarineContext(): Flow<MarineContextEntity?>

    @Query("DELETE FROM tide_points")
    suspend fun clearTidePoints()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTidePoints(points: List<TidePointEntity>)

    @Query("DELETE FROM tide_extremes")
    suspend fun clearTideExtremes()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertTideExtremes(extremes: List<TideExtremeEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertTideStationMeta(meta: TideStationMetaEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMarineContext(context: MarineContextEntity)

    @Transaction
    suspend fun replaceTideData(
        points: List<TidePointEntity>,
        extremes: List<TideExtremeEntity>,
        meta: TideStationMetaEntity,
    ) {
        clearTidePoints()
        if (points.isNotEmpty()) insertTidePoints(points)
        clearTideExtremes()
        if (extremes.isNotEmpty()) insertTideExtremes(extremes)
        upsertTideStationMeta(meta)
    }
}

@Dao
interface UvDao {
    @Query("SELECT * FROM uv_hourly ORDER BY epochMs ASC")
    fun observeUvHourly(): Flow<List<UvHourlyEntity>>

    @Query("DELETE FROM uv_hourly")
    suspend fun clearUvHourly()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertUvHourly(rows: List<UvHourlyEntity>)

    @Transaction
    suspend fun replaceUvHourly(rows: List<UvHourlyEntity>) {
        clearUvHourly()
        insertUvHourly(rows)
    }
}

@Dao
interface WeatherDao {
    @Query("SELECT * FROM weather_current WHERE id = 1")
    fun observeCurrentWeather(): Flow<WeatherCurrentEntity?>

    @Query("SELECT * FROM weather_hourly ORDER BY epochMs ASC")
    fun observeWeatherHourly(): Flow<List<WeatherHourlyEntity>>

    @Query("SELECT * FROM weather_daily ORDER BY dayIndex ASC")
    fun observeWeatherDaily(): Flow<List<WeatherDailyEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertCurrentWeather(current: WeatherCurrentEntity)

    @Query("DELETE FROM weather_hourly")
    suspend fun clearWeatherHourly()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWeatherHourly(rows: List<WeatherHourlyEntity>)

    @Query("DELETE FROM weather_daily")
    suspend fun clearWeatherDaily()

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertWeatherDaily(rows: List<WeatherDailyEntity>)

    @Transaction
    suspend fun replaceWeatherForecast(
        current: WeatherCurrentEntity,
        hourly: List<WeatherHourlyEntity>,
        daily: List<WeatherDailyEntity>,
    ) {
        upsertCurrentWeather(current)
        clearWeatherHourly()
        if (hourly.isNotEmpty()) insertWeatherHourly(hourly)
        clearWeatherDaily()
        if (daily.isNotEmpty()) insertWeatherDaily(daily)
    }
}

@Dao
interface BeachWaterDao {
    @Query("SELECT * FROM beach_water_quality ORDER BY isFavorite DESC, name ASC")
    fun observeAllBeaches(): Flow<List<BeachWaterEntity>>

    @Query("SELECT * FROM beach_water_quality")
    suspend fun getAllBeachesSnapshot(): List<BeachWaterEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertBeaches(beaches: List<BeachWaterEntity>)

    @Query("UPDATE beach_water_quality SET isFavorite = :isFavorite WHERE id = :beachId")
    suspend fun setFavorite(beachId: String, isFavorite: Boolean)
}

@Dao
interface SyncMetadataDao {
    @Query("SELECT lastSyncedAtMs FROM sync_metadata WHERE streamKey = :streamKey")
    fun observeLastSynced(streamKey: String): Flow<Long?>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSync(meta: SyncMetadataEntity)
}
