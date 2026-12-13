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
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.serenetype.keyboard.data.AnimationPreset
import com.serenetype.keyboard.data.BottomBackdropType
import com.serenetype.keyboard.data.KeyTapEffectColorMode
import com.serenetype.keyboard.data.KeyTapEffectStyle
import com.serenetype.keyboard.data.KeyboardConfig
import com.serenetype.keyboard.theme.KeyboardPalette
import com.serenetype.keyboard.theme.TapWaveBackdropShaderController
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

internal class TapEffectPulse {
    var active: Boolean = false
    var rootX: Float = 0f
    var rootY: Float = 0f
    var ageSec: Float = 0f
    var durationSec: Float = 0.78f
    var seed: Int = 0
}

internal class WaveReactionSample {
    var signedHeight: Float = 0f
    var crest: Float = 0f
    var glow: Float = 0f
    var dirX: Float = 0f
    var dirY: Float = -1f
    var colorSeed: Int = 0
}

private fun localizedMaxRadiusDp(style: KeyTapEffectStyle, intensity: Float): Float {
    val norm = ((intensity.coerceIn(0.25f, 1.0f) - 0.25f) / 0.75f).coerceIn(0f, 1f)
    return when (style) {
        KeyTapEffectStyle.RIPPLE -> 46f + 60f * norm
        KeyTapEffectStyle.LIQUID -> 48f + 54f * norm
        KeyTapEffectStyle.GLOW -> 36f + 44f * norm
        KeyTapEffectStyle.PARTICLES -> 28f + 24f * norm
    }
}

private fun styleDurationSec(style: KeyTapEffectStyle): Float = when (style) {
    KeyTapEffectStyle.RIPPLE -> 0.78f
    KeyTapEffectStyle.LIQUID -> 0.74f
    KeyTapEffectStyle.GLOW -> 0.56f
    KeyTapEffectStyle.PARTICLES -> 0.46f
}

private fun smoothPulseEnvelope(t: Float): Float {
    val attack = (t / 0.06f).coerceIn(0f, 1f)
    val smoothAttack = attack * attack * (3f - 2f * attack)
    val decay = (1f - t).coerceIn(0f, 1f).pow(1.45f)
    return smoothAttack * decay
}

@Stable
internal class KeyTapEffectController {
    val pulses: Array<TapEffectPulse> = Array(16) { TapEffectPulse() }
    private var nextIndex: Int = 0

    var hasActivePulses by mutableStateOf(false)
        private set

    var activePulseCount: Int = 0
        private set

    var frameTick by mutableLongStateOf(0L)
        private set

    var lastTapRootX by mutableFloatStateOf(-1f)
        private set

    var lastTapRootY by mutableFloatStateOf(-1f)
        private set

    var backdropImpulse by mutableFloatStateOf(0f)
        private set

    fun emitTap(rootX: Float, rootY: Float, durationSec: Float = 0.78f) {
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
        var count = 0
        for (i in pulses.indices) if (pulses[i].active) count++
        activePulseCount = count
        hasActivePulses = true
        frameTick++
    }

    fun clear() {
        for (i in pulses.indices) {
            pulses[i].active = false
        }
        activePulseCount = 0
        backdropImpulse = 0f
        hasActivePulses = false
        frameTick++
    }

    fun step(dtSec: Float) {
        var count = 0
        for (i in pulses.indices) {
            val p = pulses[i]
            if (!p.active) continue
            p.ageSec += dtSec
            if (p.ageSec >= p.durationSec) {
                p.active = false
            } else {
                count++
            }
        }
        activePulseCount = count
        if (backdropImpulse > 0f) {
            backdropImpulse = (backdropImpulse - dtSec * 2.2f).coerceAtLeast(0f)
        }
        hasActivePulses = count > 0 || backdropImpulse > 0.002f
        frameTick++
    }

    fun crowdDamping(): Float = 1f / sqrt(activePulseCount.coerceAtLeast(1).toFloat())

