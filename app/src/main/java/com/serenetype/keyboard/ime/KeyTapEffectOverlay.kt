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
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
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

internal class SparkParticle {
    var xDp: Float = 0f
    var yDp: Float = 0f
    var vxDp: Float = 0f
    var vyDp: Float = 0f
    var lifeRatio: Float = 1f
    var sizeMul: Float = 1f
    var curlSign: Float = 1f
}

internal class TapEffectPulse {
    var active: Boolean = false
    var rootX: Float = 0f
    var rootY: Float = 0f
    var ageSec: Float = 0f
    var durationSec: Float = 0.78f
    var seed: Int = 0
    val sparks: Array<SparkParticle> = Array(14) { SparkParticle() }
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
        KeyTapEffectStyle.GLOW -> 44f + 46f * norm
        KeyTapEffectStyle.PARTICLES -> 46f + 42f * norm
    }
}

private fun styleDurationSec(style: KeyTapEffectStyle): Float = when (style) {
    KeyTapEffectStyle.RIPPLE -> 0.78f
    KeyTapEffectStyle.LIQUID -> 0.74f
    KeyTapEffectStyle.GLOW -> 0.62f
    KeyTapEffectStyle.PARTICLES -> 0.58f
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

    var defaultDurationSec: Float = 0.78f

    fun emitTap(rootX: Float, rootY: Float, durationSec: Float = defaultDurationSec) {
        if (!rootX.isFinite() || !rootY.isFinite()) return
        val p = pulses[nextIndex]
        p.active = true
        p.rootX = rootX
        p.rootY = rootY
        p.ageSec = 0f
        p.durationSec = durationSec
        p.seed = (rootX.toInt() * 73856093) xor (rootY.toInt() * 19349663) xor (nextIndex * 83492791)
        val twoPi = 2f * PI.toFloat()
        val baseAngle = ((p.seed and 0xFF) / 255f) * twoPi
        val sector = twoPi / p.sparks.size
        var rng = p.seed xor 0x517CC1B7
        for (s in p.sparks.indices) {
            rng = rng * 1664525 + 1013904223
            val j1 = ((rng ushr 16) and 0xFF) / 255f
            rng = rng * 1664525 + 1013904223
            val j2 = ((rng ushr 16) and 0xFF) / 255f
            rng = rng * 1664525 + 1013904223
            val j3 = ((rng ushr 16) and 0xFF) / 255f
            val angle = baseAngle + s * sector + (j1 - 0.5f) * sector * 0.72f
            val speed = 135f + j2 * 115f
            val sp = p.sparks[s]
            sp.xDp = cos(angle) * 4f
            sp.yDp = sin(angle) * 4f
            sp.vxDp = cos(angle) * speed
            sp.vyDp = sin(angle) * speed - 26f
            sp.lifeRatio = 0.70f + j3 * 0.30f
            sp.sizeMul = 0.80f + j2 * 0.55f
            sp.curlSign = if ((s and 1) == 0) 1f else -1f
        }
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
        val drag = exp(-3.8f * dtSec)
        val gravDp = 210f * dtSec
        for (i in pulses.indices) {
            val p = pulses[i]
            if (!p.active) continue
            p.ageSec += dtSec
            if (p.ageSec >= p.durationSec) {
                p.active = false
            } else {
                for (s in p.sparks.indices) {
                    val sp = p.sparks[s]
                    val speed = hypot(sp.vxDp, sp.vyDp)
                    if (speed > 1f) {
                        val curl = sin(p.ageSec * 12f + s * 1.3f) * 55f * sp.curlSign * dtSec
                        sp.vxDp += (-sp.vyDp / speed) * curl
                        sp.vyDp += (sp.vxDp / speed) * curl
                    }
                    sp.vxDp *= drag
                    sp.vyDp = sp.vyDp * drag + gravDp
                    sp.xDp += sp.vxDp * dtSec
                    sp.yDp += sp.vyDp * dtSec
                }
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
                    val bloom = exp(-norm * norm * 2.2f) * fade
                    h = bloom * 0.55f
                    e = bloom * 0.72f
                    g = bloom * 1.15f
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
    controller.defaultDurationSec = styleDurationSec(config.keyTapEffectStyle)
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
        if (!controller.hasActivePulses) {
            renderEffect = null
            return@graphicsLayer
        }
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
        renderEffect = effect?.asComposeRenderEffect()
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
                val sheenAlpha = ((c * 0.13f + g * 0.09f) * intensity * 0.65f).coerceIn(0f, 0.18f)
                drawRect(color = tint.copy(alpha = sheenAlpha))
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
    val accentBase = palette.accent

    val brushCache = remember(accentBase) {
        fun ringBrush(c: Color): Brush = Brush.radialGradient(
            0.0f to Color.Transparent,
            0.54f to Color.Transparent,
            0.84f to c,
            1.0f to Color.Transparent,
            center = Offset.Zero,
            radius = 1f,
        )
        fun glowBrush(c: Color): Brush = Brush.radialGradient(
            0.0f to c,
            0.45f to c.copy(alpha = 0.40f),
            1.0f to Color.Transparent,
            center = Offset.Zero,
            radius = 1f,
        )
        val iceColor = Color(0xFF9AD8FF)
        val prismColors = Array(12) { idx -> Color.hsv(idx * 30f, 0.62f, 1.0f) }
        TapEffectBrushCache(
            accentRing = ringBrush(accentBase),
            accentGlow = glowBrush(accentBase),
            iceRing = ringBrush(iceColor),
            iceGlow = glowBrush(iceColor),
            whiteRing = ringBrush(Color.White),
            prismRings = Array(12) { idx -> ringBrush(prismColors[idx]) },
            prismGlows = Array(12) { idx -> glowBrush(prismColors[idx]) },
            prismColors = prismColors,
            accentCore = lerp(accentBase, Color.White, 0.45f),
            iceCore = lerp(iceColor, Color.White, 0.45f),
            prismCores = Array(12) { idx -> lerp(prismColors[idx], Color.White, 0.45f) },
        )
    }

    Canvas(
        modifier = modifier.graphicsLayer {
            compositingStrategy = if (controller.hasActivePulses) {
                CompositingStrategy.Offscreen
            } else {
                CompositingStrategy.Auto
            }
        }
    ) {
        if (!controller.hasActivePulses) return@Canvas
        controller.frameTick
        val origin = cardRootOriginProvider()
        val intensity = config.keyTapEffectIntensity.coerceIn(0.25f, 1.0f)
        val style = config.keyTapEffectStyle
        val colorMode = config.keyTapEffectColorMode
        val maxRadiusPx = localizedMaxRadiusDp(style, intensity).dp.toPx()
        val dur = styleDurationSec(style)
        val crowd = controller.crowdDamping()
        val blend = if (isDarkSurface) BlendMode.Screen else BlendMode.SrcOver
        val minRad = 10.dp.toPx()
        val glowMinRad = 18.dp.toPx()
        val fgGlowMinRad = 16.dp.toPx()
        val fgGlowExpand = 22.dp.toPx()
        val flashRad = 18.dp.toPx()
        val sparkHaloStroke = 3.8.dp.toPx()
        val sparkCoreStroke = 1.5.dp.toPx()
        val sparkTipRad = 1.25.dp.toPx()
        val scaleByIntensity = 0.62f + 0.48f * intensity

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

            val prismIdx = ((p.seed ushr 4) and 0xFF) % 12

            if (isBackdropLayer) {
                val isGlow = style == KeyTapEffectStyle.GLOW
                val scaleDown = when {
                    isGlow && hasAgslBackdrop -> 0.62f
                    isGlow -> 0.95f
                    hasAgslBackdrop -> 0.22f
                    else -> 0.72f
                }
                val bgRadius = if (isGlow) {
                    glowMinRad + maxRadiusPx * (0.35f + 0.65f * easeOut)
                } else {
                    minRad + maxRadiusPx * easeOut
                }
                val baseAlpha = if (isGlow) 0.62f else 0.28f
                val bgAlpha = (baseAlpha * fade * intensity * scaleDown).coerceIn(0f, 0.68f)
                if (bgAlpha <= 0.005f) continue

                val isRing = style == KeyTapEffectStyle.RIPPLE || style == KeyTapEffectStyle.LIQUID
                val unitBrush = when (colorMode) {
                    KeyTapEffectColorMode.ACCENT -> if (isRing) brushCache.accentRing else brushCache.accentGlow
                    KeyTapEffectColorMode.ICE -> if (isRing) brushCache.iceRing else brushCache.iceGlow
                    KeyTapEffectColorMode.PRISM -> if (isRing) brushCache.prismRings[prismIdx] else brushCache.prismGlows[prismIdx]
                }
                translate(left = cx, top = cy) {
                    scale(scaleX = bgRadius, scaleY = bgRadius, pivot = Offset.Zero) {
                        drawCircle(
                            brush = unitBrush,
                            radius = 1f,
                            center = Offset.Zero,
                            alpha = bgAlpha,
                            blendMode = blend,
                        )
                    }
                }
            } else {
                when (style) {
                    KeyTapEffectStyle.RIPPLE, KeyTapEffectStyle.LIQUID -> {
                        val shimmerScale = if (hasCustomBackdrop) 0.45f else 0.85f
                        val r = minRad + maxRadiusPx * easeOut
                        val crestAlpha = (0.14f * fade * intensity * shimmerScale).coerceIn(0f, 0.16f)
                        if (crestAlpha > 0.005f) {
                            val unitBrush = if (isDarkSurface) {
                                brushCache.whiteRing
                            } else when (colorMode) {
                                KeyTapEffectColorMode.ACCENT -> brushCache.accentRing
                                KeyTapEffectColorMode.ICE -> brushCache.iceRing
                                KeyTapEffectColorMode.PRISM -> brushCache.prismRings[prismIdx]
                            }
                            translate(left = cx, top = cy) {
                                scale(scaleX = r, scaleY = r, pivot = Offset.Zero) {
                                    drawCircle(
                                        brush = unitBrush,
                                        radius = 1f,
                                        center = Offset.Zero,
                                        alpha = crestAlpha,
                                        blendMode = blend,
                                    )
                                }
                            }
                        }
                    }

                    KeyTapEffectStyle.GLOW -> {
                        val fgRadius = fgGlowMinRad + fgGlowExpand * easeOut
                        val fgAlpha = ((if (isDarkSurface) 0.24f else 0.15f) * fade * intensity).coerceIn(0f, 0.26f)
                        if (fgAlpha > 0.005f) {
                            val unitBrush = when (colorMode) {
                                KeyTapEffectColorMode.ACCENT -> brushCache.accentGlow
                                KeyTapEffectColorMode.ICE -> brushCache.iceGlow
                                KeyTapEffectColorMode.PRISM -> brushCache.prismGlows[prismIdx]
                            }
                            translate(left = cx, top = cy) {
                                scale(scaleX = fgRadius, scaleY = fgRadius, pivot = Offset.Zero) {
                                    drawCircle(
                                        brush = unitBrush,
                                        radius = 1f,
                                        center = Offset.Zero,
                                        alpha = fgAlpha,
                                        blendMode = blend,
                                    )
                                }
                            }
                        }
                    }

                    KeyTapEffectStyle.PARTICLES -> {
                        if (t < 0.22f) {
                            val flashAlpha = ((1f - t / 0.22f) * 0.42f * intensity * crowd).coerceIn(0f, 0.45f)
                            val flashBrush = when (colorMode) {
                                KeyTapEffectColorMode.ACCENT -> brushCache.accentGlow
                                KeyTapEffectColorMode.ICE -> brushCache.iceGlow
                                KeyTapEffectColorMode.PRISM -> brushCache.prismGlows[prismIdx]
                            }
                            translate(left = cx, top = cy) {
                                scale(scaleX = flashRad, scaleY = flashRad, pivot = Offset.Zero) {
                                    drawCircle(
                                        brush = flashBrush,
                                        radius = 1f,
                                        center = Offset.Zero,
                                        alpha = flashAlpha,
                                        blendMode = blend,
                                    )
                                }
                            }
                        }
                        val baseColor = when (colorMode) {
                            KeyTapEffectColorMode.ACCENT -> accentBase
                            KeyTapEffectColorMode.ICE -> Color(0xFF9AD8FF)
                            KeyTapEffectColorMode.PRISM -> brushCache.prismColors[prismIdx]
                        }
                        val fixedCoreColor = when (colorMode) {
                            KeyTapEffectColorMode.ACCENT -> brushCache.accentCore
                            KeyTapEffectColorMode.ICE -> brushCache.iceCore
                            KeyTapEffectColorMode.PRISM -> Color.White
                        }
                        for (k in p.sparks.indices) {
                            val sp = p.sparks[k]
                            val localT = (t / sp.lifeRatio).coerceIn(0f, 1f)
                            if (localT >= 1f) continue
                            val lifeFade = (1f - localT).pow(1.35f) * crowd
                            val haloAlpha = (0.38f * lifeFade * intensity).coerceIn(0f, 0.45f)
                            val coreAlpha = (0.92f * lifeFade * intensity).coerceIn(0f, 0.96f)
                            if (coreAlpha <= 0.01f) continue

                            val headX = cx + sp.xDp * density * scaleByIntensity
                            val headY = cy + sp.yDp * density * scaleByIntensity
                            val tailX = headX - sp.vxDp * density * scaleByIntensity * 0.028f
                            val tailY = headY - sp.vyDp * density * scaleByIntensity * 0.028f
                            val head = Offset(headX, headY)
                            val tail = Offset(tailX, tailY)
                            val pColor = if (colorMode == KeyTapEffectColorMode.PRISM) {
                                brushCache.prismColors[(prismIdx + k) % 12]
                            } else {
                                baseColor
                            }
                            val coreColor = if (colorMode == KeyTapEffectColorMode.PRISM) {
                                brushCache.prismCores[(prismIdx + k) % 12]
                            } else {
                                fixedCoreColor
                            }
                            val shrink = (1f - localT * 0.45f) * sp.sizeMul
                            drawLine(
                                color = pColor.copy(alpha = haloAlpha),
                                start = tail,
                                end = head,
                                strokeWidth = (sparkHaloStroke * shrink).coerceAtLeast(1.2f),
                                cap = StrokeCap.Round,
                                blendMode = blend,
                            )
                            drawLine(
                                color = coreColor.copy(alpha = coreAlpha),
                                start = tail,
                                end = head,
                                strokeWidth = (sparkCoreStroke * shrink).coerceAtLeast(0.75f),
                                cap = StrokeCap.Round,
                                blendMode = blend,
                            )
                            drawCircle(
                                color = Color.White.copy(alpha = (coreAlpha * 0.85f).coerceIn(0f, 0.9f)),
                                radius = (sparkTipRad * shrink).coerceAtLeast(0.6f),
                                center = head,
                                blendMode = blend,
                            )
                        }
                    }
                }
            }
        }
    }
}

private class TapEffectBrushCache(
    val accentRing: Brush,
    val accentGlow: Brush,
    val iceRing: Brush,
    val iceGlow: Brush,
    val whiteRing: Brush,
    val prismRings: Array<Brush>,
    val prismGlows: Array<Brush>,
    val prismColors: Array<Color>,
    val accentCore: Color,
    val iceCore: Color,
    val prismCores: Array<Color>,
)
