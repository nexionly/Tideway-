package com.example.ui.components

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.ui.theme.TidewayThemeTokens
import com.example.util.ThermalTone
import com.example.util.WeatherScene
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

@DrawableRes
fun WeatherScene.backdropDrawableRes(): Int = when (this) {
    WeatherScene.SUNNY_WARM -> R.drawable.img_weather_sunny_warm_1796566940620
    WeatherScene.SUNNY_MILD -> R.drawable.img_hero_sky_1796170214631
    WeatherScene.CLEAR_COOL -> R.drawable.img_weather_clear_cool_1796566941179
    WeatherScene.PARTLY_CLOUDY_MILD -> R.drawable.img_weather_cloudy_fog_1796566942878
    WeatherScene.CLOUDY_FOG -> R.drawable.img_weather_cloudy_fog_1796566942878
    WeatherScene.RAIN -> R.drawable.img_weather_rain_storm_1796566946684
    WeatherScene.STORM -> R.drawable.img_weather_rain_storm_1796566946684
    WeatherScene.SNOW -> R.drawable.img_weather_snow_1796566944175
    WeatherScene.CLEAR_NIGHT -> R.drawable.img_weather_clear_night_1796566947170
}

@StringRes
fun WeatherScene.backdropDescriptionRes(): Int = when (this) {
    WeatherScene.SUNNY_WARM, WeatherScene.SUNNY_MILD -> R.string.cd_weather_bg_sunny_warm
    WeatherScene.CLEAR_COOL -> R.string.cd_weather_bg_clear_cool
    WeatherScene.PARTLY_CLOUDY_MILD, WeatherScene.CLOUDY_FOG -> R.string.cd_weather_bg_cloudy_fog
    WeatherScene.RAIN, WeatherScene.STORM -> R.string.cd_weather_bg_rain_storm
    WeatherScene.SNOW -> R.string.cd_weather_bg_snow
    WeatherScene.CLEAR_NIGHT -> R.string.cd_weather_bg_clear_night
}

@Composable
fun weatherSceneAccentColor(
    scene: WeatherScene,
    thermalTone: ThermalTone,
): Color {
    val tokens = TidewayThemeTokens.colors
    return when {
        scene == WeatherScene.SUNNY_WARM || thermalTone == ThermalTone.HOT -> tokens.uvHigh
        scene == WeatherScene.SUNNY_MILD || thermalTone == ThermalTone.WARM -> tokens.uvModerate
        scene == WeatherScene.SNOW || thermalTone == ThermalTone.FREEZING -> tokens.chartAccent
        scene == WeatherScene.STORM -> tokens.uvExtreme
        scene == WeatherScene.RAIN -> tokens.chartSecondary
        scene == WeatherScene.CLEAR_NIGHT -> tokens.chartSecondary
        scene == WeatherScene.CLEAR_COOL -> tokens.chartAccent
        else -> tokens.chartAccent
    }
}

