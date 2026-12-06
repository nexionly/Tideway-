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

object WeatherCodeMapper {
    fun describe(code: Int, isDay: Boolean = true): WeatherConditionInfo {
        return when (code) {
            0 -> WeatherConditionInfo(
                label = if (isDay) "Clear Sky" else "Clear Night",
                icon = if (isDay) Icons.Rounded.WbSunny else Icons.Rounded.NightsStay,
            )
            1 -> WeatherConditionInfo(
                label = if (isDay) "Mostly Clear" else "Mostly Clear",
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
}
