package com.example.widget

import android.content.Context
import android.os.Build
import android.util.SizeF
import android.view.View
import android.widget.RemoteViews
import com.example.R
import com.example.ui.ROUTE_TIDES
import com.example.ui.ROUTE_UV
import com.example.ui.ROUTE_WEATHER
import com.example.util.UnitFormatters
import com.example.util.UvCategory
import com.example.util.VancouverTime
import com.example.util.WeatherCodeMapper
import java.util.Locale

/**
 * 1. Tide Glance Widget (2x2 compact <-> 4x2 wide with 24h tide curve & water temperature).
 */
class TideGlanceWidgetProvider : BaseTidewayWidgetProvider() {

    override suspend fun buildRemoteViews(
        context: Context,
        widgetId: Int,
        minWidthDp: Int,
        minHeightDp: Int,
        data: TidewayWidgetData,
        forceNetworkRefresh: Boolean,
    ): RemoteViews {
        val compactViews = buildCompactViews(context, widgetId, data)
        val wideViews = buildWideViews(context, widgetId, data)

        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            RemoteViews(
                mapOf(
                    SizeF(110f, 110f) to compactViews,
                    SizeF(230f, 110f) to wideViews,
                ),
            )
        } else {
            if (minWidthDp >= 230) wideViews else compactViews
        }
    }

    private fun buildCompactViews(
        context: Context,
        widgetId: Int,
        data: TidewayWidgetData,
    ): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_tide_glance_compact)
        val units = data.preferences.unitSystem
        val loc = data.activeLocation
        val zone = loc.timeZone
        val tide = data.tideSnapshot

        views.setTextViewText(R.id.tv_location, loc.shortLabel)

        if (data.isInlandNoTides) {
            views.setTextViewText(R.id.tv_tide_height, "Inland")
            views.setTextViewText(R.id.tv_tide_trend, "No ocean tides")
            views.setInt(R.id.tv_tide_trend, "setBackgroundResource", R.drawable.widget_pill_blue)
            views.setTextViewText(R.id.tv_next_extreme, "Tap to switch coast")
            views.setTextViewText(R.id.tv_next_detail, loc.country.ifBlank { "Tideway" })
        } else if (tide != null) {
            views.setTextViewText(R.id.tv_tide_height, UnitFormatters.formatHeight(tide.currentHeightMeters, units))
            val rising = tide.isRising
            views.setTextViewText(R.id.tv_tide_trend, if (rising) "↑ Rising" else "↓ Falling")
            views.setInt(
                R.id.tv_tide_trend,
                "setBackgroundResource",
                if (rising) R.drawable.widget_pill_teal else R.drawable.widget_pill_blue,
            )
            val nextExt = tide.nextExtreme
            if (nextExt != null) {
                val tag = if (nextExt.isHigh) "High" else "Low"
                val countdown = VancouverTime.formatCountdown(nextExt.epochMs - data.nowMs)
                val timeStr = VancouverTime.formatTime12h(nextExt.epochMs, zone)
                val heightStr = UnitFormatters.formatHeight(nextExt.heightMeters, units)
                views.setTextViewText(R.id.tv_next_extreme, "$tag in $countdown")
                views.setTextViewText(R.id.tv_next_detail, "$timeStr · $heightStr")
            } else {
                views.setTextViewText(R.id.tv_next_extreme, tide.stationLabel)
                views.setTextViewText(R.id.tv_next_detail, "Live predictions")
            }
        } else {
            views.setTextViewText(R.id.tv_tide_height, "—")
            views.setTextViewText(R.id.tv_tide_trend, "Tap to sync")
            views.setTextViewText(R.id.tv_next_extreme, "Open Tideway")
            views.setTextViewText(R.id.tv_next_detail, loc.name)
        }

        views.setOnClickPendingIntent(
            R.id.widget_root,
            TidewayWidgetUpdater.buildOpenAppPendingIntent(context, ROUTE_TIDES, requestCode = 1000 + widgetId),
        )
        views.setOnClickPendingIntent(
            R.id.btn_refresh,
            TidewayWidgetUpdater.buildRefreshPendingIntent(context, TideGlanceWidgetProvider::class.java, 1100 + widgetId),
        )
        return views
    }

    private fun buildWideViews(
        context: Context,
        widgetId: Int,
        data: TidewayWidgetData,
    ): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_tide_glance_wide)
        val units = data.preferences.unitSystem
        val loc = data.activeLocation
        val zone = loc.timeZone
        val tide = data.tideSnapshot
        val waterTempC = data.marineContext?.seaSurfaceTempC

        val headerLabel = if (tide != null && !data.isInlandNoTides) {
            "${loc.name} · ${tide.stationLabel}"
        } else {
            loc.shortLabel
        }
        views.setTextViewText(R.id.tv_location, headerLabel)

        if (waterTempC != null) {
            views.setViewVisibility(R.id.tv_water_temp_pill, View.VISIBLE)
            views.setTextViewText(
                R.id.tv_water_temp_pill,
                "Water ${UnitFormatters.formatTemperature(waterTempC, units)}",
            )
        } else {
            views.setViewVisibility(R.id.tv_water_temp_pill, View.GONE)
        }

        if (data.isInlandNoTides) {
            views.setTextViewText(R.id.tv_tide_height, "Inland")
            views.setTextViewText(R.id.tv_tide_trend, "No tides")
            views.setTextViewText(R.id.tv_next_high, "Switch to a coastal spot")
            views.setTextViewText(R.id.tv_next_low, "")
            views.setImageViewBitmap(
                R.id.iv_tide_curve,
                WidgetVisualRenderer.renderTideCurveBitmap(emptyList(), data.nowMs),
            )
        } else if (tide != null) {
            views.setTextViewText(R.id.tv_tide_height, UnitFormatters.formatHeight(tide.currentHeightMeters, units))
            val arrow = if (tide.isRising) "↑ Rising" else "↓ Falling"
            val countdown = tide.nextExtreme?.let { VancouverTime.formatCountdown(it.epochMs - data.nowMs) }
            views.setTextViewText(
                R.id.tv_tide_trend,
                if (countdown != null) "$arrow · $countdown" else arrow,
            )
            views.setInt(
                R.id.tv_tide_trend,
                "setBackgroundResource",
                if (tide.isRising) R.drawable.widget_pill_teal else R.drawable.widget_pill_blue,
            )

            val highText = tide.nextHigh?.let {
                "High ${VancouverTime.formatTime12h(it.epochMs, zone)} (${UnitFormatters.formatHeight(it.heightMeters, units)})"
            } ?: "High —"
            val lowText = tide.nextLow?.let {
                "Low ${VancouverTime.formatTime12h(it.epochMs, zone)} (${UnitFormatters.formatHeight(it.heightMeters, units)})"
            } ?: "Low —"
            views.setTextViewText(R.id.tv_next_high, highText)
            views.setTextViewText(R.id.tv_next_low, lowText)

            val curveBitmap = WidgetVisualRenderer.renderTideCurveBitmap(tide.chartPoints, data.nowMs)
            views.setImageViewBitmap(R.id.iv_tide_curve, curveBitmap)
        } else {
            views.setTextViewText(R.id.tv_tide_height, "—")
            views.setTextViewText(R.id.tv_tide_trend, "Syncing")
            views.setTextViewText(R.id.tv_next_high, "Tap refresh to load tides")
            views.setTextViewText(R.id.tv_next_low, "")
            views.setImageViewBitmap(
                R.id.iv_tide_curve,
                WidgetVisualRenderer.renderTideCurveBitmap(emptyList(), data.nowMs),
            )
        }

        views.setOnClickPendingIntent(
            R.id.widget_root,
            TidewayWidgetUpdater.buildOpenAppPendingIntent(context, ROUTE_TIDES, requestCode = 1200 + widgetId),
        )
        views.setOnClickPendingIntent(
            R.id.btn_refresh,
            TidewayWidgetUpdater.buildRefreshPendingIntent(context, TideGlanceWidgetProvider::class.java, 1300 + widgetId),
        )
        return views
    }
}