    /**
     * Fills up to 6 newest active waves in card-local coordinates for the AGSL backdrop shader.
     * Each slot is [localX, localY, radiusPx, strength].
     */
    fun fillBackdropWaves(
        originX: Float,
        originY: Float,
        density: Float,
        style: KeyTapEffectStyle,
        intensity: Float,
        outWaves: Array<FloatArray>,
    ) {
        for (s in 0 until 6) outWaves[s][3] = 0f
        if (!hasActivePulses) return

        val maxRadiusPx = localizedMaxRadiusDp(style, intensity) * density
        val dur = styleDurationSec(style)
        val crowd = crowdDamping()

        var slot = 0
        for (offset in 1..pulses.size) {
            val idx = (nextIndex - offset + pulses.size) % pulses.size
            val p = pulses[idx]
            if (!p.active) continue
            val t = (p.ageSec / dur).coerceIn(0f, 1f)
            if (t >= 1f) continue
            val ease = 1f - (1f - t).pow(1.75f)
            val env = smoothPulseEnvelope(t) * crowd
            val rad = (8f * density) + maxRadiusPx * ease
            val target = outWaves[slot]
            target[0] = p.rootX - originX
            target[1] = p.rootY - originY
            target[2] = rad
            target[3] = env
            slot++
            if (slot >= 6) break
        }
    }

