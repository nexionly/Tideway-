package com.example.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        TidePointEntity::class,
        TideExtremeEntity::class,
        TideStationMetaEntity::class,
        MarineContextEntity::class,
        UvHourlyEntity::class,
        WeatherCurrentEntity::class,
        WeatherHourlyEntity::class,
        WeatherDailyEntity::class,
        BeachWaterEntity::class,
        SyncMetadataEntity::class,
    ],
    version = 3,
    exportSchema = false,
)
abstract class TidewayDatabase : RoomDatabase() {
    abstract fun tideDao(): TideDao
    abstract fun uvDao(): UvDao
    abstract fun weatherDao(): WeatherDao
    abstract fun beachWaterDao(): BeachWaterDao
    abstract fun syncMetadataDao(): SyncMetadataDao

    companion object {
        @Volatile
        private var instance: TidewayDatabase? = null

        fun getInstance(context: Context): TidewayDatabase {
            return instance ?: synchronized(this) {
                instance ?: Room.databaseBuilder(
                    context.applicationContext,
                    TidewayDatabase::class.java,
                    "tideway_marine.db",
                )
                    .fallbackToDestructiveMigration(true)
                    .build()
                    .also { instance = it }
            }
        }
    }
}
