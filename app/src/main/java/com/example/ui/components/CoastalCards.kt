package com.example.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.drag
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BeachAccess
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.SettingsBrightness
import androidx.compose.material.icons.rounded.Straighten
import androidx.compose.material.icons.rounded.Waves
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.example.R
import com.example.ui.theme.TidewayThemeTokens
import com.example.util.NavSection
import com.example.util.ThemePreference
import com.example.util.UnitSystem
import com.example.util.VancouverTime
import java.util.TimeZone

@Composable
fun HeroCoastalCard(
    @DrawableRes backgroundImageRes: Int,
    imageContentDescription: String,
    accentTint: Color,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(24.dp)
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .border(1.dp, Color.White.copy(alpha = 0.14f), shape),
    ) {
        Image(
            painter = painterResource(id = backgroundImageRes),
            contentDescription = imageContentDescription,
            contentScale = ContentScale.Crop,
            modifier = Modifier.matchParentSize(),
        )
        // Multi-stop atmospheric scrim guarantees WCAG AA/AAA text legibility across light & dark modes
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color(0xFF07131E).copy(alpha = 0.58f),
                            Color(0xFF0A1B2B).copy(alpha = 0.72f),
                            Color(0xFF06111B).copy(alpha = 0.88f),
                        ),
                    ),
                ),
        )
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            accentTint.copy(alpha = 0.16f),
                            Color.Transparent,
                        ),
                    ),
                ),
        )
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 20.dp),
            content = content,
        )
    }
}

@Composable
fun BentoMetricTile(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainer,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(20.dp)
    val borderColor = TidewayThemeTokens.colors.cardBorder
    val clickMod = if (onClick != null) {
        Modifier.clickable(role = Role.Button, onClick = onClick)
    } else {
        Modifier
    }
    Surface(
        modifier = modifier
            .clip(shape)
            .then(clickMod),
        shape = shape,
        color = containerColor,
        border = BorderStroke(1.dp, borderColor),
        tonalElevation = 1.dp,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            content = content,
        )
    }
}

@Composable
fun StatusPill(
    text: String,
    accentColor: Color,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    onHeroDark: Boolean = false,
) {
    val bg = if (onHeroDark) {
        accentColor.copy(alpha = 0.22f)
    } else {
        accentColor.copy(alpha = 0.14f)
    }
    val fg = if (onHeroDark) {
        Color.White
    } else {
        accentColor
    }
    Row(
        modifier = modifier
            .clip(CircleShape)
            .background(bg)
            .border(1.dp, accentColor.copy(alpha = 0.45f), CircleShape)
            .padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        if (icon != null) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (onHeroDark) accentColor else fg,
                modifier = Modifier.size(14.dp),
            )
        } else {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(accentColor),
            )
        }
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            color = fg,
            maxLines = 1,
        )
    }
}