@Composable
fun WeatherHeroCard(
    scene: WeatherScene,
    thermalTone: ThermalTone,
    accentColor: Color,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(24.dp)
    val tokens = TidewayThemeTokens.colors

    val thermalGlowColor = when (thermalTone) {
        ThermalTone.HOT -> tokens.uvVeryHigh
        ThermalTone.WARM -> tokens.uvModerate
        ThermalTone.MILD -> tokens.chartAccent
        ThermalTone.COOL -> tokens.chartSecondary
        ThermalTone.FREEZING -> tokens.chartAccent
    }

    // Lighter top scrim lets the sky/sun/snow/storm art stay vivid while guaranteeing high-contrast text below
    val topScrimAlpha = when (scene) {
        WeatherScene.CLEAR_NIGHT -> 0.24f
        WeatherScene.RAIN, WeatherScene.STORM -> 0.34f
        WeatherScene.SUNNY_WARM, WeatherScene.SUNNY_MILD -> 0.38f
        WeatherScene.SNOW, WeatherScene.CLEAR_COOL -> 0.44f
        WeatherScene.CLOUDY_FOG, WeatherScene.PARTLY_CLOUDY_MILD -> 0.40f
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .border(1.dp, Color.White.copy(alpha = 0.16f), shape),
    ) {
        Crossfade(
            targetState = scene,
            animationSpec = tween(durationMillis = 550),
            label = "weather_hero_backdrop",
            modifier = Modifier.matchParentSize(),
        ) { targetScene ->
            Image(
                painter = painterResource(id = targetScene.backdropDrawableRes()),
                contentDescription = stringResource(targetScene.backdropDescriptionRes()),
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        }

        // Atmospheric readability scrim
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color(0xFF06101A).copy(alpha = topScrimAlpha),
                            Color(0xFF081624).copy(alpha = 0.56f),
                            Color(0xFF050E17).copy(alpha = 0.84f),
                        ),
                    ),
                ),
        )

        // Subtle temperature-and-condition radial color wash
        Box(
            modifier = Modifier
                .matchParentSize()
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            accentColor.copy(alpha = 0.16f),
                            Color.Transparent,
                            thermalGlowColor.copy(
                                alpha = when (scene) {
                                    WeatherScene.SUNNY_WARM -> 0.26f
                                    WeatherScene.PARTLY_CLOUDY_MILD -> 0.18f
                                    else -> 0.12f
                                },
                            ),
                        ),
                    ),
                ),
        )

        // Subtle animated atmospheric particles / sun halo / stars overlay
        WeatherAtmosphereOverlay(
            scene = scene,
            accentColor = thermalGlowColor,
            modifier = Modifier.matchParentSize(),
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
private fun WeatherAtmosphereOverlay(
    scene: WeatherScene,
    accentColor: Color,
    modifier: Modifier = Modifier,
) {
    val transition = rememberInfiniteTransition(label = "weather_atmosphere")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(
                durationMillis = when (scene) {
                    WeatherScene.RAIN, WeatherScene.STORM -> 1400
                    WeatherScene.SNOW -> 6500
                    WeatherScene.CLEAR_NIGHT -> 4200
                    else -> 5400
                },
                easing = LinearEasing,
            ),
            repeatMode = RepeatMode.Restart,
        ),
        label = "weather_phase",
    )

    Canvas(modifier = modifier) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas

        when (scene) {
            WeatherScene.SNOW -> {
                val count = 26
                for (i in 0 until count) {
                    val seedX = ((i * 37 + 13) % 100) / 100f
                    val seedY = ((i * 53 + 7) % 100) / 100f
                    val speed = 0.7f + (i % 4) * 0.22f
                    val yFrac = (seedY + phase * speed) % 1f
                    val sway = sin((phase * 2.0 * PI + i * 0.9)).toFloat() * 14f
                    val x = (seedX * w + sway + w) % w
                    val y = yFrac * h
                    val radius = 1.6.dp.toPx() + (i % 3) * 0.9.dp.toPx()
                    val alpha = 0.35f + (i % 3) * 0.16f
                    drawCircle(
                        color = Color.White.copy(alpha = alpha),
                        radius = radius,
                        center = Offset(x, y),
                    )
                }
            }

            WeatherScene.RAIN, WeatherScene.STORM -> {
                val count = if (scene == WeatherScene.STORM) 34 else 24
                val strokeW = 1.2.dp.toPx()
                val dropLen = 14.dp.toPx()
                val slant = -4.5.dp.toPx()
                for (i in 0 until count) {
                    val seedX = ((i * 29 + 11) % 100) / 100f
                    val seedY = ((i * 61 + 19) % 100) / 100f
                    val speed = 1f + (i % 3) * 0.35f
                    val yFrac = (seedY + phase * speed) % 1f
                    val x = seedX * w
                    val y = yFrac * (h + dropLen) - dropLen
                    drawLine(
                        color = Color.White.copy(alpha = 0.22f + (i % 3) * 0.08f),
                        start = Offset(x, y),
                        end = Offset(x + slant, y + dropLen),
                        strokeWidth = strokeW,
                        cap = StrokeCap.Round,
                    )
                }
                if (scene == WeatherScene.STORM) {
                    // Subtle periodic distant cloud illumination
                    val flashAlpha = if (phase in 0.72f..0.78f) 0.14f else 0f
                    if (flashAlpha > 0f) {
                        drawRect(color = Color.White.copy(alpha = flashAlpha))
                    }
                }
            }

            WeatherScene.SUNNY_WARM, WeatherScene.SUNNY_MILD -> {
                val pulse = 0.88f + 0.12f * sin(phase * 2.0 * PI).toFloat()
                val sunCenter = Offset(w * 0.90f, h * 0.14f)
                val glowRadius = (w * 0.44f) * pulse
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            accentColor.copy(alpha = if (scene == WeatherScene.SUNNY_WARM) 0.36f else 0.24f),
                            accentColor.copy(alpha = 0.08f),
                            Color.Transparent,
                        ),
                        center = sunCenter,
                        radius = glowRadius,
                    ),
                    radius = glowRadius,
                    center = sunCenter,
                )
            }

            WeatherScene.CLEAR_NIGHT -> {
                val count = 18
                for (i in 0 until count) {
                    val sx = ((i * 41 + 17) % 94 + 3) / 100f * w
                    val sy = ((i * 23 + 9) % 58 + 6) / 100f * h
                    val twinkle = 0.3f + 0.7f * ((sin(phase * 2.0 * PI + i * 1.4).toFloat() + 1f) * 0.5f)
                    val r = if (i % 4 == 0) 1.8.dp.toPx() else 1.1.dp.toPx()
                    drawCircle(
                        color = Color.White.copy(alpha = 0.55f * twinkle),
                        radius = r,
                        center = Offset(sx, sy),
                    )
                }
            }

            WeatherScene.CLOUDY_FOG, WeatherScene.PARTLY_CLOUDY_MILD -> {
                val drift = cos(phase * 2.0 * PI).toFloat() * w * 0.08f
                val fogCenter = Offset(w * 0.55f + drift, h * 0.32f)
                val fogRadius = w * 0.65f
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            Color.White.copy(alpha = if (scene == WeatherScene.PARTLY_CLOUDY_MILD) 0.12f else 0.08f),
                            Color.Transparent,
                        ),
                        center = fogCenter,
                        radius = fogRadius,
                    ),
                    radius = fogRadius,
                    center = fogCenter,
                )
            }

            WeatherScene.CLEAR_COOL -> {
                val shimmer = 0.85f + 0.15f * sin(phase * 2.0 * PI).toFloat()
                val horizonCenter = Offset(w * 0.78f, h * 0.18f)
                val radius = w * 0.42f * shimmer
                drawCircle(
                    brush = Brush.radialGradient(
                        colors = listOf(
                            accentColor.copy(alpha = 0.22f),
                            Color.Transparent,
                        ),
                        center = horizonCenter,
                        radius = radius,
                    ),
                    radius = radius,
                    center = horizonCenter,
                )
            }
        }
    }
}
