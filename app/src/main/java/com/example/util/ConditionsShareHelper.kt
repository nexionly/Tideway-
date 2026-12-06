package com.example.util

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import androidx.core.content.FileProvider
import com.example.R
import com.example.ui.components.backdropDrawableRes
import com.example.ui.viewmodel.TidewayUiState
import java.io.File
import java.io.FileOutputStream
import kotlin.math.roundToInt

object ConditionsShareHelper {

    fun buildSummaryText(uiState: TidewayUiState): String {
        val loc = uiState.activeLocation
        val zone = loc.timeZone
        val units = uiState.preferences.unitSystem
        val weather = uiState.weatherSnapshot
        val tide = uiState.tideSnapshot
        val marine = uiState.marineContext
        val lunar = LunarAstronomy.compute(uiState.nowEpochMs, loc.latitude, loc.longitude, zone)

        val lines = mutableListOf<String>()
        lines.add("Tideway · ${loc.shortLabel}")
        lines.add(VancouverTime.formatFooterClock(uiState.nowEpochMs, zone))
        lines.add("")

        if (weather != null) {
            val cur = weather.current
            val cond = WeatherCodeMapper.describe(cur.weatherCode, cur.isDay).label
            val temp = UnitFormatters.formatTemperatureRounded(cur.tempC, units)
            val feels = UnitFormatters.formatTemperatureRounded(cur.feelsLikeC, units)
            val hiLo = if (weather.todayHighC != null && weather.todayLowC != null) {
                " (H ${UnitFormatters.formatTemperatureRounded(weather.todayHighC, units)} / L ${UnitFormatters.formatTemperatureRounded(weather.todayLowC, units)})"
            } else {
                ""
            }
            lines.add("Weather: $temp · $cond · Feels like $feels$hiLo")

            val rise = weather.sunriseEpochMs?.let { VancouverTime.formatTime12h(it, zone) }
            val set = weather.sunsetEpochMs?.let { VancouverTime.formatTime12h(it, zone) }
            if (rise != null && set != null) {
                lines.add("Sun: Sunrise $rise · Sunset $set")
            }
        }

        if (tide != null && !uiState.isInlandNoTides) {
            val height = UnitFormatters.formatHeight(tide.currentHeightMeters, units)
            val trend = if (tide.isRising) "Rising" else "Falling"
            val nextPart = tide.nextExtreme?.let { ext ->
                val label = if (ext.isHigh) "High" else "Low"
                val time = VancouverTime.formatTime12h(ext.epochMs, zone)
                val h = UnitFormatters.formatHeight(ext.heightMeters, units)
                " · Next $label $time ($h)"
            }.orEmpty()
            lines.add("Tide: $height ($trend)$nextPart")
        }

        if (marine != null) {
            val parts = mutableListOf<String>()
            val waveM = marine.swellHeightM ?: marine.waveHeightM
            val period = marine.swellPeriodSec ?: marine.wavePeriodSec
            val dir = marine.swellDirectionDeg ?: marine.waveDirectionDeg
            if (waveM != null) {
                val pText = period?.let { " @ ${it.roundToInt()}s" }.orEmpty()
                val dText = dir?.let { " ${UnitFormatters.formatCompassDirection(it)}" }.orEmpty()
                parts.add("Swell ${UnitFormatters.formatWaveHeight(waveM, units)}$pText$dText")
            }
            marine.seaSurfaceTempC?.let {
                parts.add("Sea ${UnitFormatters.formatTemperature(it, units)}")
            }
            if (parts.isNotEmpty()) {
                lines.add("Ocean: ${parts.joinToString(" · ")}")
            }
        }

        lines.add("Moon: ${lunar.phaseName} (${lunar.illuminationPct}%) · ${lunar.tidalRegime.label}")
        return lines.joinToString("\n")
    }

