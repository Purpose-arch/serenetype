package com.serenetype.keyboard.ime

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.serenetype.keyboard.data.AnimationPreset
import com.serenetype.keyboard.data.KeyTapEffectColorMode
import com.serenetype.keyboard.data.KeyTapEffectStyle
import com.serenetype.keyboard.data.KeyboardConfig
import com.serenetype.keyboard.theme.KeyboardPalette
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin

internal class TapEffectPulse {
    var active: Boolean = false
    var rootX: Float = 0f
    var rootY: Float = 0f
    var ageSec: Float = 0f
    var durationSec: Float = 0.44f
    var seed: Int = 0
}

@Stable
internal class KeyTapEffectController {
    val pulses: Array<TapEffectPulse> = Array(16) { TapEffectPulse() }
    private var nextIndex: Int = 0

    var hasActivePulses by mutableStateOf(false)
        private set

    var frameTick by mutableLongStateOf(0L)
        private set

    var lastTapRootX by mutableFloatStateOf(-1f)
        private set

    var lastTapRootY by mutableFloatStateOf(-1f)
        private set

    var backdropImpulse by mutableFloatStateOf(0f)
        private set

    fun emitTap(rootX: Float, rootY: Float) {
        if (!rootX.isFinite() || !rootY.isFinite()) return
        val p = pulses[nextIndex]
        p.active = true
        p.rootX = rootX
        p.rootY = rootY
        p.ageSec = 0f
        p.durationSec = 0.44f
        p.seed = (rootX.toInt() * 73856093) xor (rootY.toInt() * 19349663) xor (nextIndex * 83492791)
        nextIndex = (nextIndex + 1) % pulses.size

        lastTapRootX = rootX
        lastTapRootY = rootY
        backdropImpulse = 1f
        hasActivePulses = true
        frameTick++
    }

    fun clear() {
        for (i in pulses.indices) {
            pulses[i].active = false
        }
        backdropImpulse = 0f
        hasActivePulses = false
        frameTick++
    }

    fun step(dtSec: Float) {
        var anyActive = false
        for (i in pulses.indices) {
            val p = pulses[i]
            if (!p.active) continue
            p.ageSec += dtSec
            if (p.ageSec >= p.durationSec) {
                p.active = false
            } else {
                anyActive = true
            }
        }
        if (backdropImpulse > 0f) {
            backdropImpulse = (backdropImpulse - dtSec * 2.9f).coerceAtLeast(0f)
            if (backdropImpulse > 0.002f) anyActive = true
        }
        if (!anyActive) {
            hasActivePulses = false
        }
        frameTick++
    }
}

internal val LocalKeyTapEffectController = compositionLocalOf<KeyTapEffectController?> { null }

