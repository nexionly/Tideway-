package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.TideExtremeEntity
import com.example.data.local.TidePointEntity
import com.example.data.local.UvHourlyEntity
import com.example.ui.theme.TidewayThemeTokens
import com.example.util.UnitFormatters
import com.example.util.UnitSystem
import com.example.util.UvCategory
import com.example.util.VancouverTime
import java.util.Locale
import java.util.TimeZone
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min

/**
 * Compact inline tide sparkline showing either an approaching crest (High) or trough (Low).
 */
@Composable
fun TideMiniCurve(
    isHigh: Boolean,
    accentColor: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas

        val strokePath = Path()
        val fillPath = Path()
        val steps = 36
        var apexOffset = Offset(w * 0.5f, h * 0.5f)
        var bestY = if (isHigh) Float.MAX_VALUE else Float.MIN_VALUE

        for (i in 0..steps) {
            val t = i / steps.toFloat()
            val x = t * w
            val wave = if (isHigh) {
                (1.0 - cos(2.0 * PI * t)) * 0.5 // 0 -> 1 -> 0 crest
            } else {
                (1.0 + cos(2.0 * PI * t)) * 0.5 // 1 -> 0 -> 1 trough
            }
            val y = h * (0.82f - 0.62f * wave.toFloat())
            if (i == 0) {
                strokePath.moveTo(x, y)
                fillPath.moveTo(x, h)
                fillPath.lineTo(x, y)
            } else {
                strokePath.lineTo(x, y)
                fillPath.lineTo(x, y)
            }
            if ((isHigh && y < bestY) || (!isHigh && y > bestY)) {
                bestY = y
                apexOffset = Offset(x, y)
            }
        }
        fillPath.lineTo(w, h)
        fillPath.close()

        drawPath(
            path = fillPath,
            brush = Brush.verticalGradient(
                colors = listOf(
                    accentColor.copy(alpha = 0.28f),
                    Color.Transparent,
                ),
            ),
        )
        drawPath(
            path = strokePath,
            color = accentColor,
            style = Stroke(width = 2.4.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round),
        )
        drawCircle(
            color = accentColor.copy(alpha = 0.28f),
            radius = 6.dp.toPx(),
            center = apexOffset,
        )
        drawCircle(
            color = accentColor,
            radius = 3.2.dp.toPx(),
            center = apexOffset,
        )
    }
}

/**
 * Interactive 48-hour continuous tide forecast curve with water-height gradient fill,
 * synchronized Vancouver "Now" marker, extrema dots, and horizontal touch scrubbing.
 */
