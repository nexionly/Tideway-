package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Air
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Compress
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.WbTwilight
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.WeatherDailyEntity
import com.example.data.local.WeatherHourlyEntity
import com.example.ui.components.BentoMetricTile
import com.example.ui.components.MoonPhaseCard
import com.example.ui.components.StatusPill
import com.example.ui.components.VancouverFooter
import com.example.ui.components.WeatherHeroCard
import com.example.ui.components.weatherSceneAccentColor
import com.example.ui.theme.TidewayThemeTokens
import com.example.ui.viewmodel.TidewayUiState
import com.example.util.LunarAstronomy
import com.example.util.SolarAstronomy
import com.example.util.SolarPhase
import com.example.util.TwilightBand
import com.example.util.UnitFormatters
import com.example.util.UnitSystem
import com.example.util.VancouverTime
import com.example.util.WeatherCodeMapper
import java.util.Locale
import java.util.TimeZone
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WeatherScreen(
    uiState: TidewayUiState,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val snapshot = uiState.weatherSnapshot
    val tokens = TidewayThemeTokens.colors
    val unitSystem = uiState.preferences.unitSystem
    val location = uiState.activeLocation
    val targetZone = location.timeZone

    PullToRefreshBox(
        isRefreshing = uiState.isRefreshingUv,
        onRefresh = onRefresh,
        modifier = modifier
            .fillMaxSize()
            .testTag("weather_screen"),
    ) {
        if (snapshot == null) {
            WeatherEmptyState(
                locationName = location.name,
                isLoading = uiState.isRefreshingUv,
                error = uiState.uvError,
                onRetry = onRefresh,
            )
        } else {
            val current = snapshot.current
            val condition = WeatherCodeMapper.describe(current.weatherCode, current.isDay)
            val weatherScene = WeatherCodeMapper.resolveScene(
                weatherCode = current.weatherCode,
                isDay = current.isDay,
                tempC = current.tempC,
                cloudCoverPct = current.cloudCoverPct,
            )
            val thermalTone = WeatherCodeMapper.resolveThermalTone(current.tempC)
            val accentColor = weatherSceneAccentColor(weatherScene, thermalTone)

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // 1. Primary Weather Hero Card (dynamic imagery for condition + temperature)
                item(key = "weather_hero") {
                    WeatherHeroCard(
                        scene = weatherScene,
                        thermalTone = thermalTone,
                        accentColor = accentColor,
                        modifier = Modifier.testTag("weather_hero_card"),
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
                                text = condition.label,
                                accentColor = accentColor,
                                icon = condition.icon,
                                onHeroDark = true,
                            )
                        }

                        Spacer(modifier = Modifier.height(12.dp))

                        Row(
                            verticalAlignment = Alignment.Bottom,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Text(
                                text = UnitFormatters.formatTemperatureRounded(current.tempC, unitSystem),
                                style = MaterialTheme.typography.displayLarge,
                                color = tokens.heroTextPrimary,
                                modifier = Modifier.testTag("current_weather_temp"),
                            )
                            Column(modifier = Modifier.padding(bottom = 8.dp)) {
                                Text(
                                    text = "${stringResource(R.string.weather_feels_like)} ${UnitFormatters.formatTemperatureRounded(current.feelsLikeC, unitSystem)}",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = tokens.heroTextSecondary,
                                )
                                if (snapshot.todayHighC != null && snapshot.todayLowC != null) {
                                    Text(
                                        text = "H ${UnitFormatters.formatTemperatureRounded(snapshot.todayHighC, unitSystem)} · L ${UnitFormatters.formatTemperatureRounded(snapshot.todayLowC, unitSystem)}",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = accentColor,
                                    )
                                }
                            }
                        }
                    }
                }

                // 2. Sunrise & Sunset Solar Arc + Twilight Phases Card
                item(key = "weather_sun_arc") {
                    SunriseSunsetCard(
                        sunriseMs = snapshot.sunriseEpochMs,
                        sunsetMs = snapshot.sunsetEpochMs,
                        nextSunriseMs = snapshot.nextSunriseEpochMs,
                        daylightDurationSec = snapshot.daylightDurationSec,
                        latitudeDeg = location.latitude,
                        longitudeDeg = location.longitude,
                        nowEpochMs = uiState.nowEpochMs,
                        targetZone = targetZone,
                    )
                }

                // 2b. Moon Phase, Illumination & Moonrise/Moonset Card
                item(key = "weather_lunar") {
                    val lunar = LunarAstronomy.compute(
                        epochMs = uiState.nowEpochMs,
                        latitudeDeg = location.latitude,
                        longitudeDeg = location.longitude,
                        targetZone = targetZone,
                    )
                    MoonPhaseCard(
                        lunar = lunar,
                        targetZone = targetZone,
                    )
                }

                // 3. Hourly Forecast Strip (Next 24 Hours)
                if (snapshot.next24Hours.isNotEmpty()) {
                    item(key = "weather_hourly_strip") {
                        HourlyWeatherCard(
                            hours = snapshot.next24Hours,
                            nowEpochMs = uiState.nowEpochMs,
                            unitSystem = unitSystem,
                            targetZone = targetZone,
                        )
                    }
                }

                // 4. Bento Metrics Row 1: Wind & Gusts + Rain & Clouds
                item(key = "weather_bento_row_1") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        BentoMetricTile(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Air,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = stringResource(R.string.weather_wind_title),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            val dir = UnitFormatters.formatCompassDirection(current.windDirectionDeg)
                            Text(
                                text = "$dir ${UnitFormatters.formatWindSpeed(current.windSpeedKmh, unitSystem)}",
                                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "${stringResource(R.string.weather_gusts_prefix)} ${UnitFormatters.formatWindSpeed(current.windGustsKmh, unitSystem)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                        BentoMetricTile(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.WaterDrop,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = stringResource(R.string.weather_precip_title),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            val precipProb = snapshot.todayPrecipProbPct ?: 0
                            Text(
                                text = "$precipProb%",
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "${String.format(Locale.US, "%.1f", current.precipitationMm)} mm · ${current.cloudCoverPct}% clouds",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                            )
                        }
                    }
                }

                // 5. Bento Metrics Row 2: Humidity + Barometric Pressure
                item(key = "weather_bento_row_2") {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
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
                                    text = stringResource(R.string.weather_humidity_title),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = "${current.humidityPct}%",
                                style = MaterialTheme.typography.headlineMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            val comfort = when {
                                current.humidityPct >= 80 -> "Humid marine air"
                                current.humidityPct >= 45 -> "Comfortable"
                                else -> "Dry air"
                            }
                            Text(
                                text = comfort,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }

                        BentoMetricTile(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Compress,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(16.dp),
                                )
                                Text(
                                    text = stringResource(R.string.weather_pressure_title),
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = UnitFormatters.formatPressure(current.pressureHpa, unitSystem),
                                style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            val trendLabel = when {
                                current.pressureHpa >= 1020.0 -> "High · Settled"
                                current.pressureHpa <= 1005.0 -> "Low · Unsettled"
                                else -> "Sea-level normal"
                            }
                            Text(
                                text = trendLabel,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                // 6. 7-Day Forecast Card
                if (snapshot.dailyForecast.isNotEmpty()) {
                    item(key = "weather_daily_7day") {
                        DailyForecastCard(
                            days = snapshot.dailyForecast,
                            nowEpochMs = uiState.nowEpochMs,
                            unitSystem = unitSystem,
                            targetZone = targetZone,
                        )
                    }
                }

                // 7. Local Clock Footer
                item(key = "weather_footer") {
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
private fun SunriseSunsetCard(
    sunriseMs: Long?,
    sunsetMs: Long?,
    nextSunriseMs: Long?,
    daylightDurationSec: Double?,
    latitudeDeg: Double,
    longitudeDeg: Double,
    nowEpochMs: Long,
    targetZone: TimeZone,
) {
    val tokens = TidewayThemeTokens.colors
    val amberGlow = MaterialTheme.colorScheme.tertiary
    val horizonColor = MaterialTheme.colorScheme.outlineVariant
    val nightArcColor = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)

    val solar = remember(nowEpochMs / 60_000L, latitudeDeg, longitudeDeg, targetZone.id) {
        SolarAstronomy.compute(
            epochMs = nowEpochMs,
            latitudeDeg = latitudeDeg,
            longitudeDeg = longitudeDeg,
            targetZone = targetZone,
        )
    }

    val effectiveSunriseMs = sunriseMs ?: (solar.sunriseSunset as? TwilightBand.Window)?.dawnMs
    val effectiveSunsetMs = sunsetMs ?: (solar.sunriseSunset as? TwilightBand.Window)?.duskMs

    val daylightFraction: Float? = if (effectiveSunriseMs != null && effectiveSunsetMs != null && effectiveSunsetMs > effectiveSunriseMs) {
        when {
            nowEpochMs < effectiveSunriseMs -> 0f
            nowEpochMs > effectiveSunsetMs -> 1f
            else -> ((nowEpochMs - effectiveSunriseMs).toDouble() / (effectiveSunsetMs - effectiveSunriseMs).toDouble())
                .toFloat()
                .coerceIn(0f, 1f)
        }
    } else {
        null
    }

    val isDaytime = effectiveSunriseMs != null && effectiveSunsetMs != null && nowEpochMs in effectiveSunriseMs..effectiveSunsetMs
    val statusCaption = when {
        effectiveSunriseMs == null || effectiveSunsetMs == null -> ""
        nowEpochMs < effectiveSunriseMs -> "Sunrise in ${VancouverTime.formatCountdown(effectiveSunriseMs - nowEpochMs)}"
        nowEpochMs <= effectiveSunsetMs -> "Sunset in ${VancouverTime.formatCountdown(effectiveSunsetMs - nowEpochMs)}"
        nextSunriseMs != null -> "Next sunrise in ${VancouverTime.formatCountdown(nextSunriseMs - nowEpochMs)}"
        else -> "After sunset"
    }

    val phaseColor = when (solar.currentPhase) {
        SolarPhase.DAYLIGHT -> amberGlow
        SolarPhase.GOLDEN_HOUR -> Color(0xFFF59E0B)
        SolarPhase.CIVIL_TWILIGHT -> Color(0xFF38BDF8)
        SolarPhase.NAUTICAL_TWILIGHT -> tokens.chartAccent
        SolarPhase.ASTRONOMICAL_TWILIGHT -> Color(0xFF818CF8)
        SolarPhase.NIGHT -> MaterialTheme.colorScheme.onSurfaceVariant
    }

    BentoMetricTile(modifier = Modifier.testTag("sunrise_sunset_card")) {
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
                    imageVector = Icons.Rounded.WbTwilight,
                    contentDescription = null,
                    tint = amberGlow,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = stringResource(R.string.weather_sun_arc_title),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            }
            StatusPill(
                text = solar.currentPhase.label,
                accentColor = phaseColor,
                modifier = Modifier.testTag("weather_solar_phase_pill"),
            )
        }

        val subtitleLine = buildString {
            if (statusCaption.isNotBlank()) append(statusCaption)
            if (daylightDurationSec != null) {
                if (isNotEmpty()) append(" · ")
                append("${UnitFormatters.formatDaylightSeconds(daylightDurationSec)} daylight")
            }
        }
        if (subtitleLine.isNotBlank()) {
            Spacer(modifier = Modifier.height(3.dp))
            Text(
                text = subtitleLine,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Solar horizon arc canvas
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(82.dp),
        ) {
            val w = size.width
            val h = size.height
            val padX = 16.dp.toPx()
            val horizonY = h - 14.dp.toPx()
            val arcSpanX = (w - padX * 2f).coerceAtLeast(1f)
            val arcHeight = (horizonY - 12.dp.toPx()).coerceAtLeast(10f)

            // Dashed horizon baseline
            drawLine(
                color = horizonColor,
                start = Offset(0f, horizonY),
                end = Offset(w, horizonY),
                strokeWidth = 1.2.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 6f), 0f),
            )

            // Full solar arc background track
            val fullPath = Path()
            val fillPath = Path()
            val steps = 48
            for (i in 0..steps) {
                val t = i / steps.toFloat()
                val x = padX + t * arcSpanX
                val y = horizonY - sin(t * PI).toFloat() * arcHeight
                if (i == 0) {
                    fullPath.moveTo(x, y)
                    fillPath.moveTo(x, horizonY)
                    fillPath.lineTo(x, y)
                } else {
                    fullPath.lineTo(x, y)
                    fillPath.lineTo(x, y)
                }
            }
            fillPath.lineTo(padX + arcSpanX, horizonY)
            fillPath.close()

            drawPath(
                path = fillPath,
                brush = Brush.verticalGradient(
                    colors = listOf(amberGlow.copy(alpha = 0.22f), Color.Transparent),
                    startY = horizonY - arcHeight,
                    endY = horizonY,
                ),
            )

            drawPath(
                path = fullPath,
                color = nightArcColor,
                style = Stroke(width = 2.2.dp.toPx(), cap = StrokeCap.Round),
            )

            // Elapsed sunlit arc + live sun orb
            if (daylightFraction != null && daylightFraction > 0f) {
                val progressPath = Path()
                val pSteps = (steps * daylightFraction).toInt().coerceAtLeast(1)
                for (i in 0..pSteps) {
                    val t = (i / steps.toFloat()).coerceAtMost(daylightFraction)
                    val x = padX + t * arcSpanX
                    val y = horizonY - sin(t * PI).toFloat() * arcHeight
                    if (i == 0) progressPath.moveTo(x, y) else progressPath.lineTo(x, y)
                }
                drawPath(
                    path = progressPath,
                    color = amberGlow,
                    style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round),
                )
            }

            // Sunrise & Sunset anchor dots on the horizon
            drawCircle(color = amberGlow, radius = 3.5.dp.toPx(), center = Offset(padX, horizonY))
            drawCircle(color = amberGlow, radius = 3.5.dp.toPx(), center = Offset(padX + arcSpanX, horizonY))

            // Glowing live sun marker during daytime
            if (daylightFraction != null && isDaytime) {
                val sunX = padX + daylightFraction * arcSpanX
                val sunY = horizonY - sin(daylightFraction * PI).toFloat() * arcHeight
                drawCircle(color = amberGlow.copy(alpha = 0.28f), radius = 12.dp.toPx(), center = Offset(sunX, sunY))
                drawCircle(color = Color.White, radius = 5.5.dp.toPx(), center = Offset(sunX, sunY))
                drawCircle(color = amberGlow, radius = 3.8.dp.toPx(), center = Offset(sunX, sunY))
            }
        }

        Spacer(modifier = Modifier.height(6.dp))

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column {
                Text(
                    text = stringResource(R.string.weather_sunrise_label),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = effectiveSunriseMs?.let { VancouverTime.formatTime12h(it, targetZone) } ?: "—",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.testTag("weather_sunrise_time"),
                )
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = stringResource(R.string.weather_solar_noon_label),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = "${VancouverTime.formatTime12h(solar.solarNoonMs, targetZone)} · ${solar.maxElevationDeg}°",
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.testTag("weather_solar_noon_time"),
                )
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = stringResource(R.string.weather_sunset_label),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    text = effectiveSunsetMs?.let { VancouverTime.formatTime12h(it, targetZone) } ?: "—",
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.testTag("weather_sunset_time"),
                )
            }
        }

        Spacer(modifier = Modifier.height(14.dp))
        HorizontalDivider(color = tokens.cardBorder.copy(alpha = 0.7f))
        Spacer(modifier = Modifier.height(12.dp))

        // Twilight & Golden Hour Breakdown Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = stringResource(R.string.weather_twilight_section_title),
                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1.45f),
            )
            Text(
                text = stringResource(R.string.weather_twilight_dawn_col),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.End,
                modifier = Modifier.weight(0.85f),
            )
            Text(
                text = stringResource(R.string.weather_twilight_dusk_col),
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.End,
                modifier = Modifier.weight(0.85f),
            )
        }

        Spacer(modifier = Modifier.height(6.dp))

        TwilightPhaseRow(
            title = stringResource(R.string.weather_golden_hour_label),
            subtitle = stringResource(R.string.weather_golden_hour_desc),
            band = solar.goldenHour,
            accentColor = Color(0xFFF59E0B),
            isCurrentPhase = solar.currentPhase == SolarPhase.GOLDEN_HOUR,
            targetZone = targetZone,
            modifier = Modifier.testTag("twilight_row_golden"),
        )
        TwilightPhaseRow(
            title = stringResource(R.string.weather_civil_twilight_label),
            subtitle = stringResource(R.string.weather_civil_twilight_desc),
            band = solar.civilTwilight,
            accentColor = Color(0xFF38BDF8),
            isCurrentPhase = solar.currentPhase == SolarPhase.CIVIL_TWILIGHT,
            targetZone = targetZone,
            modifier = Modifier.testTag("twilight_row_civil"),
        )
        TwilightPhaseRow(
            title = stringResource(R.string.weather_nautical_twilight_label),
            subtitle = stringResource(R.string.weather_nautical_twilight_desc),
            band = solar.nauticalTwilight,
            accentColor = tokens.chartAccent,
            isCurrentPhase = solar.currentPhase == SolarPhase.NAUTICAL_TWILIGHT,
            targetZone = targetZone,
            modifier = Modifier.testTag("twilight_row_nautical"),
        )
        TwilightPhaseRow(
            title = stringResource(R.string.weather_astro_twilight_label),
            subtitle = stringResource(R.string.weather_astro_twilight_desc),
            band = solar.astronomicalTwilight,
            accentColor = Color(0xFF818CF8),
            isCurrentPhase = solar.currentPhase == SolarPhase.ASTRONOMICAL_TWILIGHT,
            targetZone = targetZone,
            modifier = Modifier.testTag("twilight_row_astronomical"),
        )
    }
}