/**
 * 2. Coastal Snapshot Widget (4x2 all-in-one tide, weather, water temp & UV dashboard).
 */
class CoastalSnapshotWidgetProvider : BaseTidewayWidgetProvider() {

    override suspend fun buildRemoteViews(
        context: Context,
        widgetId: Int,
        minWidthDp: Int,
        minHeightDp: Int,
        data: TidewayWidgetData,
        forceNetworkRefresh: Boolean,
    ): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_coastal_snapshot)
        val units = data.preferences.unitSystem
        val loc = data.activeLocation
        val zone = loc.timeZone

        views.setTextViewText(R.id.tv_location, loc.shortLabel)
        views.setTextViewText(R.id.tv_updated_time, VancouverTime.formatTime12h(data.nowMs, zone))

        // Tile 1: Tide
        val tide = data.tideSnapshot
        if (data.isInlandNoTides) {
            views.setTextViewText(R.id.tv_snap_tide, "Inland")
            views.setTextViewText(R.id.tv_snap_tide_sub, "No tides")
        } else if (tide != null) {
            views.setTextViewText(R.id.tv_snap_tide, UnitFormatters.formatHeight(tide.currentHeightMeters, units))
            views.setTextViewText(R.id.tv_snap_tide_sub, if (tide.isRising) "↑ Rising" else "↓ Falling")
        } else {
            views.setTextViewText(R.id.tv_snap_tide, "—")
            views.setTextViewText(R.id.tv_snap_tide_sub, "Tides")
        }

        // Tile 2: Weather
        val weather = data.weatherSnapshot
        if (weather != null) {
            val cur = weather.current
            views.setTextViewText(R.id.tv_snap_weather, UnitFormatters.formatTemperatureRounded(cur.tempC, units))
            views.setTextViewText(
                R.id.tv_snap_weather_sub,
                WeatherCodeMapper.describe(cur.weatherCode, cur.isDay).label,
            )
        } else {
            views.setTextViewText(R.id.tv_snap_weather, "—")
            views.setTextViewText(R.id.tv_snap_weather_sub, "Weather")
        }

        // Tile 3: Water Temp
        val waterTempC = data.marineContext?.seaSurfaceTempC
        if (waterTempC != null) {
            views.setTextViewText(R.id.tv_snap_water, UnitFormatters.formatTemperature(waterTempC, units))
            views.setTextViewText(R.id.tv_snap_water_sub, waterTempComfortShort(waterTempC))
        } else {
            views.setTextViewText(R.id.tv_snap_water, "—")
            views.setTextViewText(R.id.tv_snap_water_sub, "Coastal")
        }

        // Tile 4: UV Index
        val uv = data.uvSnapshot
        if (uv != null) {
            views.setTextViewText(R.id.tv_snap_uv, String.format(Locale.US, "%.1f", uv.currentUv))
            views.setTextViewText(R.id.tv_snap_uv_sub, uv.category.label)
        } else {
            views.setTextViewText(R.id.tv_snap_uv, "—")
            views.setTextViewText(R.id.tv_snap_uv_sub, "Solar UV")
        }

        // Deep-link each tile directly to its corresponding tab
        views.setOnClickPendingIntent(
            R.id.widget_root,
            TidewayWidgetUpdater.buildOpenAppPendingIntent(context, ROUTE_TIDES, requestCode = 2000 + widgetId),
        )
        views.setOnClickPendingIntent(
            R.id.tile_tide,
            TidewayWidgetUpdater.buildOpenAppPendingIntent(context, ROUTE_TIDES, requestCode = 2050 + widgetId),
        )
        views.setOnClickPendingIntent(
            R.id.tile_weather,
            TidewayWidgetUpdater.buildOpenAppPendingIntent(context, ROUTE_WEATHER, requestCode = 2100 + widgetId),
        )
        views.setOnClickPendingIntent(
            R.id.tile_water,
            TidewayWidgetUpdater.buildOpenAppPendingIntent(context, ROUTE_TIDES, requestCode = 2150 + widgetId),
        )
        views.setOnClickPendingIntent(
            R.id.tile_uv,
            TidewayWidgetUpdater.buildOpenAppPendingIntent(context, ROUTE_UV, requestCode = 2200 + widgetId),
        )
        views.setOnClickPendingIntent(
            R.id.btn_refresh,
            TidewayWidgetUpdater.buildRefreshPendingIntent(context, CoastalSnapshotWidgetProvider::class.java, 2300 + widgetId),
        )
        return views
    }
}

