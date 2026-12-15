package com.example.widget

import android.content.Context
import android.view.View
import android.widget.RemoteViews
import com.example.R
import com.example.ui.ROUTE_TIDES
import com.example.ui.ROUTE_WATER
import com.example.util.MarineLocation
import com.example.util.TidalRegime
import com.example.util.UnitFormatters
import com.example.util.VancouverTime
import kotlin.math.roundToInt

/**
 * 5. Water Temp & Swell / Cold Plunge Widget (2x2 / 4x2 live buoy or marine water temp + swell).
 */
class WaterSwellWidgetProvider : BaseTidewayWidgetProvider() {

    override suspend fun buildRemoteViews(
        context: Context,
        widgetId: Int,
        minWidthDp: Int,
        minHeightDp: Int,
        data: TidewayWidgetData,
        forceNetworkRefresh: Boolean,
    ): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_water_swell)
        val units = data.preferences.unitSystem
        val loc = data.activeLocation
        val marine = data.marineContext

        views.setTextViewText(R.id.tv_location, "Water · ${loc.name}")

        val waterTempC = marine?.seaSurfaceTempC
        if (waterTempC != null) {
            views.setTextViewText(R.id.tv_water_temp, UnitFormatters.formatTemperature(waterTempC, units))
            views.setTextViewText(R.id.tv_temp_band, waterTempComfortShort(waterTempC))
            val pillBg = when {
                waterTempC < 10.0 -> R.drawable.widget_pill_blue
                waterTempC < 16.0 -> R.drawable.widget_pill_teal
                waterTempC < 22.0 -> R.drawable.widget_pill_green
                else -> R.drawable.widget_pill_amber
            }
            views.setInt(R.id.tv_temp_band, "setBackgroundResource", pillBg)
        } else {
            views.setTextViewText(R.id.tv_water_temp, "—")
            views.setTextViewText(R.id.tv_temp_band, if (data.isInlandNoTides) "Inland" else "Coastal")
        }

        val waveM = marine?.swellHeightM ?: marine?.waveHeightM
        val period = marine?.swellPeriodSec ?: marine?.wavePeriodSec
        val dir = marine?.swellDirectionDeg ?: marine?.waveDirectionDeg
        val swellText = if (waveM != null) {
            buildString {
                append("Swell ")
                append(UnitFormatters.formatWaveHeight(waveM, units))
                if (period != null) append(" · ${period.roundToInt()}s")
                if (dir != null) append(" ${UnitFormatters.formatCompassDirection(dir)}")
            }
        } else {
            "Sheltered coastal waters"
        }
        views.setTextViewText(R.id.tv_swell_line, swellText)
        views.setTextViewText(
            R.id.tv_source_line,
            marine?.waterTempSource ?: "Tap refresh to sync",
        )

        views.setOnClickPendingIntent(
            R.id.widget_root,
            TidewayWidgetUpdater.buildOpenAppPendingIntent(context, ROUTE_TIDES, requestCode = 5000 + widgetId),
        )
        views.setOnClickPendingIntent(
            R.id.btn_refresh,
            TidewayWidgetUpdater.buildRefreshPendingIntent(context, WaterSwellWidgetProvider::class.java, 5100 + widgetId),
        )
        return views
    }
}

/**
 * 6. Moon & Tides Widget (2x2 illuminated lunar disc, Spring/Neap tide regime & moonrise/moonset).
 */
class MoonTidesWidgetProvider : BaseTidewayWidgetProvider() {

