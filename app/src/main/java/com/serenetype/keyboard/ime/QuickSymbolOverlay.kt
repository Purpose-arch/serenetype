package com.serenetype.keyboard.ime

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.serenetype.keyboard.data.KeyboardConfig
import com.serenetype.keyboard.data.QuickPopupAnim
import com.serenetype.keyboard.theme.KeyboardPalette
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.tanh

@Composable
internal fun QuickSymbolOverlay(
    visible: Boolean,
    quickSymbols: List<String>,
    selectedIdx: Int,
    touchRootX: Float = Float.NaN,
    overlayBounds: Rect?,
    anchorX: Float,
    rootWidthPx: Float,
    config: KeyboardConfig,
    palette: KeyboardPalette,
    fontFamily: FontFamily,
    onBoundsChange: (Rect) -> Unit,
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
    val popupShape = remember { RoundedCornerShape(16.dp) }

    AnimatedVisibility(
        visible = visible && quickSymbols.isNotEmpty(),
        enter = when (config.quickSymbolPopupAnim) {
            QuickPopupAnim.NONE -> EnterTransition.None
            QuickPopupAnim.POP -> fadeIn(tween(80)) + scaleIn(tween(110), initialScale = 0.90f)
            QuickPopupAnim.FADE -> fadeIn(tween(110))
            QuickPopupAnim.SLIDE_UP -> fadeIn(tween(100)) + slideInVertically(tween(130)) { it / 3 }
        },
        exit = when (config.quickSymbolPopupAnim) {
            QuickPopupAnim.NONE -> ExitTransition.None
            QuickPopupAnim.POP, QuickPopupAnim.FADE -> fadeOut(tween(70))
            QuickPopupAnim.SLIDE_UP -> fadeOut(tween(80)) + slideOutVertically(tween(90)) { it / 4 }
        },
        modifier = modifier
            .padding(bottom = (config.bottomPaddingDp + config.keyHeightDp + config.verticalGapDp + 8f).dp)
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
        val sidePadPx = with(density) { config.sidePaddingDp.dp.toPx() }
        val overlayW = overlayBounds?.width ?: (cols * cellPx + (cols - 1).coerceAtLeast(0) * gapPx + padPx * 2f)
        val maxStartPx = if (rootWidthPx > 0f && overlayW > 0f) {
            (rootWidthPx - overlayW - sidePadPx).coerceAtLeast(sidePadPx)
        } else {
            Float.MAX_VALUE
        }
        val clampedLeft = anchorX.coerceIn(sidePadPx, maxStartPx)
        val isDragging = !touchRootX.isNaN()
        val pressScale by animateFloatAsState(
            targetValue = if (isDragging) 1.04f else 1f,
            animationSpec = spring(dampingRatio = 0.85f, stiffness = 450f),
            label = "QuickLiquidPressScale"
        )

        val pillColAnim = remember(quickSymbols) { Animatable(0f) }
        val pillRowAnim = remember(quickSymbols) { Animatable(0f) }
        var prevSelectedIdx by remember(quickSymbols) { mutableIntStateOf(-1) }

        LaunchedEffect(visible) {
            if (!visible) prevSelectedIdx = -1
        }

        LaunchedEffect(selectedIdx, cols) {
            if (selectedIdx in quickSymbols.indices) {
                val tCol = (selectedIdx % cols).toFloat()
                val tRow = (selectedIdx / cols).toFloat()
                val cameFromOutside = prevSelectedIdx !in quickSymbols.indices
                prevSelectedIdx = selectedIdx
                if (cameFromOutside) {
                    pillColAnim.snapTo(tCol)
                    pillRowAnim.snapTo(tRow)
                } else {
                    launch {
                        pillColAnim.animateTo(
                            targetValue = tCol,
                            animationSpec = spring(dampingRatio = 0.85f, stiffness = 420f)
                        )
                    }
                    launch {
                        pillRowAnim.animateTo(
                            targetValue = tRow,
                            animationSpec = spring(dampingRatio = 0.85f, stiffness = 420f)
                        )
                    }
                }
            } else {
                prevSelectedIdx = selectedIdx
            }
        }

        val pillAlpha by animateFloatAsState(
            targetValue = if (selectedIdx in quickSymbols.indices) 1f else 0f,
            animationSpec = tween(85),
            label = "QuickLiquidPillAlpha"
        )

        Column(
            modifier = Modifier
                .onGloballyPositioned { coords -> onBoundsChange(coords.boundsInRoot()) }
                .shadow(
                    elevation = 10.dp,
                    shape = popupShape,
                    ambientColor = Color.Black.copy(alpha = 0.24f),
                    spotColor = Color.Black.copy(alpha = 0.28f)
                )
                .clip(popupShape)
                .background(palette.keyBackground)
                .then(
                    if (showOuterRim) Modifier.border(0.85.dp, outerRimBrush, popupShape)
                    else Modifier
                )
                .padding(padDp)
                .drawBehind {
                    if (pillAlpha > 0.01f) {
                        val baseLeft = pillColAnim.value * stepPx
                        val stickyPullPx = if (!touchRootX.isNaN() && cols > 1) {
                            val contentStartX = (overlayBounds?.left ?: clampedLeft) + padPx
                            val pillCenterInRoot = contentStartX + baseLeft + cellPx / 2f
                            val deltaPx = touchRootX - pillCenterInRoot
                            val maxPullPx = cellPx * 0.16f
                            maxPullPx * tanh((deltaPx / (cellPx * 0.75f)).toDouble()).toFloat()
                        } else {
                            0f
                        }
                        val left = (baseLeft + stickyPullPx).coerceIn(0f, (size.width - cellPx).coerceAtLeast(0f))
                        val top = (pillRowAnim.value * stepPx).coerceIn(0f, (size.height - cellPx).coerceAtLeast(0f))
                        val cr = CornerRadius(pillRadiusPx, pillRadiusPx)
                        val pillCenter = Offset(left + cellPx / 2f, top + cellPx / 2f)

                        val velX = (abs(pillColAnim.velocity) / 14f).coerceIn(0f, 0.20f)
                        val velY = (abs(pillRowAnim.velocity) / 14f).coerceIn(0f, 0.20f)
                        val scaleX = (1f / (1f - velX * 0.75f)) * (1f - velY * 0.25f) * pressScale
                        val scaleY = (1f / (1f - velY * 0.75f)) * (1f - velX * 0.25f) * pressScale

                        scale(scaleX = scaleX, scaleY = scaleY, pivot = pillCenter) {
                            drawRoundRect(
                                color = palette.accent.copy(alpha = palette.accent.alpha * pillAlpha),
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
                                targetValue = if (isSel) 1.06f else 1f,
                                animationSpec = spring(dampingRatio = 0.85f, stiffness = 520f),
                                label = "QuickSymScale"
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
                                    color = if (isSel) palette.accentText else palette.keyText,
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