/**
 * 3. Sun & Sky / Golden Hour Widget (4x2 solar arc, sunrise/sunset, daylight duration & countdown).
 */
class SunSkyWidgetProvider : BaseTidewayWidgetProvider() {

    override suspend fun buildRemoteViews(
        context: Context,
        widgetId: Int,
        minWidthDp: Int,
        minHeightDp: Int,
        data: TidewayWidgetData,
        forceNetworkRefresh: Boolean,
    ): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_sun_sky)
        val loc = data.activeLocation
        val zone = loc.timeZone
        val weather = data.weatherSnapshot
        val sunriseMs = weather?.sunriseEpochMs ?: data.uvSnapshot?.sunriseEpochMs
        val sunsetMs = weather?.sunsetEpochMs ?: data.uvSnapshot?.sunsetEpochMs
        val nextSunriseMs = weather?.nextSunriseEpochMs

        views.setTextViewText(R.id.tv_location, "Sun & Sky · ${loc.shortLabel}")
        views.setTextViewText(
            R.id.tv_sunrise,
            sunriseMs?.let { VancouverTime.formatTime12h(it, zone) } ?: "—",
        )
        views.setTextViewText(
            R.id.tv_sunset,
            sunsetMs?.let { VancouverTime.formatTime12h(it, zone) } ?: "—",
        )
        views.setTextViewText(
            R.id.tv_daylight,
            weather?.daylightDurationSec?.let { "${UnitFormatters.formatDaylightSeconds(it)} daylight" } ?: "Solar schedule",
        )

        val countdownLabel = when {
            sunriseMs != null && data.nowMs < sunriseMs ->
                "Sunrise in ${VancouverTime.formatCountdown(sunriseMs - data.nowMs)}"
            sunsetMs != null && data.nowMs < sunsetMs ->
                "Sunset in ${VancouverTime.formatCountdown(sunsetMs - data.nowMs)}"
            nextSunriseMs != null && data.nowMs < nextSunriseMs ->
                "Sunrise in ${VancouverTime.formatCountdown(nextSunriseMs - data.nowMs)}"
            else -> "After sunset"
        }
        views.setTextViewText(R.id.tv_sun_countdown, countdownLabel)

        val arcBitmap = WidgetVisualRenderer.renderSunArcBitmap(
            nowMs = data.nowMs,
            sunriseMs = sunriseMs,
            sunsetMs = sunsetMs,
        )
        views.setImageViewBitmap(R.id.iv_sun_arc, arcBitmap)

        views.setOnClickPendingIntent(
            R.id.widget_root,
            TidewayWidgetUpdater.buildOpenAppPendingIntent(context, ROUTE_WEATHER, requestCode = 3000 + widgetId),
        )
        views.setOnClickPendingIntent(
            R.id.btn_refresh,
            TidewayWidgetUpdater.buildRefreshPendingIntent(context, SunSkyWidgetProvider::class.java, 3100 + widgetId),
        )
        return views
    }
}

