package com.serenetype.keyboard.ime

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.layout.onSizeChanged
import com.serenetype.keyboard.data.AmbientParticleTheme
import com.serenetype.keyboard.data.SnowLayerMode
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.tan
import kotlin.random.Random

internal enum class SnowfallPlane {
    BACKGROUND,
    FOREGROUND,
}

internal class SnowflakeParticle(
    var nx: Float,
    var ny: Float,
    val depth: Float,
    val speedFactor: Float,
    val flutterAmp: Float,
    val flutterFreq: Float,
    val flutterPhase: Float,
    val secondaryPhase: Float,
    val isBokeh: Boolean,
    val tumbleFreq: Float,
    val tumblePhase: Float,
    val spinDir: Float,
    val colorVariant: Int,
)

internal class KeyboardSnowfallState(
    bgCount: Int = 36,
    fgCount: Int = 22,
) {
    val bgFlakes: Array<SnowflakeParticle> = Array(bgCount) { createFlake(it * 17 + 3, isForeground = false) }
    val fgFlakes: Array<SnowflakeParticle> = Array(fgCount) { createFlake(it * 31 + 11, isForeground = true) }

    var widthPx: Float = 0f
    var heightPx: Float = 0f
    var elapsedSec: Float = 0f
    var frameTick by mutableLongStateOf(0L)

    private fun createFlake(seed: Int, isForeground: Boolean): SnowflakeParticle {
        val rng = Random(seed)
        val isBokeh = isForeground && rng.nextFloat() > 0.78f
        val depth = when {
            isBokeh -> 0.78f + rng.nextFloat() * 0.22f
            isForeground -> 0.38f + rng.nextFloat() * 0.50f
            else -> 0.12f + rng.nextFloat() * 0.48f
        }
        return SnowflakeParticle(
            nx = rng.nextFloat(),
            ny = rng.nextFloat(),
            depth = depth,
            speedFactor = 0.70f + rng.nextFloat() * 0.56f,
            flutterAmp = (0.012f + rng.nextFloat() * 0.020f) * (0.65f + depth * 0.45f),
            flutterFreq = 0.75f + rng.nextFloat() * 1.15f,
            flutterPhase = rng.nextFloat() * (2f * PI.toFloat()),
            secondaryPhase = rng.nextFloat() * (2f * PI.toFloat()),
            isBokeh = isBokeh,
            tumbleFreq = 1.4f + rng.nextFloat() * 2.2f,
            tumblePhase = rng.nextFloat() * (2f * PI.toFloat()),
            spinDir = if (rng.nextBoolean()) 1f else -1f,
            colorVariant = rng.nextInt(4),
        )
    }

    fun step(
        dtSec: Float,
        speedMultiplier: Float,
        directionDeg: Float,
        updateBg: Boolean,
        updateFg: Boolean,
        riseUpward: Boolean = false,
    ) {
        val w = widthPx
        val h = heightPx
        if (w <= 1f || h <= 1f) return

        elapsedSec += dtSec
        val rad = directionDeg.coerceIn(-45f, 45f) * (PI.toFloat() / 180f)
        val windTan = tan(rad)
        val signY = if (riseUpward) -1f else 1f
        val baseFallPxPerSec = 52f * speedMultiplier.coerceIn(0.3f, 2.5f) * signY
        val marginNormX = 28f / w
        val marginNormY = 28f / h

        if (updateBg) {
            stepArray(bgFlakes, dtSec, baseFallPxPerSec * 0.72f, windTan, w, h, marginNormX, marginNormY)
        }
        if (updateFg) {
            stepArray(fgFlakes, dtSec, baseFallPxPerSec * 1.08f, windTan, w, h, marginNormX, marginNormY)
        }
        frameTick++
    }

    private fun stepArray(
        flakes: Array<SnowflakeParticle>,
        dtSec: Float,
        baseFallPxPerSec: Float,
        windTan: Float,
        w: Float,
        h: Float,
        marginNormX: Float,
        marginNormY: Float,
    ) {
        for (i in flakes.indices) {
            val f = flakes[i]
            val fallPx = baseFallPxPerSec * (0.50f + 0.65f * f.depth) * f.speedFactor
            val gust = 0.55f * sin(elapsedSec * 0.42f + f.ny * 1.9f) +
                0.35f * sin(elapsedSec * 0.91f + f.nx * 2.4f)
            val gustLift = 0.08f * sin(elapsedSec * 0.68f + f.nx * 3.1f) * (1f - f.depth * 0.55f)
            val dy = ((fallPx * (1f - gustLift)) * dtSec) / h
            val primarySway = sin(elapsedSec * f.flutterFreq + f.flutterPhase)
            val secondarySway = 0.42f * sin(elapsedSec * (f.flutterFreq * 1.73f) + f.secondaryPhase)
            val flutterVx = (primarySway + secondarySway) * f.flutterAmp * f.speedFactor
            val gustVx = gust * (0.018f + 0.022f * f.depth)
            val dx = ((abs(fallPx) * windTan) * dtSec) / w + (flutterVx + gustVx) * dtSec

            var nx = f.nx + dx
            var ny = f.ny + dy

            if (ny > 1f + marginNormY) {
                ny = -marginNormY
            } else if (ny < -marginNormY) {
                ny = 1f + marginNormY
            }

            if (nx > 1f + marginNormX) {
                nx -= (1f + marginNormX * 2f)
            } else if (nx < -marginNormX) {
                nx += (1f + marginNormX * 2f)
            }

            f.nx = nx
            f.ny = ny
        }
    }
}

