package com.serenetype.keyboard.ime

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import com.serenetype.keyboard.data.SnowLayerMode
import kotlin.math.PI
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
    val isCrystal: Boolean,
)

internal class KeyboardSnowfallState(
    bgCount: Int = 40,
    fgCount: Int = 26,
) {
    val bgFlakes: Array<SnowflakeParticle> = Array(bgCount) { createFlake(it * 17 + 3, isForeground = false) }
    val fgFlakes: Array<SnowflakeParticle> = Array(fgCount) { createFlake(it * 31 + 11, isForeground = true) }

    var widthPx: Float = 0f
    var heightPx: Float = 0f
    var elapsedSec: Float = 0f
    var frameTick by mutableLongStateOf(0L)

    private fun createFlake(seed: Int, isForeground: Boolean): SnowflakeParticle {
        val rng = Random(seed)
        val depth = if (isForeground) 0.45f + rng.nextFloat() * 0.55f else 0.12f + rng.nextFloat() * 0.52f
        return SnowflakeParticle(
            nx = rng.nextFloat(),
            ny = rng.nextFloat(),
            depth = depth,
            speedFactor = 0.72f + rng.nextFloat() * 0.56f,
            flutterAmp = (0.015f + rng.nextFloat() * 0.025f) * (0.6f + depth * 0.5f),
            flutterFreq = 0.9f + rng.nextFloat() * 1.4f,
            flutterPhase = rng.nextFloat() * (2f * PI.toFloat()),
            isCrystal = isForeground && depth > 0.72f && rng.nextFloat() > 0.45f,
        )
    }

    fun step(
        dtSec: Float,
        speedMultiplier: Float,
        directionDeg: Float,
        updateBg: Boolean,
        updateFg: Boolean,
    ) {
        val w = widthPx
        val h = heightPx
        if (w <= 1f || h <= 1f) return

        elapsedSec += dtSec
        val rad = directionDeg.coerceIn(-45f, 45f) * (PI.toFloat() / 180f)
        val windTan = tan(rad)
        val baseFallPxPerSec = 58f * speedMultiplier.coerceIn(0.3f, 2.5f)
        val marginNormX = 24f / w
        val marginNormY = 24f / h

        if (updateBg) {
            stepArray(bgFlakes, dtSec, baseFallPxPerSec * 0.78f, windTan, w, h, marginNormX, marginNormY)
        }
        if (updateFg) {
            stepArray(fgFlakes, dtSec, baseFallPxPerSec * 1.12f, windTan, w, h, marginNormX, marginNormY)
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
            val fallPx = baseFallPxPerSec * (0.55f + 0.65f * f.depth) * f.speedFactor
            val dy = (fallPx * dtSec) / h
            val flutterVx = sin(elapsedSec * f.flutterFreq + f.flutterPhase) * f.flutterAmp * f.speedFactor
            val dx = ((fallPx * windTan) * dtSec) / w + flutterVx * dtSec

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
): KeyboardSnowfallState {
    val state = remember { KeyboardSnowfallState() }
    val latestSpeed by rememberUpdatedState(speed)
    val latestDirection by rememberUpdatedState(directionDeg)
    val latestLayer by rememberUpdatedState(layerMode)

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
                        )
                    }
                }
                lastNanos = now
            }
        }
    }
    return state
}

private const val COS_30 = 0.8660254f
private const val SIN_30 = 0.5f

@Composable
internal fun KeyboardSnowfallCanvas(
    state: KeyboardSnowfallState,
    plane: SnowfallPlane,
    isLightSurface: Boolean,
    modifier: Modifier = Modifier,
) {
    val coreColor = Color.White
    val haloColor = if (isLightSurface) Color(0xFF8FB8EA) else Color(0xFFD6E9FF)

    Canvas(
        modifier = modifier.onSizeChanged { sz ->
            if (sz.width > 0 && sz.height > 0) {
                state.widthPx = sz.width.toFloat()
                state.heightPx = sz.height.toFloat()
            }
        }
    ) {
        // Read tick so only draw phase invalidates on each frame
        state.frameTick
        val w = size.width
        val h = size.height
        if (w <= 1f || h <= 1f) return@Canvas

        val flakes = if (plane == SnowfallPlane.BACKGROUND) state.bgFlakes else state.fgFlakes
        val baseRadiusPx = if (plane == SnowfallPlane.BACKGROUND) 1.35f * density else 1.75f * density
        val maxAlpha = if (plane == SnowfallPlane.BACKGROUND) 0.62f else 0.88f

        for (i in flakes.indices) {
            val f = flakes[i]
            val cx = f.nx * w
            val cy = f.ny * h
            val r = baseRadiusPx * (0.55f + 0.90f * f.depth)
            val alpha = (0.35f + 0.65f * f.depth) * maxAlpha

            // Soft outer winter halo
            drawCircle(
                color = haloColor,
                radius = r * 2.15f,
                center = Offset(cx, cy),
                alpha = alpha * (if (isLightSurface) 0.34f else 0.22f),
            )
            // Crisp snowflake core
            drawCircle(
                color = coreColor,
                radius = r,
                center = Offset(cx, cy),
                alpha = alpha,
            )

            // Delicate 6-point crystal glint on close foreground flakes
            if (f.isCrystal) {
                val arm = r * 1.9f
                val strokeW = (0.65f * density).coerceAtLeast(1f)
                val glintAlpha = alpha * 0.62f
                drawLine(
                    color = coreColor,
                    start = Offset(cx, cy - arm),
                    end = Offset(cx, cy + arm),
                    strokeWidth = strokeW,
                    alpha = glintAlpha,
                )
                val dx = arm * COS_30
                val dy = arm * SIN_30
                drawLine(
                    color = coreColor,
                    start = Offset(cx - dx, cy - dy),
                    end = Offset(cx + dx, cy + dy),
                    strokeWidth = strokeW,
                    alpha = glintAlpha,
                )
                drawLine(
                    color = coreColor,
                    start = Offset(cx - dx, cy + dy),
                    end = Offset(cx + dx, cy - dy),
                    strokeWidth = strokeW,
                    alpha = glintAlpha,
                )
            }
        }
    }
}
