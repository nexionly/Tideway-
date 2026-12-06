package com.example.util

import java.util.Locale
import kotlin.math.roundToInt

enum class UnitSystem {
    METRIC,
    IMPERIAL,
}

enum class ThemePreference {
    SYSTEM,
    LIGHT,
    DARK,
}

enum class FitzpatrickSkinType(
    val code: String,
    val label: String,
    val toneDescription: String,
    // Standard minimal erythemal dose (MED) constant in UV-index-minutes before sunburn onset
    val uvIndexMinutesThreshold: Double,
) {
    TYPE_1("I", "Type I", "Very fair · burns very easily", 133.0),
    TYPE_2("II", "Type II", "Fair · burns easily", 167.0),
    TYPE_3("III", "Type III", "Light olive · burns moderately", 200.0),
    TYPE_4("IV", "Type IV", "Medium · tans easily", 300.0),
    TYPE_5("V", "Type V", "Brown · rarely burns", 400.0),
    TYPE_6("VI", "Type VI", "Deep brown · very rarely burns", 600.0),
}

enum class UvCategory(
    val label: String,
    val advice: String,
) {
    LOW("Low", "Minimal protection required for normal outdoor time."),
    MODERATE("Moderate", "Wear sunglasses and SPF 30+ near reflective water."),
    HIGH("High", "Apply SPF 30+, wear a brimmed hat, seek shade midday."),
    VERY_HIGH("Very High", "Extra protection required — unprotected skin burns rapidly."),
    EXTREME("Extreme", "Take full sun precautions and avoid peak midday exposure."),
}

object UnitFormatters {
    private const val METERS_TO_FEET = 3.28084
    private const val KMH_TO_MPH = 0.621371

    fun convertHeight(meters: Double, unitSystem: UnitSystem): Double {
        return if (unitSystem == UnitSystem.METRIC) meters else meters * METERS_TO_FEET
    }

    fun heightUnit(unitSystem: UnitSystem): String {
        return if (unitSystem == UnitSystem.METRIC) "m" else "ft"
    }

    fun formatHeightValue(meters: Double, unitSystem: UnitSystem): String {
        val value = convertHeight(meters, unitSystem)
        return String.format(Locale.US, "%.1f", value)
    }

    fun formatHeight(meters: Double, unitSystem: UnitSystem): String {
        return "${formatHeightValue(meters, unitSystem)} ${heightUnit(unitSystem)}"
    }

    fun formatTemperature(celsius: Double, unitSystem: UnitSystem): String {
        return if (unitSystem == UnitSystem.METRIC) {
            String.format(Locale.US, "%.1f°C", celsius)
        } else {
            val f = celsius * 9.0 / 5.0 + 32.0
            String.format(Locale.US, "%.1f°F", f)
        }
    }

    fun formatTemperatureRounded(celsius: Double, unitSystem: UnitSystem): String {
        return if (unitSystem == UnitSystem.METRIC) {
            "${celsius.roundToInt()}°"
        } else {
            val f = celsius * 9.0 / 5.0 + 32.0
            "${f.roundToInt()}°"
        }
    }

    fun formatPressure(hpa: Double, unitSystem: UnitSystem): String {
        return if (unitSystem == UnitSystem.METRIC) {
            "${hpa.roundToInt()} hPa"
        } else {
            val inHg = hpa * 0.02952998
            String.format(Locale.US, "%.2f inHg", inHg)
        }
    }

    fun formatDaylightSeconds(seconds: Double): String {
        val totalMinutes = (seconds / 60.0).roundToInt().coerceAtLeast(0)
        val h = totalMinutes / 60
        val m = totalMinutes % 60
        return "${h}h ${m}m"
    }

    fun formatWindSpeed(kmh: Double, unitSystem: UnitSystem): String {
        return if (unitSystem == UnitSystem.METRIC) {
            "${kmh.roundToInt()} km/h"
        } else {
            "${(kmh * KMH_TO_MPH).roundToInt()} mph"
        }
    }

    fun formatWaveHeight(meters: Double, unitSystem: UnitSystem): String {
        val value = convertHeight(meters, unitSystem)
        return String.format(Locale.US, "%.1f %s", value, heightUnit(unitSystem))
    }

    fun formatCompassDirection(degrees: Int): String {
        val dirs = listOf("N", "NNE", "NE", "ENE", "E", "ESE", "SE", "SSE", "S", "SSW", "SW", "WSW", "W", "WNW", "NW", "NNW")
        val normalized = ((degrees % 360) + 360) % 360
        val index = ((normalized + 11.25) / 22.5).toInt() % 16
        return dirs[index]
    }

    fun classifyUv(uvIndex: Double): UvCategory {
        return when {
            uvIndex < 3.0 -> UvCategory.LOW
            uvIndex < 6.0 -> UvCategory.MODERATE
            uvIndex < 8.0 -> UvCategory.HIGH
            uvIndex < 11.0 -> UvCategory.VERY_HIGH
            else -> UvCategory.EXTREME
        }
    }

    /**
     * Returns safe unprotected exposure minutes, or null when UV is negligible (< 0.5).
     */
    fun safeSunMinutes(uvIndex: Double, skinType: FitzpatrickSkinType): Int? {
        if (uvIndex < 0.5) return null
        val raw = (skinType.uvIndexMinutesThreshold / uvIndex).roundToInt()
        return raw.coerceIn(5, 360)
    }

    fun formatDurationMinutes(minutes: Int?): String {
        if (minutes == null) return "Low Risk"
        val h = minutes / 60
        val m = minutes % 60
        return when {
            h > 0 && m > 0 -> "${h}h ${m}m"
            h > 0 -> "${h}h"
            else -> "${m} min"
        }
    }
}