@Composable
fun InteractiveTideChart(
    points: List<TidePointEntity>,
    extremes: List<TideExtremeEntity>,
    nowEpochMs: Long,
    unitSystem: UnitSystem,
    modifier: Modifier = Modifier,
    targetZone: TimeZone = VancouverTime.zone,
) {
    if (points.size < 2) return

    var scrubbedIndex by remember(points) { mutableStateOf<Int?>(null) }
    val lineColor = TidewayThemeTokens.colors.chartAccent
    val secondaryColor = TidewayThemeTokens.colors.chartSecondary
    val gridColor = MaterialTheme.colorScheme.outlineVariant
    val surfaceColor = MaterialTheme.colorScheme.surfaceContainer

    val minEpoch = points.first().epochMs
    val maxEpoch = points.last().epochMs
    val timeSpan = max(1L, maxEpoch - minEpoch).toDouble()

    val minVal = points.minOf { it.heightMeters }
    val maxVal = points.maxOf { it.heightMeters }
    val yMin = (minVal - 0.35).coerceAtLeast(-0.5)
    val yMax = maxVal + 0.45
    val ySpan = max(0.5, yMax - yMin)

    val scrubbedPoint = scrubbedIndex?.let { points.getOrNull(it) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("interactive_tide_chart"),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        // Header with dynamic scrub readout
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                Text(
                    text = stringResource(R.string.tide_chart_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = if (scrubbedPoint != null) {
                        VancouverTime.formatScrubTimestamp(scrubbedPoint.epochMs, nowEpochMs, targetZone)
                    } else {
                        stringResource(R.string.tide_chart_scrub_hint)
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (scrubbedPoint != null) lineColor else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (scrubbedPoint != null) {
                Text(
                    text = UnitFormatters.formatHeight(scrubbedPoint.heightMeters, unitSystem),
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    color = lineColor,
                )
            } else {
                Text(
                    text = "${UnitFormatters.formatHeight(minVal, unitSystem)} – ${UnitFormatters.formatHeight(maxVal, unitSystem)}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        // Interactive Canvas
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(190.dp)
                .pointerInput(points) {
                    detectTapGestures(
                        onTap = { offset ->
                            val fraction = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                            val targetEpoch = minEpoch + (fraction * timeSpan).toLong()
                            scrubbedIndex = points.indices.minByOrNull { abs(points[it].epochMs - targetEpoch) }
                        },
                    )
                }
                .pointerInput(points) {
                    detectHorizontalDragGestures(
                        onHorizontalDrag = { change, _ ->
                            change.consume()
                            val fraction = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                            val targetEpoch = minEpoch + (fraction * timeSpan).toLong()
                            scrubbedIndex = points.indices.minByOrNull { abs(points[it].epochMs - targetEpoch) }
                        },
                        onDragEnd = { scrubbedIndex = null },
                        onDragCancel = { scrubbedIndex = null },
                    )
                },
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                val topPad = 14.dp.toPx()
                val bottomPad = 12.dp.toPx()
                val chartHeight = max(1f, h - topPad - bottomPad)

                fun xFor(epoch: Long): Float =
                    (((epoch - minEpoch) / timeSpan).toFloat() * w).coerceIn(0f, w)

                fun yFor(meters: Double): Float {
                    val norm = ((meters - yMin) / ySpan).toFloat().coerceIn(0f, 1f)
                    return topPad + chartHeight * (1f - norm)
                }

                // Subtle horizontal depth grid lines
                val dashEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 8f), 0f)
                for (step in 0..3) {
                    val y = topPad + chartHeight * (step / 3f)
                    drawLine(
                        color = gridColor,
                        start = Offset(0f, y),
                        end = Offset(w, y),
                        strokeWidth = 1.dp.toPx(),
                        pathEffect = dashEffect,
                    )
                }

                // Smooth tide path & gradient water fill
                val curvePath = Path()
                val fillPath = Path()
                points.forEachIndexed { idx, p ->
                    val px = xFor(p.epochMs)
                    val py = yFor(p.heightMeters)
                    if (idx == 0) {
                        curvePath.moveTo(px, py)
                        fillPath.moveTo(px, h - bottomPad)
                        fillPath.lineTo(px, py)
                    } else {
                        val prev = points[idx - 1]
                        val prevX = xFor(prev.epochMs)
                        val prevY = yFor(prev.heightMeters)
                        val midX = (prevX + px) * 0.5f
                        curvePath.cubicTo(midX, prevY, midX, py, px, py)
                        fillPath.cubicTo(midX, prevY, midX, py, px, py)
                    }
                }
                fillPath.lineTo(xFor(points.last().epochMs), h - bottomPad)
                fillPath.close()

                drawPath(
                    path = fillPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            lineColor.copy(alpha = 0.34f),
                            secondaryColor.copy(alpha = 0.12f),
                            Color.Transparent,
                        ),
                        startY = topPad,
                        endY = h - bottomPad,
                    ),
                )

                drawPath(
                    path = curvePath,
                    brush = Brush.horizontalGradient(listOf(secondaryColor, lineColor, secondaryColor)),
                    style = Stroke(
                        width = 2.8.dp.toPx(),
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round,
                    ),
                )

                // Extrema markers along the curve
                extremes.forEach { ext ->
                    if (ext.epochMs in minEpoch..maxEpoch) {
                        val ex = xFor(ext.epochMs)
                        val ey = yFor(ext.heightMeters)
                        val dotColor = if (ext.isHigh) lineColor else secondaryColor
                        drawCircle(color = surfaceColor, radius = 4.6.dp.toPx(), center = Offset(ex, ey))
                        drawCircle(color = dotColor, radius = 3.2.dp.toPx(), center = Offset(ex, ey))
                    }
                }

                // "Now" marker synchronized to Vancouver local time
                if (nowEpochMs in minEpoch..maxEpoch) {
                    val nowX = xFor(nowEpochMs)
                    val closestNow = points.minByOrNull { abs(it.epochMs - nowEpochMs) }
                    val nowY = closestNow?.let { yFor(it.heightMeters) } ?: (h * 0.5f)
                    drawLine(
                        color = lineColor.copy(alpha = 0.5f),
                        start = Offset(nowX, topPad),
                        end = Offset(nowX, h - bottomPad),
                        strokeWidth = 1.4.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f), 0f),
                    )
                    drawCircle(color = lineColor.copy(alpha = 0.25f), radius = 10.dp.toPx(), center = Offset(nowX, nowY))
                    drawCircle(color = Color.White, radius = 4.8.dp.toPx(), center = Offset(nowX, nowY))
                    drawCircle(color = lineColor, radius = 3.dp.toPx(), center = Offset(nowX, nowY))
                }

                // Active touch-scrub crosshair
                if (scrubbedPoint != null) {
                    val sx = xFor(scrubbedPoint.epochMs)
                    val sy = yFor(scrubbedPoint.heightMeters)
                    drawLine(
                        color = Color.White.copy(alpha = 0.7f),
                        start = Offset(sx, 0f),
                        end = Offset(sx, h - bottomPad),
                        strokeWidth = 1.5.dp.toPx(),
                    )
                    drawCircle(color = lineColor.copy(alpha = 0.3f), radius = 11.dp.toPx(), center = Offset(sx, sy))
                    drawCircle(color = Color.White, radius = 5.dp.toPx(), center = Offset(sx, sy))
                    drawCircle(color = lineColor, radius = 3.2.dp.toPx(), center = Offset(sx, sy))
                }
            }
        }

        // X-axis Vancouver time labels
        val tickIndices = listOf(0, points.size / 4, points.size / 2, (points.size * 3) / 4, points.lastIndex)
            .distinct()
            .filter { it in points.indices }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            tickIndices.forEach { idx ->
                val p = points[idx]
                val isNowish = abs(p.epochMs - nowEpochMs) < 90 * 60_000L
                Text(
                    text = if (isNowish) "NOW" else VancouverTime.formatCompactHour(p.epochMs, targetZone),
                    style = MaterialTheme.typography.labelSmall.copy(
                        fontWeight = if (isNowish) FontWeight.Bold else FontWeight.Normal,
                    ),
                    color = if (isNowish) lineColor else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

/**
 * Interactive daylight UV bell-curve chart comparing actual UV against dashed Clear-Sky UV
 * with EPA dynamic color thresholds and touch scrubbing.
 */
@Composable
fun InteractiveUvChart(
    points: List<UvHourlyEntity>,
    nowEpochMs: Long,
    modifier: Modifier = Modifier,
    targetZone: TimeZone = VancouverTime.zone,
) {
    if (points.size < 2) return

    var scrubbedIndex by remember(points) { mutableStateOf<Int?>(null) }
    val tokens = TidewayThemeTokens.colors
    val gridColor = MaterialTheme.colorScheme.outlineVariant

    val minEpoch = points.first().epochMs
    val maxEpoch = points.last().epochMs
    val timeSpan = max(1L, maxEpoch - minEpoch).toDouble()

    val maxChartUv = max(
        4.0,
        points.maxOf { max(it.uvIndex, it.clearSkyUvIndex) } * 1.18,
    )

    val scrubbed = scrubbedIndex?.let { points.getOrNull(it) }
    val peakUv = points.maxOf { it.uvIndex }
    val peakColor = uvColorFor(UnitFormatters.classifyUv(peakUv), tokens)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .testTag("interactive_uv_chart"),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                Text(
                    text = stringResource(R.string.uv_chart_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = if (scrubbed != null) {
                        "${VancouverTime.formatTime12h(scrubbed.epochMs, targetZone)} · Clouds ${scrubbed.cloudCoverPct}%"
                    } else {
                        stringResource(R.string.uv_chart_scrub_hint)
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (scrubbed != null) peakColor else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            if (scrubbed != null) {
                val scrubColor = uvColorFor(UnitFormatters.classifyUv(scrubbed.uvIndex), tokens)
                Text(
                    text = "UV ${String.format(Locale.US, "%.1f", scrubbed.uvIndex)}",
                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    color = scrubColor,
                )
            } else {
                Text(
                    text = "Dashed: Clear-sky",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(176.dp)
                .pointerInput(points) {
                    detectTapGestures(
                        onTap = { offset ->
                            val fraction = (offset.x / size.width.toFloat()).coerceIn(0f, 1f)
                            val targetEpoch = minEpoch + (fraction * timeSpan).toLong()
                            scrubbedIndex = points.indices.minByOrNull { abs(points[it].epochMs - targetEpoch) }
                        },
                    )
                }
                .pointerInput(points) {
                    detectHorizontalDragGestures(
                        onHorizontalDrag = { change, _ ->
                            change.consume()
                            val fraction = (change.position.x / size.width.toFloat()).coerceIn(0f, 1f)
                            val targetEpoch = minEpoch + (fraction * timeSpan).toLong()
                            scrubbedIndex = points.indices.minByOrNull { abs(points[it].epochMs - targetEpoch) }
                        },
                        onDragEnd = { scrubbedIndex = null },
                        onDragCancel = { scrubbedIndex = null },
                    )
                },
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val w = size.width
                val h = size.height
                val topPad = 14.dp.toPx()
                val bottomPad = 10.dp.toPx()
                val chartH = max(1f, h - topPad - bottomPad)

                fun xFor(epoch: Long): Float =
                    (((epoch - minEpoch) / timeSpan).toFloat() * w).coerceIn(0f, w)

                fun yFor(uv: Double): Float {
                    val norm = (uv / maxChartUv).toFloat().coerceIn(0f, 1f)
                    return topPad + chartH * (1f - norm)
                }

                // Grid lines
                val dashGrid = PathEffect.dashPathEffect(floatArrayOf(6f, 8f), 0f)
                for (step in 0..3) {
                    val y = topPad + chartH * (step / 3f)
                    drawLine(
                        color = gridColor,
                        start = Offset(0f, y),
                        end = Offset(w, y),
                        strokeWidth = 1.dp.toPx(),
                        pathEffect = dashGrid,
                    )
                }

                // Clear-sky reference dashed curve
                val clearPath = Path()
                points.forEachIndexed { idx, p ->
                    val px = xFor(p.epochMs)
                    val py = yFor(p.clearSkyUvIndex)
                    if (idx == 0) {
                        clearPath.moveTo(px, py)
                    } else {
                        val prev = points[idx - 1]
                        val midX = (xFor(prev.epochMs) + px) * 0.5f
                        clearPath.cubicTo(midX, yFor(prev.clearSkyUvIndex), midX, py, px, py)
                    }
                }
                drawPath(
                    path = clearPath,
                    color = tokens.chartSecondary.copy(alpha = 0.45f),
                    style = Stroke(
                        width = 1.6.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f),
                    ),
                )

                // Actual UV bell curve + gradient area fill
                val uvPath = Path()
                val fillPath = Path()
                points.forEachIndexed { idx, p ->
                    val px = xFor(p.epochMs)
                    val py = yFor(p.uvIndex)
                    if (idx == 0) {
                        uvPath.moveTo(px, py)
                        fillPath.moveTo(px, h - bottomPad)
                        fillPath.lineTo(px, py)
                    } else {
                        val prev = points[idx - 1]
                        val prevX = xFor(prev.epochMs)
                        val prevY = yFor(prev.uvIndex)
                        val midX = (prevX + px) * 0.5f
                        uvPath.cubicTo(midX, prevY, midX, py, px, py)
                        fillPath.cubicTo(midX, prevY, midX, py, px, py)
                    }
                }
                fillPath.lineTo(xFor(points.last().epochMs), h - bottomPad)
                fillPath.close()

                drawPath(
                    path = fillPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            peakColor.copy(alpha = 0.40f),
                            tokens.uvLow.copy(alpha = 0.14f),
                            Color.Transparent,
                        ),
                        startY = topPad,
                        endY = h - bottomPad,
                    ),
                )

                drawPath(
                    path = uvPath,
                    brush = Brush.verticalGradient(
                        colors = listOf(peakColor, tokens.uvLow),
                        startY = topPad,
                        endY = h - bottomPad,
                    ),
                    style = Stroke(
                        width = 3.dp.toPx(),
                        cap = StrokeCap.Round,
                        join = StrokeJoin.Round,
                    ),
                )

                // Now indicator
                if (nowEpochMs in minEpoch..maxEpoch) {
                    val nx = xFor(nowEpochMs)
                    val nearest = points.minByOrNull { abs(it.epochMs - nowEpochMs) }
                    val ny = nearest?.let { yFor(it.uvIndex) } ?: (h - bottomPad)
                    val nowColor = uvColorFor(UnitFormatters.classifyUv(nearest?.uvIndex ?: 0.0), tokens)
                    drawLine(
                        color = nowColor.copy(alpha = 0.55f),
                        start = Offset(nx, topPad),
                        end = Offset(nx, h - bottomPad),
                        strokeWidth = 1.4.dp.toPx(),
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f),
                    )
                    drawCircle(color = nowColor.copy(alpha = 0.25f), radius = 9.dp.toPx(), center = Offset(nx, ny))
                    drawCircle(color = Color.White, radius = 4.5.dp.toPx(), center = Offset(nx, ny))
                    drawCircle(color = nowColor, radius = 2.8.dp.toPx(), center = Offset(nx, ny))
                }

                // Scrub crosshair
                if (scrubbed != null) {
                    val sx = xFor(scrubbed.epochMs)
                    val sy = yFor(scrubbed.uvIndex)
                    val sc = uvColorFor(UnitFormatters.classifyUv(scrubbed.uvIndex), tokens)
                    drawLine(
                        color = Color.White.copy(alpha = 0.7f),
                        start = Offset(sx, 0f),
                        end = Offset(sx, h - bottomPad),
                        strokeWidth = 1.5.dp.toPx(),
                    )
                    drawCircle(color = sc.copy(alpha = 0.3f), radius = 10.dp.toPx(), center = Offset(sx, sy))
                    drawCircle(color = Color.White, radius = 5.dp.toPx(), center = Offset(sx, sy))
                    drawCircle(color = sc, radius = 3.dp.toPx(), center = Offset(sx, sy))
                }
            }
        }

        // X-axis labels
        val tickIndices = listOf(0, points.size / 3, (points.size * 2) / 3, points.lastIndex)
            .distinct()
            .filter { it in points.indices }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            tickIndices.forEach { idx ->
                Text(
                    text = VancouverTime.formatCompactHour(points[idx].epochMs, targetZone),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}

fun uvColorFor(
    category: UvCategory,
    tokens: com.example.ui.theme.TidewayExtendedColors,
): Color {
    return when (category) {
        UvCategory.LOW -> tokens.uvLow
        UvCategory.MODERATE -> tokens.uvModerate
        UvCategory.HIGH -> tokens.uvHigh
        UvCategory.VERY_HIGH -> tokens.uvVeryHigh
        UvCategory.EXTREME -> tokens.uvExtreme
    }
}
