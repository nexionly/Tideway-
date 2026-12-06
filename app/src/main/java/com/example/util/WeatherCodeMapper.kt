package com.example.util

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.FilterDrama
import androidx.compose.material.icons.rounded.Grain
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.Thunderstorm
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.ui.graphics.vector.ImageVector

data class WeatherConditionInfo(
    val label: String,
    val icon: ImageVector,
)

enum class WeatherScene {
    SUNNY_WARM,
    SUNNY_MILD,
    CLEAR_COOL,
    PARTLY_CLOUDY_MILD,
    CLOUDY_FOG,
    RAIN,
    STORM,
    SNOW,
    CLEAR_NIGHT,
}

enum class ThermalTone {
    FREEZING,
    COOL,
    MILD,
    WARM,
    HOT,
}

object WeatherCodeMapper {
    fun describe(code: Int, isDay: Boolean = true): WeatherConditionInfo {
        return when (code) {
            0 -> WeatherConditionInfo(
                label = if (isDay) "Clear Sky" else "Clear Night",
                icon = if (isDay) Icons.Rounded.WbSunny else Icons.Rounded.NightsStay,
            )
            1 -> WeatherConditionInfo(
                label = "Mostly Clear",
                icon = if (isDay) Icons.Rounded.WbSunny else Icons.Rounded.NightsStay,
            )
            2 -> WeatherConditionInfo(
                label = "Partly Cloudy",
                icon = Icons.Rounded.FilterDrama,
            )
            3 -> WeatherConditionInfo(
                label = "Overcast",
                icon = Icons.Rounded.Cloud,
            )
            45, 48 -> WeatherConditionInfo(
                label = "Coastal Fog",
                icon = Icons.Rounded.Cloud,
            )
            51, 53, 55 -> WeatherConditionInfo(
                label = "Drizzle",
                icon = Icons.Rounded.Grain,
            )
            56, 57 -> WeatherConditionInfo(
                label = "Freezing Drizzle",
                icon = Icons.Rounded.AcUnit,
            )
            61 -> WeatherConditionInfo(
                label = "Light Rain",
                icon = Icons.Rounded.WaterDrop,
            )
            63 -> WeatherConditionInfo(
                label = "Rain",
                icon = Icons.Rounded.WaterDrop,
            )
            65 -> WeatherConditionInfo(
                label = "Heavy Rain",
                icon = Icons.Rounded.WaterDrop,
            )
            66, 67 -> WeatherConditionInfo(
                label = "Freezing Rain",
                icon = Icons.Rounded.AcUnit,
            )
            71, 73, 75, 77 -> WeatherConditionInfo(
                label = "Snow",
                icon = Icons.Rounded.AcUnit,
            )
            80, 81, 82 -> WeatherConditionInfo(
                label = "Rain Showers",
                icon = Icons.Rounded.WaterDrop,
            )
            85, 86 -> WeatherConditionInfo(
                label = "Snow Showers",
                icon = Icons.Rounded.AcUnit,
            )
            95, 96, 99 -> WeatherConditionInfo(
                label = "Thunderstorm",
                icon = Icons.Rounded.Thunderstorm,
            )
            else -> WeatherConditionInfo(
                label = "Cloudy",
                icon = Icons.Rounded.Cloud,
            )
        }
    }

    fun resolveScene(
        weatherCode: Int,
        isDay: Boolean,
        tempC: Double,
        cloudCoverPct: Int = 0,
    ): WeatherScene {
        return when {
            weatherCode in setOf(56, 57, 66, 67, 71, 73, 75, 77, 85, 86) -> WeatherScene.SNOW
            weatherCode in setOf(95, 96, 99) -> WeatherScene.STORM
            weatherCode in setOf(51, 53, 55, 61, 63, 65, 80, 81, 82) -> {
                if (tempC <= 0.5) WeatherScene.SNOW else WeatherScene.RAIN
            }
            weatherCode in setOf(45, 48) -> WeatherScene.CLOUDY_FOG
            !isDay -> {
                if (weatherCode == 3 && cloudCoverPct >= 85) {
                    WeatherScene.CLOUDY_FOG
                } else {
                    WeatherScene.CLEAR_NIGHT
                }
            }
            weatherCode == 3 || cloudCoverPct >= 82 -> WeatherScene.CLOUDY_FOG
            tempC >= 20.0 -> WeatherScene.SUNNY_WARM
            tempC <= 10.0 -> WeatherScene.CLEAR_COOL
            weatherCode == 2 -> WeatherScene.PARTLY_CLOUDY_MILD
            else -> WeatherScene.SUNNY_MILD
        }
    }

    fun resolveThermalTone(tempC: Double): ThermalTone = when {
        tempC <= 1.0 -> ThermalTone.FREEZING
        tempC <= 10.0 -> ThermalTone.COOL
        tempC < 20.0 -> ThermalTone.MILD
        tempC < 27.0 -> ThermalTone.WARM
        else -> ThermalTone.HOT
    }
}
