package com.realtimeweather.app.ui.background

import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import android.provider.Settings
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.dp
import com.realtimeweather.app.core.weather.ParticleEffect
import com.realtimeweather.app.core.weather.SceneVisuals
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/**
 * Full-screen gradient that cross-fades between scenes, a slowly drifting light, and a particle
 * layer (rain, snow, clouds, stars, fog, lightning). Particles are pure functions of time, so
 * each frame only re-draws — nothing recomposes.
 */
@Composable
fun WeatherBackground(visuals: SceneVisuals, modifier: Modifier = Modifier, animate: Boolean = true) {
    val top by animateColorAsState(Color(visuals.gradient[0]), tween(900), label = "top")
    val mid by animateColorAsState(Color(visuals.gradient[1]), tween(900), label = "mid")
    val bottom by animateColorAsState(Color(visuals.gradient[2]), tween(900), label = "bottom")
    val time = rememberSceneTime(animate)

    Box(
        modifier = modifier
            .fillMaxSize()
            .drawBehind {
                drawRect(Brush.verticalGradient(listOf(top, mid, bottom)))
                // Slow, soft light that wanders across the top half: the "living" gradient.
                val t = time.value
                val cx = size.width * (0.5f + 0.35f * sin(t * 2f * PI.toFloat() / 40f))
                val cy = size.height * (0.18f + 0.06f * cos(t * 2f * PI.toFloat() / 55f))
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(Color.White.copy(alpha = 0.10f), Color.Transparent),
                        center = Offset(cx, cy),
                        radius = size.width * 0.9f,
                    ),
                    radius = size.width * 0.9f,
                    center = Offset(cx, cy),
                )
            },
    ) {
        Crossfade(targetState = visuals.particles to visuals.intensity, animationSpec = tween(900), label = "particles") { (effect, intensity) ->
            ParticleLayer(effect, intensity, time)
        }
    }
}

@Composable
private fun rememberSceneTime(animate: Boolean): State<Float> {
    val time = remember { mutableFloatStateOf(0f) }
    val context = LocalContext.current
    val systemAnimationsOn = remember {
        Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) > 0f
    }
    val lifecycleOwner = LocalLifecycleOwner.current
    if (animate && systemAnimationsOn) {
        LaunchedEffect(lifecycleOwner) {
            // Only animate while the screen is actually visible (saves battery in the background).
            lifecycleOwner.repeatOnLifecycle(Lifecycle.State.RESUMED) {
                val offset = time.floatValue
                val start = withFrameNanos { it }
                while (true) {
                    withFrameNanos { frame -> time.floatValue = offset + (frame - start) / 1_000_000_000f }
                }
            }
        }
    }
    return time
}

private class Particle(
    val x: Float,
    val phase: Float,
    val speed: Float,
    val size: Float,
    val alpha: Float,
    val wobble: Float,
)

private fun particles(count: Int, seed: Int): List<Particle> {
    val r = Random(seed)
    return List(count) {
        Particle(
            x = r.nextFloat(),
            phase = r.nextFloat(),
            speed = 0.6f + r.nextFloat() * 0.8f,
            size = r.nextFloat(),
            alpha = 0.35f + r.nextFloat() * 0.65f,
            wobble = r.nextFloat() * 2f * PI.toFloat(),
        )
    }
}

@Composable
private fun ParticleLayer(effect: ParticleEffect, intensity: Float, time: State<Float>) {
    val k = intensity.coerceIn(0.15f, 1f)
    val rain = remember(effect, k) { particles((40 + 90 * k).toInt(), 11) }
    val flakes = remember(effect, k) { particles((30 + 70 * k).toInt(), 23) }
    val stars = remember { particles(70, 37) }
    val clouds = remember { particles(6, 51) }

    Canvas(Modifier.fillMaxSize()) {
        val t = time.value
        when (effect) {
            ParticleEffect.SUN_GLOW -> drawSun(t)
            ParticleEffect.STARS -> drawStars(stars, t)
            ParticleEffect.CLOUDS -> drawClouds(clouds, t, 0.07f + 0.08f * k)
            ParticleEffect.FOG -> drawFog(clouds, t, 0.10f + 0.08f * k)
            ParticleEffect.DRIZZLE -> {
                drawClouds(clouds, t, 0.06f)
                drawRain(rain, t, speed = 0.55f, length = 10.dp.toPx(), width = 1.2.dp.toPx(), alpha = 0.35f)
            }
            ParticleEffect.RAIN -> {
                drawClouds(clouds, t, 0.06f)
                drawRain(rain, t, speed = 0.9f + 0.4f * k, length = (16 + 10 * k).dp.toPx(), width = 1.5.dp.toPx(), alpha = 0.45f)
            }
            ParticleEffect.SLEET -> {
                drawRain(rain.take(rain.size / 2), t, speed = 0.8f, length = 14.dp.toPx(), width = 1.4.dp.toPx(), alpha = 0.4f)
                drawSnow(flakes.take(flakes.size / 2), t)
            }
            ParticleEffect.SNOW -> {
                drawClouds(clouds, t, 0.05f)
                drawSnow(flakes, t)
            }
            ParticleEffect.THUNDER -> {
                drawClouds(clouds, t, 0.09f)
                drawRain(rain, t, speed = 1.2f, length = 22.dp.toPx(), width = 1.5.dp.toPx(), alpha = 0.45f)
                drawLightning(t)
            }
        }
    }
}