@Composable
internal fun rememberKeyboardSnowfallState(
    enabled: Boolean,
    layerMode: SnowLayerMode,
    speed: Float,
    directionDeg: Float,
    particleTheme: AmbientParticleTheme = AmbientParticleTheme.SNOW,
): KeyboardSnowfallState {
    val state = remember { KeyboardSnowfallState() }
    val latestSpeed by rememberUpdatedState(speed)
    val latestDirection by rememberUpdatedState(directionDeg)
    val latestLayer by rememberUpdatedState(layerMode)
    val latestTheme by rememberUpdatedState(particleTheme)

    LaunchedEffect(enabled) {
        if (!enabled) return@LaunchedEffect
        var lastNanos = 0L
        while (true) {
            withFrameNanos { now ->
                if (lastNanos != 0L) {
                    val dt = ((now - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.034f)
                    if (dt > 0f) {
                        val mode = latestLayer
                        state.step(
                            dtSec = dt,
                            speedMultiplier = latestSpeed,
                            directionDeg = latestDirection,
                            updateBg = mode == SnowLayerMode.BACKGROUND || mode == SnowLayerMode.BOTH,
                            updateFg = mode == SnowLayerMode.FOREGROUND || mode == SnowLayerMode.BOTH,
                            riseUpward = latestTheme == AmbientParticleTheme.SPARKS,
                        )
                    }
                }
                lastNanos = now
            }
        }
    }
    return state
}

private const val FLAKE_BUCKET_COUNT = 10

private class FlakeBrushBucket(
    val radiusPx: Float,
    val crispBrush: Brush,
    val bokehBrush: Brush,
)

@Composable
internal fun KeyboardSnowfallCanvas(
    state: KeyboardSnowfallState,
    plane: SnowfallPlane,
    isLightSurface: Boolean,
    particleTheme: AmbientParticleTheme = AmbientParticleTheme.SNOW,
    modifier: Modifier = Modifier,
) {
    val density = androidx.compose.ui.platform.LocalDensity.current.density
    val buckets = remember(isLightSurface, density, particleTheme) {
        val (coreColor, midColor) = when (particleTheme) {
            AmbientParticleTheme.SNOW -> {
                (if (isLightSurface) Color(0xFFF6FAFF) else Color(0xFFFAFDFF)) to
                    (if (isLightSurface) Color(0xFF9AC5F4) else Color(0xFFE6F3FF))
            }
            AmbientParticleTheme.SAKURA -> {
                Color(0xFFFFE6F2) to Color(0xFFFF8EC4)
            }
            AmbientParticleTheme.SPARKS -> {
                Color(0xFFFFF4CC) to Color(0xFFFFA93A)
            }
            AmbientParticleTheme.STARS -> {
                Color(0xFFFFFFFF) to Color(0xFF9AD8FF)
            }
        }
        val minR = 1.6f * density
        val maxR = 6.2f * density
        Array(FLAKE_BUCKET_COUNT) { idx ->
            val frac = idx.toFloat() / (FLAKE_BUCKET_COUNT - 1).toFloat()
            val r = minR + (maxR - minR) * frac
            val crisp = Brush.radialGradient(
                colorStops = arrayOf(
                    0.00f to coreColor,
                    0.28f to coreColor.copy(alpha = 0.90f),
                    0.58f to midColor.copy(alpha = if (isLightSurface) 0.56f else 0.36f),
                    1.00f to Color.Transparent,
                ),
                center = Offset.Zero,
                radius = r,
            )
            val bokeh = Brush.radialGradient(
                colorStops = arrayOf(
                    0.00f to coreColor.copy(alpha = if (isLightSurface) 0.42f else 0.38f),
                    0.46f to midColor.copy(alpha = if (isLightSurface) 0.46f else 0.40f),
                    0.68f to coreColor.copy(alpha = if (isLightSurface) 0.62f else 0.56f),
                    0.86f to midColor.copy(alpha = if (isLightSurface) 0.20f else 0.14f),
                    1.00f to Color.Transparent,
                ),
                center = Offset.Zero,
                radius = r,
            )
            FlakeBrushBucket(radiusPx = r, crispBrush = crisp, bokehBrush = bokeh)
        }
    }
    val petalPath = remember { Path() }
    val starPath = remember { Path() }

    Canvas(
        modifier = modifier.onSizeChanged { sz ->
            if (sz.width > 0 && sz.height > 0) {
                state.widthPx = sz.width.toFloat()
                state.heightPx = sz.height.toFloat()
            }
        }
    ) {
        state.frameTick
        val w = size.width
        val h = size.height
        if (w <= 1f || h <= 1f) return@Canvas

        val elapsed = state.elapsedSec
        val flakes = if (plane == SnowfallPlane.BACKGROUND) state.bgFlakes else state.fgFlakes
        val maxAlpha = if (plane == SnowfallPlane.BACKGROUND) 0.58f else 0.84f

        for (i in flakes.indices) {
            val f = flakes[i]
            val topFade = (f.ny / 0.08f).coerceIn(0f, 1f)
            val botFade = ((1f - f.ny) / 0.08f).coerceIn(0f, 1f)
            val edgeFade = (topFade * topFade * (3f - 2f * topFade)) * (botFade * botFade * (3f - 2f * botFade))
            val baseAlpha = (0.34f + 0.66f * f.depth) * maxAlpha
            val twinkle = if (particleTheme == AmbientParticleTheme.STARS || particleTheme == AmbientParticleTheme.SPARKS) {
                0.65f + 0.35f * sin(elapsed * (f.tumbleFreq * 1.4f) + f.tumblePhase)
            } else 1f
            val alpha = (if (f.isBokeh) baseAlpha * 0.56f else baseAlpha) * edgeFade * twinkle
            if (alpha <= 0.01f) continue

            val cx = f.nx * w
            val cy = f.ny * h
            val sizeNorm = when {
                f.isBokeh -> 0.72f + 0.28f * f.depth
                plane == SnowfallPlane.BACKGROUND -> 0.08f + 0.38f * f.depth
                else -> 0.22f + 0.50f * f.depth
            }.coerceIn(0f, 1f)
            val bucketIdx = (sizeNorm * (FLAKE_BUCKET_COUNT - 1)).toInt().coerceIn(0, FLAKE_BUCKET_COUNT - 1)
            val bucket = buckets[bucketIdx]
            val brush = if (f.isBokeh) bucket.bokehBrush else bucket.crispBrush

            when (particleTheme) {
                AmbientParticleTheme.SAKURA -> {
                    val r = bucket.radiusPx * 1.15f
                    val tumbleAngle = elapsed * f.tumbleFreq * f.spinDir + f.tumblePhase
                    val rotDeg = tumbleAngle * 42f
                    val scaleX = 0.68f + 0.32f * abs(cos(tumbleAngle))
                    petalPath.rewind()
                    petalPath.moveTo(0f, -r)
                    petalPath.cubicTo(r * 0.9f, -r * 0.35f, r * 0.75f, r * 0.65f, 0f, r)
                    petalPath.cubicTo(-r * 0.75f, r * 0.65f, -r * 0.9f, -r * 0.35f, 0f, -r)
                    val petalColor = when (f.colorVariant) {
                        0 -> Color(0xFFFFB7D5)
                        1 -> Color(0xFFFFD6E8)
                        2 -> Color(0xFFFF9EC7)
                        else -> Color(0xFFFFEAF3)
                    }
                    translate(left = cx, top = cy) {
                        rotate(degrees = rotDeg, pivot = Offset.Zero) {
                            scale(scaleX = scaleX, scaleY = 1f, pivot = Offset.Zero) {
                                drawPath(path = petalPath, color = petalColor.copy(alpha = alpha))
                            }
                        }
                    }
                }
                AmbientParticleTheme.STARS -> {
                    val r = bucket.radiusPx * 1.25f
                    val innerR = r * 0.28f
                    val rotDeg = elapsed * f.tumbleFreq * 18f * f.spinDir
                    starPath.rewind()
                    starPath.moveTo(0f, -r)
                    starPath.lineTo(innerR, -innerR)
                    starPath.lineTo(r, 0f)
                    starPath.lineTo(innerR, innerR)
                    starPath.lineTo(0f, r)
                    starPath.lineTo(-innerR, innerR)
                    starPath.lineTo(-r, 0f)
                    starPath.lineTo(-innerR, -innerR)
                    starPath.close()
                    val starColor = when (f.colorVariant) {
                        0 -> Color(0xFFFFFFFF)
                        1 -> Color(0xFFFFF3B0)
                        2 -> Color(0xFF9AD8FF)
                        else -> Color(0xFFE0C3FC)
                    }
                    translate(left = cx, top = cy) {
                        rotate(degrees = rotDeg, pivot = Offset.Zero) {
                            drawPath(path = starPath, color = starColor.copy(alpha = alpha))
                        }
                    }
                }
                else -> {
                    if (plane == SnowfallPlane.FOREGROUND && !f.isBokeh) {
                        val tumbleAngle = elapsed * f.tumbleFreq * f.spinDir + f.tumblePhase
                        val scaleX = 0.72f + 0.28f * abs(cos(tumbleAngle))
                        val scaleY = 0.86f + 0.14f * sin(tumbleAngle * 0.7f)
                        val rotDeg = sin(tumbleAngle * 0.5f) * 18f
                        translate(left = cx, top = cy) {
                            rotate(degrees = rotDeg, pivot = Offset.Zero) {
                                scale(scaleX = scaleX, scaleY = scaleY, pivot = Offset.Zero) {
                                    drawCircle(
                                        brush = brush,
                                        radius = bucket.radiusPx,
                                        center = Offset.Zero,
                                        alpha = alpha,
                                    )
                                }
                            }
                        }
                    } else {
                        translate(left = cx, top = cy) {
                            drawCircle(
                                brush = brush,
                                radius = bucket.radiusPx,
                                center = Offset.Zero,
                                alpha = alpha,
                            )
                        }
                    }
                }
            }
        }
    }
}