    override suspend fun buildRemoteViews(
        context: Context,
        widgetId: Int,
        minWidthDp: Int,
        minHeightDp: Int,
        data: TidewayWidgetData,
        forceNetworkRefresh: Boolean,
    ): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_moon_tides)
        val zone = data.activeLocation.timeZone
        val lunar = data.lunarSnapshot

        views.setTextViewText(R.id.tv_regime_badge, lunar.tidalRegime.label)
        val regimeBg = when (lunar.tidalRegime) {
            TidalRegime.SPRING -> R.drawable.widget_pill_amber
            TidalRegime.NEAP -> R.drawable.widget_pill_blue
            TidalRegime.MODERATE -> R.drawable.widget_pill_teal
        }
        views.setInt(R.id.tv_regime_badge, "setBackgroundResource", regimeBg)

        views.setTextViewText(R.id.tv_moon_phase, lunar.phaseName)
        views.setTextViewText(R.id.tv_moon_illum, "${lunar.illuminationPct}% lit")

        val riseStr = lunar.moonriseEpochMs?.let { "↑ ${VancouverTime.formatTime12h(it, zone)}" } ?: "↑ —"
        val setStr = lunar.moonsetEpochMs?.let { "↓ ${VancouverTime.formatTime12h(it, zone)}" } ?: "↓ —"
        views.setTextViewText(R.id.tv_moonrise, riseStr)
        views.setTextViewText(R.id.tv_moonset, setStr)

        views.setImageViewBitmap(
            R.id.iv_moon_disc,
            WidgetVisualRenderer.renderMoonDiscBitmap(lunar.phaseFraction),
        )

        views.setOnClickPendingIntent(
            R.id.widget_root,
            TidewayWidgetUpdater.buildOpenAppPendingIntent(context, ROUTE_TIDES, requestCode = 6000 + widgetId),
        )
        views.setOnClickPendingIntent(
            R.id.btn_refresh,
            TidewayWidgetUpdater.buildRefreshPendingIntent(context, MoonTidesWidgetProvider::class.java, 6100 + widgetId),
        )
        return views
    }
}

/**
 * 7. Vancouver Beach Watch Widget (4x2 favorite Vancouver beach swim safety, E. coli & water temp).
 */
class VancouverBeachWidgetProvider : BaseTidewayWidgetProvider() {

    override suspend fun buildRemoteViews(
        context: Context,
        widgetId: Int,
        minWidthDp: Int,
        minHeightDp: Int,
        data: TidewayWidgetData,
        forceNetworkRefresh: Boolean,
    ): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_vancouver_beach)
        val units = data.preferences.unitSystem
        val beach = data.selectedBeach

        if (beach != null) {
            views.setTextViewText(R.id.tv_beach_area, "VANCOUVER · ${beach.area.uppercase()}")
            views.setTextViewText(R.id.tv_beach_name, beach.name)

            val (statusLabel, statusBg) = when (beach.status) {
                "SAFE" -> "Safe for Swimming" to R.drawable.widget_pill_green
                "ADVISORY" -> "Swim Advisory" to R.drawable.widget_pill_amber
                "CLOSED" -> "Beach Closed" to R.drawable.widget_pill_red
                else -> "Off-Season" to R.drawable.widget_pill_blue
            }
            views.setTextViewText(R.id.tv_beach_status, statusLabel)
            views.setInt(R.id.tv_beach_status, "setBackgroundResource", statusBg)

            val ecoliStr = beach.ecoliGeoMean?.let { "$it CFU / 100 mL" }
                ?: if (beach.isSeasonalOff) "May–Sept" else "Pending"
            views.setTextViewText(R.id.tv_beach_ecoli, ecoliStr)

            val waterTempC = beach.waterTempC ?: data.marineContext?.seaSurfaceTempC
            views.setTextViewText(
                R.id.tv_beach_water_temp,
                waterTempC?.let { UnitFormatters.formatTemperature(it, units) } ?: "—",
            )
            views.setTextViewText(
                R.id.tv_beach_sampled,
                beach.sampledDateIso?.takeIf { it.isNotBlank() } ?: if (beach.isSeasonalOff) "Off-season" else "Live VCH",
            )
        } else {
            views.setTextViewText(R.id.tv_beach_area, "VANCOUVER BEACH WATCH")
            views.setTextViewText(R.id.tv_beach_name, "Kitsilano Beach")
            views.setTextViewText(R.id.tv_beach_status, "Tap to load")
            views.setTextViewText(R.id.tv_beach_ecoli, "—")
            views.setTextViewText(R.id.tv_beach_water_temp, "—")
            views.setTextViewText(R.id.tv_beach_sampled, "VCH")
        }

        // Open directly to Water tab (selecting Vancouver if user is currently on a different city)
        val targetLoc = if (data.activeLocation.isVancouverArea) null else MarineLocation.VANCOUVER_DEFAULT
        views.setOnClickPendingIntent(
            R.id.widget_root,
            TidewayWidgetUpdater.buildOpenAppPendingIntent(
                context = context,
                route = ROUTE_WATER,
                location = targetLoc,
                requestCode = 7000 + widgetId,
            ),
        )
        views.setOnClickPendingIntent(
            R.id.btn_refresh,
            TidewayWidgetUpdater.buildRefreshPendingIntent(context, VancouverBeachWidgetProvider::class.java, 7100 + widgetId),
        )
        return views
    }
}

