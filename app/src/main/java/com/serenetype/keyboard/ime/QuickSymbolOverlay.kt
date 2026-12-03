package com.serenetype.keyboard.ime

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Spring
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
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
import com.serenetype.keyboard.data.KeyboardConfig
import com.serenetype.keyboard.data.QuickPopupAnim
import com.serenetype.keyboard.theme.KeyboardPalette
import kotlin.math.roundToInt

@Composable
internal fun QuickSymbolOverlay(
    visible: Boolean,
    quickSymbols: List<String>,
    selectedIdx: Int,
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
    val isDark = palette.popupBackground.luminance() < 0.5f
    val glassSheenBrush = remember(palette.popupBackground, isDark) {
        Brush.verticalGradient(
            listOf(
                Color.White.copy(alpha = if (isDark) 0.11f else 0.44f),
                Color.Transparent,
                Color.Black.copy(alpha = if (isDark) 0.10f else 0.04f)
            )
        )
    }
    val outerRimBrush = remember(palette.glassRimTop, palette.glassRimBottom, palette.divider, isDark) {
        val top = if (palette.glassRimTop != Color.Transparent) palette.glassRimTop else Color.White.copy(alpha = if (isDark) 0.28f else 0.85f)
        val bot = if (palette.glassRimBottom != Color.Transparent) palette.glassRimBottom else palette.divider
        Brush.verticalGradient(listOf(top, bot))
    }
    val popupShape = remember { RoundedCornerShape(16.dp) }

    AnimatedVisibility(
        visible = visible && quickSymbols.isNotEmpty(),
        enter = when (config.quickSymbolPopupAnim) {
            QuickPopupAnim.NONE -> EnterTransition.None
            QuickPopupAnim.POP -> fadeIn(tween(80)) + scaleIn(tween(110), initialScale = 0.86f)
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
        val stepPx = cellPx + gapPx
        val pillRadiusPx = with(density) { 10.dp.toPx() }
        val pillStrokePx = with(density) { 0.9.dp.toPx() }
        val pillRimColor = Color.White.copy(alpha = if (isDark) 0.42f else 0.78f)

        val safeIdx = selectedIdx.coerceIn(0, (quickSymbols.size - 1).coerceAtLeast(0))
        val targetCol = safeIdx % cols
        val targetRow = safeIdx / cols

        val pillX by animateFloatAsState(
            targetValue = targetCol * stepPx,
            animationSpec = spring(dampingRatio = 0.68f, stiffness = 560f),
            label = "QuickLiquidPillX"
        )
        val pillY by animateFloatAsState(
            targetValue = targetRow * stepPx,
            animationSpec = spring(dampingRatio = 0.68f, stiffness = 560f),
            label = "QuickLiquidPillY"
        )

        Column(
            modifier = Modifier
                .onGloballyPositioned { coords -> onBoundsChange(coords.boundsInRoot()) }
                .shadow(
                    elevation = 10.dp,
                    shape = popupShape,
                    ambientColor = Color.Black.copy(alpha = 0.26f),
                    spotColor = Color.Black.copy(alpha = 0.32f)
                )
                .clip(popupShape)
                .background(palette.popupBackground)
                .background(glassSheenBrush)
                .border(0.9.dp, outerRimBrush, popupShape)
                .padding(padDp)
                .drawBehind {
                    if (selectedIdx in quickSymbols.indices) {
                        val cr = CornerRadius(pillRadiusPx, pillRadiusPx)
                        drawRoundRect(
                            brush = Brush.verticalGradient(
                                colors = listOf(palette.accent.copy(alpha = 0.94f), palette.accent),
                                startY = pillY,
                                endY = pillY + cellPx
                            ),
                            topLeft = Offset(pillX, pillY),
                            size = Size(cellPx, cellPx),
                            cornerRadius = cr
                        )
                        drawRoundRect(
                            brush = Brush.verticalGradient(
                                colors = listOf(Color.White.copy(alpha = 0.34f), Color.Transparent),
                                startY = pillY,
                                endY = pillY + cellPx * 0.55f
                            ),
                            topLeft = Offset(pillX, pillY),
                            size = Size(cellPx, cellPx),
                            cornerRadius = cr
                        )
                        drawRoundRect(
                            color = pillRimColor,
                            topLeft = Offset(pillX + pillStrokePx / 2f, pillY + pillStrokePx / 2f),
                            size = Size(cellPx - pillStrokePx, cellPx - pillStrokePx),
                            cornerRadius = cr,
                            style = Stroke(width = pillStrokePx)
                        )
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
                                targetValue = if (isSel) 1.09f else 1f,
                                animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMedium),
                                label = "QuickSymScale"
                            )
                            Box(
                                modifier = Modifier
                                    .size(cellSizeDp)
                                    .graphicsLayer { scaleX = qScale; scaleY = qScale }
                                    .clip(RoundedCornerShape(10.dp)),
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
                                    color = if (isSel) palette.accentText else palette.popupText,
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
