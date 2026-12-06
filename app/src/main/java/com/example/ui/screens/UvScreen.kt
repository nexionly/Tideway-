package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.WbTwilight
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.components.BentoMetricTile
import com.example.ui.components.HeroCoastalCard
import com.example.ui.components.InteractiveUvChart
import com.example.ui.components.StatusPill
import com.example.ui.components.VancouverFooter
import com.example.ui.components.uvColorFor
import com.example.ui.theme.TidewayThemeTokens
import com.example.ui.viewmodel.TidewayUiState
import com.example.util.FitzpatrickSkinType
import com.example.util.UnitFormatters
import com.example.util.VancouverTime
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun UvScreen(
    uiState: TidewayUiState,
    onSelectSkinType: (FitzpatrickSkinType) -> Unit,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val snapshot = uiState.uvSnapshot
    val tokens = TidewayThemeTokens.colors
    val selectedSkin = uiState.preferences.skinType
    val unitSystem = uiState.preferences.unitSystem
    val location = uiState.activeLocation
    val targetZone = location.timeZone

    PullToRefreshBox(
        isRefreshing = uiState.isRefreshingUv,
        onRefresh = onRefresh,
        modifier = modifier
            .fillMaxSize()
            .testTag("uv_screen"),
    ) {
        if (snapshot == null) {
            UvEmptyState(
                locationName = location.name,
                isLoading = uiState.isRefreshingUv,
                error = uiState.uvError,
                onRetry = onRefresh,
            )
        } else {
            val uvColor = uvColorFor(snapshot.category, tokens)
            val safeMinutesSelected = UnitFormatters.safeSunMinutes(snapshot.currentUv, selectedSkin)

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // 1. Primary UV Hero Tile
                item(key = "uv_hero") {
                    HeroCoastalCard(
                        backgroundImageRes = R.drawable.img_hero_sky_1796170214631,
                        imageContentDescription = stringResource(R.string.cd_uv_hero_bg),
                        accentTint = uvColor,
                        modifier = Modifier.testTag("uv_hero_card"),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = location.shortLabel,
                                style = MaterialTheme.typography.labelMedium,
                                color = tokens.heroTextSecondary,
                            )
                            StatusPill(
                                text = snapshot.category.label,
                                accentColor = uvColor,
                                icon = Icons.Rounded.WbSunny,
                                onHeroDark = true,
                            )
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        Row(
                            verticalAlignment = Alignment.Bottom,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(
                                text = String.format(Locale.US, "%.1f", snapshot.currentUv),
                                style = MaterialTheme.typography.displayLarge,
                                color = tokens.heroTextPrimary,
                                modifier = Modifier.testTag("current_uv_value"),
                            )
                            Text(
                                text = "UV INDEX",
                                style = MaterialTheme.typography.labelLarge,
                                color = uvColor,
                                modifier = Modifier.padding(bottom = 10.dp),
                            )
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        val peakTimeText = snapshot.peakTimeEpochMs?.let {
                            VancouverTime.formatTime12h(it, targetZone)
                        } ?: "Midday"
                        Text(
                            text = "${stringResource(R.string.uv_peak_label)} ${String.format(Locale.US, "%.1f", snapshot.peakUvToday)} · $peakTimeText",
                            style = MaterialTheme.typography.titleMedium,
                            color = tokens.heroTextPrimary.copy(alpha = 0.92f),
                            modifier = Modifier.testTag("uv_peak_text"),
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = snapshot.category.advice,
                            style = MaterialTheme.typography.bodySmall,
                            color = tokens.heroTextSecondary,
                        )
                    }
                }

                // 2. Cloud Factor & Solar Window Bento Row
                item(key = "uv_cloud_solar_row") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        // Cloud Factor & Clear-Sky Comparison
                        BentoMetricTile(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Cloud,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = stringResource(R.string.uv_cloud_attenuation),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                )
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "${snapshot.cloudCoverPct}%",
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "${stringResource(R.string.uv_clear_sky_compare)} ${String.format(Locale.US, "%.1f", snapshot.currentClearSkyUv)} (−${snapshot.attenuationPct}%)",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary,
                                maxLines = 1,
                            )
                        }

                        // Solar Daylight & Coastal Air Context
                        BentoMetricTile(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.WbTwilight,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.tertiary,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = stringResource(R.string.tide_daylight_label),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            val rise = snapshot.sunriseEpochMs?.let { VancouverTime.formatTime12h(it, targetZone) } ?: "—"
                            val set = snapshot.sunsetEpochMs?.let { VancouverTime.formatTime12h(it, targetZone) } ?: "—"
                            Text(
                                text = rise,
                                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            val airSuffix = uiState.marineContext?.let {
                                " · ${UnitFormatters.formatTemperature(it.airTempC, unitSystem)}"
                            }.orEmpty()
                            Text(
                                text = "Sunset $set$airSuffix",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                            )
                        }
                    }
                }

                // 3. Safe Sun Exposure + Interactive Fitzpatrick Skin Type Selector
                item(key = "uv_skin_exposure") {
                    BentoMetricTile(modifier = Modifier.testTag("skin_exposure_card")) {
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
                                    imageVector = Icons.Rounded.Shield,
                                    contentDescription = null,
                                    tint = uvColor,
                                    modifier = Modifier.size(18.dp),
                                )
                                Text(
                                    text = stringResource(R.string.uv_safe_exposure_title),
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                            }
                            Text(
                                text = UnitFormatters.formatDurationMinutes(safeMinutesSelected),
                                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                                color = uvColor,
                                modifier = Modifier.testTag("selected_skin_burn_time"),
                            )
                        }

                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = if (safeMinutesSelected == null) {
                                stringResource(R.string.uv_low_night_safe)
                            } else {
                                "${selectedSkin.label} (${selectedSkin.toneDescription})"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )

                        Spacer(modifier = Modifier.height(12.dp))

                        // Interactive Fitzpatrick I–VI Selector Chips
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            FitzpatrickSkinType.entries.forEach { skin ->
                                val isSelected = skin == selectedSkin
                                val mins = UnitFormatters.safeSunMinutes(snapshot.currentUv, skin)
                                val chipShape = RoundedCornerShape(14.dp)
                                Surface(
                                    modifier = Modifier
                                        .clip(chipShape)
                                        .testTag("skin_type_${skin.code}")
                                        .clickable(role = Role.RadioButton) { onSelectSkinType(skin) },
                                    shape = chipShape,
                                    color = if (isSelected) {
                                        MaterialTheme.colorScheme.primaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainerHigh
                                    },
                                    border = BorderStroke(
                                        width = if (isSelected) 1.5.dp else 1.dp,
                                        color = if (isSelected) MaterialTheme.colorScheme.primary else tokens.cardBorder,
                                    ),
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                    ) {
                                        Text(
                                            text = "Type ${skin.code}",
                                            style = MaterialTheme.typography.labelLarge,
                                            color = if (isSelected) {
                                                MaterialTheme.colorScheme.onPrimaryContainer
                                            } else {
                                                MaterialTheme.colorScheme.onSurface
                                            },
                                        )
                                        Text(
                                            text = if (mins != null) "${mins}m" else "Safe",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (isSelected) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            },
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // 4. Interactive Hourly UV Bell-Curve Chart
                item(key = "uv_chart") {
                    BentoMetricTile {
                        InteractiveUvChart(
                            points = snapshot.daylightCurve,
                            nowEpochMs = uiState.nowEpochMs,
                            targetZone = targetZone,
                        )
                    }
                }

                // 5. Minimal Footer
                item(key = "uv_footer") {
                    VancouverFooter(
                        nowEpochMs = uiState.nowEpochMs,
                        lastSyncedMs = uiState.uvLastSyncedMs,
                        errorMessage = uiState.uvError,
                        onRetry = onRefresh,
                        locationName = location.name,
                        targetZone = targetZone,
                    )
                }
            }
        }
    }
}

@Composable
private fun UvEmptyState(
    locationName: String,
    isLoading: Boolean,
    error: String?,
    onRetry: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (isLoading) {
                CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                Text(
                    text = "Loading $locationName UV index…",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                Icon(
                    imageVector = Icons.Rounded.WbSunny,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(44.dp),
                )
                Text(
                    text = error ?: stringResource(R.string.uv_empty_message),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                Button(
                    onClick = onRetry,
                    modifier = Modifier.testTag("uv_empty_retry"),
                ) {
                    Text(text = stringResource(R.string.error_retry))
                }
            }
        }
    }
}