    /**
     * Samples signed-height wave interference at a button's root-space center so neighboring
     * buttons subtly float/bob on the water surface and catch soft directional light.
     */
    fun sampleWaveAt(
        rootX: Float,
        rootY: Float,
        density: Float,
        style: KeyTapEffectStyle,
        intensity: Float,
        out: WaveReactionSample,
    ) {
        out.signedHeight = 0f
        out.crest = 0f
        out.glow = 0f
        out.dirX = 0f
        out.dirY = -1f
        out.colorSeed = 0
        if (!hasActivePulses) return

        val maxRadiusPx = localizedMaxRadiusDp(style, intensity) * density
        val bandPx = when (style) {
            KeyTapEffectStyle.RIPPLE -> 17f * density
            KeyTapEffectStyle.LIQUID -> 21f * density
            KeyTapEffectStyle.GLOW -> 30f * density
            KeyTapEffectStyle.PARTICLES -> 15f * density
        }
        val dur = styleDurationSec(style)
        val crowd = crowdDamping()

        var sumHeight = 0f
        var sumEnergy = 0f
        var sumGlow = 0f
        var bestWeight = 0f
        var sumDirX = 0f
        var sumDirY = 0f

        for (i in pulses.indices) {
            val p = pulses[i]
            if (!p.active) continue
            val dx = rootX - p.rootX
            val dy = rootY - p.rootY
            val dist = hypot(dx, dy)
            if (dist > maxRadiusPx + bandPx * 2.5f) continue

            val t = (p.ageSec / dur).coerceIn(0f, 1f)
            if (t >= 1f) continue
            val ease = 1f - (1f - t).pow(1.75f)
            val fade = smoothPulseEnvelope(t) * crowd
            val waveR = (8f * density) + maxRadiusPx * ease

            val h: Float
            val e: Float
            val g: Float
            when (style) {
                KeyTapEffectStyle.RIPPLE -> {
                    val dr = dist - waveR
                    val env = exp(-(dr * dr) / (2f * bandPx * bandPx))
                    val osc = cos(dr * (2.6f / bandPx))
                    h = osc * env * fade
                    e = env * fade
                    g = env * fade * 0.55f
                }
                KeyTapEffectStyle.LIQUID -> {
                    val dr = dist - waveR
                    val env = exp(-(dr * dr) / (2f * bandPx * bandPx))
                    h = env * fade
                    e = env * fade
                    g = env * fade * 0.65f
                }
                KeyTapEffectStyle.GLOW -> {
                    val norm = dist / waveR.coerceAtLeast(1f)
                    val bloom = exp(-norm * norm * 2.5f) * fade
                    h = bloom * 0.45f
                    e = bloom * 0.55f
                    g = bloom
                }
                KeyTapEffectStyle.PARTICLES -> {
                    val dr = dist - waveR
                    val env = exp(-(dr * dr) / (2f * bandPx * bandPx))
                    h = env * fade * 0.35f
                    e = env * fade * 0.40f
                    g = env * fade * 0.35f
                }
            }

            if (abs(h) > 0.004f || e > 0.004f || g > 0.004f) {
                sumHeight += h
                sumEnergy += e
                sumGlow += g
                val invD = if (dist > 1f) 1f / dist else 0f
                val w = maxOf(abs(h), g)
                sumDirX += dx * invD * w
                sumDirY += dy * invD * w
                if (w > bestWeight) {
                    bestWeight = w
                    out.colorSeed = p.seed
                }
            }
        }

        // Soft saturation so rapid typing never flickers or blows out
        out.signedHeight = sumHeight / (1f + abs(sumHeight) * 0.85f)
        out.crest = sumEnergy / (1f + sumEnergy * 0.90f)
        out.glow = sumGlow / (1f + sumGlow * 0.90f)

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
        Color.hsv(hue, 0.62f, 1.0f)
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
    val waves = remember { Array(6) { FloatArray(4) } }

    return Modifier.graphicsLayer {
        if (!controller.hasActivePulses) return@graphicsLayer
        controller.frameTick
        val origin = cardRootOriginProvider()
        controller.fillBackdropWaves(
            originX = origin.x,
            originY = origin.y,
            density = density,
            style = config.keyTapEffectStyle,
            intensity = config.keyTapEffectIntensity,
            outWaves = waves,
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
            seed = waves[0][0].toInt() xor waves[0][1].toInt(),
        )
        val normInt = ((config.keyTapEffectIntensity.coerceIn(0.25f, 1.0f) - 0.25f) / 0.75f).coerceIn(0f, 1f)
        val bandDp = 14f + 8f * normInt
        val effect = shaderController.buildRenderEffect(
            size = size,
            waves = waves,
            styleMode = styleMode,
            intensity = config.keyTapEffectIntensity,
            isDark = isDark,
            tintColor = tintColor,
            bandWidthPx = bandDp * density,
        )
        if (effect != null) {
            renderEffect = effect.asComposeRenderEffect()
        }
    }
}

/**
 * Makes any Compose button/key physically and optically react when an expanding tap wave
 * passes across it (signed wave bobbing + soft-clamped directional sheen, zero flicker).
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
                intensity = config.keyTapEffectIntensity,
                out = sample,
            )
            if (abs(sample.signedHeight) > 0.01f) {
                val lift = sample.signedHeight * 0.022f * config.keyTapEffectIntensity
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
                intensity = config.keyTapEffectIntensity,
                out = sample,
            )
            val c = sample.crest
            val g = sample.glow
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
                val sheenAlpha = ((c * 0.13f + g * 0.09f) * intensity).coerceIn(0f, 0.22f)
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
    val hasCustomBackdrop = config.cardBackdropType != BottomBackdropType.NONE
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
        val maxRadiusPx = localizedMaxRadiusDp(style, intensity).dp.toPx()
        val dur = styleDurationSec(style)
        val crowd = controller.crowdDamping()
        val blend = if (isDarkSurface) BlendMode.Plus else BlendMode.SrcOver

        for (i in controller.pulses.indices) {
            val p = controller.pulses[i]
            if (!p.active) continue

            val t = (p.ageSec / dur).coerceIn(0f, 1f)
            if (t >= 1f) continue
            val easeOut = 1f - (1f - t).pow(1.75f)
            val fade = smoothPulseEnvelope(t) * crowd
            val cx = p.rootX - origin.x
            val cy = p.rootY - origin.y

            if (cx < -160f || cx > size.width + 160f || cy < -160f || cy > size.height + 160f) {
                continue
            }

            val baseColor = resolveTapEffectColor(colorMode, accentBase, p.seed)
            val center = Offset(cx, cy)

            if (isBackdropLayer) {
                // Soft localized illumination in key gaps (kept subtle when AGSL shader is active)
                val scaleDown = if (hasAgslBackdrop) 0.22f else 0.72f
                val bgRadius = 10.dp.toPx() + maxRadiusPx * easeOut
                val bgAlpha = (0.28f * fade * intensity * scaleDown).coerceIn(0f, 0.34f)
                if (bgAlpha <= 0.005f) continue

                if (style == KeyTapEffectStyle.RIPPLE || style == KeyTapEffectStyle.LIQUID) {
                    val bandRatio = (18.dp.toPx() / bgRadius.coerceAtLeast(1f)).coerceIn(0.12f, 0.42f)
                    val innerStop = (1f - bandRatio * 1.5f).coerceAtLeast(0f)
                    val crestStop = (1f - bandRatio * 0.45f).coerceIn(innerStop + 0.01f, 0.96f)
                    drawCircle(
                        brush = Brush.radialGradient(
                            0.0f to Color.Transparent,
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
                            0.45f to baseColor.copy(alpha = bgAlpha * 0.40f),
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
                // Foreground layer: NO cheap 2D circles over keys!
                // Only ultra-subtle caustic shimmer (or delicate micro-sparks for PARTICLES).
                when (style) {
                    KeyTapEffectStyle.RIPPLE, KeyTapEffectStyle.LIQUID -> {
                        val shimmerScale = if (hasCustomBackdrop) 0.45f else 0.85f
                        val r = 10.dp.toPx() + maxRadiusPx * easeOut
                        val bandW = 16.dp.toPx()
                        val innerStop = ((r - bandW * 1.5f) / r).coerceIn(0f, 0.86f)
                        val crestStop = ((r - bandW * 0.42f) / r).coerceIn(innerStop + 0.02f, 0.96f)
                        val crestAlpha = (0.14f * fade * intensity * shimmerScale).coerceIn(0f, 0.16f)
                        if (crestAlpha > 0.005f) {
                            drawCircle(
                                brush = Brush.radialGradient(
                                    0.0f to Color.Transparent,
                                    innerStop to Color.Transparent,
                                    crestStop to (if (isDarkSurface) Color.White else baseColor).copy(alpha = crestAlpha),
                                    1.0f to Color.Transparent,
                                    center = center,
                                    radius = r,
                                ),
                                radius = r,
                                center = center,
                                blendMode = blend,
                            )
                        }
                    }

                    KeyTapEffectStyle.GLOW -> {
                        // Glow stays behind the keys in isBackdropLayer so it never washes out labels
                    }

                    KeyTapEffectStyle.PARTICLES -> {
                        val count = 8
                        val goldenAngle = 2.3999632f
                        val baseAngle = ((p.seed and 0xFF) / 255f) * (2f * PI.toFloat())
                        for (k in 0 until count) {
                            val angle = baseAngle + k * goldenAngle
                            val speedMul = 0.65f + ((k * 37 + (p.seed ushr 3)) and 0x7) / 12f
                            val dist = maxRadiusPx * easeOut * speedMul
                            val tailDist = (dist - 7.dp.toPx() * (1f - t * 0.55f) * speedMul).coerceAtLeast(0f)
                            val grav = t * t * 9.dp.toPx()
                            val head = Offset(
                                cx + cos(angle) * dist,
                                cy + sin(angle) * dist + grav,
                            )
                            val tail = Offset(
                                cx + cos(angle) * tailDist,
                                cy + sin(angle) * tailDist + grav * 0.72f,
                            )
                            val pColor = if (colorMode == KeyTapEffectColorMode.PRISM) {
                                Color.hsv(((k * 42f + ((p.seed and 0xFF) * 1.4f)) % 360f), 0.65f, 1.0f)
                            } else {
                                baseColor
                            }
                            val strokeW = (2.0.dp.toPx() * (1f - t * 0.55f)).coerceAtLeast(0.75f)
                            drawLine(
                                color = pColor.copy(alpha = (0.50f * fade * intensity).coerceIn(0f, 0.55f)),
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
