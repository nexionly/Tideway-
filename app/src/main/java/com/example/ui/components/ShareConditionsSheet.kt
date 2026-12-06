package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.Notes
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.TidewayThemeTokens
import com.example.ui.viewmodel.TidewayUiState
import com.example.util.ConditionsShareHelper
import com.example.util.LunarAstronomy
import com.example.util.UnitFormatters
import com.example.util.VancouverTime
import com.example.util.WeatherCodeMapper
import com.example.util.WeatherScene
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShareConditionsBottomSheet(
    uiState: TidewayUiState,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val context = LocalContext.current
    val tokens = TidewayThemeTokens.colors
    val loc = uiState.activeLocation
    val zone = loc.timeZone
    val units = uiState.preferences.unitSystem
    val weather = uiState.weatherSnapshot
    val tide = uiState.tideSnapshot
    val marine = uiState.marineContext

    val lunar = remember(uiState.nowEpochMs, loc.latitude, loc.longitude, loc.timezoneId) {
        LunarAstronomy.compute(uiState.nowEpochMs, loc.latitude, loc.longitude, zone)
    }

    val scene = remember(weather) {
        if (weather != null) {
            WeatherCodeMapper.resolveScene(
                weatherCode = weather.current.weatherCode,
                isDay = weather.current.isDay,
                tempC = weather.current.tempC,
                cloudCoverPct = weather.current.cloudCoverPct,
            )
        } else {
            WeatherScene.SUNNY_MILD
        }
    }
    val thermalTone = remember(weather) {
        WeatherCodeMapper.resolveThermalTone(weather?.current?.tempC ?: 15.0)
    }
    val accent = weatherSceneAccentColor(scene, thermalTone)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = stringResource(R.string.share_sheet_title),
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = stringResource(R.string.share_sheet_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            // Live Coastal Snapshot Preview Card
            WeatherHeroCard(
                scene = scene,
                thermalTone = thermalTone,
                accentColor = accent,
                modifier = Modifier.testTag("share_preview_card"),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = "TIDEWAY",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = tokens.chartAccent,
                    )
                    Text(
                        text = VancouverTime.formatFooterClock(uiState.nowEpochMs, zone),
                        style = MaterialTheme.typography.labelSmall,
                        color = tokens.heroTextSecondary,
                    )
                }

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = loc.shortLabel,
                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                    color = tokens.heroTextPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )

                Spacer(modifier = Modifier.height(10.dp))

                if (weather != null) {
                    val cond = WeatherCodeMapper.describe(weather.current.weatherCode, weather.current.isDay)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = UnitFormatters.formatTemperatureRounded(weather.current.tempC, units),
                            style = MaterialTheme.typography.displayMedium.copy(fontWeight = FontWeight.Bold),
                            color = tokens.heroTextPrimary,
                        )
                        Column {
                            Text(
                                text = cond.label,
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = tokens.heroTextPrimary,
                            )
                            if (weather.todayHighC != null && weather.todayLowC != null) {
                                Text(
                                    text = "H ${UnitFormatters.formatTemperatureRounded(weather.todayHighC, units)} · L ${UnitFormatters.formatTemperatureRounded(weather.todayLowC, units)}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = accent,
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                }

                // 2x2 Frosted Mini Telemetry Preview
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    val tideVal = if (tide != null && !uiState.isInlandNoTides) {
                        "${UnitFormatters.formatHeight(tide.currentHeightMeters, units)} ${if (tide.isRising) "↑" else "↓"}"
                    } else {
                        "Inland"
                    }
                    val tideSub = if (tide != null && !uiState.isInlandNoTides) {
                        tide.nextExtreme?.let { ext ->
                            "${if (ext.isHigh) "High" else "Low"} ${VancouverTime.formatTime12h(ext.epochMs, zone)}"
                        } ?: "Coastal"
                    } else {
                        "No tides"
                    }
                    ShareMiniMetric(
                        label = "Tides",
                        value = tideVal,
                        detail = tideSub,
                        modifier = Modifier.weight(1f),
                    )

                    val sunsetStr = weather?.sunsetEpochMs?.let { VancouverTime.formatTime12h(it, zone) } ?: "—"
                    val sunriseStr = weather?.sunriseEpochMs?.let { "Rise ${VancouverTime.formatTime12h(it, zone)}" } ?: "Solar"
                    ShareMiniMetric(
                        label = "Sunset",
                        value = sunsetStr,
                        detail = sunriseStr,
                        modifier = Modifier.weight(1f),
                    )
                }

                Spacer(modifier = Modifier.height(8.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    ShareMiniMetric(
                        label = "Moon",
                        value = lunar.phaseName,
                        detail = "${lunar.illuminationPct}% · ${lunar.tidalRegime.label}",
                        modifier = Modifier.weight(1f),
                    )

                    val waveM = marine?.swellHeightM ?: marine?.waveHeightM
                    val seaTemp = marine?.seaSurfaceTempC
                    val oceanVal = when {
                        waveM != null -> UnitFormatters.formatWaveHeight(waveM, units)
                        seaTemp != null -> UnitFormatters.formatTemperature(seaTemp, units)
                        else -> uiState.uvSnapshot?.let { "UV ${String.format(java.util.Locale.US, "%.1f", it.currentUv)}" } ?: "—"
                    }
                    val oceanDetail = when {
                        waveM != null -> {
                            val p = marine?.swellPeriodSec ?: marine?.wavePeriodSec
                            val s = seaTemp?.let { " · ${UnitFormatters.formatTemperature(it, units)}" }.orEmpty()
                            "${p?.let { "${it.roundToInt()}s" } ?: "Swell"}$s"
                        }
                        else -> uiState.uvSnapshot?.category?.label ?: "Conditions"
                    }
                    ShareMiniMetric(
                        label = if (waveM != null || seaTemp != null) "Swell & Sea" else "UV Index",
                        value = oceanVal,
                        detail = oceanDetail,
                        modifier = Modifier.weight(1f),
                    )
                }
            }

            // Action Buttons
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Button(
                    onClick = {
                        ConditionsShareHelper.shareCardImage(context, uiState)
                        onDismiss()
                    },
                    modifier = Modifier
                        .weight(1.3f)
                        .height(50.dp)
                        .testTag("share_image_btn"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Image,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(text = stringResource(R.string.share_as_image_button))
                }
                OutlinedButton(
                    onClick = {
                        ConditionsShareHelper.shareSummaryText(context, uiState)
                        onDismiss()
                    },
                    modifier = Modifier
                        .weight(0.9f)
                        .height(50.dp)
                        .testTag("share_text_btn"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Notes,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(text = stringResource(R.string.share_as_text_button))
                }
            }
        }
    }
}

@Composable
private fun ShareMiniMetric(
    label: String,
    value: String,
    detail: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = Color(0xFF071624).copy(alpha = 0.65f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 11.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.68f),
                maxLines = 1,
            )
            Text(
                text = value,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = detail,
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFFCBD5E1),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
