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
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.layout.onSizeChanged
import com.serenetype.keyboard.data.AmbientParticleTheme
import com.serenetype.keyboard.data.SnowLayerMode
import com.serenetype.keyboard.theme.LocalRenderQualityPolicy
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.atan2
import kotlin.math.cos
import kotlin.math.pow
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
    bgCount: Int = 22,
    fgCount: Int = 14,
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
            // Fractal-drag terminal velocity scaling (weak size dependence, depth parallax)
            val fractalSpeed = (0.45f + 0.55f * f.depth).pow(0.82f) * f.speedFactor
            val tumbleAngle = elapsedSec * f.tumbleFreq * f.spinDir + f.tumblePhase
            // Aerodynamic slip: particles fall slightly faster when edge-on, slower when flat
            val aeroSlip = 0.86f + 0.28f * (1f - abs(cos(tumbleAngle)))
            val fallPx = baseFallPxPerSec * fractalSpeed * aeroSlip
            val gust = 0.55f * sin(elapsedSec * 0.42f + f.ny * 1.9f) +
                0.35f * sin(elapsedSec * 0.91f + f.nx * 2.4f)
            val gustLift = 0.10f * sin(elapsedSec * 0.68f + f.nx * 3.1f) * (1f - f.depth * 0.55f)
            val dy = ((fallPx * (1f - gustLift)) * dtSec) / h
            val primarySway = cos(elapsedSec * f.flutterFreq + f.flutterPhase)
            val secondarySway = 0.38f * sin(elapsedSec * (f.flutterFreq * 1.68f) + f.secondaryPhase)
            val flutterVx = (primarySway + secondarySway) * f.flutterAmp * f.speedFactor
            val gustVx = gust * (0.016f + 0.020f * f.depth)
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
        // Cap ambient snowfall updates to ~60 Hz on 120/144 Hz screens to cut battery draw roughly in half.
        val minFrameNanos = 15_500_000L
        while (true) {
            withFrameNanos { now ->
                if (lastNanos == 0L) {
                    lastNanos = now
                } else {
                    val deltaNanos = now - lastNanos
                    if (deltaNanos >= minFrameNanos) {
                        val dt = (deltaNanos / 1_000_000_000f).coerceIn(0f, 0.034f)
                        val mode = latestLayer
                        state.step(
                            dtSec = dt,
                            speedMultiplier = latestSpeed,
                            directionDeg = latestDirection,
                            updateBg = mode == SnowLayerMode.BACKGROUND || mode == SnowLayerMode.BOTH,
                            updateFg = mode == SnowLayerMode.FOREGROUND || mode == SnowLayerMode.BOTH,
                            riseUpward = latestTheme == AmbientParticleTheme.SPARKS,
                        )
                        lastNanos = now
                    }
                }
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
        val minR = 1.2f * density
        val maxR = 4.2f * density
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
    val sakuraBrushes = remember {
        listOf(
            Brush.linearGradient(listOf(Color(0xFFFFF0F6), Color(0xFFFFA8CC)), start = Offset(0f, -12f), end = Offset(0f, 12f)),
            Brush.linearGradient(listOf(Color(0xFFFFFFFF), Color(0xFFFFC2DC)), start = Offset(0f, -12f), end = Offset(0f, 12f)),
            Brush.linearGradient(listOf(Color(0xFFFFE6F0), Color(0xFFFF8BB9)), start = Offset(0f, -12f), end = Offset(0f, 12f)),
            Brush.linearGradient(listOf(Color(0xFFFFF5F9), Color(0xFFFFB7D5)), start = Offset(0f, -12f), end = Offset(0f, 12f)),
        )
    }

    val renderPolicy = LocalRenderQualityPolicy.current
    val scale = renderPolicy.maxSnowfallScale.coerceIn(0f, 1f)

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

        if (scale <= 0f) return@Canvas
        val elapsed = state.elapsedSec
        val flakes = if (plane == SnowfallPlane.BACKGROUND) state.bgFlakes else state.fgFlakes
        val activeCount = (flakes.size * scale).toInt().coerceIn(0, flakes.size)
        val maxAlpha = if (plane == SnowfallPlane.BACKGROUND) 0.42f else 0.64f

        for (i in 0 until activeCount) {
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
                    val r = bucket.radiusPx * 1.22f
                    val tumbleAngle = elapsed * f.tumbleFreq * f.spinDir + f.tumblePhase
                    val rotDeg = tumbleAngle * 38f + sin(elapsed * 1.1f + f.flutterPhase) * 14f
                    val scaleX = 0.62f + 0.38f * abs(cos(tumbleAngle))
                    petalPath.rewind()
                    petalPath.moveTo(0f, r * 0.92f)
                    petalPath.cubicTo(r * 0.92f, r * 0.45f, r * 0.95f, -r * 0.48f, r * 0.36f, -r * 0.96f)
                    petalPath.lineTo(0f, -r * 0.66f)
                    petalPath.lineTo(-r * 0.36f, -r * 0.96f)
                    petalPath.cubicTo(-r * 0.95f, -r * 0.48f, -r * 0.92f, r * 0.45f, 0f, r * 0.92f)
                    petalPath.close()
                    val pBrush = sakuraBrushes[f.colorVariant % sakuraBrushes.size]
                    translate(left = cx, top = cy) {
                        rotate(degrees = rotDeg, pivot = Offset.Zero) {
                            scale(scaleX = scaleX, scaleY = 1f, pivot = Offset.Zero) {
                                drawPath(path = petalPath, brush = pBrush, alpha = alpha)
                            }
                        }
                    }
                }
                AmbientParticleTheme.SPARKS -> {
                    val streakLen = bucket.radiusPx * (1.7f + 1.2f * f.depth)
                    val vxApprox = cos(elapsed * f.flutterFreq + f.flutterPhase) * 0.42f
                    val tiltDeg = atan2(vxApprox, 1f) * (180f / PI.toFloat())
                    val emberColor = when (f.colorVariant) {
                        0 -> Color(0xFFFF8C24)
                        1 -> Color(0xFFFFB347)
                        2 -> Color(0xFFFF6B35)
                        else -> Color(0xFFFFD166)
                    }
                    val blend = if (isLightSurface) BlendMode.SrcOver else BlendMode.Screen
                    translate(left = cx, top = cy) {
                        rotate(degrees = tiltDeg, pivot = Offset.Zero) {
                            drawCircle(
                                brush = bucket.crispBrush,
                                radius = bucket.radiusPx * 1.35f,
                                center = Offset.Zero,
                                alpha = alpha * 0.48f,
                                blendMode = blend,
                            )
                            drawLine(
                                color = emberColor.copy(alpha = alpha * 0.85f),
                                start = Offset(0f, streakLen * 0.55f),
                                end = Offset(0f, -streakLen * 0.55f),
                                strokeWidth = (bucket.radiusPx * 0.48f).coerceAtLeast(1.4f),
                                cap = StrokeCap.Round,
                                blendMode = blend,
                            )
                            drawLine(
                                color = Color(0xFFFFF8E1).copy(alpha = alpha * 0.95f),
                                start = Offset(0f, streakLen * 0.24f),
                                end = Offset(0f, -streakLen * 0.36f),
                                strokeWidth = (bucket.radiusPx * 0.22f).coerceAtLeast(0.8f),
                                cap = StrokeCap.Round,
                                blendMode = blend,
                            )
                        }
                    }
                }
                AmbientParticleTheme.STARS -> {
                    val r = bucket.radiusPx * 1.25f
                    val innerR = r * 0.24f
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
                    val blend = if (isLightSurface) BlendMode.SrcOver else BlendMode.Screen
                    translate(left = cx, top = cy) {
                        drawCircle(
                            brush = bucket.crispBrush,
                            radius = r * 1.35f,
                            center = Offset.Zero,
                            alpha = alpha * 0.45f,
                            blendMode = blend,
                        )
                        rotate(degrees = rotDeg, pivot = Offset.Zero) {
                            drawPath(path = starPath, color = starColor.copy(alpha = alpha))
                        }
                    }
                }
                AmbientParticleTheme.SNOW -> {
                    val isCrystal = plane == SnowfallPlane.FOREGROUND && !f.isBokeh && f.colorVariant == 0
                    if (isCrystal) {
                        val crystalR = bucket.radiusPx * 1.35f
                        val rotDeg = elapsed * f.tumbleFreq * 22f * f.spinDir + f.tumblePhase * 30f
                        val crystalColor = if (isLightSurface) Color(0xFF7CB7F0) else Color(0xFFF2F8FF)
                        translate(left = cx, top = cy) {
                            drawCircle(
                                brush = bucket.crispBrush,
                                radius = crystalR * 0.95f,
                                center = Offset.Zero,
                                alpha = alpha * 0.35f,
                            )
                            rotate(degrees = rotDeg, pivot = Offset.Zero) {
                                drawSnowCrystal(
                                    radius = crystalR,
                                    color = crystalColor.copy(alpha = alpha * 0.92f),
                                    strokePx = (density * 0.95f).coerceAtLeast(1.1f),
                                )
                            }
                        }
                    } else if (plane == SnowfallPlane.FOREGROUND && !f.isBokeh) {
                        val tumbleAngle = elapsed * f.tumbleFreq * f.spinDir + f.tumblePhase
                        val scaleX = 0.78f + 0.22f * abs(cos(tumbleAngle))
                        val scaleY = 0.86f + 0.14f * sin(tumbleAngle * 0.7f)
                        val rotDeg = sin(tumbleAngle * 0.5f) * 16f
                        translate(left = cx, top = cy) {
                            rotate(degrees = rotDeg, pivot = Offset.Zero) {
                                scale(scaleX = scaleX, scaleY = scaleY, pivot = Offset.Zero) {
                                    drawCircle(
                                        brush = bucket.crispBrush,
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

private fun DrawScope.drawSnowCrystal(radius: Float, color: Color, strokePx: Float) {
    val branchPos = radius * 0.56f
    val branchLen = radius * 0.34f
    for (arm in 0 until 6) {
        rotate(degrees = arm * 60f, pivot = Offset.Zero) {
            drawLine(
                color = color,
                start = Offset.Zero,
                end = Offset(0f, -radius),
                strokeWidth = strokePx,
                cap = StrokeCap.Round,
            )
            drawLine(
                color = color,
                start = Offset(0f, -branchPos),
                end = Offset(branchLen * 0.65f, -branchPos - branchLen * 0.65f),
                strokeWidth = strokePx * 0.82f,
                cap = StrokeCap.Round,
            )
            drawLine(
                color = color,
                start = Offset(0f, -branchPos),
                end = Offset(-branchLen * 0.65f, -branchPos - branchLen * 0.65f),
                strokeWidth = strokePx * 0.82f,
                cap = StrokeCap.Round,
            )
        }
    }
}
