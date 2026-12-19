package com.example.util

import java.util.Calendar
import java.util.TimeZone
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.acos
import kotlin.math.asin
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.tan

enum class SolarPhase(val label: String) {
    DAYLIGHT("Daylight"),
    GOLDEN_HOUR("Golden Hour"),
    CIVIL_TWILIGHT("Civil Twilight"),
    NAUTICAL_TWILIGHT("Nautical Twilight"),
    ASTRONOMICAL_TWILIGHT("Astronomical"),
    NIGHT("Night"),
}

sealed class TwilightBand {
    data class Window(val dawnMs: Long, val duskMs: Long) : TwilightBand()
    data object AlwaysAbove : TwilightBand()
    data object AlwaysBelow : TwilightBand()
}

data class SolarTwilightSnapshot(
    val solarNoonMs: Long,
    val maxElevationDeg: Int,
    val currentAltitudeDeg: Double,
    val currentPhase: SolarPhase,
    val sunriseSunset: TwilightBand,       // -0.833° official sunrise / sunset
    val goldenHour: TwilightBand,          // +6.0° morning end / evening start
    val civilTwilight: TwilightBand,       // -6.0° First Light / Last Light
    val nauticalTwilight: TwilightBand,    // -12.0° Nautical Dawn / Dusk (sea horizon)
    val astronomicalTwilight: TwilightBand,// -18.0° Astronomical Dawn / Dusk (full dark)
)

/**
 * Pure-Kotlin NOAA solar ephemeris calculator for Civil, Nautical, and Astronomical twilight,
 * Golden Hour, Solar Noon, and live solar elevation worldwide — completely offline.
 */
object SolarAstronomy {
    private const val DEG_TO_RAD = PI / 180.0
    private const val RAD_TO_DEG = 180.0 / PI
    private const val DAY_MS = 86_400_000L

    private const val ALT_GOLDEN_HOUR = 6.0
    private const val ALT_SUNRISE_SET = -0.833
    private const val ALT_CIVIL = -6.0
    private const val ALT_NAUTICAL = -12.0
    private const val ALT_ASTRONOMICAL = -18.0