    fun shareSummaryText(context: Context, uiState: TidewayUiState) {
        val text = buildSummaryText(uiState)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "Tideway Conditions · ${uiState.activeLocation.shortLabel}")
            putExtra(Intent.EXTRA_TEXT, text)
        }
        context.startActivity(Intent.createChooser(intent, "Share conditions"))
    }

    fun shareCardImage(context: Context, uiState: TidewayUiState): Result<Unit> = runCatching {
        val bitmap = renderConditionsCardBitmap(context, uiState)
        val dir = File(context.cacheDir, "shared_cards").apply { mkdirs() }
        val file = File(dir, "tideway_conditions.png")
        FileOutputStream(file).use { out ->
            bitmap.compress(Bitmap.CompressFormat.PNG, 95, out)
        }
        bitmap.recycle()

        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file,
        )
        val caption = buildSummaryText(uiState)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, caption)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, "Share Tideway Snapshot"))
    }

    fun renderConditionsCardBitmap(context: Context, uiState: TidewayUiState): Bitmap {
        val width = 1080
        val height = 1280
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        val loc = uiState.activeLocation
        val zone = loc.timeZone
        val units = uiState.preferences.unitSystem
        val weather = uiState.weatherSnapshot
        val tide = uiState.tideSnapshot
        val marine = uiState.marineContext
        val uv = uiState.uvSnapshot
        val lunar = LunarAstronomy.compute(uiState.nowEpochMs, loc.latitude, loc.longitude, zone)

        val scene = if (weather != null) {
            WeatherCodeMapper.resolveScene(
                weatherCode = weather.current.weatherCode,
                isDay = weather.current.isDay,
                tempC = weather.current.tempC,
                cloudCoverPct = weather.current.cloudCoverPct,
            )
        } else {
            WeatherScene.SUNNY_MILD
        }

        // 1. Base gradient backdrop
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f,
                0f,
                0f,
                height.toFloat(),
                intArrayOf(
                    Color.parseColor("#081C2E"),
                    Color.parseColor("#0B263B"),
                    Color.parseColor("#06131F"),
                ),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP,
            )
        }
        canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)

        // 2. Top weather photography banner (crop-fit into upper 560px)
        val bannerHeight = 580
        val rawPhoto = runCatching {
            BitmapFactory.decodeResource(context.resources, scene.backdropDrawableRes())
        }.getOrNull()
        if (rawPhoto != null) {
            val scale = maxOf(width.toFloat() / rawPhoto.width, bannerHeight.toFloat() / rawPhoto.height)
            val scaledW = (rawPhoto.width * scale).roundToInt()
            val scaledH = (rawPhoto.height * scale).roundToInt()
            val left = (width - scaledW) / 2
            val top = (bannerHeight - scaledH) / 2
            canvas.save()
            canvas.clipRect(0, 0, width, bannerHeight)
            canvas.drawBitmap(rawPhoto, null, Rect(left, top, left + scaledW, top + scaledH), Paint(Paint.FILTER_BITMAP_FLAG))
            canvas.restore()
            rawPhoto.recycle()

            val scrimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    0f,
                    0f,
                    0f,
                    bannerHeight.toFloat(),
                    intArrayOf(
                        Color.argb(120, 6, 17, 27),
                        Color.argb(150, 7, 21, 34),
                        Color.argb(255, 10, 31, 49),
                    ),
                    floatArrayOf(0f, 0.6f, 1f),
                    Shader.TileMode.CLAMP,
                )
            }
            canvas.drawRect(0f, 0f, width.toFloat(), bannerHeight.toFloat(), scrimPaint)
        }

        // Typography paints
        val brandPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#2DD4BF")
            textSize = 30f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            letterSpacing = 0.14f
        }
        val subtitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#CBD5E1")
            textSize = 34f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 62f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val tempPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 156f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val condPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#F1F5F9")
            textSize = 44f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val labelPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#94A3B8")
            textSize = 28f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val valuePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 48f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val detailPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#CBD5E1")
            textSize = 30f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        val accentPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#2DD4BF")
            textSize = 30f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }

        val pad = 72f

        // 3. Header: brand + location + local time
        canvas.drawText("TIDEWAY", pad, 108f, brandPaint)
        canvas.drawText(loc.shortLabel, pad, 184f, titlePaint)
        canvas.drawText(VancouverTime.formatFooterClock(uiState.nowEpochMs, zone), pad, 234f, subtitlePaint)

        // 4. Weather Hero Block
        if (weather != null) {
            val cur = weather.current
            val tempStr = UnitFormatters.formatTemperatureRounded(cur.tempC, units)
            val condLabel = WeatherCodeMapper.describe(cur.weatherCode, cur.isDay).label
            val feelsStr = "Feels like ${UnitFormatters.formatTemperatureRounded(cur.feelsLikeC, units)}"
            val hiLoStr = if (weather.todayHighC != null && weather.todayLowC != null) {
                "H ${UnitFormatters.formatTemperatureRounded(weather.todayHighC, units)} · L ${UnitFormatters.formatTemperatureRounded(weather.todayLowC, units)}"
            } else {
                ""
            }
            canvas.drawText(tempStr, pad, 444f, tempPaint)
            val tempWidth = tempPaint.measureText(tempStr)
            val infoX = pad + tempWidth + 36f
            canvas.drawText(condLabel, infoX, 366f, condPaint)
            canvas.drawText(feelsStr, infoX, 414f, subtitlePaint)
            if (hiLoStr.isNotEmpty()) {
                canvas.drawText(hiLoStr, infoX, 456f, accentPaint)
            }
        } else if (tide != null) {
            val heightStr = UnitFormatters.formatHeight(tide.currentHeightMeters, units)
            canvas.drawText(heightStr, pad, 444f, tempPaint)
        }

        // 5. 2x2 Frosted Telemetry Bento Grid
        val cardBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(185, 15, 39, 59)
        }
        val cardBorderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(65, 148, 163, 184)
            style = Paint.Style.STROKE
            strokeWidth = 2.5f
        }

        val gap = 28f
        val tileW = (width - pad * 2 - gap) / 2f
        val tileH = 264f
        val row1Y = 556f
        val row2Y = row1Y + tileH + gap

        fun drawTile(
            x: Float,
            y: Float,
            label: String,
            primary: String,
            line1: String,
            line2: String,
            accentHex: String = "#2DD4BF",
        ) {
            val rect = RectF(x, y, x + tileW, y + tileH)
            canvas.drawRoundRect(rect, 36f, 36f, cardBgPaint)
            canvas.drawRoundRect(rect, 36f, 36f, cardBorderPaint)

            val tx = x + 36f
            canvas.drawText(label.uppercase(), tx, y + 60f, labelPaint)
            canvas.drawText(primary, tx, y + 132f, valuePaint)
            val line1Paint = Paint(accentPaint).apply { color = Color.parseColor(accentHex) }
            canvas.drawText(line1, tx, y + 184f, line1Paint)
            if (line2.isNotEmpty()) {
                canvas.drawText(line2, tx, y + 228f, detailPaint)
            }
        }

        // Tile 1: Tides
        if (tide != null && !uiState.isInlandNoTides) {
            val hStr = UnitFormatters.formatHeight(tide.currentHeightMeters, units)
            val trendStr = if (tide.isRising) "Rising tide" else "Falling tide"
            val nextStr = tide.nextExtreme?.let { ext ->
                val tag = if (ext.isHigh) "High" else "Low"
                "$tag ${VancouverTime.formatTime12h(ext.epochMs, zone)} (${UnitFormatters.formatHeight(ext.heightMeters, units)})"
            } ?: tide.stationLabel
            drawTile(pad, row1Y, "Tides", hStr, trendStr, nextStr, "#2DD4BF")
        } else {
            drawTile(pad, row1Y, "Tides", "Inland", "No tidal station", loc.country.ifBlank { "Global forecast" }, "#94A3B8")
        }

        // Tile 2: Sunrise & Sunset
        val riseStr = weather?.sunriseEpochMs?.let { VancouverTime.formatTime12h(it, zone) } ?: "—"
        val setStr = weather?.sunsetEpochMs?.let { VancouverTime.formatTime12h(it, zone) } ?: "—"
        val daylightStr = weather?.daylightDurationSec?.let { "${UnitFormatters.formatDaylightSeconds(it)} daylight" } ?: "Solar schedule"
        drawTile(
            pad + tileW + gap,
            row1Y,
            "Sunrise & Sunset",
            setStr,
            "Sunrise $riseStr",
            daylightStr,
            "#FBBF24",
        )

        // Tile 3: Moon & Tides
        val moonRise = lunar.moonriseEpochMs?.let { "Rise ${VancouverTime.formatTime12h(it, zone)}" } ?: lunar.nextMajorEventLabel
        drawTile(
            pad,
            row2Y,
            "Moon & Tides",
            lunar.phaseName,
            "${lunar.illuminationPct}% · ${lunar.tidalRegime.label}",
            moonRise,
            "#FDE68A",
        )

        // Tile 4: Ocean Swell & UV
        val waveM = marine?.swellHeightM ?: marine?.waveHeightM
        val seaTemp = marine?.seaSurfaceTempC
        if (waveM != null || seaTemp != null) {
            val swellPrimary = waveM?.let { UnitFormatters.formatWaveHeight(it, units) }
                ?: seaTemp?.let { UnitFormatters.formatTemperature(it, units) }
                ?: "—"
            val periodDir = buildString {
                val p = marine?.swellPeriodSec ?: marine?.wavePeriodSec
                val d = marine?.swellDirectionDeg ?: marine?.waveDirectionDeg
                if (p != null) append("${p.roundToInt()}s period")
                if (d != null) {
                    if (isNotEmpty()) append(" · ")
                    append(UnitFormatters.formatCompassDirection(d))
                }
            }.ifBlank { "Coastal ocean" }
            val seaLine = seaTemp?.let { "Sea temp ${UnitFormatters.formatTemperature(it, units)}" }
                ?: uv?.let { "UV ${String.format(java.util.Locale.US, "%.1f", it.currentUv)} · ${it.category.label}" }
                ?: ""
            drawTile(pad + tileW + gap, row2Y, "Ocean Swell", swellPrimary, periodDir, seaLine, "#38BDF8")
        } else {
            val uvVal = uv?.let { String.format(java.util.Locale.US, "UV %.1f", it.currentUv) } ?: "—"
            val uvCat = uv?.category?.label ?: "Solar UV"
            val windLine = weather?.let {
                "Wind ${UnitFormatters.formatCompassDirection(it.current.windDirectionDeg)} ${UnitFormatters.formatWindSpeed(it.current.windSpeedKmh, units)}"
            } ?: ""
            drawTile(pad + tileW + gap, row2Y, "UV & Wind", uvVal, uvCat, windLine, "#38BDF8")
        }

        // 6. Clean footer bar
        val footerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#64748B")
            textSize = 26f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        canvas.drawText("Generated with Tideway · Coastal Tides, Weather & Astronomy", pad, height - 64f, footerPaint)

        return bitmap
    }
}
