package com.example.widget

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.DashPathEffect
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import com.example.data.local.TidePointEntity
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Renders high-DPI Canvas bitmaps (24h tide curve, solar arc, illuminated Moon disc, UV spectrum bar)
 * for Tideway home screen widgets.
 */
object WidgetVisualRenderer {

    fun renderTideCurveBitmap(
        points: List<TidePointEntity>,
        nowMs: Long,
        widthPx: Int = 520,
        heightPx: Int = 150,
    ): Bitmap {
        val bitmap = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val w = widthPx.toFloat()
        val h = heightPx.toFloat()
        val padX = 14f
        val padTop = 18f
        val padBottom = 14f
        val chartW = w - padX * 2f
        val chartH = h - padTop - padBottom

        // 24-hour window centered slightly forward: -4h to +20h
        val startMs = nowMs - 4 * 3_600_000L
        val endMs = nowMs + 20 * 3_600_000L
        val windowPoints = points.filter { it.epochMs in startMs..endMs }.ifEmpty { points.take(48) }

        // Subtle mid-tide reference dashed line
        val guidePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(65, 148, 163, 184)
            style = Paint.Style.STROKE
            strokeWidth = 2f
            pathEffect = DashPathEffect(floatArrayOf(8f, 8f), 0f)
        }
        canvas.drawLine(padX, padTop + chartH * 0.55f, w - padX, padTop + chartH * 0.55f, guidePaint)

        if (windowPoints.size < 2) {
            return bitmap
        }

        val minT = windowPoints.first().epochMs.toDouble()
        val maxT = windowPoints.last().epochMs.toDouble().coerceAtLeast(minT + 1.0)
        val minH = windowPoints.minOf { it.heightMeters }
        val maxH = windowPoints.maxOf { it.heightMeters }
        val spanH = (maxH - minH).coerceAtLeast(0.4)

        fun xFor(epochMs: Long): Float = padX + (((epochMs - minT) / (maxT - minT)).toFloat().coerceIn(0f, 1f)) * chartW
        fun yFor(heightM: Double): Float = padTop + chartH - (((heightM - minH) / spanH).toFloat().coerceIn(0f, 1f)) * chartH