@Composable
internal fun rememberKeyTapEffectController(
    config: KeyboardConfig,
): KeyTapEffectController {
    val controller = remember { KeyTapEffectController() }
    val enabled = config.keyTapEffectEnabled && config.animPreset != AnimationPreset.OFF

    LaunchedEffect(enabled, controller.hasActivePulses) {
        if (!enabled) {
            controller.clear()
            return@LaunchedEffect
        }
        if (!controller.hasActivePulses) return@LaunchedEffect

        var lastNanos = 0L
        while (controller.hasActivePulses) {
            withFrameNanos { now ->
                if (lastNanos != 0L) {
                    val dt = ((now - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.034f)
                    if (dt > 0f) {
                        controller.step(dt)
                    }
                }
                lastNanos = now
            }
        }
    }
    return controller
}

@Composable
internal fun KeyboardTapEffectCanvas(
    controller: KeyTapEffectController,
    cardRootOriginProvider: () -> Offset,
    config: KeyboardConfig,
    palette: KeyboardPalette,
    isBackdropLayer: Boolean,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        controller.frameTick
        val origin = cardRootOriginProvider()
        val intensity = config.keyTapEffectIntensity.coerceIn(0.25f, 1.0f)
        val style = config.keyTapEffectStyle
        val colorMode = config.keyTapEffectColorMode
        val accentBase = palette.accent

        for (i in controller.pulses.indices) {
            val p = controller.pulses[i]
            if (!p.active) continue

            val t = (p.ageSec / p.durationSec).coerceIn(0f, 1f)
            val easeOut = 1f - (1f - t).pow(3f)
            val fade = (1f - t).pow(1.45f)
            val cx = p.rootX - origin.x
            val cy = p.rootY - origin.y

            if (cx < -160f || cx > size.width + 160f || cy < -160f || cy > size.height + 160f) {
                continue
            }

            val baseColor = when (colorMode) {
                KeyTapEffectColorMode.ACCENT -> accentBase
                KeyTapEffectColorMode.ICE -> Color(0xFF9AD4FF)
                KeyTapEffectColorMode.PRISM -> {
                    val hue = (((p.seed ushr 4) and 0xFF) / 255f) * 360f
                    Color.hsv(hue, 0.72f, 1.0f)
                }
            }

            val center = Offset(cx, cy)

            if (isBackdropLayer) {
                // Broad ambient glow + ripple behind keys (illuminates video, photo, gradient & solid backdrops)
                val bgRadius = (26.dp.toPx() + 68.dp.toPx() * easeOut) * (0.85f + 0.30f * intensity)
                val bgAlpha = (0.48f * fade * intensity).coerceIn(0f, 0.75f)
                drawCircle(
                    brush = Brush.radialGradient(
                        0.0f to baseColor.copy(alpha = bgAlpha),
                        0.45f to baseColor.copy(alpha = bgAlpha * 0.45f),
                        1.0f to Color.Transparent,
                        center = center,
                        radius = bgRadius,
                    ),
                    radius = bgRadius,
                    center = center,
                    blendMode = BlendMode.Plus,
                )
                if (style == KeyTapEffectStyle.RIPPLE || style == KeyTapEffectStyle.LIQUID) {
                    val ringR = 14.dp.toPx() + 56.dp.toPx() * easeOut
                    val ringStroke = (3.2.dp.toPx() * (1f - t * 0.65f)).coerceAtLeast(0.8f)
                    drawCircle(
                        color = baseColor.copy(alpha = (0.55f * fade * intensity).coerceIn(0f, 0.8f)),
                        radius = ringR,
                        center = center,
                        style = Stroke(width = ringStroke),
                        blendMode = BlendMode.Plus,
                    )
                }
            } else {
                when (style) {
                    KeyTapEffectStyle.RIPPLE -> {
                        val r = 10.dp.toPx() + 48.dp.toPx() * easeOut
                        val strokeW = (2.4.dp.toPx() * (1f - t * 0.6f)).coerceAtLeast(0.75f)
                        drawCircle(
                            color = baseColor.copy(alpha = (0.46f * fade * intensity).coerceIn(0f, 0.7f)),
                            radius = r,
                            center = center,
                            style = Stroke(width = strokeW),
                        )
                        drawCircle(
                            brush = Brush.radialGradient(
                                0.0f to baseColor.copy(alpha = 0.24f * fade * intensity),
                                1.0f to Color.Transparent,
                                center = center,
                                radius = r * 0.78f,
                            ),
                            radius = r * 0.78f,
                            center = center,
                        )
                    }
                    KeyTapEffectStyle.GLOW -> {
                        val r = 16.dp.toPx() + 36.dp.toPx() * easeOut
                        drawCircle(
                            brush = Brush.radialGradient(
                                0.0f to baseColor.copy(alpha = 0.44f * fade * intensity),
                                0.55f to baseColor.copy(alpha = 0.18f * fade * intensity),
                                1.0f to Color.Transparent,
                                center = center,
                                radius = r,
                            ),
                            radius = r,
                            center = center,
                        )
                    }
                    KeyTapEffectStyle.LIQUID -> {
                        val r = 12.dp.toPx() + 44.dp.toPx() * easeOut
                        drawCircle(
                            color = Color.White.copy(alpha = (0.34f * fade * intensity).coerceIn(0f, 0.5f)),
                            radius = r,
                            center = center,
                            style = Stroke(width = 1.6.dp.toPx()),
                        )
                    }
                    KeyTapEffectStyle.PARTICLES -> {
                        val count = 7
                        val maxDist = 42.dp.toPx() * (0.75f + 0.45f * intensity)
                        val baseAngle = ((p.seed and 0xFF) / 255f) * (2f * PI.toFloat())
                        for (k in 0 until count) {
                            val angle = baseAngle + k * ((2f * PI.toFloat()) / count) + (k % 2) * 0.18f
                            val dist = maxDist * easeOut * (0.72f + (k % 3) * 0.14f)
                            val px = cx + cos(angle) * dist
                            val py = cy + sin(angle) * dist + (t * t * 8.dp.toPx())
                            val pr = (2.6.dp.toPx() * (1f - t * 0.65f)).coerceAtLeast(0.8f)
                            val pColor = if (colorMode == KeyTapEffectColorMode.PRISM) {
                                Color.hsv(((k * 51f + ((p.seed and 0xFF) * 1.4f)) % 360f), 0.72f, 1.0f)
                            } else {
                                baseColor
                            }
                            drawCircle(
                                color = pColor.copy(alpha = (0.75f * fade * intensity).coerceIn(0f, 0.9f)),
                                radius = pr,
                                center = Offset(px, py),
                            )
                        }
                    }
                }
            }
        }
    }
}
