package com.example

import com.example.data.remote.NdbcBuoyFetcher
import com.example.ui.viewmodel.TidewayUiState
import com.example.util.ConditionsShareHelper
import com.example.util.FitzpatrickSkinType
import com.example.util.LunarAstronomy
import com.example.util.MarineLocation
import com.example.util.NavSection
import com.example.util.SolarAstronomy
import com.example.util.ThermalTone
import com.example.util.TidalRegime
import com.example.util.TwilightBand
import com.example.util.UnitFormatters
import com.example.util.UnitSystem
import com.example.util.UvCategory
import com.example.util.VancouverTime
import com.example.util.WeatherCodeMapper
import com.example.util.WeatherScene
import com.example.widget.WidgetDataLoader
import com.example.widget.waterTempComfortShort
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

        // Dynamic weather scene & thermal tone resolution
        assertEquals(WeatherScene.SUNNY_WARM, WeatherCodeMapper.resolveScene(0, isDay = true, tempC = 25.0))
        assertEquals(WeatherScene.SUNNY_MILD, WeatherCodeMapper.resolveScene(0, isDay = true, tempC = 15.0))
        assertEquals(WeatherScene.CLEAR_COOL, WeatherCodeMapper.resolveScene(0, isDay = true, tempC = 5.0))
        assertEquals(WeatherScene.CLOUDY_FOG, WeatherCodeMapper.resolveScene(3, isDay = true, tempC = 14.0, cloudCoverPct = 95))
        assertEquals(WeatherScene.RAIN, WeatherCodeMapper.resolveScene(63, isDay = true, tempC = 11.0))
        assertEquals(WeatherScene.STORM, WeatherCodeMapper.resolveScene(95, isDay = true, tempC = 19.0))
        assertEquals(WeatherScene.SNOW, WeatherCodeMapper.resolveScene(73, isDay = true, tempC = -2.0))
        assertEquals(WeatherScene.CLEAR_NIGHT, WeatherCodeMapper.resolveScene(0, isDay = false, tempC = 12.0))
        assertEquals(ThermalTone.FREEZING, WeatherCodeMapper.resolveThermalTone(-1.0))
        assertEquals(ThermalTone.HOT, WeatherCodeMapper.resolveThermalTone(30.0))
    }

    @Test
    fun navSection_reorderingAndSerializationPreserveHiddenSections() {
        assertEquals(NavSection.WEATHER, NavSection.DEFAULT_ORDER.first())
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

    @Test
    fun favoriteLocations_toggleAndEncodeRoundTrip() {
        val tofino = MarineLocation.POPULAR_PRESETS.first { it.name == "Tofino" }
        val custom = MarineLocation(
            name = "St. John's | Harbor",
            region = "Newfoundland\\Labrador",
            country = "Canada",
            countryCode = "CA",
            latitude = 47.5615,
            longitude = -52.7126,
            timezoneId = "America/St_Johns",
        )

        var favs = emptyList<MarineLocation>()
        favs = MarineLocation.toggleFavorite(favs, tofino)
        favs = MarineLocation.toggleFavorite(favs, custom)
        assertEquals(2, favs.size)
        assertTrue(favs.first().sameLocationAs(custom))

        val encoded = MarineLocation.encodeFavorites(favs)
        val decoded = MarineLocation.decodeFavorites(encoded)
        assertEquals(favs, decoded)

        // Toggling an existing favorite removes it
        val removed = MarineLocation.toggleFavorite(decoded, tofino)
        assertEquals(1, removed.size)
        assertTrue(removed.first().sameLocationAs(custom))
    }

    @Test
    fun lunarAstronomy_computesPhasesRegimesAndMoonTimes() {
        val vancouverTz = TimeZone.getTimeZone("America/Vancouver")
        // Known New Moon anchor: 2000-01-06T18:14:00Z -> phase ~0.0, Spring Tide
        val newMoonMs = VancouverTime.parseUtcIsoToEpoch("2000-01-06T18:14:00Z")!!
        val newMoon = LunarAstronomy.compute(newMoonMs, 49.2827, -123.1207, vancouverTz)
        assertEquals("New Moon", newMoon.phaseName)
        assertEquals(TidalRegime.SPRING, newMoon.tidalRegime)
        assertTrue(newMoon.illuminationPct <= 2)

        // Half synodic month later (~14.765 days) -> Full Moon, Spring Tide, ~100% illuminated
        val fullMoonMs = newMoonMs + (14.765 * 86_400_000.0).toLong()
        val fullMoon = LunarAstronomy.compute(fullMoonMs, 49.2827, -123.1207, vancouverTz)
        assertEquals("Full Moon", fullMoon.phaseName)
        assertEquals(TidalRegime.SPRING, fullMoon.tidalRegime)
        assertTrue(fullMoon.illuminationPct >= 98)
        assertTrue(fullMoon.moonriseEpochMs != null || fullMoon.moonsetEpochMs != null)

        // Quarter synodic month later (~7.38 days) -> First Quarter, Neap Tide, ~50% illuminated
        val firstQuarterMs = newMoonMs + (7.382 * 86_400_000.0).toLong()
        val firstQuarter = LunarAstronomy.compute(firstQuarterMs, 49.2827, -123.1207, vancouverTz)
        assertEquals("First Quarter", firstQuarter.phaseName)
        assertEquals(TidalRegime.NEAP, firstQuarter.tidalRegime)
        assertTrue(firstQuarter.illuminationPct in 45..55)
    }

    @Test
    fun conditionsShareHelper_formatsStructuredSummary() {
        val summary = ConditionsShareHelper.buildSummaryText(TidewayUiState())
        assertTrue(summary.contains("Tideway · Vancouver, BC"))
        assertTrue(summary.contains("Moon:"))
    }

    @Test
    fun ndbcBuoyFetcher_parsesWaterTempAndWavesSkippingMissing() {
        val sample = """
            #STN       LAT      LON  YYYY MM DD hh mm WDIR WSPD   GST WVHT  DPD APD MWD   PRES  PTDY  ATMP  WTMP  DEWP  VIS  TIDE
            #text      deg      deg    yr mo da hr mn degT  m/s   m/s    m  sec sec degT  hPa   hPa  degC  degC  degC  nmi    ft
            46146   49.340 -123.730  2026 06 15 18 00  290  6.2   8.1  0.6    4  MM  285 1018.4  +0.3  15.2  14.8    MM   MM    MM
            99999   49.200 -123.100  2026 06 15 18 00   MM   MM    MM   MM   MM  MM   MM 1018.0    MM  16.0    MM    MM   MM    MM
            46087   48.494 -124.728  2026 06 15 18 00  310  8.0  10.0  1.8   11  MM  295 1016.0    MM  12.1  11.3    MM   MM    MM
        """.trimIndent()

        val parsed = NdbcBuoyFetcher.parseLatestObs(sample)
        assertEquals(2, parsed.size)

        val halibutBank = parsed[0]
        assertEquals("46146", halibutBank.stationId)
        assertEquals(14.8, halibutBank.waterTempC!!, 0.01)
        assertEquals(0.6, halibutBank.waveHeightM!!, 0.01)
        assertEquals(4.0, halibutBank.wavePeriodSec!!, 0.01)
        assertEquals(285, halibutBank.waveDirectionDeg)

        val neahBay = parsed[1]
        assertEquals("46087", neahBay.stationId)
        assertEquals(11.3, neahBay.waterTempC!!, 0.01)
        assertEquals(1.8, neahBay.waveHeightM!!, 0.01)
    }

    @Test
    fun widgetDataLoader_resolvesFavoriteStripWithoutDuplicates() {
        val tofino = MarineLocation.POPULAR_PRESETS.first { it.name == "Tofino" }
        val sydney = MarineLocation.POPULAR_PRESETS.first { it.name == "Sydney" }
        val resolved = WidgetDataLoader.resolveFavoriteStripLocations(
            favorites = listOf(tofino, tofino),
            activeLocation = sydney,
            limit = 3,
        )
        assertEquals(3, resolved.size)
        assertEquals("Tofino", resolved[0].name)
        assertEquals("Sydney", resolved[1].name)
        assertEquals(3, resolved.map { it.name }.toSet().size)

        assertEquals("Cold plunge", waterTempComfortShort(8.5))
        assertEquals("Brisk water", waterTempComfortShort(13.0))
        assertEquals("Mild water", waterTempComfortShort(19.0))
        assertEquals("Warm water", waterTempComfortShort(24.0))
    }

    @Test
    fun solarAstronomy_computesTwilightBandsAndOrdering() {
        val vancouverTz = TimeZone.getTimeZone("America/Vancouver")
        // Winter in Vancouver: all twilight phases cleanly cross
        val winterNoonMs = VancouverTime.parseUtcIsoToEpoch("2026-12-19T20:00:00Z")!!
        val winter = SolarAstronomy.compute(winterNoonMs, 49.2827, -123.1207, vancouverTz)

        val astro = winter.astronomicalTwilight as TwilightBand.Window
        val nautical = winter.nauticalTwilight as TwilightBand.Window
        val civil = winter.civilTwilight as TwilightBand.Window
        val sun = winter.sunriseSunset as TwilightBand.Window
        val golden = winter.goldenHour as TwilightBand.Window

        assertTrue(astro.dawnMs < nautical.dawnMs)
        assertTrue(nautical.dawnMs < civil.dawnMs)
        assertTrue(civil.dawnMs < sun.dawnMs)
        assertTrue(sun.dawnMs < golden.dawnMs)
        assertTrue(golden.dawnMs < winter.solarNoonMs)
        assertTrue(winter.solarNoonMs < golden.duskMs)
        assertTrue(golden.duskMs < sun.duskMs)
        assertTrue(sun.duskMs < civil.duskMs)
        assertTrue(civil.duskMs < nautical.duskMs)
        assertTrue(nautical.duskMs < astro.duskMs)
        assertTrue(winter.maxElevationDeg in 15..20)

        // Summer solstice in Vancouver (49.28°N): sun never drops below -18°, so astronomical twilight lasts all night
        val summerNoonMs = VancouverTime.parseUtcIsoToEpoch("2026-06-21T20:00:00Z")!!
        val summer = SolarAstronomy.compute(summerNoonMs, 49.2827, -123.1207, vancouverTz)
        assertEquals(TwilightBand.AlwaysAbove, summer.astronomicalTwilight)
        assertTrue(summer.nauticalTwilight is TwilightBand.Window)
        assertTrue(summer.civilTwilight is TwilightBand.Window)
        assertTrue(summer.maxElevationDeg in 62..66)
    }
}