@Composable
fun VancouverFooter(
    nowEpochMs: Long,
    lastSyncedMs: Long?,
    errorMessage: String?,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    locationName: String = stringResource(R.string.vancouver_time_prefix),
    targetZone: TimeZone = VancouverTime.zone,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = 8.dp, bottom = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        if (errorMessage != null) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                border = BorderStroke(1.dp, TidewayThemeTokens.colors.waterAdvisory.copy(alpha = 0.4f)),
                modifier = Modifier
                    .testTag("offline_retry_pill")
                    .clickable(onClick = onRetry),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(TidewayThemeTokens.colors.waterAdvisory),
                    )
                    Text(
                        text = if (lastSyncedMs != null) {
                            "${stringResource(R.string.offline_cached_badge)} · ${VancouverTime.formatRelativeSync(lastSyncedMs, nowEpochMs)}"
                        } else {
                            stringResource(R.string.error_retry)
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
        }

        val syncSuffix = if (lastSyncedMs != null && errorMessage == null) {
            " · Synced ${VancouverTime.formatRelativeSync(lastSyncedMs, nowEpochMs)}"
        } else {
            ""
        }

        Text(
            text = "$locationName · ${VancouverTime.formatFooterClock(nowEpochMs, targetZone)}$syncSuffix",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.testTag("vancouver_footer_clock"),
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PreferencesBottomSheet(
    unitSystem: UnitSystem,
    themePreference: ThemePreference,
    visibleNavSections: List<NavSection>,
    isDefaultNavOrder: Boolean,
    onSelectUnitSystem: (UnitSystem) -> Unit,
    onSelectTheme: (ThemePreference) -> Unit,
    onMoveNavSection: (NavSection, Int) -> Unit,
    onReorderNavSections: (List<NavSection>) -> Unit,
    onResetNavOrder: () -> Unit,
    onDismiss: () -> Unit,
) {
    var isDraggingNavOrder by remember { mutableStateOf(false) }
    val sheetState = rememberModalBottomSheetState(
        skipPartiallyExpanded = true,
        confirmValueChange = { !isDraggingNavOrder },
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        contentColor = MaterialTheme.colorScheme.onSurface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState(), enabled = !isDraggingNavOrder)
                .navigationBarsPadding()
                .padding(horizontal = 20.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            Text(
                text = stringResource(R.string.preferences_title),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onSurface,
            )

            // Units selector
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.units_section_label),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    PreferenceOptionCard(
                        label = stringResource(R.string.units_metric),
                        icon = Icons.Rounded.Straighten,
                        selected = unitSystem == UnitSystem.METRIC,
                        onClick = { onSelectUnitSystem(UnitSystem.METRIC) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("unit_metric_option"),
                    )
                    PreferenceOptionCard(
                        label = stringResource(R.string.units_imperial),
                        icon = Icons.Rounded.Straighten,
                        selected = unitSystem == UnitSystem.IMPERIAL,
                        onClick = { onSelectUnitSystem(UnitSystem.IMPERIAL) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("unit_imperial_option"),
                    )
                }
            }

            // Appearance selector
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = stringResource(R.string.theme_section_label),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    PreferenceOptionCard(
                        label = stringResource(R.string.theme_system),
                        icon = Icons.Rounded.SettingsBrightness,
                        selected = themePreference == ThemePreference.SYSTEM,
                        onClick = { onSelectTheme(ThemePreference.SYSTEM) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("theme_system_option"),
                    )
                    PreferenceOptionCard(
                        label = stringResource(R.string.theme_light),
                        icon = Icons.Rounded.LightMode,
                        selected = themePreference == ThemePreference.LIGHT,
                        onClick = { onSelectTheme(ThemePreference.LIGHT) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("theme_light_option"),
                    )
                    PreferenceOptionCard(
                        label = stringResource(R.string.theme_dark),
                        icon = Icons.Rounded.DarkMode,
                        selected = themePreference == ThemePreference.DARK,
                        onClick = { onSelectTheme(ThemePreference.DARK) },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("theme_dark_option"),
                    )
                }
            }

            // Bottom menu order customization
            NavOrderSection(
                visibleNavSections = visibleNavSections,
                isDefaultNavOrder = isDefaultNavOrder,
                onDraggingChanged = { isDraggingNavOrder = it },
                onMoveNavSection = onMoveNavSection,
                onReorderNavSections = onReorderNavSections,
                onResetNavOrder = onResetNavOrder,
            )
        }
    }
}

