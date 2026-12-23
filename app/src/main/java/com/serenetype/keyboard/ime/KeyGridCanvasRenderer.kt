package com.serenetype.keyboard.ime

import androidx.compose.runtime.snapshots.SnapshotStateMap
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.drawText
import com.serenetype.keyboard.data.AnimationPreset
import com.serenetype.keyboard.data.KeyboardConfig
import com.serenetype.keyboard.input.KeyDetector
import com.serenetype.keyboard.theme.KeyboardPalette

internal fun Modifier.unifiedGridCanvas(
    keyDetector: KeyDetector,
    gridCornerRad: CornerRadius,
    cornerPx: Float,
    config: KeyboardConfig,
    palette: KeyboardPalette,
    gridRootOriginProvider: () -> Offset,
    shadowOffsetPx: Float,
    shadowScratchPath: Path,
    innerHighlight: Color,
    glassCaustic: Color,
    glassIridescent: Color,
    usePrismaticRim: Boolean,
    rimTopColor: Color,
    rimBotColor: Color,
    rowSheenBrushes: HashMap<Long, Brush>,
    keyRimBrushes: HashMap<String, Brush>,
    rowRimBrushes: HashMap<Long, Brush>,
    gridBorderStroke: Stroke,
    glassIsDark: Boolean,
    labelLayouts: Map<String, Pair<TextLayoutResult, TextLayoutResult?>>,
    pressedKeyCounts: SnapshotStateMap<String, Int>,
    glideTrailVersionProvider: () -> Int,
    glideTrailController: GlideTrailController,
    isGlidingProvider: () -> Boolean,
    glidePoints: List<Offset>,
    glideTrailPath: Path,
    tapEffectController: KeyTapEffectController? = null,
    densityPx: Float = 1f,
    waveSample: WaveReactionSample = WaveReactionSample(),
): Modifier = this
    .drawBehind {
        keyDetector.boundsVersion
        val entries = keyDetector.getDrawEntries()
        val cr = gridCornerRad
        val showShadow = config.showKeyShadow
        val showBorder = (config.showKeyBorder || config.glassSpecularRim) && palette.keyBorder != Color.Transparent
        val origin = gridRootOriginProvider()
        val originX = origin.x
        val originY = origin.y
        val keyBg = palette.keyBackground
        val hasSheen = innerHighlight != Color.Transparent
        val hasCaustic = glassCaustic != Color.Transparent
        val hintOffsetX = 3.5f * densityPx
        val hintOffsetY = 2.0f * densityPx
        for (i in entries.indices) {
            val e = entries[i]
            val keyId = e.key
            if ((pressedKeyCounts[keyId] ?: 0) > 0) continue
            val rect = e.rect
            val left = rect.left - originX
            val top = rect.top - originY
            val sz = Size(rect.width, rect.height)
            val topLeft = Offset(left, top)
            if (showShadow) {
                drawKeyShadowRoundRect(
                    shadowColor = palette.keyShadow,
                    keyBgAlpha = keyBg.alpha,
                    topLeft = topLeft,
                    size = sz,
                    cornerRadius = cr,
                    offsetPx = shadowOffsetPx,
                    scratchPath = shadowScratchPath,
                )
            }
            drawRoundRect(
                color = keyBg,
                topLeft = topLeft,
                size = sz,
                cornerRadius = cr
            )
            if (hasSheen) {
                val sheenKey = (top.toBits().toLong() shl 32) or (sz.height.toBits().toLong() and 0xFFFFFFFFL)
                val keySheenBrush = rowSheenBrushes.getOrPut(sheenKey) {
                    if (hasCaustic) {
                        Brush.verticalGradient(
                            0.0f to innerHighlight.copy(alpha = (innerHighlight.alpha * 1.25f).coerceAtMost(0.55f)),
                            0.28f to innerHighlight.copy(alpha = innerHighlight.alpha * 0.42f),
                            0.58f to Color.Transparent,
                            1.0f to glassCaustic,
                            startY = top,
                            endY = top + sz.height
                        )
                    } else {
                        Brush.verticalGradient(
                            colors = listOf(innerHighlight, Color.Transparent),
                            startY = top,
                            endY = top + sz.height
                        )
                    }
                }
                drawRoundRect(
                    brush = keySheenBrush,
                    topLeft = topLeft,
                    size = sz,
                    cornerRadius = cr
                )
            }
            if (showBorder) {
                val keyRimBrush = if (usePrismaticRim) {
                    keyRimBrushes.getOrPut(keyId) {
                        Brush.linearGradient(
                            0.0f to rimTopColor,
                            0.34f to glassIridescent,
                            0.68f to rimBotColor,
                            1.0f to glassCaustic,
                            start = topLeft,
                            end = Offset(left + sz.width, top + sz.height)
                        )
                    }
                } else {
                    val cacheKey = (top.toBits().toLong() shl 32) or (sz.height.toBits().toLong() and 0xFFFFFFFFL)
                    rowRimBrushes.getOrPut(cacheKey) {
                        Brush.verticalGradient(
                            colors = listOf(rimTopColor, rimBotColor),
                            startY = top,
                            endY = top + sz.height
                        )
                    }
                }
                drawRoundRect(
                    brush = keyRimBrush,
                    topLeft = topLeft,
                    size = sz,
                    cornerRadius = cr,
                    style = gridBorderStroke
                )
            }
            val layouts = labelLayouts[keyId]
            if (layouts != null) {
                val mainLayout = layouts.first
                val tx = left + (sz.width - mainLayout.size.width) * 0.5f
                val ty = top + (sz.height - mainLayout.size.height) * 0.5f
                drawText(mainLayout, topLeft = Offset(tx, ty))
                val hintLayout = layouts.second
                if (hintLayout != null) {
                    val hx = left + sz.width - hintLayout.size.width - hintOffsetX
                    val hy = top + hintOffsetY
                    drawText(hintLayout, topLeft = Offset(hx, hy))
                }
            }
        }
    }
    .drawBehind {
        if (pressedKeyCounts.isEmpty()) return@drawBehind
        val entries = keyDetector.getDrawEntries()
        val cr = gridCornerRad
        val showShadow = config.showKeyShadow
        val showBorder = (config.showKeyBorder || config.glassSpecularRim) && palette.keyBorder != Color.Transparent
        val origin = gridRootOriginProvider()
        val originX = origin.x
        val originY = origin.y
        val pressedBg = palette.keyPressedBackground
        val hasSheen = innerHighlight != Color.Transparent
        val pressedSheenColor = if (hasSheen) {
            innerHighlight.copy(alpha = (innerHighlight.alpha * 1.55f).coerceAtMost(0.52f))
        } else {
            Color.Transparent
        }
        val hintOffsetX = 3.5f * densityPx
        val hintOffsetY = 2.0f * densityPx
        for (i in entries.indices) {
            val e = entries[i]
            if ((pressedKeyCounts[e.key] ?: 0) <= 0) continue
            val rect = e.rect
            val left = rect.left - originX
            val top = rect.top - originY
            val sz = Size(rect.width, rect.height)
            val topLeft = Offset(left, top)
            if (showShadow) {
                drawKeyShadowRoundRect(
                    shadowColor = palette.keyShadow,
                    keyBgAlpha = pressedBg.alpha,
                    topLeft = topLeft,
                    size = sz,
                    cornerRadius = cr,
                    offsetPx = shadowOffsetPx,
                    scratchPath = shadowScratchPath,
                )
            }
            drawRoundRect(
                color = pressedBg,
                topLeft = topLeft,
                size = sz,
                cornerRadius = cr
            )
            if (hasSheen) {
                drawRoundRect(
                    color = pressedSheenColor,
                    topLeft = topLeft,
                    size = sz,
                    cornerRadius = cr
                )
            }
            if (showBorder) {
                val keyRimBrush = if (usePrismaticRim) {
                    keyRimBrushes[e.key]
                } else {
                    val cacheKey = (top.toBits().toLong() shl 32) or (sz.height.toBits().toLong() and 0xFFFFFFFFL)
                    rowRimBrushes[cacheKey]
                }
                if (keyRimBrush != null) {
                    drawRoundRect(
                        brush = keyRimBrush,
                        topLeft = topLeft,
                        size = sz,
                        cornerRadius = cr,
                        style = gridBorderStroke
                    )
                }
            }
            val layouts = labelLayouts[e.key]
            if (layouts != null) {
                val mainLayout = layouts.first
                val tx = left + (sz.width - mainLayout.size.width) * 0.5f
                val ty = top + (sz.height - mainLayout.size.height) * 0.5f
                drawText(mainLayout, topLeft = Offset(tx, ty))
                val hintLayout = layouts.second
                if (hintLayout != null) {
                    val hx = left + sz.width - hintLayout.size.width - hintOffsetX
                    val hy = top + hintOffsetY
                    drawText(hintLayout, topLeft = Offset(hx, hy))
                }
            }
        }
    }
    .drawWithContent {
        drawContent()
        if (tapEffectController != null &&
            config.keyTapEffectEnabled &&
            config.animPreset != AnimationPreset.OFF &&
            tapEffectController.hasActivePulses &&
            tapEffectController.activePulseCount > 0
        ) {
            tapEffectController.frameTick
            val entries = keyDetector.getDrawEntries()
            val origin = gridRootOriginProvider()
            val originX = origin.x
            val originY = origin.y
            val intensity = config.keyTapEffectIntensity.coerceIn(0.25f, 1.0f)
            val style = config.keyTapEffectStyle
            val colorMode = config.keyTapEffectColorMode
            val accent = palette.accent
            val customColor = Color(config.keyTapEffectCustomColorArgb)
            val gradStart = Color(config.keyTapEffectGradientStartArgb)
            val gradEnd = Color(config.keyTapEffectGradientEndArgb)
            val cr = gridCornerRad
            for (i in entries.indices) {
                val rect = entries[i].rect
                tapEffectController.sampleWaveAt(
                    rootX = rect.center.x,
                    rootY = rect.center.y,
                    density = densityPx,
                    style = style,
                    intensity = intensity,
                    out = waveSample,
                )
                val c = waveSample.crest
                val g = waveSample.glow
                if (c <= 0.01f && g <= 0.01f) continue

                val tint = resolveTapEffectColor(
                    colorMode = colorMode,
                    accent = accent,
                    seed = waveSample.colorSeed,
                    customColor = customColor,
                    gradientStart = gradStart,
                    gradientEnd = gradEnd,
                )
                val sheenAlpha = ((c * 0.12f + g * 0.08f) * intensity).coerceIn(0f, 0.20f)
                drawRoundRect(
                    color = tint.copy(alpha = sheenAlpha),
                    topLeft = Offset(rect.left - originX, rect.top - originY),
                    size = Size(rect.width, rect.height),
                    cornerRadius = cr,
                )
            }
        }
        if (glideTrailVersionProvider() >= 0) {
            val origin = gridRootOriginProvider()
            with(glideTrailController) {
                drawTrail(
                    isGliding = isGlidingProvider(),
                    glidePoints = glidePoints,
                    glideTrailPath = glideTrailPath,
                    originX = origin.x,
                    originY = origin.y,
                    palette = palette,
                )
            }
        }
    }