    fun compute(
        epochMs: Long,
        latitudeDeg: Double,
        longitudeDeg: Double,
        targetZone: TimeZone,
    ): SolarTwilightSnapshot {
        val localNoonCal = Calendar.getInstance(targetZone).apply {
            timeInMillis = epochMs
            set(Calendar.HOUR_OF_DAY, 12)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val localNoonMs = localNoonCal.timeInMillis

        // Anchor UTC midnight to the UTC day containing local noon, then wrap within ±12h of local noon
        val utcMidnightMs = (localNoonMs / DAY_MS) * DAY_MS - if (localNoonMs < 0 && localNoonMs % DAY_MS != 0L) DAY_MS else 0L
        val noonEphem = solarEphemeris(epochToJulianDay(localNoonMs))
        var solarNoonMs = utcMidnightMs + ((720.0 - 4.0 * longitudeDeg - noonEphem.eqTimeMin) * 60_000.0).toLong()
        while (solarNoonMs - localNoonMs > DAY_MS / 2) solarNoonMs -= DAY_MS
        while (localNoonMs - solarNoonMs > DAY_MS / 2) solarNoonMs += DAY_MS

        // Refine solar noon once using ephemeris at the estimated solar noon
        val refinedNoonEphem = solarEphemeris(epochToJulianDay(solarNoonMs))
        val refinedUtcMidnight = (solarNoonMs / DAY_MS) * DAY_MS - if (solarNoonMs < 0 && solarNoonMs % DAY_MS != 0L) DAY_MS else 0L
        var refinedSolarNoonMs = refinedUtcMidnight + ((720.0 - 4.0 * longitudeDeg - refinedNoonEphem.eqTimeMin) * 60_000.0).toLong()
        while (refinedSolarNoonMs - localNoonMs > DAY_MS / 2) refinedSolarNoonMs -= DAY_MS
        while (localNoonMs - refinedSolarNoonMs > DAY_MS / 2) refinedSolarNoonMs += DAY_MS

        val maxAltDeg = (90.0 - abs(latitudeDeg - refinedNoonEphem.declinationDeg)).roundToInt().coerceIn(-90, 90)
        val currentAlt = sunAltitudeDeg(epochToJulianDay(epochMs), latitudeDeg, longitudeDeg)
        val phase = classifyPhase(currentAlt)

        return SolarTwilightSnapshot(
            solarNoonMs = refinedSolarNoonMs,
            maxElevationDeg = maxAltDeg,
            currentAltitudeDeg = currentAlt,
            currentPhase = phase,
            sunriseSunset = computeBand(refinedSolarNoonMs, latitudeDeg, longitudeDeg, ALT_SUNRISE_SET),
            goldenHour = computeBand(refinedSolarNoonMs, latitudeDeg, longitudeDeg, ALT_GOLDEN_HOUR),
            civilTwilight = computeBand(refinedSolarNoonMs, latitudeDeg, longitudeDeg, ALT_CIVIL),
            nauticalTwilight = computeBand(refinedSolarNoonMs, latitudeDeg, longitudeDeg, ALT_NAUTICAL),
            astronomicalTwilight = computeBand(refinedSolarNoonMs, latitudeDeg, longitudeDeg, ALT_ASTRONOMICAL),
        )
    }

    private fun computeBand(
        solarNoonMs: Long,
        latDeg: Double,
        lonDeg: Double,
        targetAltDeg: Double,
    ): TwilightBand {
        val noonEphem = solarEphemeris(epochToJulianDay(solarNoonMs))
        val initialCosH = cosHourAngle(latDeg, noonEphem.declinationDeg, targetAltDeg)
        if (initialCosH < -1.0) return TwilightBand.AlwaysAbove
        if (initialCosH > 1.0) return TwilightBand.AlwaysBelow

        val initialDeltaMs = (acos(initialCosH) * RAD_TO_DEG * 4.0 * 60_000.0).toLong()
        val estDawnMs = solarNoonMs - initialDeltaMs
        val estDuskMs = solarNoonMs + initialDeltaMs

        val dawnMs = refineCrossing(estDawnMs, solarNoonMs, latDeg, lonDeg, targetAltDeg, isMorning = true)
        val duskMs = refineCrossing(estDuskMs, solarNoonMs, latDeg, lonDeg, targetAltDeg, isMorning = false)

        return if (dawnMs != null && duskMs != null) {
            TwilightBand.Window(dawnMs = dawnMs, duskMs = duskMs)
        } else if (initialCosH < 0.0) {
            TwilightBand.AlwaysAbove
        } else {
            TwilightBand.AlwaysBelow
        }
    }

    private fun refineCrossing(
        estimateMs: Long,
        solarNoonMs: Long,
        latDeg: Double,
        lonDeg: Double,
        targetAltDeg: Double,
        isMorning: Boolean,
    ): Long? {
        val ephem = solarEphemeris(epochToJulianDay(estimateMs))
        val cosH = cosHourAngle(latDeg, ephem.declinationDeg, targetAltDeg)
        if (cosH < -1.0 || cosH > 1.0) return null
        val hourAngleDeg = acos(cosH) * RAD_TO_DEG
        val deltaMinutes = hourAngleDeg * 4.0
        val utcMidnightMs = (solarNoonMs / DAY_MS) * DAY_MS - if (solarNoonMs < 0 && solarNoonMs % DAY_MS != 0L) DAY_MS else 0L
        val noonMinutes = 720.0 - 4.0 * lonDeg - ephem.eqTimeMin
        val eventMinutes = if (isMorning) noonMinutes - deltaMinutes else noonMinutes + deltaMinutes
        var eventMs = utcMidnightMs + (eventMinutes * 60_000.0).toLong()
        while (eventMs - solarNoonMs > DAY_MS / 2) eventMs -= DAY_MS
        while (solarNoonMs - eventMs > DAY_MS / 2) eventMs += DAY_MS
        return eventMs
    }

    private fun cosHourAngle(latDeg: Double, decDeg: Double, targetAltDeg: Double): Double {
        val latRad = latDeg * DEG_TO_RAD
        val decRad = decDeg * DEG_TO_RAD
        val altRad = targetAltDeg * DEG_TO_RAD
        val denom = cos(latRad) * cos(decRad)
        if (abs(denom) < 1e-9) return if (sin(altRad) > sin(latRad) * sin(decRad)) 2.0 else -2.0
        return (sin(altRad) - sin(latRad) * sin(decRad)) / denom
    }

    private fun sunAltitudeDeg(jd: Double, latDeg: Double, lonDeg: Double): Double {
        val ephem = solarEphemeris(jd)
        val utcFraction = (jd + 0.5) - kotlin.math.floor(jd + 0.5)
        val utcMinutes = utcFraction * 1440.0
        val trueSolarTimeMin = (utcMinutes + ephem.eqTimeMin + 4.0 * lonDeg + 1440.0) % 1440.0
        val hourAngleDeg = trueSolarTimeMin / 4.0 - 180.0

        val latRad = latDeg * DEG_TO_RAD
        val decRad = ephem.declinationDeg * DEG_TO_RAD
        val haRad = hourAngleDeg * DEG_TO_RAD
        val sinAlt = sin(latRad) * sin(decRad) + cos(latRad) * cos(decRad) * cos(haRad)
        return asin(sinAlt.coerceIn(-1.0, 1.0)) * RAD_TO_DEG
    }

    private fun classifyPhase(altDeg: Double): SolarPhase = when {
        altDeg >= ALT_GOLDEN_HOUR -> SolarPhase.DAYLIGHT
        altDeg >= ALT_SUNRISE_SET -> SolarPhase.GOLDEN_HOUR
        altDeg >= ALT_CIVIL -> SolarPhase.CIVIL_TWILIGHT
        altDeg >= ALT_NAUTICAL -> SolarPhase.NAUTICAL_TWILIGHT
        altDeg >= ALT_ASTRONOMICAL -> SolarPhase.ASTRONOMICAL_TWILIGHT
        else -> SolarPhase.NIGHT
    }

    private data class SolarEphem(
        val declinationDeg: Double,
        val eqTimeMin: Double,
    )

    private fun solarEphemeris(jd: Double): SolarEphem {
        val t = (jd - 2451545.0) / 36525.0
        val l0 = normalizeDeg(280.46646 + t * (36000.76983 + 0.0003032 * t))
        val m = normalizeDeg(357.52911 + t * (35999.05029 - 0.0001537 * t))
        val mRad = m * DEG_TO_RAD
        val e = 0.016708634 - t * (0.000042037 + 0.0000001267 * t)

        val c = sin(mRad) * (1.914602 - t * (0.004817 + 0.000014 * t)) +
            sin(2.0 * mRad) * (0.019993 - 0.000101 * t) +
            sin(3.0 * mRad) * 0.000289

        val trueLon = l0 + c
        val omega = 125.04 - 1934.136 * t
        val lambda = trueLon - 0.00569 - 0.00478 * sin(omega * DEG_TO_RAD)

        val meanObliqDeg = 23.0 + (26.0 + (21.448 - t * (46.815 + t * (0.00059 - t * 0.001813))) / 60.0) / 60.0
        val obliqCorrDeg = meanObliqDeg + 0.00256 * cos(omega * DEG_TO_RAD)

        val obliqRad = obliqCorrDeg * DEG_TO_RAD
        val lambdaRad = lambda * DEG_TO_RAD
        val decDeg = asin((sin(obliqRad) * sin(lambdaRad)).coerceIn(-1.0, 1.0)) * RAD_TO_DEG

        val y = tan(obliqRad / 2.0).let { it * it }
        val l0Rad = l0 * DEG_TO_RAD
        val eqTimeRad = y * sin(2.0 * l0Rad) -
            2.0 * e * sin(mRad) +
            4.0 * e * y * sin(mRad) * cos(2.0 * l0Rad) -
            0.5 * y * y * sin(4.0 * l0Rad) -
            1.25 * e * e * sin(2.0 * mRad)
        val eqTimeMin = 4.0 * eqTimeRad * RAD_TO_DEG

        return SolarEphem(declinationDeg = decDeg, eqTimeMin = eqTimeMin)
    }

    private fun epochToJulianDay(epochMs: Long): Double = epochMs / 86_400_000.0 + 2440587.5

    private fun normalizeDeg(deg: Double): Double {
        val r = deg % 360.0
        return if (r < 0.0) r + 360.0 else r
    }
}