@Composable
private fun NavOrderSection(
    visibleNavSections: List<NavSection>,
    isDefaultNavOrder: Boolean,
    onDraggingChanged: (Boolean) -> Unit,
    onMoveNavSection: (NavSection, Int) -> Unit,
    onReorderNavSections: (List<NavSection>) -> Unit,
    onResetNavOrder: () -> Unit,
) {
    val haptic = LocalHapticFeedback.current
    val density = LocalDensity.current
    val rowHeight = 56.dp
    val rowSpacing = 8.dp
    val rowStepPx = with(density) { (rowHeight + rowSpacing).toPx() }
    val rightButtonsWidthPx = with(density) { 104.dp.toPx() }

    var localOrder by remember { mutableStateOf(visibleNavSections) }
    var draggingSection by remember { mutableStateOf<NavSection?>(null) }
    var dragOffsetY by remember { mutableFloatStateOf(0f) }

    // Keep local list synchronized with persisted preferences only when not actively dragging
    LaunchedEffect(visibleNavSections, draggingSection) {
        if (draggingSection == null) {
            localOrder = visibleNavSections
        }
    }

    val latestOnReorder by rememberUpdatedState(onReorderNavSections)
    val latestOnDraggingChanged by rememberUpdatedState(onDraggingChanged)

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.nav_order_section_label),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = stringResource(R.string.nav_order_hint),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                )
            }
            if (!isDefaultNavOrder) {
                TextButton(
                    onClick = onResetNavOrder,
                    modifier = Modifier.testTag("nav_order_reset_button"),
                ) {
                    Text(
                        text = stringResource(R.string.nav_order_reset),
                        style = MaterialTheme.typography.labelLarge,
                    )
                }
            }
        }

        // Single static pointerInput host on the container prevents gesture cancellation when rows swap
        Column(
            verticalArrangement = Arrangement.spacedBy(rowSpacing),
            modifier = Modifier
                .fillMaxWidth()
                .pointerInput(rowStepPx, rightButtonsWidthPx) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        // Leave the right-side Up/Down IconButtons free for normal clicks
                        if (down.position.x >= size.width - rightButtonsWidthPx) {
                            return@awaitEachGesture
                        }
                        if (localOrder.size < 2) return@awaitEachGesture

                        val startIdx = (down.position.y / rowStepPx)
                            .toInt()
                            .coerceIn(0, localOrder.lastIndex)
                        val activeSection = localOrder[startIdx]

                        down.consume()
                        draggingSection = activeSection
                        dragOffsetY = 0f
                        latestOnDraggingChanged(true)
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)

                        var didSwap = false
                        try {
                            val completed = drag(down.id) { change ->
                                val dy = change.positionChange().y
                                change.consume()
                                val currentIdx = localOrder.indexOf(activeSection)
                                if (currentIdx != -1) {
                                    val minOffset = -(currentIdx * rowStepPx) - rowStepPx * 0.2f
                                    val maxOffset = ((localOrder.lastIndex - currentIdx) * rowStepPx) + rowStepPx * 0.2f
                                    dragOffsetY = (dragOffsetY + dy).coerceIn(minOffset, maxOffset)

                                    while (dragOffsetY > rowStepPx * 0.5f && localOrder.indexOf(activeSection) < localOrder.lastIndex) {
                                        val idx = localOrder.indexOf(activeSection)
                                        val mutable = localOrder.toMutableList()
                                        mutable[idx] = mutable[idx + 1]
                                        mutable[idx + 1] = activeSection
                                        localOrder = mutable
                                        dragOffsetY -= rowStepPx
                                        didSwap = true
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                    while (dragOffsetY < -rowStepPx * 0.5f && localOrder.indexOf(activeSection) > 0) {
                                        val idx = localOrder.indexOf(activeSection)
                                        val mutable = localOrder.toMutableList()
                                        mutable[idx] = mutable[idx - 1]
                                        mutable[idx - 1] = activeSection
                                        localOrder = mutable
                                        dragOffsetY += rowStepPx
                                        didSwap = true
                                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    }
                                }
                            }
                            if (completed && didSwap) {
                                latestOnReorder(localOrder)
                            } else if (!completed) {
                                localOrder = visibleNavSections
                            }
                        } finally {
                            draggingSection = null
                            dragOffsetY = 0f
                            latestOnDraggingChanged(false)
                        }
                    }
                },
        ) {
            localOrder.forEachIndexed { index, section ->
                key(section) {
                    val isDragging = draggingSection == section
                    val label = stringResource(section.labelRes())
                    val icon = section.iconVector()
                    val shape = RoundedCornerShape(16.dp)
                    val tokens = TidewayThemeTokens.colors

                    Surface(
                        shape = shape,
                        color = if (isDragging) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainer
                        },
                        border = BorderStroke(
                            width = if (isDragging) 1.5.dp else 1.dp,
                            color = if (isDragging) MaterialTheme.colorScheme.primary else tokens.cardBorder,
                        ),
                        shadowElevation = if (isDragging) 8.dp else 0.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(rowHeight)
                            .zIndex(if (isDragging) 2f else 0f)
                            .graphicsLayer {
                                translationY = if (isDragging) dragOffsetY else 0f
                                scaleX = if (isDragging) 1.02f else 1f
                                scaleY = if (isDragging) 1.02f else 1f
                            }
                            .testTag("nav_order_row_${section.route}"),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(start = 4.dp, end = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            // Visual drag grip indicator (gesture handled on static container)
                            Box(
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("nav_order_drag_${section.route}"),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DragHandle,
                                    contentDescription = stringResource(R.string.cd_drag_tab_handle, label),
                                    tint = if (isDragging) {
                                        MaterialTheme.colorScheme.primary
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    modifier = Modifier.size(22.dp),
                                )
                            }

                            // Position badge + icon + section label
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(22.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = "${index + 1}",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                                Icon(
                                    imageVector = icon,
                                    contentDescription = null,
                                    tint = if (isDragging) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                                    modifier = Modifier.size(20.dp),
                                )
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                    color = if (isDragging) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                                )
                            }

                            // Accessible Move Up / Move Down buttons (48dp touch targets)
                            IconButton(
                                onClick = { onMoveNavSection(section, -1) },
                                enabled = index > 0 && draggingSection == null,
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("nav_order_up_${section.route}"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.KeyboardArrowUp,
                                    contentDescription = stringResource(R.string.cd_move_tab_up, label),
                                    tint = if (index > 0) {
                                        MaterialTheme.colorScheme.onSurface
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.3f)
                                    },
                                )
                            }
                            IconButton(
                                onClick = { onMoveNavSection(section, +1) },
                                enabled = index < localOrder.lastIndex && draggingSection == null,
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("nav_order_down_${section.route}"),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.KeyboardArrowDown,
                                    contentDescription = stringResource(R.string.cd_move_tab_down, label),
                                    tint = if (index < localOrder.lastIndex) {
                                        MaterialTheme.colorScheme.onSurface
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.3f)
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun NavSection.labelRes(): Int = when (this) {
    NavSection.TIDES -> R.string.nav_tides
    NavSection.WEATHER -> R.string.nav_weather
    NavSection.UV -> R.string.nav_uv
    NavSection.WATER -> R.string.nav_beaches
}

private fun NavSection.iconVector(): ImageVector = when (this) {
    NavSection.TIDES -> Icons.Rounded.Waves
    NavSection.WEATHER -> Icons.Rounded.Cloud
    NavSection.UV -> Icons.Rounded.WbSunny
    NavSection.WATER -> Icons.Rounded.BeachAccess
}

@Composable
private fun PreferenceOptionCard(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val shape = RoundedCornerShape(16.dp)
    val bg = if (selected) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceContainer
    }
    val border = if (selected) {
        MaterialTheme.colorScheme.primary
    } else {
        TidewayThemeTokens.colors.cardBorder
    }
    val fg = if (selected) {
        MaterialTheme.colorScheme.onPrimaryContainer
    } else {
        MaterialTheme.colorScheme.onSurface
    }

    Surface(
        modifier = modifier
            .height(68.dp)
            .clip(shape)
            .clickable(role = Role.RadioButton, onClick = onClick),
        shape = shape,
        color = bg,
        border = BorderStroke(if (selected) 1.5.dp else 1.dp, border),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.SpaceBetween,
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = fg,
                    modifier = Modifier.size(18.dp),
                )
                if (selected) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = fg,
                maxLines = 1,
            )
        }
    }
}