@Composable
private fun TwilightPhaseRow(
    title: String,
    subtitle: String,
    band: TwilightBand,
    accentColor: Color,
    isCurrentPhase: Boolean,
    targetZone: TimeZone,
    modifier: Modifier = Modifier,
) {
    val allNightLabel = stringResource(R.string.weather_twilight_all_night)
    val noneLabel = stringResource(R.string.weather_twilight_none)

    val (morningText, eveningText) = when (band) {
        is TwilightBand.Window ->
            VancouverTime.formatTime12h(band.dawnMs, targetZone) to
                VancouverTime.formatTime12h(band.duskMs, targetZone)
        TwilightBand.AlwaysAbove -> allNightLabel to allNightLabel
        TwilightBand.AlwaysBelow -> noneLabel to noneLabel
    }

    val rowBg = if (isCurrentPhase) {
        accentColor.copy(alpha = 0.12f)
    } else {
        Color.Transparent
    }

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .background(rowBg)
            .padding(horizontal = 6.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier.weight(1.45f),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(CircleShape)
                    .background(accentColor),
            )
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontWeight = if (isCurrentPhase) FontWeight.Bold else FontWeight.SemiBold,
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
        }
        Text(
            text = morningText,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = if (isCurrentPhase) FontWeight.Bold else FontWeight.Medium,
            ),
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.End,
            maxLines = 1,
            modifier = Modifier.weight(0.85f),
        )
        Text(
            text = eveningText,
            style = MaterialTheme.typography.labelMedium.copy(
                fontWeight = if (isCurrentPhase) FontWeight.Bold else FontWeight.Medium,
            ),
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.End,
            maxLines = 1,
            modifier = Modifier.weight(0.85f),
        )
    }
}