/**
 * 4. UV & Safe Sun Timer Widget (2x2 current UV, risk pill, UV spectrum bar, peak & Fitzpatrick safe minutes).
 */
class UvSafeSunWidgetProvider : BaseTidewayWidgetProvider() {

    override suspend fun buildRemoteViews(
        context: Context,
        widgetId: Int,
        minWidthDp: Int,
        minHeightDp: Int,
        data: TidewayWidgetData,
        forceNetworkRefresh: Boolean,
    ): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_uv_safe_sun)
        val loc = data.activeLocation
        val zone = loc.timeZone
        val uv = data.uvSnapshot
        val skinType = data.preferences.skinType

        views.setTextViewText(R.id.tv_location, "UV · ${loc.name}")

        if (uv != null) {
            views.setTextViewText(R.id.tv_uv_value, String.format(Locale.US, "%.1f", uv.currentUv))
            views.setTextViewText(R.id.tv_uv_badge, uv.category.label)

            val pillBg = when (uv.category) {
                UvCategory.LOW -> R.drawable.widget_pill_green
                UvCategory.MODERATE -> R.drawable.widget_pill_amber
                UvCategory.HIGH, UvCategory.VERY_HIGH, UvCategory.EXTREME -> R.drawable.widget_pill_red
            }
            views.setInt(R.id.tv_uv_badge, "setBackgroundResource", pillBg)

            val safeMins = UnitFormatters.safeSunMinutes(uv.currentUv, skinType)
            val safeText = if (safeMins == null) {
                "Minimal UV · Safe (${skinType.label})"
            } else {
                "Safe sun: ~$safeMins min (${skinType.label})"
            }
            views.setTextViewText(R.id.tv_safe_sun, safeText)

            val peakTime = uv.peakTimeEpochMs?.let { " at ${VancouverTime.formatTime12h(it, zone)}" }.orEmpty()
            views.setTextViewText(
                R.id.tv_uv_peak,
                String.format(Locale.US, "Peak %.1f%s", uv.peakUvToday, peakTime),
            )
            views.setImageViewBitmap(R.id.iv_uv_bar, WidgetVisualRenderer.renderUvBarBitmap(uv.currentUv))
        } else {
            views.setTextViewText(R.id.tv_uv_value, "—")
            views.setTextViewText(R.id.tv_uv_badge, "Syncing")
            views.setTextViewText(R.id.tv_safe_sun, "Tap to load UV")
            views.setTextViewText(R.id.tv_uv_peak, loc.shortLabel)
            views.setImageViewBitmap(R.id.iv_uv_bar, WidgetVisualRenderer.renderUvBarBitmap(0.0))
        }

        views.setOnClickPendingIntent(
            R.id.widget_root,
            TidewayWidgetUpdater.buildOpenAppPendingIntent(context, ROUTE_UV, requestCode = 4000 + widgetId),
        )
        views.setOnClickPendingIntent(
            R.id.btn_refresh,
            TidewayWidgetUpdater.buildRefreshPendingIntent(context, UvSafeSunWidgetProvider::class.java, 4100 + widgetId),
        )
        return views
    }
}

internal fun waterTempComfortShort(tempC: Double): String = when {
    tempC < 10.0 -> "Cold plunge"
    tempC < 16.0 -> "Brisk water"
    tempC < 22.0 -> "Mild water"
    else -> "Warm water"
}
