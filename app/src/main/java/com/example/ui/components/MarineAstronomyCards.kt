package com.example.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Navigation
import androidx.compose.material.icons.rounded.NorthEast
import androidx.compose.material.icons.rounded.SouthEast
import androidx.compose.material.icons.rounded.Thermostat
import androidx.compose.material.icons.rounded.Waves
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.MarineContextEntity
import com.example.ui.theme.TidewayThemeTokens
import com.example.util.LunarSnapshot
import com.example.util.TidalRegime
import com.example.util.UnitFormatters
import com.example.util.UnitSystem
import com.example.util.VancouverTime
import java.util.Locale
import java.util.TimeZone
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun MoonPhaseCard(
    lunar: LunarSnapshot,
    targetZone: TimeZone,
    modifier: Modifier = Modifier,
) {
    val tokens = TidewayThemeTokens.colors
    val regimeColor = when (lunar.tidalRegime) {
        TidalRegime.SPRING -> tokens.uvModerate
        TidalRegime.NEAP -> tokens.chartSecondary
        TidalRegime.MODERATE -> MaterialTheme.colorScheme.primary
    }

    BentoMetricTile(modifier = modifier.testTag("moon_phase_card")) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.DarkMode,
                    contentDescription = null,
                    tint = tokens.uvModerate,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = stringResource(R.string.lunar_card_title),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            StatusPill(
                text = lunar.tidalRegime.label,
                accentColor = regimeColor,
            )
        }

        Spacer(modifier = Modifier.height(14.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            MoonPhaseDisc(
                phaseFraction = lunar.phaseFraction,
                litColor = Color(0xFFFDE68A),
                darkColor = MaterialTheme.colorScheme.surfaceContainerHighest,
                rimColor = tokens.cardBorder,
                modifier = Modifier.size(62.dp),
            )

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp),
            ) {
                Text(
                    text = lunar.phaseName,
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = "${lunar.illuminationPct}% illuminated · ${lunar.nextMajorEventLabel}",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = lunar.tidalRegime.summary,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))
        HorizontalDivider(color = tokens.cardBorder.copy(alpha = 0.6f))
        Spacer(modifier = Modifier.height(10.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.NorthEast,
                    contentDescription = null,
                    tint = tokens.uvModerate,
                    modifier = Modifier.size(16.dp),
                )
                Column {
                    Text(
                        text = stringResource(R.string.lunar_moonrise_label),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = lunar.moonriseEpochMs?.let { VancouverTime.formatTime12h(it, targetZone) } ?: "—",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = stringResource(R.string.lunar_age_label),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = String.format(Locale.US, "Day %.1f", lunar.ageDays),
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = stringResource(R.string.lunar_moonset_label),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = lunar.moonsetEpochMs?.let { VancouverTime.formatTime12h(it, targetZone) } ?: "—",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
                Icon(
                    imageVector = Icons.Rounded.SouthEast,
                    contentDescription = null,
                    tint = tokens.chartSecondary,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

/**
 * Renders an astronomically accurate illuminated Moon disc for [phaseFraction] in [0.0, 1.0).
 */
@Composable
fun MoonPhaseDisc(
    phaseFraction: Double,
    litColor: Color,
    darkColor: Color,
    rimColor: Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val cx = size.width / 2f
        val cy = size.height / 2f
        val r = (minOf(size.width, size.height) / 2f) * 0.86f

        // Subtle outer moonlight glow proportional to illumination
        val illum = ((1.0 - cos(2.0 * PI * phaseFraction)) * 0.5).toFloat().coerceIn(0f, 1f)
        if (illum > 0.08f) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(
                        litColor.copy(alpha = 0.24f * illum),
                        Color.Transparent,
                    ),
                    center = Offset(cx, cy),
                    radius = r * 1.38f,
                ),
                radius = r * 1.38f,
                center = Offset(cx, cy),
            )
        }

        // Base unlit lunar sphere
        drawCircle(
            color = darkColor,
            radius = r,
            center = Offset(cx, cy),
        )

        // Illuminated lunar polygon bounded by the outer limb and elliptical terminator
        val isWaxing = phaseFraction < 0.5
        val k = cos(2.0 * PI * phaseFraction).toFloat() // +1 at New, 0 at Quarter, -1 at Full
        val steps = 48
        val litPath = Path()

        // Outer illuminated limb from North pole (-PI/2) to South pole (+PI/2)
        // Waxing illuminates the right limb (+x); waning illuminates the left limb (-x)
        val limbSign = if (isWaxing) 1f else -1f
        for (i in 0..steps) {
            val theta = -PI / 2.0 + PI * (i.toDouble() / steps)
            val px = cx + limbSign * r * cos(theta).toFloat()
            val py = cy + r * sin(theta).toFloat()
            if (i == 0) litPath.moveTo(px, py) else litPath.lineTo(px, py)
        }

        // Elliptical terminator back from South pole (+PI/2) to North pole (-PI/2)
        // When waxing: terminator x = cx + (r * k) * cos(theta); at New k=+1 (cancels right limb), at Full k=-1 (reaches left limb)
        // When waning: terminator x = cx - (r * k) * cos(theta)
        val termSign = if (isWaxing) k else -k
        for (i in steps downTo 0) {
            val theta = -PI / 2.0 + PI * (i.toDouble() / steps)
            val px = cx + termSign * r * cos(theta).toFloat()
            val py = cy + r * sin(theta).toFloat()
            litPath.lineTo(px, py)
        }
        litPath.close()

        drawPath(
            path = litPath,
            brush = Brush.radialGradient(
                colors = listOf(
                    Color(0xFFFFFBEB),
                    litColor,
                    Color(0xFFF59E0B).copy(alpha = 0.85f),
                ),
                center = Offset(cx + limbSign * r * 0.25f, cy - r * 0.2f),
                radius = r * 1.5f,
            ),
        )

        // Crisp subtle orbital rim
        drawCircle(
            color = rimColor.copy(alpha = 0.7f),
            radius = r,
            center = Offset(cx, cy),
            style = Stroke(width = 1.2.dp.toPx()),
        )
    }
}

