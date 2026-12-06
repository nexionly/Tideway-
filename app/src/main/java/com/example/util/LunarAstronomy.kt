package com.example.util

import java.util.Calendar
import java.util.TimeZone
import kotlin.math.PI
import kotlin.math.asin
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sin

enum class TidalRegime(
    val label: String,
    val summary: String,
) {
    SPRING(
        label = "Spring Tide",
        summary = "Stronger highs & lower lows near New/Full Moon",
    ),
    NEAP(
        label = "Neap Tide",
        summary = "Gentler tidal swings near Quarter Moon",
    ),
    MODERATE(
        label = "Moderate Tide",
        summary = "Transitional tidal range between Spring & Neap",
    ),
}

data class LunarSnapshot(
    val phaseFraction: Double, // 0.0 = New, 0.25 = First Quarter, 0.5 = Full, 0.75 = Last Quarter
    val illuminationPct: Int,
    val ageDays: Double,
    val phaseName: String,
    val isWaxing: Boolean,
    val tidalRegime: TidalRegime,
    val nextMajorEventLabel: String,
    val moonriseEpochMs: Long?,
    val moonsetEpochMs: Long?,
)

/**
 * Pure-Kotlin astronomical calculations for lunar phase, illumination, Spring/Neap tide regime,
 * and local moonrise/moonset times using Jean Meeus low-precision lunar ephemeris formulas.
 * Runs completely offline for any location and timezone worldwide.
 */
object LunarAstronomy {
    private const val SYNODIC_MONTH_DAYS = 29.53058867
    private const val REF_NEW_MOON_JD = 2451550.09766 // 2000-01-06 18:14 UTC
    private const val DEG_TO_RAD = PI / 180.0
    private const val RAD_TO_DEG = 180.0 / PI

    fun compute(
        epochMs: Long,
        latitudeDeg: Double,
        longitudeDeg: Double,
        targetZone: TimeZone,
    ): LunarSnapshot {
        val jd = epochToJulianDay(epochMs)
        val phase = lunarPhaseFraction(jd)
        val illumination = ((1.0 - cos(2.0 * PI * phase)) * 50.0).roundToInt().coerceIn(0, 100)
        val ageDays = phase * SYNODIC_MONTH_DAYS
        val isWaxing = phase < 0.5

        val phaseName = when {
            phase < 0.03 || phase >= 0.97 -> "New Moon"
            phase < 0.22 -> "Waxing Crescent"
            phase < 0.28 -> "First Quarter"
            phase < 0.47 -> "Waxing Gibbous"
            phase < 0.53 -> "Full Moon"
            phase < 0.72 -> "Waning Gibbous"
            phase < 0.78 -> "Last Quarter"
            else -> "Waning Crescent"
        }

        // Distance in days to nearest Spring (New or Full) and Neap (1st or Last Quarter)
        val distToNew = minOf(ageDays, SYNODIC_MONTH_DAYS - ageDays)
        val distToFull = kotlin.math.abs(ageDays - SYNODIC_MONTH_DAYS * 0.5)
        val distToSpring = minOf(distToNew, distToFull)
        val distToQ1 = kotlin.math.abs(ageDays - SYNODIC_MONTH_DAYS * 0.25)
        val distToQ3 = kotlin.math.abs(ageDays - SYNODIC_MONTH_DAYS * 0.75)
        val distToNeap = minOf(distToQ1, distToQ3)

        val regime = when {
            distToSpring <= 2.5 -> TidalRegime.SPRING
            distToNeap <= 2.5 -> TidalRegime.NEAP
            else -> TidalRegime.MODERATE
        }

        val daysToFull = if (phase <= 0.5) {
            (0.5 - phase) * SYNODIC_MONTH_DAYS
        } else {
            (1.5 - phase) * SYNODIC_MONTH_DAYS
        }
        val daysToNew = (1.0 - phase) * SYNODIC_MONTH_DAYS
        val nextMajorLabel = if (daysToFull <= daysToNew) {
            val d = daysToFull.roundToInt()
            if (d == 0) "Full Moon today" else "Full Moon in ${d}d"
        } else {
            val d = daysToNew.roundToInt()
            if (d == 0) "New Moon today" else "New Moon in ${d}d"
        }

        val (moonriseMs, moonsetMs) = computeMoonRiseSet(
            nowEpochMs = epochMs,
            latDeg = latitudeDeg,
            lonDeg = longitudeDeg,
            targetZone = targetZone,
        )

        return LunarSnapshot(
            phaseFraction = phase,
            illuminationPct = illumination,
            ageDays = ageDays,
            phaseName = phaseName,
            isWaxing = isWaxing,
            tidalRegime = regime,
            nextMajorEventLabel = nextMajorLabel,
            moonriseEpochMs = moonriseMs,
            moonsetEpochMs = moonsetMs,
        )
    }

