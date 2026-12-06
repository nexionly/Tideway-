package com.example

import com.example.util.FitzpatrickSkinType
import com.example.util.MarineLocation
import com.example.util.NavSection
import com.example.util.UnitFormatters
import com.example.util.UnitSystem
import com.example.util.UvCategory
import com.example.util.VancouverTime
import com.example.util.WeatherCodeMapper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.TimeZone

class ExampleUnitTest {

    @Test
    fun unitFormatters_convertMetricAndImperial() {
        assertEquals("3.4 m", UnitFormatters.formatHeight(3.4, UnitSystem.METRIC))
        assertEquals("11.2 ft", UnitFormatters.formatHeight(3.4, UnitSystem.IMPERIAL))
        assertEquals("15.0°C", UnitFormatters.formatTemperature(15.0, UnitSystem.METRIC))
        assertEquals("59.0°F", UnitFormatters.formatTemperature(15.0, UnitSystem.IMPERIAL))
        assertEquals("15°", UnitFormatters.formatTemperatureRounded(15.2, UnitSystem.METRIC))
        assertEquals("59°", UnitFormatters.formatTemperatureRounded(15.0, UnitSystem.IMPERIAL))
        assertEquals("1013 hPa", UnitFormatters.formatPressure(1013.2, UnitSystem.METRIC))
        assertEquals("29.92 inHg", UnitFormatters.formatPressure(1013.2, UnitSystem.IMPERIAL))
        assertEquals("14h 30m", UnitFormatters.formatDaylightSeconds(14.5 * 3600.0))
        assertEquals("NW", UnitFormatters.formatCompassDirection(315))
    }

    @Test
    fun weatherCodeMapper_describesDayNightAndConditions() {
        assertEquals("Clear Sky", WeatherCodeMapper.describe(0, isDay = true).label)
        assertEquals("Clear Night", WeatherCodeMapper.describe(0, isDay = false).label)
        assertEquals("Partly Cloudy", WeatherCodeMapper.describe(2).label)
        assertEquals("Coastal Fog", WeatherCodeMapper.describe(45).label)
        assertEquals("Rain", WeatherCodeMapper.describe(63).label)
        assertEquals("Thunderstorm", WeatherCodeMapper.describe(95).label)
    }

    @Test
    fun navSection_reorderingAndSerializationPreserveHiddenSections() {
        assertEquals(NavSection.DEFAULT_ORDER, NavSection.parseOrder(null))
        assertEquals(
            listOf(NavSection.WEATHER, NavSection.UV, NavSection.TIDES, NavSection.WATER),
            NavSection.parseOrder("weather,uv"),
        )

        val serialized = NavSection.serializeOrder(listOf(NavSection.UV, NavSection.TIDES))
        assertEquals("uv,tides,weather,water", serialized)

        // When Water is hidden (outside Vancouver), moving UV earlier skips over Water cleanly
        val initial = listOf(NavSection.TIDES, NavSection.WATER, NavSection.UV, NavSection.WEATHER)
        val nonVancouverVisible = setOf(NavSection.TIDES, NavSection.UV, NavSection.WEATHER)
        val moved = NavSection.moveSection(initial, NavSection.UV, delta = -1, visibleSections = nonVancouverVisible)
        assertEquals(
            listOf(NavSection.UV, NavSection.WATER, NavSection.TIDES, NavSection.WEATHER),
            moved,
        )

        val reordered = NavSection.applyVisibleOrder(
            fullOrder = initial,
            reorderedVisible = listOf(NavSection.WEATHER, NavSection.UV, NavSection.TIDES),
        )
        assertEquals(
            listOf(NavSection.WEATHER, NavSection.WATER, NavSection.UV, NavSection.TIDES),
            reordered,
        )
    }

    @Test
    fun uvClassificationAndFitzpatrickBurnTimes() {
        assertEquals(UvCategory.LOW, UnitFormatters.classifyUv(2.0))
        assertEquals(UvCategory.MODERATE, UnitFormatters.classifyUv(4.5))
        assertEquals(UvCategory.HIGH, UnitFormatters.classifyUv(6.8))
        assertEquals(UvCategory.VERY_HIGH, UnitFormatters.classifyUv(9.2))
        assertEquals(UvCategory.EXTREME, UnitFormatters.classifyUv(11.5))

        assertNull(UnitFormatters.safeSunMinutes(0.2, FitzpatrickSkinType.TYPE_2))
        assertEquals(33, UnitFormatters.safeSunMinutes(5.0, FitzpatrickSkinType.TYPE_2))
    }

    @Test
    fun timezoneParsing_supportsGlobalTimezones() {
        val utcEpoch = VancouverTime.parseUtcIsoToEpoch("2026-06-15T19:00:00Z")
        assertNotNull(utcEpoch)
        assertEquals("12:00 PM", VancouverTime.formatTime12h(utcEpoch!!, TimeZone.getTimeZone("America/Vancouver")))
        assertEquals("8:00 PM", VancouverTime.formatTime12h(utcEpoch, TimeZone.getTimeZone("Europe/London")))
        assertEquals("4:00 AM", VancouverTime.formatTime12h(utcEpoch, TimeZone.getTimeZone("Asia/Tokyo")))
        assertEquals("2h 45m", VancouverTime.formatCountdown((2 * 60 + 45) * 60_000L))
    }

    @Test
    fun waterQualityAvailability_isExclusiveToVancouverArea() {
        assertTrue(MarineLocation.VANCOUVER_DEFAULT.isVancouverArea)

        val northVan = MarineLocation(
            name = "North Vancouver",
            region = "British Columbia",
            country = "Canada",
            countryCode = "CA",
            latitude = 49.3200,
            longitude = -123.0724,
            timezoneId = "America/Vancouver",
        )
        assertTrue(northVan.isVancouverArea)

        val seattle = MarineLocation.POPULAR_PRESETS.first { it.name == "Seattle" }
        val victoria = MarineLocation.POPULAR_PRESETS.first { it.name == "Victoria" }
        val sydney = MarineLocation.POPULAR_PRESETS.first { it.name == "Sydney" }
        val tokyo = MarineLocation.POPULAR_PRESETS.first { it.name == "Tokyo" }

        assertFalse(seattle.isVancouverArea)
        assertFalse(victoria.isVancouverArea)
        assertFalse(sydney.isVancouverArea)
        assertFalse(tokyo.isVancouverArea)
    }
}
