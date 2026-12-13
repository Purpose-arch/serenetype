package com.serenetype.keyboard.ime

import android.os.Build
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
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.serenetype.keyboard.data.AnimationPreset
import com.serenetype.keyboard.data.KeyTapEffectColorMode
import com.serenetype.keyboard.data.KeyTapEffectStyle
import com.serenetype.keyboard.data.KeyboardConfig
import com.serenetype.keyboard.theme.KeyboardPalette
import com.serenetype.keyboard.theme.TapWaveBackdropShaderController
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.sin

internal class TapEffectPulse {
    var active: Boolean = false
    var rootX: Float = 0f
    var rootY: Float = 0f
    var ageSec: Float = 0f
    var durationSec: Float = 0.62f
    var seed: Int = 0
}

internal class WaveReactionSample {
    var crest: Float = 0f
    var glow: Float = 0f
    var dirX: Float = 0f
    var dirY: Float = -1f
    var colorSeed: Int = 0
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

    fun emitTap(rootX: Float, rootY: Float, durationSec: Float = 0.62f) {
        if (!rootX.isFinite() || !rootY.isFinite()) return
        val p = pulses[nextIndex]
        p.active = true
        p.rootX = rootX
        p.rootY = rootY
        p.ageSec = 0f
        p.durationSec = durationSec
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
            backdropImpulse = (backdropImpulse - dtSec * 2.4f).coerceAtLeast(0f)
            if (backdropImpulse > 0.002f) anyActive = true
        }
        if (!anyActive) {
            hasActivePulses = false
        }
        frameTick++
    }

    /**
     * Fills up to 4 newest active waves in card-local coordinates for the AGSL backdrop shader.
     * Each slot is [localX, localY, radiusPx, strength].
     */
    fun fillBackdropWaves(
        originX: Float,
        originY: Float,
        density: Float,
        style: KeyTapEffectStyle,
        out0: FloatArray,
        out1: FloatArray,
        out2: FloatArray,
        out3: FloatArray,
    ) {
        out0[3] = 0f
        out1[3] = 0f
        out2[3] = 0f
        out3[3] = 0f
        if (!hasActivePulses) return

        val maxRadiusPx = when (style) {
            KeyTapEffectStyle.RIPPLE -> 230f * density
            KeyTapEffectStyle.LIQUID -> 215f * density
            KeyTapEffectStyle.GLOW -> 145f * density
            KeyTapEffectStyle.PARTICLES -> 115f * density
        }

        // Collect up to 4 most recent active pulses (smallest ageSec)
        var slot = 0
        for (offset in 1..pulses.size) {
            val idx = (nextIndex - offset + pulses.size) % pulses.size
            val p = pulses[idx]
            if (!p.active) continue
            val t = (p.ageSec / p.durationSec).coerceIn(0f, 1f)
            val ease = 1f - (1f - t).pow(2.35f)
            val fade = (1f - t).pow(1.45f)
            val rad = (14f * density) + maxRadiusPx * ease
            val target = when (slot) {
                0 -> out0
                1 -> out1
                2 -> out2
                else -> out3
            }
            target[0] = p.rootX - originX
            target[1] = p.rootY - originY
            target[2] = rad
            target[3] = fade
            slot++
            if (slot >= 4) break
        }
    }

    /**
     * Samples the combined wave reaction at a button's root-space center so neighboring
     * buttons visibly lift, tilt/shimmer, and catch caustic light as the wave sweeps past.
     */
    fun sampleWaveAt(
        rootX: Float,
        rootY: Float,
        density: Float,
        style: KeyTapEffectStyle,
        out: WaveReactionSample,
    ) {
        out.crest = 0f
        out.glow = 0f
        out.dirX = 0f
        out.dirY = -1f
        out.colorSeed = 0
        if (!hasActivePulses) return

        val maxRadiusPx = when (style) {
            KeyTapEffectStyle.RIPPLE -> 230f * density
            KeyTapEffectStyle.LIQUID -> 215f * density
            KeyTapEffectStyle.GLOW -> 130f * density
            KeyTapEffectStyle.PARTICLES -> 105f * density
        }
        val bandPx = when (style) {
            KeyTapEffectStyle.RIPPLE -> 32f * density
            KeyTapEffectStyle.LIQUID -> 38f * density
            KeyTapEffectStyle.GLOW -> 54f * density
            KeyTapEffectStyle.PARTICLES -> 28f * density
        }

        var bestWeight = 0f
        var sumDirX = 0f
        var sumDirY = 0f
        for (i in pulses.indices) {
            val p = pulses[i]
            if (!p.active) continue
            val dx = rootX - p.rootX
            val dy = rootY - p.rootY
            val dist = hypot(dx, dy)
            if (dist > maxRadiusPx + bandPx * 2f) continue

            val t = (p.ageSec / p.durationSec).coerceIn(0f, 1f)
            val ease = 1f - (1f - t).pow(2.35f)
            val fade = (1f - t).pow(1.45f)
            val waveR = (14f * density) + maxRadiusPx * ease

            val c: Float
            val g: Float
            when (style) {
                KeyTapEffectStyle.RIPPLE, KeyTapEffectStyle.LIQUID -> {
                    val dr = dist - waveR
                    val env = exp(-(dr * dr) / (2f * bandPx * bandPx))
                    val dr2 = dist - (waveR - bandPx * 1.3f).coerceAtLeast(0f)
                    val env2 = exp(-(dr2 * dr2) / (2f * (bandPx * 0.72f) * (bandPx * 0.72f))) * 0.42f
                    c = (env + env2) * fade
                    g = env * fade * 0.65f
                }
                KeyTapEffectStyle.GLOW -> {
                    val norm = dist / waveR.coerceAtLeast(1f)
                    val bloom = exp(-norm * norm * 2.1f) * fade
                    c = bloom * 0.60f
                    g = bloom
                }
                KeyTapEffectStyle.PARTICLES -> {
                    val dr = dist - waveR
                    val env = exp(-(dr * dr) / (2f * bandPx * bandPx))
                    c = env * fade * 0.55f
                    g = env * fade * 0.50f
                }
            }

            if (c > 0.004f || g > 0.004f) {
                out.crest = (out.crest + c).coerceAtMost(1.25f)
                out.glow = (out.glow + g).coerceAtMost(1.25f)
                val invD = if (dist > 1f) 1f / dist else 0f
                val w = maxOf(c, g)
                sumDirX += dx * invD * w
                sumDirY += dy * invD * w
                if (w > bestWeight) {
                    bestWeight = w
                    out.colorSeed = p.seed
                }
            }
        }
        val dLen = hypot(sumDirX, sumDirY)
        if (dLen > 0.001f) {
            out.dirX = sumDirX / dLen
            out.dirY = sumDirY / dLen
        }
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

internal fun resolveTapEffectColor(
    colorMode: KeyTapEffectColorMode,
    accent: Color,
    seed: Int,
): Color = when (colorMode) {
    KeyTapEffectColorMode.ACCENT -> accent
    KeyTapEffectColorMode.ICE -> Color(0xFF9AD8FF)
    KeyTapEffectColorMode.PRISM -> {
        val hue = (((seed ushr 4) and 0xFF) / 255f) * 360f
        Color.hsv(hue, 0.68f, 1.0f)
    }
}

@Composable
internal fun rememberTapWaveBackdropModifier(
    enabled: Boolean,
    size: Size,
    cardRootOriginProvider: () -> Offset,
    controller: KeyTapEffectController?,
    config: KeyboardConfig,
    palette: KeyboardPalette,
    isDark: Boolean,
): Modifier {
    if (!enabled || controller == null || Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
        return Modifier
    }
    val density = LocalDensity.current.density
    val shaderController = remember { TapWaveBackdropShaderController() }
    val w0 = remember { FloatArray(4) }
    val w1 = remember { FloatArray(4) }
    val w2 = remember { FloatArray(4) }
    val w3 = remember { FloatArray(4) }

    return Modifier.graphicsLayer {
        if (!controller.hasActivePulses) return@graphicsLayer
        controller.frameTick
        val origin = cardRootOriginProvider()
        controller.fillBackdropWaves(
            originX = origin.x,
            originY = origin.y,
            density = density,
            style = config.keyTapEffectStyle,
            out0 = w0,
            out1 = w1,
            out2 = w2,
            out3 = w3,
        )
        val styleMode = when (config.keyTapEffectStyle) {
            KeyTapEffectStyle.RIPPLE -> 0f
            KeyTapEffectStyle.GLOW -> 1f
            KeyTapEffectStyle.LIQUID -> 2f
            KeyTapEffectStyle.PARTICLES -> 3f
        }
        val tintColor = resolveTapEffectColor(
            colorMode = config.keyTapEffectColorMode,
            accent = palette.accent,
            seed = w0[0].toInt() xor w0[1].toInt(),
        )
        val effect = shaderController.buildRenderEffect(
            size = size,
            w0 = w0,
            w1 = w1,
            w2 = w2,
            w3 = w3,
            styleMode = styleMode,
            intensity = config.keyTapEffectIntensity,
            isDark = isDark,
            tintColor = tintColor,
            bandWidthPx = 28f * density,
        )
        if (effect != null) {
            renderEffect = effect.asComposeRenderEffect()
        }
    }
}

/**
 * Makes any Compose button/key physically and optically react when an expanding tap wave
 * passes across it (micro-lift on the wave crest + directional caustic sheen clipped to [shape]).
 */
internal fun Modifier.keyTapWaveReaction(
    shape: Shape,
    config: KeyboardConfig,
    palette: KeyboardPalette,
    keyCenterProvider: () -> Offset,
): Modifier = composed {
    val controller = LocalKeyTapEffectController.current
    val enabled = config.keyTapEffectEnabled && config.animPreset != AnimationPreset.OFF
    if (!enabled || controller == null) return@composed this

    val density = LocalDensity.current.density
    val sample = remember { WaveReactionSample() }
    val clipPath = remember { Path() }
    val isDarkKey = palette.keyBackground.luminance() < 0.48f

    this
        .graphicsLayer {
            if (!controller.hasActivePulses) return@graphicsLayer
            controller.frameTick
            val center = keyCenterProvider()
            if (center.x <= 0f && center.y <= 0f) return@graphicsLayer
            controller.sampleWaveAt(
                rootX = center.x,
                rootY = center.y,
                density = density,
                style = config.keyTapEffectStyle,
                out = sample,
            )
            if (sample.crest > 0.01f) {
                val lift = sample.crest.coerceAtMost(1f) * 0.032f * config.keyTapEffectIntensity
                scaleX = 1f + lift
                scaleY = 1f + lift
            }
        }
        .drawWithContent {
            drawContent()
            if (!controller.hasActivePulses) return@drawWithContent
            controller.frameTick
            val center = keyCenterProvider()
            if (center.x <= 0f && center.y <= 0f) return@drawWithContent
            controller.sampleWaveAt(
                rootX = center.x,
                rootY = center.y,
                density = density,
                style = config.keyTapEffectStyle,
                out = sample,
            )
            val c = sample.crest.coerceAtMost(1f)
            val g = sample.glow.coerceAtMost(1f)
            if (c <= 0.01f && g <= 0.01f) return@drawWithContent

            val intensity = config.keyTapEffectIntensity.coerceIn(0.25f, 1.0f)
            val tint = resolveTapEffectColor(config.keyTapEffectColorMode, palette.accent, sample.colorSeed)
            val outline = shape.createOutline(size, layoutDirection, this)
            clipPath.rewind()
            when (outline) {
                is Outline.Rounded -> clipPath.addRoundRect(outline.roundRect)
                is Outline.Rectangle -> clipPath.addRect(outline.rect)
                is Outline.Generic -> clipPath.addPath(outline.path)
            }
            clipPath(clipPath) {
                val sheenAlpha = ((c * 0.24f + g * 0.14f) * intensity).coerceIn(0f, 0.42f)
                val hw = size.width * 0.5f
                val hh = size.height * 0.5f
                val sweepStart = Offset(hw - sample.dirX * hw, hh - sample.dirY * hh)
                val sweepEnd = Offset(hw + sample.dirX * hw, hh + sample.dirY * hh)
                val leadColor = if (isDarkKey) Color.White else tint
                drawRect(
                    brush = Brush.linearGradient(
                        0.0f to tint.copy(alpha = sheenAlpha * 0.85f),
                        0.45f to leadColor.copy(alpha = sheenAlpha * 0.45f),
                        1.0f to Color.Transparent,
                        start = sweepStart,
                        end = sweepEnd,
                    )
                )
            }
            if (c > 0.04f) {
                val rimAlpha = (c * 0.36f * intensity).coerceIn(0f, 0.48f)
                drawOutline(
                    outline = outline,
                    color = (if (isDarkKey) Color.White else tint).copy(alpha = rimAlpha),
                    style = Stroke(width = 1.dp.toPx()),
                )
            }
        }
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
    val hasCustomBackdrop = config.cardBackdropType != com.serenetype.keyboard.data.BottomBackdropType.NONE
    val hasAgslBackdrop = isBackdropLayer && hasCustomBackdrop && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU
    val isDarkSurface = palette.keyBackground.luminance() < 0.48f

    Canvas(modifier = modifier) {
        if (!controller.hasActivePulses) return@Canvas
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
            val easeOut = 1f - (1f - t).pow(2.35f)
            val fade = (1f - t).pow(1.45f)
            val cx = p.rootX - origin.x
            val cy = p.rootY - origin.y

            if (cx < -240f || cx > size.width + 240f || cy < -240f || cy > size.height + 240f) {
                continue
            }

            val baseColor = resolveTapEffectColor(colorMode, accentBase, p.seed)
            val center = Offset(cx, cy)

            if (isBackdropLayer) {
                // When AGSL shader is already distorting & lighting the backdrop, keep canvas subtle.
                // When backdrop is NONE or API < 33, paint rich multi-layered caustic glow in key gaps.
                val scaleDown = if (hasAgslBackdrop) 0.35f else 1.0f
                val bgRadius = when (style) {
                    KeyTapEffectStyle.RIPPLE, KeyTapEffectStyle.LIQUID -> 14.dp.toPx() + 185.dp.toPx() * easeOut
                    KeyTapEffectStyle.GLOW -> 24.dp.toPx() + 125.dp.toPx() * easeOut
                    KeyTapEffectStyle.PARTICLES -> 18.dp.toPx() + 85.dp.toPx() * easeOut
                }
                val bgAlpha = (0.44f * fade * intensity * scaleDown).coerceIn(0f, 0.72f)
                val blend = if (isDarkSurface) BlendMode.Plus else BlendMode.SrcOver

                if (style == KeyTapEffectStyle.RIPPLE || style == KeyTapEffectStyle.LIQUID) {
                    val bandRatio = (26.dp.toPx() / bgRadius.coerceAtLeast(1f)).coerceIn(0.08f, 0.38f)
                    val innerStop = (1f - bandRatio * 1.6f).coerceAtLeast(0f)
                    val crestStop = (1f - bandRatio * 0.55f).coerceIn(innerStop + 0.01f, 0.96f)
                    drawCircle(
                        brush = Brush.radialGradient(
                            0.0f to baseColor.copy(alpha = bgAlpha * 0.18f),
                            innerStop to Color.Transparent,
                            crestStop to baseColor.copy(alpha = bgAlpha),
                            1.0f to Color.Transparent,
                            center = center,
                            radius = bgRadius,
                        ),
                        radius = bgRadius,
                        center = center,
                        blendMode = blend,
                    )
                } else {
                    drawCircle(
                        brush = Brush.radialGradient(
                            0.0f to baseColor.copy(alpha = bgAlpha),
                            0.45f to baseColor.copy(alpha = bgAlpha * 0.42f),
                            1.0f to Color.Transparent,
                            center = center,
                            radius = bgRadius,
                        ),
                        radius = bgRadius,
                        center = center,
                        blendMode = blend,
                    )
                }
            } else {
                val blend = if (isDarkSurface) BlendMode.Plus else BlendMode.SrcOver
                when (style) {
                    KeyTapEffectStyle.RIPPLE -> {
                        val r = 12.dp.toPx() + 168.dp.toPx() * easeOut
                        val bandW = 24.dp.toPx()
                        val innerStop = ((r - bandW * 1.45f) / r).coerceIn(0f, 0.90f)
                        val crestStop = ((r - bandW * 0.45f) / r).coerceIn(innerStop + 0.02f, 0.97f)
                        val crestAlpha = (0.34f * fade * intensity).coerceIn(0f, 0.52f)
                        drawCircle(
                            brush = Brush.radialGradient(
                                0.0f to Color.Transparent,
                                innerStop to Color.Transparent,
                                crestStop to baseColor.copy(alpha = crestAlpha),
                                1.0f to Color.Transparent,
                                center = center,
                                radius = r,
                            ),
                            radius = r,
                            center = center,
                            blendMode = blend,
                        )
                        // Thin specular water meniscus along the leading crest
                        val meniscusAlpha = (0.28f * fade * intensity).coerceIn(0f, 0.45f)
                        drawCircle(
                            color = (if (isDarkSurface) Color.White else baseColor).copy(alpha = meniscusAlpha),
                            radius = (r - bandW * 0.35f).coerceAtLeast(4f),
                            center = center,
                            style = Stroke(width = 1.15.dp.toPx()),
                            blendMode = blend,
                        )
                        // Trailing secondary echo ripple
                        if (t > 0.12f) {
                            val t2 = ((t - 0.12f) / 0.88f).coerceIn(0f, 1f)
                            val ease2 = 1f - (1f - t2).pow(2.3f)
                            val fade2 = (1f - t2).pow(1.6f)
                            val r2 = 8.dp.toPx() + 125.dp.toPx() * ease2
                            drawCircle(
                                color = baseColor.copy(alpha = (0.18f * fade2 * intensity).coerceIn(0f, 0.32f)),
                                radius = r2,
                                center = center,
                                style = Stroke(width = 1.6.dp.toPx()),
                                blendMode = blend,
                            )
                        }
                    }

                    KeyTapEffectStyle.LIQUID -> {
                        val r = 14.dp.toPx() + 155.dp.toPx() * easeOut
                        val bandW = 28.dp.toPx()
                        val innerStop = ((r - bandW * 1.5f) / r).coerceIn(0f, 0.88f)
                        val crestStop = ((r - bandW * 0.42f) / r).coerceIn(innerStop + 0.02f, 0.96f)
                        drawCircle(
                            brush = Brush.radialGradient(
                                0.0f to Color.Transparent,
                                innerStop to baseColor.copy(alpha = 0.06f * fade * intensity),
                                crestStop to Color.White.copy(alpha = 0.30f * fade * intensity),
                                1.0f to Color.Transparent,
                                center = center,
                                radius = r,
                            ),
                            radius = r,
                            center = center,
                            blendMode = blend,
                        )
                    }

                    KeyTapEffectStyle.GLOW -> {
                        val r = 20.dp.toPx() + 72.dp.toPx() * easeOut
                        val coreAlpha = (0.36f * fade * intensity).coerceIn(0f, 0.55f)
                        drawCircle(
                            brush = Brush.radialGradient(
                                0.0f to Color.White.copy(alpha = coreAlpha * 0.55f),
                                0.28f to baseColor.copy(alpha = coreAlpha),
                                0.68f to baseColor.copy(alpha = coreAlpha * 0.25f),
                                1.0f to Color.Transparent,
                                center = center,
                                radius = r,
                            ),
                            radius = r,
                            center = center,
                            blendMode = blend,
                        )
                    }

                    KeyTapEffectStyle.PARTICLES -> {
                        val count = 12
                        val maxDist = 54.dp.toPx() * (0.75f + 0.45f * intensity)
                        val goldenAngle = 2.3999632f
                        val baseAngle = ((p.seed and 0xFF) / 255f) * (2f * PI.toFloat())
                        for (k in 0 until count) {
                            val angle = baseAngle + k * goldenAngle
                            val speedMul = 0.65f + ((k * 37 + (p.seed ushr 3)) and 0x7) / 11f
                            val dist = maxDist * easeOut * speedMul
                            val tailDist = (dist - 10.dp.toPx() * (1f - t * 0.5f) * speedMul).coerceAtLeast(0f)
                            val grav = t * t * 14.dp.toPx()
                            val head = Offset(
                                cx + cos(angle) * dist,
                                cy + sin(angle) * dist + grav,
                            )
                            val tail = Offset(
                                cx + cos(angle) * tailDist,
                                cy + sin(angle) * tailDist + grav * 0.72f,
                            )
                            val pColor = if (colorMode == KeyTapEffectColorMode.PRISM) {
                                Color.hsv(((k * 32f + ((p.seed and 0xFF) * 1.4f)) % 360f), 0.72f, 1.0f)
                            } else {
                                baseColor
                            }
                            val strokeW = (2.8.dp.toPx() * (1f - t * 0.55f)).coerceAtLeast(0.9f)
                            drawLine(
                                color = pColor.copy(alpha = (0.72f * fade * intensity).coerceIn(0f, 0.92f)),
                                start = tail,
                                end = head,
                                strokeWidth = strokeW,
                                cap = StrokeCap.Round,
                                blendMode = blend,
                            )
                        }
                    }
                }
            }
        }
    }
}