private fun DrawScope.drawSun(t: Float) {
    val pulse = 1f + 0.05f * sin(t * 2f * PI.toFloat() / 6f)
    val center = Offset(size.width * 0.88f, size.height * 0.04f)
    val radius = size.width * 0.85f * pulse
    drawCircle(
        brush = Brush.radialGradient(
            0f to Color(0x80FFF3CF),
            0.18f to Color(0x4DFFE3A0),
            0.5f to Color(0x1AFFD27A),
            1f to Color.Transparent,
            center = center,
            radius = radius,
        ),
        radius = radius,
        center = center,
    )
}

private fun DrawScope.drawStars(stars: List<Particle>, t: Float) {
    stars.forEach { s ->
        val twinkle = 0.55f + 0.45f * sin(t * (0.8f + s.speed) + s.wobble)
        drawCircle(
            color = Color.White.copy(alpha = (s.alpha * twinkle * 0.85f).coerceIn(0f, 1f)),
            radius = (0.6f + s.size * 1.4f).dp.toPx(),
            center = Offset(s.x * size.width, s.phase * size.height * 0.55f),
        )
    }
}

private fun DrawScope.drawClouds(clouds: List<Particle>, t: Float, alpha: Float) {
    clouds.forEachIndexed { i, c ->
        val travel = (c.x + t * 0.006f * c.speed) % 1.4f - 0.2f
        val center = Offset(travel * size.width, size.height * (0.06f + 0.42f * c.phase))
        val radius = size.width * (0.35f + 0.25f * c.size)
        drawOval(
            brush = Brush.radialGradient(
                listOf(Color.White.copy(alpha = alpha * (if (i % 2 == 0) 1f else 0.7f)), Color.Transparent),
                center = center,
                radius = radius,
            ),
            topLeft = Offset(center.x - radius * 1.4f, center.y - radius * 0.6f),
            size = Size(radius * 2.8f, radius * 1.2f),
        )
    }
}

private fun DrawScope.drawFog(bands: List<Particle>, t: Float, alpha: Float) {
    bands.forEachIndexed { i, b ->
        val shift = sin(t * 0.05f * b.speed + b.wobble) * size.width * 0.25f
        val y = size.height * (0.15f + i * 0.15f)
        val h = size.height * 0.10f
        drawOval(
            brush = Brush.verticalGradient(
                listOf(Color.Transparent, Color.White.copy(alpha = alpha), Color.Transparent),
                startY = y - h,
                endY = y + h,
            ),
            topLeft = Offset(-size.width * 0.4f + shift, y - h),
            size = Size(size.width * 1.8f, h * 2f),
        )
    }
}

private fun DrawScope.drawRain(drops: List<Particle>, t: Float, speed: Float, length: Float, width: Float, alpha: Float) {
    val slant = 0.18f
    val travel = size.height + length * 2
    drops.forEach { d ->
        val progress = (d.phase + t * speed * d.speed * 0.9f) % 1f
        val y = progress * travel - length
        val x = ((d.x * (size.width + 200f)) - 100f + y * slant) % (size.width + 100f)
        drawLine(
            color = Color.White.copy(alpha = alpha * d.alpha),
            start = Offset(x, y),
            end = Offset(x - length * slant, y - length),
            strokeWidth = width,
            cap = StrokeCap.Round,
        )
    }
}

private fun DrawScope.drawSnow(flakes: List<Particle>, t: Float) {
    flakes.forEach { f ->
        val progress = (f.phase + t * 0.045f * f.speed) % 1f
        val y = progress * (size.height + 40f) - 20f
        val x = f.x * size.width + sin(t * 0.8f * f.speed + f.wobble) * 18.dp.toPx()
        drawCircle(
            color = Color.White.copy(alpha = 0.55f + 0.4f * f.alpha * 0.8f),
            radius = (1.5f + f.size * 2.6f).dp.toPx(),
            center = Offset(x, y),
        )
    }
}

private fun DrawScope.drawLightning(t: Float) {
    val cycle = t % 7.3f
    val flash = when {
        cycle < 0.08f -> cycle / 0.08f
        cycle < 0.16f -> 1f - (cycle - 0.08f) / 0.08f
        cycle in 0.24f..0.34f -> 0.6f
        else -> 0f
    }
    if (flash > 0f) drawRect(Color.White.copy(alpha = 0.22f * flash))
}
