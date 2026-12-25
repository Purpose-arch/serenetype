package com.serenetype.keyboard.ime

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.isSpecified
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.serenetype.keyboard.data.AnimationPreset
import com.serenetype.keyboard.data.KeyboardConfig
import com.serenetype.keyboard.data.QuickPopupAnim
import com.serenetype.keyboard.theme.KeyboardPalette
import com.serenetype.keyboard.theme.SereneDockPhysics
import com.serenetype.keyboard.theme.SereneMotion
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
internal fun QuickSymbolOverlay(
    visible: Boolean,
    quickSymbols: List<String>,
    selectedIdx: Int,
    overlayBounds: Rect?,
    anchorX: Float,
    touchRootPos: Offset = Offset.Unspecified,
    rootWidthPx: Float,
    config: KeyboardConfig,
    palette: KeyboardPalette,
    fontFamily: FontFamily,
    onBoundsChange: (Rect) -> Unit,
    bottomClearanceDp: Float? = null,
    modifier: Modifier = Modifier
) {
    val density = LocalDensity.current
    val showOuterRim = (config.glassSpecularRim || config.showKeyBorder) &&
        (palette.glassRimTop != Color.Transparent || palette.glassRimBottom != Color.Transparent || palette.keyBorder != Color.Transparent)
    val outerRimBrush = remember(palette.glassRimTop, palette.glassRimBottom, palette.keyBorder) {
        val top = if (palette.glassRimTop != Color.Transparent) palette.glassRimTop else palette.keyBorder
        val bot = if (palette.glassRimBottom != Color.Transparent) palette.glassRimBottom else palette.keyBorder
        Brush.verticalGradient(listOf(top, bot))
    }
    val showPillRim = config.glassSpecularRim && (palette.glassRimTop != Color.Transparent || palette.glassRimBottom != Color.Transparent)
    val pillRimBrush = remember(palette.glassRimTop, palette.glassRimBottom, palette.keyBorder) {
        val top = if (palette.glassRimTop != Color.Transparent) palette.glassRimTop else palette.keyBorder
        val bot = if (palette.glassRimBottom != Color.Transparent) palette.glassRimBottom else palette.keyBorder
        Brush.verticalGradient(listOf(top, bot))
    }
    val isDark = palette.keyBackground.luminance() < 0.5f
    val cardFillColor = remember(palette.keyBackground, isDark) {
        palette.keyBackground.copy(alpha = (palette.keyBackground.alpha * if (isDark) 0.94f else 0.97f).coerceIn(0.86f, 0.98f))
    }
    val sheenScale = palette.keyBackground.alpha.coerceIn(0.30f, 1f)
    val glassSheenBrush = remember(palette.keyBackground, isDark, sheenScale) {
        Brush.verticalGradient(
            listOf(
                Color.White.copy(alpha = (if (isDark) 0.10f else 0.35f) * sheenScale),
                Color.Transparent,
                Color.Black.copy(alpha = (if (isDark) 0.08f else 0.03f) * sheenScale)
            )
        )
    }
    val cornerRadPx = with(density) { 16.dp.toPx() }
    val rimWidthPx = with(density) { 0.9.dp.toPx() }
    val shadowDropPx = with(density) { 2.5.dp.toPx() }
    val shadowScratchPath = remember { Path() }

    val animEnabled = config.animPreset != AnimationPreset.OFF
    AnimatedVisibility(
        visible = visible && quickSymbols.isNotEmpty(),
        enter = if (!animEnabled) EnterTransition.None else when (config.quickSymbolPopupAnim) {
            QuickPopupAnim.NONE -> EnterTransition.None
            QuickPopupAnim.POP -> fadeIn(tween(85, easing = SereneMotion.SmoothEase)) + scaleIn(SereneMotion.AppleSnappy, initialScale = 0.88f)
            QuickPopupAnim.FADE -> fadeIn(tween(110, easing = SereneMotion.AppleEase))
            QuickPopupAnim.SLIDE_UP -> fadeIn(tween(100, easing = SereneMotion.AppleEase)) + slideInVertically(SereneMotion.AppleSnappyOffset) { it / 3 }
        },
        exit = if (!animEnabled) ExitTransition.None else when (config.quickSymbolPopupAnim) {
            QuickPopupAnim.NONE -> ExitTransition.None
            QuickPopupAnim.POP, QuickPopupAnim.FADE -> fadeOut(tween(80, easing = SereneMotion.AppleEase))
            QuickPopupAnim.SLIDE_UP -> fadeOut(tween(80, easing = SereneMotion.AppleEase)) + slideOutVertically(tween(90, easing = SereneMotion.AppleEase)) { it / 4 }
        },
        modifier = modifier
            .padding(bottom = (bottomClearanceDp ?: (config.bottomPaddingDp + config.keyHeightDp + config.verticalGapDp + 8f)).dp)
            .offset {
                val sidePadPx = with(density) { config.sidePaddingDp.dp.toPx() }
                val overlayW = overlayBounds?.width ?: 0f
                val maxStartPx = if (rootWidthPx > 0f && overlayW > 0f) {
                    (rootWidthPx - overlayW - sidePadPx).coerceAtLeast(sidePadPx)
                } else {
                    Float.MAX_VALUE
                }
                IntOffset(anchorX.coerceIn(sidePadPx, maxStartPx).roundToInt(), 0)
            }
    ) {
        val cols = quickSymbols.size.coerceIn(1, 8)
        val rowsCount = ((quickSymbols.size + cols - 1) / cols).coerceAtLeast(1)
        val maxAvailDp = if (rootWidthPx > 0f) with(density) { (rootWidthPx - config.sidePaddingDp.dp.toPx() * 2f).toDp() } else 360.dp
        val gapDp = 4.dp
        val padDp = 6.dp
        val cellSizeDp = ((maxAvailDp - padDp * 2 - gapDp * (cols - 1)) / cols).coerceIn(32.dp, 42.dp)

        val cellPx = with(density) { cellSizeDp.toPx() }
        val gapPx = with(density) { gapDp.toPx() }
        val padPx = with(density) { padDp.toPx() }
        val stepPx = cellPx + gapPx
        val pillRadiusPx = with(density) { 11.dp.toPx() }
        val pillStrokePx = with(density) { 0.85.dp.toPx() }

        val pillColAnim = remember(quickSymbols) { Animatable(0f) }
        val pillRowAnim = remember(quickSymbols) { Animatable(0f) }
        var prevSelectedIdx by remember(quickSymbols) { mutableIntStateOf(-1) }

        LaunchedEffect(visible) {
            if (!visible) prevSelectedIdx = -1
        }

        LaunchedEffect(selectedIdx, cols, animEnabled) {
            if (selectedIdx in quickSymbols.indices) {
                val tCol = (selectedIdx % cols).toFloat()
                val tRow = (selectedIdx / cols).toFloat()
                val cameFromOutside = prevSelectedIdx !in quickSymbols.indices
                prevSelectedIdx = selectedIdx
                if (cameFromOutside || !animEnabled) {
                    pillColAnim.snapTo(tCol)
                    pillRowAnim.snapTo(tRow)
                } else {
                    launch {
                        pillColAnim.animateTo(
                            targetValue = tCol,
                            animationSpec = SereneDockPhysics.StickyPillSpring
                        )
                    }
                    launch {
                        pillRowAnim.animateTo(
                            targetValue = tRow,
                            animationSpec = SereneDockPhysics.StickyPillSpring
                        )
                    }
                }
            } else {
                prevSelectedIdx = selectedIdx
            }
        }

        val isInBar = selectedIdx in quickSymbols.indices
        val pillAlpha by animateFloatAsState(
            targetValue = if (isInBar) 1f else 0f,
            animationSpec = if (animEnabled) tween(85) else tween(0),
            label = "QuickLiquidPillAlpha"
        )
        val isDragging = isInBar && touchRootPos.isSpecified
        val pressScale by animateFloatAsState(
            targetValue = if (isDragging && animEnabled) SereneDockPhysics.StickyDragPressScale else 1f,
            animationSpec = if (animEnabled) SereneDockPhysics.StickyPressSpring else tween(0),
            label = "QuickStickyPressScale"
        )

        Column(
            modifier = Modifier
                .onGloballyPositioned { coords -> onBoundsChange(coords.boundsInRoot()) }
                .drawBehind {
                    val cr = CornerRadius(cornerRadPx, cornerRadPx)
                    drawKeyShadowRoundRect(
                        shadowColor = Color.Black.copy(alpha = 0.16f),
                        keyBgAlpha = palette.keyBackground.alpha,
                        topLeft = Offset.Zero,
                        size = size,
                        cornerRadius = cr,
                        offsetPx = shadowDropPx,
                        scratchPath = shadowScratchPath,
                    )
                    drawRoundRect(
                        color = cardFillColor,
                        topLeft = Offset.Zero,
                        size = size,
                        cornerRadius = cr
                    )
                    if (config.glassSpecularRim) {
                        drawRoundRect(
                            brush = glassSheenBrush,
                            topLeft = Offset.Zero,
                            size = size,
                            cornerRadius = cr
                        )
                    }
                    if (showOuterRim) {
                        drawRoundRect(
                            brush = outerRimBrush,
                            topLeft = Offset.Zero,
                            size = size,
                            cornerRadius = cr,
                            style = Stroke(width = rimWidthPx)
                        )
                    }
                }
                .padding(padDp)
                .drawBehind {
                    if (pillAlpha > 0.01f) {
                        val baseLeft = pillColAnim.value * stepPx
                        val baseTop = pillRowAnim.value * stepPx
                        val pullX = if (animEnabled && isDragging && overlayBounds != null && cols > 1) {
                            SereneDockPhysics.stickyPullPx(
                                touchPos = touchRootPos.x,
                                pillCenterPos = overlayBounds.left + padPx + baseLeft + cellPx / 2f,
                                cellSizePx = cellPx,
                            )
                        } else 0f
                        val pullY = if (animEnabled && isDragging && overlayBounds != null && rowsCount > 1) {
                            SereneDockPhysics.stickyPullPx(
                                touchPos = touchRootPos.y,
                                pillCenterPos = overlayBounds.top + padPx + baseTop + cellPx / 2f,
                                cellSizePx = cellPx,
                            )
                        } else 0f
                        val left = (baseLeft + pullX).coerceIn(0f, (size.width - cellPx).coerceAtLeast(0f))
                        val top = (baseTop + pullY).coerceIn(0f, (size.height - cellPx).coerceAtLeast(0f))
                        val cr = CornerRadius(pillRadiusPx, pillRadiusPx)
                        val pillCenter = Offset(left + cellPx / 2f, top + cellPx / 2f)

                        val (scaleX, scaleY) = if (animEnabled) {
                            SereneDockPhysics.stickyPillScale2D(
                                velocityX = pillColAnim.velocity,
                                velocityY = pillRowAnim.velocity,
                                pressScale = pressScale,
                            )
                        } else {
                            1f to 1f
                        }

                        scale(scaleX = scaleX, scaleY = scaleY, pivot = pillCenter) {
                            drawRoundRect(
                                color = palette.accent.copy(alpha = 0.24f * pillAlpha),
                                topLeft = Offset(left, top),
                                size = Size(cellPx, cellPx),
                                cornerRadius = cr
                            )
                            if (showPillRim) {
                                drawRoundRect(
                                    brush = pillRimBrush,
                                    topLeft = Offset(left + pillStrokePx / 2f, top + pillStrokePx / 2f),
                                    size = Size(cellPx - pillStrokePx, cellPx - pillStrokePx),
                                    cornerRadius = cr,
                                    alpha = pillAlpha,
                                    style = Stroke(width = pillStrokePx)
                                )
                            }
                        }
                    }
                },
            verticalArrangement = Arrangement.spacedBy(gapDp)
        ) {
            for (r in 0 until rowsCount) {
                Row(horizontalArrangement = Arrangement.spacedBy(gapDp)) {
                    for (c in 0 until cols) {
                        val idx = r * cols + c
                        if (idx < quickSymbols.size) {
                            val isSel = idx == selectedIdx
                            val qScale by animateFloatAsState(
                                targetValue = if (isSel) 1f + SereneDockPhysics.LensMagnify else 1f,
                                animationSpec = if (animEnabled) SereneDockPhysics.StickyLensSpring else tween(0),
                                label = "QuickSymScale"
                            )
                            val qColor by animateColorAsState(
                                targetValue = if (isSel) palette.keyText else palette.keyText.copy(alpha = 0.80f),
                                animationSpec = if (animEnabled) tween(90) else tween(0),
                                label = "QuickSymColor"
                            )
                            Box(
                                modifier = Modifier
                                    .size(cellSizeDp)
                                    .graphicsLayer { scaleX = qScale; scaleY = qScale }
                                    .clip(RoundedCornerShape(11.dp)),
                                contentAlignment = Alignment.Center
                            ) {
                                val qSym = quickSymbols[idx]
                                val qFontSp = when {
                                    qSym.length <= 1 -> 20f
                                    qSym.length == 2 -> 15f
                                    else -> 12f
                                }
                                Text(
                                    text = qSym,
                                    color = qColor,
                                    fontSize = qFontSp.sp,
                                    fontWeight = if (isSel) FontWeight.SemiBold else FontWeight.Normal,
                                    fontFamily = fontFamily,
                                    maxLines = 1
                                )
                            }
                        } else {
                            Spacer(modifier = Modifier.size(cellSizeDp))
                        }
                    }
                }
            }
        }
    }
}