    internal fun epochToJulianDay(epochMs: Long): Double = epochMs / 86_400_000.0 + 2440587.5

    internal fun lunarPhaseFraction(jd: Double): Double {
        val cycles = (jd - REF_NEW_MOON_JD) / SYNODIC_MONTH_DAYS
        val raw = cycles - floor(cycles)
        return if (raw < 0.0) raw + 1.0 else raw
    }

    /**
     * Computes local moonrise and moonset timestamps for the calendar day of [nowEpochMs]
     * in [targetZone] by sampling lunar topocentric altitude every 15 minutes and interpolating
     * crossings of the apparent horizon (-0.125° accounting for parallax & refraction).
     */
    private fun computeMoonRiseSet(
        nowEpochMs: Long,
        latDeg: Double,
        lonDeg: Double,
        targetZone: TimeZone,
    ): Pair<Long?, Long?> {
        val cal = Calendar.getInstance(targetZone).apply {
            timeInMillis = nowEpochMs
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        val dayStartMs = cal.timeInMillis
        val stepMinutes = 15
        val stepMs = stepMinutes * 60_000L
        val steps = (24 * 60) / stepMinutes
        val horizonDeg = -0.125

        var riseMs: Long? = null
        var setMs: Long? = null

        var prevTime = dayStartMs
        var prevAlt = moonAltitudeDeg(epochToJulianDay(prevTime), latDeg, lonDeg) - horizonDeg

        for (i in 1..steps) {
            val currTime = dayStartMs + i * stepMs
            val currAlt = moonAltitudeDeg(epochToJulianDay(currTime), latDeg, lonDeg) - horizonDeg

            if (prevAlt <= 0.0 && currAlt > 0.0 && riseMs == null) {
                val frac = (-prevAlt) / (currAlt - prevAlt)
                riseMs = prevTime + (frac * stepMs).toLong()
            } else if (prevAlt >= 0.0 && currAlt < 0.0 && setMs == null) {
                val frac = prevAlt / (prevAlt - currAlt)
                setMs = prevTime + (frac * stepMs).toLong()
            }

            prevTime = currTime
            prevAlt = currAlt
        }

        return riseMs to setMs
    }

    /**
     * Approximate topocentric altitude of the Moon in degrees (Meeus Ch. 47 simplified).
     */
    private fun moonAltitudeDeg(jd: Double, latDeg: Double, lonDeg: Double): Double {
        val d = jd - 2451545.0

        // Lunar orbital elements
        val l = normalizeDeg(218.316 + 13.176396 * d) // mean longitude
        val m = normalizeDeg(134.963 + 13.064993 * d) // mean anomaly
        val f = normalizeDeg(93.272 + 13.229350 * d) // mean distance from ascending node

        val eclLon = l + 6.289 * sin(m * DEG_TO_RAD)
        val eclLat = 5.128 * sin(f * DEG_TO_RAD)

        val obliquity = (23.4397 - 0.0000004 * d) * DEG_TO_RAD
        val lonRad = eclLon * DEG_TO_RAD
        val latRad = eclLat * DEG_TO_RAD

        val sinDec = sin(latRad) * cos(obliquity) + cos(latRad) * sin(obliquity) * sin(lonRad)
        val dec = asin(sinDec.coerceIn(-1.0, 1.0))

        val y = sin(lonRad) * cos(obliquity) - kotlin.math.tan(latRad) * sin(obliquity)
        val x = cos(lonRad)
        val ra = atan2(y, x) // radians

        // Greenwich Mean Sidereal Time in degrees -> local sidereal angle
        val gmst = normalizeDeg(280.46061837 + 360.98564736629 * d)
        val lstRad = normalizeDeg(gmst + lonDeg) * DEG_TO_RAD
        val hourAngle = lstRad - ra

        val obsLatRad = latDeg * DEG_TO_RAD
        val sinAlt = sin(obsLatRad) * sin(dec) + cos(obsLatRad) * cos(dec) * cos(hourAngle)
        // Subtract ~0.95° mean horizontal parallax effect near horizon
        return asin(sinAlt.coerceIn(-1.0, 1.0)) * RAD_TO_DEG - 0.95 * cos(asin(sinAlt.coerceIn(-1.0, 1.0)))
    }

    private fun normalizeDeg(deg: Double): Double {
        val r = deg % 360.0
        return if (r < 0.0) r + 360.0 else r
    }
}
