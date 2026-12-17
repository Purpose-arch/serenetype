package com.serenetype.keyboard.ime

import android.os.Build
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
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
import com.serenetype.keyboard.theme.LocalRenderQualityPolicy
import com.serenetype.keyboard.theme.RenderQualityTier
import com.serenetype.keyboard.theme.TapWaveBackdropShaderController
import kotlin.math.abs
import kotlin.math.pow

internal fun resolveTapEffectColor(
    colorMode: KeyTapEffectColorMode,
    accent: Color,
    seed: Int,
    customColor: Color = accent,
    gradientStart: Color = accent,
    gradientEnd: Color = accent,
    phaseDeg: Float = 0f,
): Color = when (colorMode) {
    KeyTapEffectColorMode.ACCENT -> accent
    KeyTapEffectColorMode.ICE -> Color(0xFF9AD8FF)
    KeyTapEffectColorMode.PRISM -> {
        val hue = (((seed ushr 4) and 0xFF) / 255f) * 360f
        Color.hsv(hue, 0.62f, 1.0f)
    }
    KeyTapEffectColorMode.IRIDESCENT -> {
        val hue = (phaseDeg + (((seed ushr 4) and 0xFF) / 255f) * 180f) % 360f
        Color.hsv(hue, 0.78f, 1.0f)
    }
    KeyTapEffectColorMode.CUSTOM_COLOR -> customColor
    KeyTapEffectColorMode.CUSTOM_GRADIENT -> {
        val t = ((seed ushr 4) and 0xFF) / 255f
        lerp(gradientStart, gradientEnd, t)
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
    val renderPolicy = LocalRenderQualityPolicy.current
    if (!enabled || !renderPolicy.allowTapWaveShader || controller == null || Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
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
            seed = controller.lastTapSeed,
            customColor = Color(config.keyTapEffectCustomColorArgb),
            gradientStart = Color(config.keyTapEffectGradientStartArgb),
            gradientEnd = Color(config.keyTapEffectGradientEndArgb),
        )
        val normInt = ((config.keyTapEffectIntensity.coerceIn(0.25f, 1.0f) - 0.25f) / 0.75f).coerceIn(0f, 1f)
        val bandDp = 14f + 8f * normInt
        // Disable chromatic dispersion in GLOW mode to prevent rare blue edge flashes and save GPU texture fetches.
        val allowDisp = renderPolicy.allowChromaticDispersion && config.keyTapEffectStyle != KeyTapEffectStyle.GLOW
        val effect = shaderController.buildRenderEffect(
            size = size,
            waves = waves,
            styleMode = styleMode,
            intensity = config.keyTapEffectIntensity,
            isDark = isDark,
            tintColor = tintColor,
            bandWidthPx = bandDp * density,
            allowDispersion = allowDisp,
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
    val renderPolicy = LocalRenderQualityPolicy.current
    val enabled = config.keyTapEffectEnabled && config.animPreset != AnimationPreset.OFF && renderPolicy.tier != RenderQualityTier.ECO
    if (!enabled || controller == null) return@composed this

    val density = LocalDensity.current.density
    val sample = remember { WaveReactionSample() }
    val sampleCache = remember {
        object {
            var lastTick = -1L
        }
    }
    val clipPath = remember { Path() }
    val cachedOutline = remember {
        object {
            var size = Size.Zero
            var layoutDir: androidx.compose.ui.unit.LayoutDirection? = null
            var shapeRef: Shape? = null
        }
    }

    fun ensureSampled(tick: Long) {
        if (sampleCache.lastTick == tick) return
        val center = keyCenterProvider()
        if (center.x <= 0f && center.y <= 0f) return
        controller.sampleWaveAt(
            rootX = center.x,
            rootY = center.y,
            density = density,
            style = config.keyTapEffectStyle,
            intensity = config.keyTapEffectIntensity,
            out = sample,
        )
        sampleCache.lastTick = tick
    }

    this
        .graphicsLayer {
            if (!controller.hasActivePulses) return@graphicsLayer
            val tick = controller.frameTick
            ensureSampled(tick)
            if (abs(sample.signedHeight) > 0.01f) {
                val lift = sample.signedHeight * 0.022f * config.keyTapEffectIntensity
                scaleX = 1f + lift
                scaleY = 1f + lift
            }
        }
        .drawWithContent {
            drawContent()
            if (!controller.hasActivePulses) return@drawWithContent
            val tick = controller.frameTick
            ensureSampled(tick)
            val c = sample.crest
            val g = sample.glow
            if (c <= 0.01f && g <= 0.01f) return@drawWithContent

            val intensity = config.keyTapEffectIntensity.coerceIn(0.25f, 1.0f)
            val tint = resolveTapEffectColor(
                colorMode = config.keyTapEffectColorMode,
                accent = palette.accent,
                seed = sample.colorSeed,
                customColor = Color(config.keyTapEffectCustomColorArgb),
                gradientStart = Color(config.keyTapEffectGradientStartArgb),
                gradientEnd = Color(config.keyTapEffectGradientEndArgb),
            )
            if (cachedOutline.size != size || cachedOutline.layoutDir != layoutDirection || cachedOutline.shapeRef !== shape) {
                cachedOutline.size = size
                cachedOutline.layoutDir = layoutDirection
                cachedOutline.shapeRef = shape
                val outline = shape.createOutline(size, layoutDirection, this)
                clipPath.rewind()
                when (outline) {
                    is Outline.Rounded -> clipPath.addRoundRect(outline.roundRect)
                    is Outline.Rectangle -> clipPath.addRect(outline.rect)
                    is Outline.Generic -> clipPath.addPath(outline.path)
                }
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
    val customBase = Color(config.keyTapEffectCustomColorArgb)
    val gradStart = Color(config.keyTapEffectGradientStartArgb)
    val gradEnd = Color(config.keyTapEffectGradientEndArgb)

    val brushCache = remember(accentBase, customBase, gradStart, gradEnd) {
        fun ringBrush(c: Color): Brush = Brush.radialGradient(
            0.0f to Color.Transparent,
            0.54f to Color.Transparent,
            0.84f to c,
            1.0f to Color.Transparent,
            center = Offset.Zero,
            radius = 1f,
        )
        fun dualRingBrush(inner: Color, outer: Color): Brush = Brush.radialGradient(
            0.0f to Color.Transparent,
            0.54f to Color.Transparent,
            0.72f to inner,
            0.88f to outer,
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
        fun dualGlowBrush(inner: Color, outer: Color): Brush = Brush.radialGradient(
            0.0f to inner,
            0.45f to outer.copy(alpha = 0.44f),
            1.0f to Color.Transparent,
            center = Offset.Zero,
            radius = 1f,
        )
        val iceColor = Color(0xFF9AD8FF)
        val prismColors = Array(12) { idx -> Color.hsv(idx * 30f, 0.62f, 1.0f) }
        val gradientColors = Array(12) { idx -> lerp(gradStart, gradEnd, idx / 11f) }
        TapEffectBrushCache(
            accentRing = ringBrush(accentBase),
            accentGlow = glowBrush(accentBase),
            iceRing = ringBrush(iceColor),
            iceGlow = glowBrush(iceColor),
            whiteRing = ringBrush(Color.White),
            customRing = ringBrush(customBase),
            customGlow = glowBrush(customBase),
            gradientRing = dualRingBrush(gradStart, gradEnd),
            gradientGlow = dualGlowBrush(gradStart, gradEnd),
            prismRings = Array(12) { idx -> ringBrush(prismColors[idx]) },
            prismGlows = Array(12) { idx -> glowBrush(prismColors[idx]) },
            prismColors = prismColors,
            gradientColors = gradientColors,
            accentCore = lerp(accentBase, Color.White, 0.45f),
            iceCore = lerp(iceColor, Color.White, 0.45f),
            customCore = lerp(customBase, Color.White, 0.45f),
            prismCores = Array(12) { idx -> lerp(prismColors[idx], Color.White, 0.45f) },
            gradientCores = Array(12) { idx -> lerp(gradientColors[idx], Color.White, 0.45f) },
        )
    }

    Canvas(
        modifier = modifier.graphicsLayer {
            compositingStrategy = if (controller.hasActivePulses && isDarkSurface) {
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
        val pxScale = density * scaleByIntensity
        val tailScale = pxScale * 0.028f

        for (i in controller.pulses.indices) {
            val p = controller.pulses[i]
            if (!p.active) continue

            val dur = p.durationSec.coerceAtLeast(0.05f)
            val t = (p.ageSec / dur).coerceIn(0f, 1f)
            if (t >= 1f) continue
            val easeOut = 1f - (1f - t).pow(1.75f)
            val fade = smoothPulseEnvelope(t) * crowd
            val cx = p.rootX - origin.x
            val cy = p.rootY - origin.y

            if (cx < -160f || cx > size.width + 160f || cy < -160f || cy > size.height + 160f) {
                continue
            }

            val prismIdx = (((p.seed ushr 4) and 0xFF) + if (colorMode == KeyTapEffectColorMode.IRIDESCENT) (p.ageSec * 18f).toInt() else 0) % 12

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
                    KeyTapEffectColorMode.PRISM, KeyTapEffectColorMode.IRIDESCENT -> if (isRing) brushCache.prismRings[prismIdx] else brushCache.prismGlows[prismIdx]
                    KeyTapEffectColorMode.CUSTOM_COLOR -> if (isRing) brushCache.customRing else brushCache.customGlow
                    KeyTapEffectColorMode.CUSTOM_GRADIENT -> if (isRing) brushCache.gradientRing else brushCache.gradientGlow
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
                            val unitBrush = if (
                                isDarkSurface &&
                                colorMode != KeyTapEffectColorMode.CUSTOM_COLOR &&
                                colorMode != KeyTapEffectColorMode.CUSTOM_GRADIENT &&
                                colorMode != KeyTapEffectColorMode.IRIDESCENT
                            ) {
                                brushCache.whiteRing
                            } else when (colorMode) {
                                KeyTapEffectColorMode.ACCENT -> brushCache.accentRing
                                KeyTapEffectColorMode.ICE -> brushCache.iceRing
                                KeyTapEffectColorMode.PRISM, KeyTapEffectColorMode.IRIDESCENT -> brushCache.prismRings[prismIdx]
                                KeyTapEffectColorMode.CUSTOM_COLOR -> brushCache.customRing
                                KeyTapEffectColorMode.CUSTOM_GRADIENT -> brushCache.gradientRing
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
                            if (t > 0.14f) {
                                val echoT = ((t - 0.14f) / 0.86f).coerceIn(0f, 1f)
                                val echoEase = 1f - (1f - echoT).pow(1.65f)
                                val echoR = minRad * 0.8f + maxRadiusPx * 0.78f * echoEase
                                val echoAlpha = (crestAlpha * 0.45f * (1f - echoT)).coerceIn(0f, 0.08f)
                                if (echoAlpha > 0.004f) {
                                    translate(left = cx, top = cy) {
                                        scale(scaleX = echoR, scaleY = echoR, pivot = Offset.Zero) {
                                            drawCircle(
                                                brush = unitBrush,
                                                radius = 1f,
                                                center = Offset.Zero,
                                                alpha = echoAlpha,
                                                blendMode = blend,
                                            )
                                        }
                                    }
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
                                KeyTapEffectColorMode.PRISM, KeyTapEffectColorMode.IRIDESCENT -> brushCache.prismGlows[prismIdx]
                                KeyTapEffectColorMode.CUSTOM_COLOR -> brushCache.customGlow
                                KeyTapEffectColorMode.CUSTOM_GRADIENT -> brushCache.gradientGlow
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
                                KeyTapEffectColorMode.PRISM, KeyTapEffectColorMode.IRIDESCENT -> brushCache.prismGlows[prismIdx]
                                KeyTapEffectColorMode.CUSTOM_COLOR -> brushCache.customGlow
                                KeyTapEffectColorMode.CUSTOM_GRADIENT -> brushCache.gradientGlow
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
                            KeyTapEffectColorMode.PRISM, KeyTapEffectColorMode.IRIDESCENT -> brushCache.prismColors[prismIdx]
                            KeyTapEffectColorMode.CUSTOM_COLOR -> customBase
                            KeyTapEffectColorMode.CUSTOM_GRADIENT -> gradStart
                        }
                        val fixedCoreColor = when (colorMode) {
                            KeyTapEffectColorMode.ACCENT -> brushCache.accentCore
                            KeyTapEffectColorMode.ICE -> brushCache.iceCore
                            KeyTapEffectColorMode.PRISM, KeyTapEffectColorMode.IRIDESCENT -> Color.White
                            KeyTapEffectColorMode.CUSTOM_COLOR -> brushCache.customCore
                            KeyTapEffectColorMode.CUSTOM_GRADIENT -> Color.White
                        }
                        for (k in p.sparks.indices) {
                            val sp = p.sparks[k]
                            val localT = (t / sp.lifeRatio).coerceIn(0f, 1f)
                            if (localT >= 1f) continue
                            val lifeFade = (1f - localT).pow(1.35f) * crowd
                            val haloAlpha = (0.38f * lifeFade * intensity).coerceIn(0f, 0.45f)
                            val coreAlpha = (0.92f * lifeFade * intensity).coerceIn(0f, 0.96f)
                            if (coreAlpha <= 0.01f) continue

                            val headX = cx + sp.xDp * pxScale
                            val headY = cy + sp.yDp * pxScale
                            val tailX = headX - sp.vxDp * tailScale
                            val tailY = headY - sp.vyDp * tailScale
                            val head = Offset(headX, headY)
                            val tail = Offset(tailX, tailY)
                            val pColor = when (colorMode) {
                                KeyTapEffectColorMode.PRISM, KeyTapEffectColorMode.IRIDESCENT -> brushCache.prismColors[(prismIdx + k) % 12]
                                KeyTapEffectColorMode.CUSTOM_GRADIENT -> brushCache.gradientColors[(k * 11) / (p.sparks.size - 1).coerceAtLeast(1)]
                                else -> baseColor
                            }
                            val coreColor = when (colorMode) {
                                KeyTapEffectColorMode.PRISM, KeyTapEffectColorMode.IRIDESCENT -> brushCache.prismCores[(prismIdx + k) % 12]
                                KeyTapEffectColorMode.CUSTOM_GRADIENT -> brushCache.gradientCores[(k * 11) / (p.sparks.size - 1).coerceAtLeast(1)]
                                else -> fixedCoreColor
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
    val customRing: Brush,
    val customGlow: Brush,
    val gradientRing: Brush,
    val gradientGlow: Brush,
    val prismRings: Array<Brush>,
    val prismGlows: Array<Brush>,
    val prismColors: Array<Color>,
    val gradientColors: Array<Color>,
    val accentCore: Color,
    val iceCore: Color,
    val customCore: Color,
    val prismCores: Array<Color>,
    val gradientCores: Array<Color>,
)
