package com.serenetype.keyboard.ime

import android.os.SystemClock
import androidx.compose.runtime.snapshots.SnapshotStateList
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
import androidx.compose.ui.input.pointer.PointerId
import androidx.compose.ui.input.pointer.changedToDown
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.drawText
import com.serenetype.keyboard.data.KeyboardConfig
import com.serenetype.keyboard.data.KeyboardLayouts
import com.serenetype.keyboard.gesture.GlidePoint
import com.serenetype.keyboard.gesture.KeyGeometry
import com.serenetype.keyboard.input.ActivePointer
import com.serenetype.keyboard.input.KeyDetector
import com.serenetype.keyboard.input.PointerTrackerQueue
import com.serenetype.keyboard.input.TypingTimeRecorder
import com.serenetype.keyboard.theme.KeyboardPalette
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.hypot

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
    waveBorderStroke: Stroke = Stroke(width = 1.2f * densityPx),
): Modifier = this
    .drawBehind {
        keyDetector.boundsVersion
        val entries = keyDetector.getDrawEntries()
        val cr = gridCornerRad
        val showShadow = config.showKeyShadow
        val showBorder = (config.showKeyBorder || config.glassSpecularRim) && palette.keyBorder != Color.Transparent
        val originX = gridRootOriginProvider().x
        val originY = gridRootOriginProvider().y
        val keyBg = palette.keyBackground
        for (i in entries.indices) {
            val e = entries[i]
            val keyId = e.key
            val rect = e.rect
            val left = rect.left - originX
            val top = rect.top - originY
            val sz = Size(rect.width, rect.height)
            if (showShadow) {
                drawKeyShadowRoundRect(
                    shadowColor = palette.keyShadow,
                    keyBgAlpha = keyBg.alpha,
                    topLeft = Offset(left, top),
                    size = sz,
                    cornerRadius = cr,
                    offsetPx = shadowOffsetPx,
                    scratchPath = shadowScratchPath,
                )
            }
            drawRoundRect(
                color = keyBg,
                topLeft = Offset(left, top),
                size = sz,
                cornerRadius = cr
            )
            if (innerHighlight != Color.Transparent) {
                val sheenKey = (top.toBits().toLong() shl 32) or (sz.height.toBits().toLong() and 0xFFFFFFFFL)
                val keySheenBrush = rowSheenBrushes.getOrPut(sheenKey) {
                    if (glassCaustic != Color.Transparent) {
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
                    topLeft = Offset(left, top),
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
                            start = Offset(left, top),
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
                    topLeft = Offset(left, top),
                    size = sz,
                    cornerRadius = cr,
                    style = gridBorderStroke
                )
            }
            if (config.keySnowCapsEnabled) {
                KeySnowCapRenderer.drawSnowCap(
                    drawScope = this,
                    left = left,
                    top = top,
                    width = sz.width,
                    height = sz.height,
                    topLeftRadiusPx = cornerPx,
                    topRightRadiusPx = cornerPx,
                    seed = keyId.hashCode(),
                    isDarkKey = glassIsDark,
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
                    val hx = left + sz.width - hintLayout.size.width - 4.5f
                    val hy = top + if (config.keySnowCapsEnabled) 5.5f else 2.5f
                    drawText(hintLayout, topLeft = Offset(hx, hy))
                }
            }
        }
    }
    .drawBehind {
        if (pressedKeyCounts.isEmpty()) return@drawBehind
        val entries = keyDetector.getDrawEntries()
        val cr = gridCornerRad
        val showBorder = (config.showKeyBorder || config.glassSpecularRim) && palette.keyBorder != Color.Transparent
        val originX = gridRootOriginProvider().x
        val originY = gridRootOriginProvider().y
        val pressedBg = palette.keyPressedBackground
        for (i in entries.indices) {
            val e = entries[i]
            if ((pressedKeyCounts[e.key] ?: 0) <= 0) continue
            val rect = e.rect
            val left = rect.left - originX
            val top = rect.top - originY
            val sz = Size(rect.width, rect.height)
            drawRoundRect(
                color = pressedBg,
                topLeft = Offset(left, top),
                size = sz,
                cornerRadius = cr
            )
            if (innerHighlight != Color.Transparent) {
                drawRoundRect(
                    color = innerHighlight.copy(alpha = (innerHighlight.alpha * 1.55f).coerceAtMost(0.52f)),
                    topLeft = Offset(left, top),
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
                        topLeft = Offset(left, top),
                        size = sz,
                        cornerRadius = cr,
                        style = gridBorderStroke
                    )
                }
            }
            if (config.keySnowCapsEnabled) {
                KeySnowCapRenderer.drawSnowCap(
                    drawScope = this,
                    left = left,
                    top = top,
                    width = sz.width,
                    height = sz.height,
                    topLeftRadiusPx = cornerPx,
                    topRightRadiusPx = cornerPx,
                    seed = e.key.hashCode(),
                    isDarkKey = glassIsDark,
                )
            }
            val layouts = labelLayouts[e.key]
            if (layouts != null) {
                val mainLayout = layouts.first
                val tx = left + (sz.width - mainLayout.size.width) * 0.5f
                val ty = top + (sz.height - mainLayout.size.height) * 0.5f
                drawText(mainLayout, topLeft = Offset(tx, ty))
                val hintLayout = layouts.second
                if (hintLayout != null) {
                    val hx = left + sz.width - hintLayout.size.width - 4.5f
                    val hy = top + if (config.keySnowCapsEnabled) 5.5f else 2.5f
                    drawText(hintLayout, topLeft = Offset(hx, hy))
                }
            }
        }
    }
    .drawWithContent {
        drawContent()
        if (tapEffectController != null &&
            config.keyTapEffectEnabled &&
            config.animPreset != com.serenetype.keyboard.data.AnimationPreset.OFF &&
            tapEffectController.hasActivePulses
        ) {
            tapEffectController.frameTick
            val entries = keyDetector.getDrawEntries()
            val originX = gridRootOriginProvider().x
            val originY = gridRootOriginProvider().y
            val intensity = config.keyTapEffectIntensity.coerceIn(0.25f, 1.0f)
            val cr = gridCornerRad
            for (i in entries.indices) {
                val rect = entries[i].rect
                tapEffectController.sampleWaveAt(
                    rootX = rect.center.x,
                    rootY = rect.center.y,
                    density = densityPx,
                    style = config.keyTapEffectStyle,
                    out = waveSample,
                )
                val c = waveSample.crest.coerceAtMost(1f)
                val g = waveSample.glow.coerceAtMost(1f)
                if (c <= 0.01f && g <= 0.01f) continue

                val left = rect.left - originX
                val top = rect.top - originY
                val w = rect.width
                val h = rect.height
                val hw = w * 0.5f
                val hh = h * 0.5f
                val tint = resolveTapEffectColor(config.keyTapEffectColorMode, palette.accent, waveSample.colorSeed)
                val sheenAlpha = ((c * 0.24f + g * 0.14f) * intensity).coerceIn(0f, 0.42f)
                val leadColor = if (glassIsDark) Color.White else tint
                drawRoundRect(
                    brush = Brush.linearGradient(
                        0.0f to tint.copy(alpha = sheenAlpha * 0.85f),
                        0.45f to leadColor.copy(alpha = sheenAlpha * 0.45f),
                        1.0f to Color.Transparent,
                        start = Offset(left + hw - waveSample.dirX * hw, top + hh - waveSample.dirY * hh),
                        end = Offset(left + hw + waveSample.dirX * hw, top + hh + waveSample.dirY * hh),
                    ),
                    topLeft = Offset(left, top),
                    size = Size(w, h),
                    cornerRadius = cr,
                )
                if (c > 0.04f) {
                    drawRoundRect(
                        color = leadColor.copy(alpha = (c * 0.38f * intensity).coerceIn(0f, 0.50f)),
                        topLeft = Offset(left, top),
                        size = Size(w, h),
                        cornerRadius = cr,
                        style = waveBorderStroke,
                    )
                }
            }
        }
        if (glideTrailVersionProvider() >= 0) {
            with(glideTrailController) {
                drawTrail(
                    isGliding = isGlidingProvider(),
                    glidePoints = glidePoints,
                    glideTrailPath = glideTrailPath,
                    originX = gridRootOriginProvider().x,
                    originY = gridRootOriginProvider().y,
                    palette = palette,
                )
            }
        }
    }