        val linePath = Path()
        val fillPath = Path()
        windowPoints.forEachIndexed { idx, pt ->
            val x = xFor(pt.epochMs)
            val y = yFor(pt.heightMeters)
            if (idx == 0) {
                linePath.moveTo(x, y)
                fillPath.moveTo(x, h - padBottom)
                fillPath.lineTo(x, y)
            } else {
                val prev = windowPoints[idx - 1]
                val px = xFor(prev.epochMs)
                val py = yFor(prev.heightMeters)
                val midX = (px + x) / 2f
                linePath.cubicTo(midX, py, midX, y, x, y)
                fillPath.cubicTo(midX, py, midX, y, x, y)
            }
        }
        fillPath.lineTo(xFor(windowPoints.last().epochMs), h - padBottom)
        fillPath.close()

        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f,
                padTop,
                0f,
                h - padBottom,
                Color.argb(120, 45, 212, 191),
                Color.argb(10, 56, 189, 248),
                Shader.TileMode.CLAMP,
            )
            style = Paint.Style.FILL
        }
        canvas.drawPath(fillPath, fillPaint)

        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                padX,
                0f,
                w - padX,
                0f,
                Color.parseColor("#38BDF8"),
                Color.parseColor("#2DD4BF"),
                Shader.TileMode.CLAMP,
            )
            style = Paint.Style.STROKE
            strokeWidth = 5.5f
            strokeCap = Paint.Cap.ROUND
            strokeJoin = Paint.Join.ROUND
        }
        canvas.drawPath(linePath, strokePaint)

        // Glowing NOW dot
        val closest = windowPoints.minByOrNull { abs(it.epochMs - nowMs) }
        if (closest != null) {
            val nx = xFor(closest.epochMs)
            val ny = yFor(closest.heightMeters)
            val glowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.argb(90, 45, 212, 191)
                style = Paint.Style.FILL
            }
            val dotOuter = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.WHITE
                style = Paint.Style.FILL
            }
            val dotInner = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#2DD4BF")
                style = Paint.Style.FILL
            }
            canvas.drawCircle(nx, ny, 14f, glowPaint)
            canvas.drawCircle(nx, ny, 7.5f, dotOuter)
            canvas.drawCircle(nx, ny, 4.5f, dotInner)
        }

        return bitmap
    }

    fun renderSunArcBitmap(
        nowMs: Long,
        sunriseMs: Long?,
        sunsetMs: Long?,
        widthPx: Int = 520,
        heightPx: Int = 136,
    ): Bitmap {
        val bitmap = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val w = widthPx.toFloat()
        val h = heightPx.toFloat()
        val padX = 28f
        val horizonY = h - 22f
        val arcHeight = h - 44f
        val spanW = w - padX * 2f

        // Horizon baseline
        val horizonPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(80, 148, 163, 184)
            strokeWidth = 2.5f
        }
        canvas.drawLine(padX - 10f, horizonY, w - padX + 10f, horizonY, horizonPaint)

        // Full daylight arc (dim dashed)
        val fullArc = Path()
        val steps = 60
        for (i in 0..steps) {
            val t = i.toFloat() / steps
            val x = padX + t * spanW
            val y = horizonY - sin(t * PI).toFloat() * arcHeight
            if (i == 0) fullArc.moveTo(x, y) else fullArc.lineTo(x, y)
        }
        val trackPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(85, 251, 191, 36)
            style = Paint.Style.STROKE
            strokeWidth = 4.5f
            pathEffect = DashPathEffect(floatArrayOf(10f, 8f), 0f)
        }
        canvas.drawPath(fullArc, trackPaint)

        if (sunriseMs == null || sunsetMs == null || sunsetMs <= sunriseMs) {
            return bitmap
        }

        val progress = ((nowMs - sunriseMs).toDouble() / (sunsetMs - sunriseMs).toDouble()).toFloat()
        val clamped = progress.coerceIn(0f, 1f)

        if (clamped > 0f) {
            val activeArc = Path()
            val activeSteps = (steps * clamped).toInt().coerceAtLeast(1)
            for (i in 0..activeSteps) {
                val t = (i.toFloat() / steps).coerceAtMost(clamped)
                val x = padX + t * spanW
                val y = horizonY - sin(t * PI).toFloat() * arcHeight
                if (i == 0) activeArc.moveTo(x, y) else activeArc.lineTo(x, y)
            }
            val activePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = LinearGradient(
                    padX,
                    horizonY,
                    w - padX,
                    horizonY,
                    intArrayOf(Color.parseColor("#FB923C"), Color.parseColor("#FDE047"), Color.parseColor("#F59E0B")),
                    floatArrayOf(0f, 0.5f, 1f),
                    Shader.TileMode.CLAMP,
                )
                style = Paint.Style.STROKE
                strokeWidth = 6f
                strokeCap = Paint.Cap.ROUND
            }
            canvas.drawPath(activeArc, activePaint)
        }

        // Sun orb during daylight; subtle dusk/dawn horizon glow at night
        val sunX = padX + clamped * spanW
        val sunY = horizonY - sin(clamped * PI).toFloat() * arcHeight
        val isDaylight = nowMs in sunriseMs..sunsetMs
        if (isDaylight) {
            val haloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(
                    sunX,
                    sunY,
                    24f,
                    Color.argb(150, 253, 224, 71),
                    Color.TRANSPARENT,
                    Shader.TileMode.CLAMP,
                )
            }
            canvas.drawCircle(sunX, sunY, 24f, haloPaint)
            val corePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#FEF08A")
                style = Paint.Style.FILL
            }
            canvas.drawCircle(sunX, sunY, 10f, corePaint)
        } else {
            val nightDot = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = Color.parseColor("#94A3B8")
                style = Paint.Style.FILL
            }
            val xPos = if (nowMs < sunriseMs) padX else w - padX
            canvas.drawCircle(xPos, horizonY, 6.5f, nightDot)
        }

        return bitmap
    }

    fun renderMoonDiscBitmap(
        phaseFraction: Double,
        sizePx: Int = 156,
    ): Bitmap {
        val bitmap = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val cx = sizePx / 2f
        val cy = sizePx / 2f
        val r = (sizePx / 2f) * 0.78f

        val illum = ((1.0 - cos(2.0 * PI * phaseFraction)) * 0.5).toFloat().coerceIn(0f, 1f)
        if (illum > 0.08f) {
            val haloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                shader = RadialGradient(
                    cx,
                    cy,
                    r * 1.28f,
                    Color.argb((75 * illum).toInt().coerceIn(0, 120), 253, 230, 138),
                    Color.TRANSPARENT,
                    Shader.TileMode.CLAMP,
                )
            }
            canvas.drawCircle(cx, cy, r * 1.28f, haloPaint)
        }

        val darkPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.parseColor("#1E293B")
            style = Paint.Style.FILL
        }
        canvas.drawCircle(cx, cy, r, darkPaint)

        val isWaxing = phaseFraction < 0.5
        val k = cos(2.0 * PI * phaseFraction).toFloat()
        val steps = 48
        val litPath = Path()
        val limbSign = if (isWaxing) 1f else -1f

        for (i in 0..steps) {
            val theta = -PI / 2.0 + PI * (i.toDouble() / steps)
            val px = cx + limbSign * r * cos(theta).toFloat()
            val py = cy + r * sin(theta).toFloat()
            if (i == 0) litPath.moveTo(px, py) else litPath.lineTo(px, py)
        }
        val termSign = if (isWaxing) k else -k
        for (i in steps downTo 0) {
            val theta = -PI / 2.0 + PI * (i.toDouble() / steps)
            val px = cx + termSign * r * cos(theta).toFloat()
            val py = cy + r * sin(theta).toFloat()
            litPath.lineTo(px, py)
        }
        litPath.close()

        val litPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                cx + limbSign * r * 0.2f,
                cy - r * 0.2f,
                r * 1.5f,
                intArrayOf(
                    Color.parseColor("#FFFBEB"),
                    Color.parseColor("#FDE68A"),
                    Color.parseColor("#F59E0B"),
                ),
                floatArrayOf(0f, 0.55f, 1f),
                Shader.TileMode.CLAMP,
            )
            style = Paint.Style.FILL
        }
        canvas.drawPath(litPath, litPaint)

        val rimPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(120, 203, 213, 225)
            style = Paint.Style.STROKE
            strokeWidth = 2.5f
        }
        canvas.drawCircle(cx, cy, r, rimPaint)

        return bitmap
    }

    fun renderUvBarBitmap(
        uvIndex: Double,
        widthPx: Int = 360,
        heightPx: Int = 38,
    ): Bitmap {
        val bitmap = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val padX = 12f
        val barH = 14f
        val top = (heightPx - barH) / 2f
        val rect = RectF(padX, top, widthPx - padX, top + barH)

        val barPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                rect.left,
                0f,
                rect.right,
                0f,
                intArrayOf(
                    Color.parseColor("#34D399"),
                    Color.parseColor("#FBBF24"),
                    Color.parseColor("#FB923C"),
                    Color.parseColor("#F87171"),
                    Color.parseColor("#C084FC"),
                ),
                floatArrayOf(0f, 0.27f, 0.52f, 0.76f, 1f),
                Shader.TileMode.CLAMP,
            )
            style = Paint.Style.FILL
        }
        canvas.drawRoundRect(rect, barH / 2f, barH / 2f, barPaint)

        val fraction = (uvIndex / 11.5).toFloat().coerceIn(0f, 1f)
        val markerX = rect.left + fraction * rect.width()
        val markerY = heightPx / 2f

        val shadowPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(130, 5, 17, 30)
            style = Paint.Style.FILL
        }
        val markerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.FILL
        }
        canvas.drawCircle(markerX, markerY, 13f, shadowPaint)
        canvas.drawCircle(markerX, markerY, 9.5f, markerPaint)

        return bitmap
    }
}