/**
 * 8. Favorite Locations Strip Widget (4x2 comparing up to 3 saved coastal locations side by side).
 */
class FavoriteLocationsWidgetProvider : BaseTidewayWidgetProvider() {

    override suspend fun buildRemoteViews(
        context: Context,
        widgetId: Int,
        minWidthDp: Int,
        minHeightDp: Int,
        data: TidewayWidgetData,
        forceNetworkRefresh: Boolean,
    ): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.widget_favorite_locations)
        val units = data.preferences.unitSystem
        val hasCustomFavs = data.preferences.favoriteLocations.isNotEmpty()
        views.setTextViewText(
            R.id.tv_fav_header,
            if (hasCustomFavs) "FAVORITE LOCATIONS" else "COASTAL SPOTS",
        )

        val summaries = WidgetDataLoader.loadFavoriteSummaries(context, data, forceNetworkRefresh)

        data class SlotIds(
            val cardId: Int,
            val nameId: Int,
            val tempId: Int,
            val condId: Int,
            val waterId: Int,
        )

        val slots = listOf(
            SlotIds(R.id.spot_card_1, R.id.tv_spot1_name, R.id.tv_spot1_temp, R.id.tv_spot1_cond, R.id.tv_spot1_water),
            SlotIds(R.id.spot_card_2, R.id.tv_spot2_name, R.id.tv_spot2_temp, R.id.tv_spot2_cond, R.id.tv_spot2_water),
            SlotIds(R.id.spot_card_3, R.id.tv_spot3_name, R.id.tv_spot3_temp, R.id.tv_spot3_cond, R.id.tv_spot3_water),
        )

        slots.forEachIndexed { idx, slot ->
            val summary = summaries.getOrNull(idx)
            if (summary == null) {
                views.setViewVisibility(slot.cardId, View.GONE)
            } else {
                views.setViewVisibility(slot.cardId, View.VISIBLE)
                views.setTextViewText(slot.nameId, summary.location.name)
                views.setTextViewText(
                    slot.tempId,
                    summary.airTempC?.let { UnitFormatters.formatTemperatureRounded(it, units) } ?: "—",
                )
                views.setTextViewText(slot.condId, summary.conditionLabel)
                val marineLine = when {
                    summary.waterTempC != null -> "Water ${UnitFormatters.formatTemperature(summary.waterTempC, units)}"
                    summary.waveHeightM != null -> "Swell ${UnitFormatters.formatWaveHeight(summary.waveHeightM, units)}"
                    else -> summary.location.region.ifBlank { summary.location.country }
                }
                views.setTextViewText(slot.waterId, marineLine)
                views.setOnClickPendingIntent(
                    slot.cardId,
                    TidewayWidgetUpdater.buildOpenAppPendingIntent(
                        context = context,
                        route = ROUTE_TIDES,
                        location = summary.location,
                        requestCode = 8000 + widgetId * 10 + idx,
                    ),
                )
            }
        }

        views.setOnClickPendingIntent(
            R.id.btn_refresh,
            TidewayWidgetUpdater.buildRefreshPendingIntent(context, FavoriteLocationsWidgetProvider::class.java, 8900 + widgetId),
        )
        return views
    }
}
