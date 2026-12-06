package com.example.util

import java.util.TimeZone
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

data class MarineLocation(
    val name: String,
    val region: String,
    val country: String,
    val countryCode: String,
    val latitude: Double,
    val longitude: Double,
    val timezoneId: String,
) {
    val shortLabel: String
        get() = when {
            region.isNotBlank() && countryCode.isNotBlank() && countryCode in setOf("CA", "US", "AU") ->
                "$name, ${abbreviateRegion(region)}"
            country.isNotBlank() -> "$name, $country"
            else -> name
        }

    val fullSubtitle: String
        get() = listOf(region, country).filter { it.isNotBlank() }.joinToString(", ")

    val timeZone: TimeZone
        get() = TimeZone.getTimeZone(timezoneId.ifBlank { "UTC" })

    /**
     * Vancouver Coastal Health (VCH) beach water quality data only applies to Metro Vancouver,
     * Burrard Inlet, English Bay, the North Shore, and Bowen Island (~45 km radius from English Bay).
     */
    val isVancouverArea: Boolean
        get() = GeoMath.distanceKm(latitude, longitude, VANCOUVER_LAT, VANCOUVER_LON) <= VANCOUVER_WATER_RADIUS_KM

    fun sameLocationAs(other: MarineLocation): Boolean {
        return abs(latitude - other.latitude) < 0.02 && abs(longitude - other.longitude) < 0.02
    }

    companion object {
        const val VANCOUVER_LAT = 49.2827
        const val VANCOUVER_LON = -123.1207
        const val VANCOUVER_WATER_RADIUS_KM = 45.0

        fun toggleFavorite(
            current: List<MarineLocation>,
            target: MarineLocation,
        ): List<MarineLocation> {
            return if (current.any { it.sameLocationAs(target) }) {
                current.filterNot { it.sameLocationAs(target) }
            } else {
                listOf(target) + current
            }
        }

        fun encodeFavorites(favorites: List<MarineLocation>): String {
            return favorites.joinToString("\n") { loc ->
                listOf(
                    escapeField(loc.name),
                    escapeField(loc.region),
                    escapeField(loc.country),
                    escapeField(loc.countryCode),
                    loc.latitude.toString(),
                    loc.longitude.toString(),
                    escapeField(loc.timezoneId),
                ).joinToString("|")
            }
        }

        fun decodeFavorites(raw: String?): List<MarineLocation> {
            if (raw.isNullOrBlank()) return emptyList()
            return raw.split("\n").mapNotNull { line ->
                if (line.isBlank()) return@mapNotNull null
                val parts = splitEscapedFields(line)
                if (parts.size < 7) return@mapNotNull null
                val lat = parts[4].toDoubleOrNull() ?: return@mapNotNull null
                val lon = parts[5].toDoubleOrNull() ?: return@mapNotNull null
                MarineLocation(
                    name = parts[0],
                    region = parts[1],
                    country = parts[2],
                    countryCode = parts[3],
                    latitude = lat,
                    longitude = lon,
                    timezoneId = parts[6].ifBlank { "UTC" },
                )
            }
        }

        private fun escapeField(value: String): String =
            value.replace("\\", "\\\\")
                .replace("|", "\\p")
                .replace("\n", "\\n")

        private fun splitEscapedFields(line: String): List<String> {
            val fields = mutableListOf<String>()
            val current = StringBuilder()
            var i = 0
            while (i < line.length) {
                val ch = line[i]
                if (ch == '\\' && i + 1 < line.length) {
                    when (line[i + 1]) {
                        '\\' -> current.append('\\')
                        'p' -> current.append('|')
                        'n' -> current.append('\n')
                        else -> current.append(line[i + 1])
                    }
                    i += 2
                } else if (ch == '|') {
                    fields.add(current.toString())
                    current.clear()
                    i++
                } else {
                    current.append(ch)
                    i++
                }
            }
            fields.add(current.toString())
            return fields
        }

        val VANCOUVER_DEFAULT = MarineLocation(
            name = "Vancouver",
            region = "British Columbia",
            country = "Canada",
            countryCode = "CA",
            latitude = 49.2827,
            longitude = -123.1207,
            timezoneId = "America/Vancouver",
        )

        val POPULAR_PRESETS: List<MarineLocation> = listOf(
            VANCOUVER_DEFAULT,
            MarineLocation(
                name = "Tofino",
                region = "British Columbia",
                country = "Canada",
                countryCode = "CA",
                latitude = 49.1530,
                longitude = -125.9066,
                timezoneId = "America/Vancouver",
            ),
            MarineLocation(
                name = "Victoria",
                region = "British Columbia",
                country = "Canada",
                countryCode = "CA",
                latitude = 48.4284,
                longitude = -123.3656,
                timezoneId = "America/Vancouver",
            ),
            MarineLocation(
                name = "Halifax",
                region = "Nova Scotia",
                country = "Canada",
                countryCode = "CA",
                latitude = 44.6488,
                longitude = -63.5752,
                timezoneId = "America/Halifax",
            ),
            MarineLocation(
                name = "Seattle",
                region = "Washington",
                country = "United States",
                countryCode = "US",
                latitude = 47.6062,
                longitude = -122.3321,
                timezoneId = "America/Los_Angeles",
            ),
            MarineLocation(
                name = "San Francisco",
                region = "California",
                country = "United States",
                countryCode = "US",
                latitude = 37.8067,
                longitude = -122.4650,
                timezoneId = "America/Los_Angeles",
            ),
            MarineLocation(
                name = "Honolulu",
                region = "Hawaii",
                country = "United States",
                countryCode = "US",
                latitude = 21.3069,
                longitude = -157.8583,
                timezoneId = "Pacific/Honolulu",
            ),
            MarineLocation(
                name = "Sydney",
                region = "New South Wales",
                country = "Australia",
                countryCode = "AU",
                latitude = -33.8688,
                longitude = 151.2093,
                timezoneId = "Australia/Sydney",
            ),
            MarineLocation(
                name = "Brighton",
                region = "England",
                country = "United Kingdom",
                countryCode = "GB",
                latitude = 50.8225,
                longitude = -0.1372,
                timezoneId = "Europe/London",
            ),
            MarineLocation(
                name = "Tokyo",
                region = "Tokyo",
                country = "Japan",
                countryCode = "JP",
                latitude = 35.6528,
                longitude = 139.7595,
                timezoneId = "Asia/Tokyo",
            ),
        )

        private fun abbreviateRegion(region: String): String = when (region) {
            "British Columbia" -> "BC"
            "Nova Scotia" -> "NS"
            "New Brunswick" -> "NB"
            "Newfoundland and Labrador" -> "NL"
            "Prince Edward Island" -> "PE"
            "Quebec" -> "QC"
            "Ontario" -> "ON"
            "Washington" -> "WA"
            "Oregon" -> "OR"
            "California" -> "CA"
            "Hawaii" -> "HI"
            "Florida" -> "FL"
            "New York" -> "NY"
            "Massachusetts" -> "MA"
            "Maine" -> "ME"
            "Alaska" -> "AK"
            "Texas" -> "TX"
            "New South Wales" -> "NSW"
            "Queensland" -> "QLD"
            "Victoria" -> "VIC"
            "Western Australia" -> "WA"
            else -> region
        }
    }
}

object GeoMath {
    private const val EARTH_RADIUS_KM = 6371.0

    fun distanceKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2.0).pow(2.0) +
            cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) * sin(dLon / 2.0).pow(2.0)
        val c = 2.0 * atan2(sqrt(a), sqrt((1.0 - a).coerceAtLeast(0.0)))
        return EARTH_RADIUS_KM * c
    }
}