@Composable
fun MarineSwellCard(
    marineContext: MarineContextEntity,
    unitSystem: UnitSystem,
    modifier: Modifier = Modifier,
) {
    val primaryWaveM = marineContext.swellHeightM ?: marineContext.waveHeightM
    val primaryPeriod = marineContext.swellPeriodSec ?: marineContext.wavePeriodSec
    val primaryDir = marineContext.swellDirectionDeg ?: marineContext.waveDirectionDeg
    val seaTempC = marineContext.seaSurfaceTempC
    val waterTempSource = marineContext.waterTempSource

    if (primaryWaveM == null && seaTempC == null) return

    val tokens = TidewayThemeTokens.colors
    val periodQuality = when {
        primaryPeriod == null -> null
        primaryPeriod >= 11.0 -> stringResource(R.string.swell_quality_ground)
        primaryPeriod >= 7.0 -> stringResource(R.string.swell_quality_mid)
        else -> stringResource(R.string.swell_quality_wind)
    }
    val tempBand = seaTempC?.let {
        when {
            it < 10.0 -> stringResource(R.string.sea_temp_cold)
            it < 16.0 -> stringResource(R.string.sea_temp_brisk)
            it < 22.0 -> stringResource(R.string.sea_temp_mild)
            else -> stringResource(R.string.sea_temp_warm)
        }
    }

    BentoMetricTile(modifier = modifier.testTag("marine_swell_card")) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = if (primaryWaveM == null) Icons.Rounded.Thermostat else Icons.Rounded.Waves,
                    contentDescription = null,
                    tint = if (primaryWaveM == null) tokens.waterSafe else MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = stringResource(R.string.swell_card_title),
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            val headerBadge = periodQuality ?: waterTempSource
            if (headerBadge != null) {
                StatusPill(
                    text = headerBadge,
                    accentColor = if (periodQuality != null) tokens.chartAccent else tokens.waterSafe,
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))

        if (primaryWaveM == null && seaTempC != null) {
            // Sheltered bay / coastal inlet with live water temp but no open-ocean swell
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom,
            ) {
                Column {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Thermostat,
                            contentDescription = null,
                            tint = tokens.waterSafe,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = stringResource(R.string.swell_sea_temp_label),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = UnitFormatters.formatTemperature(seaTempC, unitSystem),
                        style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.testTag("marine_card_water_temp"),
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    if (tempBand != null) {
                        Text(
                            text = tempBand,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Medium),
                            color = tokens.waterSafe,
                        )
                    }
                    if (waterTempSource != null) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = waterTempSource,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.Top,
            ) {
                // Leading metric: Water Temperature + source
                Column(modifier = Modifier.weight(1.15f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Thermostat,
                            contentDescription = null,
                            tint = tokens.waterSafe,
                            modifier = Modifier.size(14.dp),
                        )
                        Text(
                            text = stringResource(R.string.swell_sea_temp_label),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = seaTempC?.let { UnitFormatters.formatTemperature(it, unitSystem) } ?: "—",
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.testTag("marine_card_water_temp"),
                    )
                    if (tempBand != null) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = tempBand,
                            style = MaterialTheme.typography.labelMedium,
                            color = tokens.waterSafe,
                        )
                    }
                    if (waterTempSource != null) {
                        Spacer(modifier = Modifier.height(1.dp))
                        Text(
                            text = waterTempSource,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                // Swell height & wave period
                Column(
                    modifier = Modifier.weight(1.0f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    Text(
                        text = stringResource(R.string.swell_height_label),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = primaryWaveM?.let { UnitFormatters.formatWaveHeight(it, unitSystem) } ?: "—",
                        style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    val periodText = primaryPeriod?.let { "${it.roundToInt()}s period" }
                    if (periodText != null) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = periodText,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }

                // Swell direction
                Column(
                    modifier = Modifier.weight(0.95f),
                    horizontalAlignment = Alignment.End,
                ) {
                    Text(
                        text = stringResource(R.string.swell_direction_label),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    if (primaryDir != null) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Navigation,
                                contentDescription = null,
                                tint = tokens.chartSecondary,
                                modifier = Modifier
                                    .size(18.dp)
                                    .rotate(((primaryDir + 180) % 360).toFloat()),
                            )
                            Text(
                                text = UnitFormatters.formatCompassDirection(primaryDir),
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                        }
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = "${((primaryDir % 360) + 360) % 360}°",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        Text(
                            text = "—",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}