@Composable
private fun HourlyWeatherCard(
    hours: List<WeatherHourlyEntity>,
    nowEpochMs: Long,
    unitSystem: UnitSystem,
    targetZone: TimeZone,
) {
    BentoMetricTile(modifier = Modifier.testTag("weather_hourly_card")) {
        Text(
            text = stringResource(R.string.weather_hourly_title),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(modifier = Modifier.height(12.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            hours.forEachIndexed { idx, hour ->
                val isNow = idx == 0 && abs(hour.epochMs - nowEpochMs) < 90 * 60_000L
                val cond = WeatherCodeMapper.describe(hour.weatherCode, hour.isDay)
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = if (isNow) {
                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHigh
                    },
                ) {
                    Column(
                        modifier = Modifier
                            .width(64.dp)
                            .padding(vertical = 10.dp, horizontal = 6.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = if (isNow) "Now" else VancouverTime.formatCompactHour(hour.epochMs, targetZone),
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = if (isNow) FontWeight.Bold else FontWeight.Medium,
                            ),
                            color = if (isNow) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Icon(
                            imageVector = cond.icon,
                            contentDescription = cond.label,
                            tint = if (isNow) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            text = UnitFormatters.formatTemperatureRounded(hour.tempC, unitSystem),
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = if (hour.precipProbPct >= 15) "${hour.precipProbPct}%" else " ",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DailyForecastCard(
    days: List<WeatherDailyEntity>,
    nowEpochMs: Long,
    unitSystem: UnitSystem,
    targetZone: TimeZone,
) {
    val weekMin = days.minOf { it.tempMinC }
    val weekMax = days.maxOf { it.tempMaxC }
    val weekSpan = (weekMax - weekMin).coerceAtLeast(1.0)
    val tokens = TidewayThemeTokens.colors

    BentoMetricTile(modifier = Modifier.testTag("weather_daily_card")) {
        Text(
            text = stringResource(R.string.weather_7day_title),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Spacer(modifier = Modifier.height(10.dp))

        days.forEachIndexed { idx, day ->
            val epochMs = VancouverTime.parseLocalIsoToEpoch(day.dateIso, targetZone)
            val dayLabel = when {
                idx == 0 -> "Today"
                epochMs != null -> VancouverTime.formatDayShort(epochMs, nowEpochMs, targetZone)
                else -> day.dateIso
            }
            val cond = WeatherCodeMapper.describe(day.weatherCode, isDay = true)
            val startFrac = ((day.tempMinC - weekMin) / weekSpan).toFloat().coerceIn(0f, 0.92f)
            val endFrac = ((day.tempMaxC - weekMin) / weekSpan).toFloat().coerceIn(startFrac + 0.08f, 1f)

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = dayLabel,
                    style = MaterialTheme.typography.titleSmall.copy(
                        fontWeight = if (idx == 0) FontWeight.Bold else FontWeight.Medium,
                    ),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.width(62.dp),
                    maxLines = 1,
                )

                Icon(
                    imageVector = cond.icon,
                    contentDescription = cond.label,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp),
                )

                Text(
                    text = if (day.precipProbMaxPct >= 15) "${day.precipProbMaxPct}%" else "",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.width(30.dp),
                    textAlign = TextAlign.End,
                )

                Text(
                    text = UnitFormatters.formatTemperatureRounded(day.tempMinC, unitSystem),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.width(34.dp),
                    textAlign = TextAlign.End,
                )

                // Horizontal thermal range bar
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(6.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(endFrac)
                            .fillMaxHeight()
                            .padding(start = 0.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .clip(CircleShape)
                                .background(
                                    Brush.horizontalGradient(
                                        0f to Color.Transparent,
                                        (startFrac / endFrac).coerceIn(0f, 0.95f) to Color.Transparent,
                                        (startFrac / endFrac).coerceIn(0f, 0.95f) to tokens.chartSecondary,
                                        1f to tokens.chartAccent,
                                    ),
                                ),
                        )
                    }
                }

                Text(
                    text = UnitFormatters.formatTemperatureRounded(day.tempMaxC, unitSystem),
                    style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.width(34.dp),
                    textAlign = TextAlign.End,
                )
            }

            if (idx < days.lastIndex) {
                HorizontalDivider(color = tokens.cardBorder, thickness = 0.8.dp)
            }
        }
    }
}

@Composable
private fun WeatherEmptyState(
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
                    text = "Loading $locationName weather…",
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
                    text = error ?: stringResource(R.string.weather_empty_message),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                Button(
                    onClick = onRetry,
                    modifier = Modifier.testTag("weather_empty_retry"),
                ) {
                    Text(text = stringResource(R.string.error_retry))
                }
            }
        }
    }
}
