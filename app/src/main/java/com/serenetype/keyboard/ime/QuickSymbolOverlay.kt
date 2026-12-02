package com.serenetype.keyboard.ime

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.graphicsLayer
import com.serenetype.keyboard.theme.SereneMotion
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.Rect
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
        val maxCellDp = ((maxAvailDp - padDp * 2 - gapDp * (cols - 1)) / cols).coerceIn(30.dp, 42.dp)
        val cellSizeDp = maxCellDp
        Column(
            modifier = Modifier
                .onGloballyPositioned { coords -> onBoundsChange(coords.boundsInRoot()) }
                .shadow(
                    elevation = 6.dp,
                    shape = RoundedCornerShape(14.dp),
                    ambientColor = Color.Black.copy(alpha = 0.24f),
                    spotColor = Color.Black.copy(alpha = 0.28f)
                )
                .clip(RoundedCornerShape(14.dp))
                .background(palette.popupBackground)
                .border(0.75.dp, palette.divider, RoundedCornerShape(14.dp))
                .padding(padDp),
            verticalArrangement = Arrangement.spacedBy(gapDp)
        ) {
            for (r in 0 until rowsCount) {
                Row(horizontalArrangement = Arrangement.spacedBy(gapDp)) {
                    for (c in 0 until cols) {
                        val idx = r * cols + c
                        if (idx < quickSymbols.size) {
                            val isSel = idx == selectedIdx
                            val qBg by animateColorAsState(
                                targetValue = if (isSel) palette.accent else palette.funcKeyBackground,
                                animationSpec = tween(75),
                                label = "QuickSymBg"
                            )
                            val qScale by animateFloatAsState(
                                targetValue = if (isSel) 1.06f else 1f,
                                animationSpec = SereneMotion.PressSpring,
                                label = "QuickSymScale"
                            )
                            Box(
                                modifier = Modifier
                                    .size(cellSizeDp)
                                    .graphicsLayer { scaleX = qScale; scaleY = qScale }
                                    .clip(RoundedCornerShape(9.dp))
                                    .background(qBg),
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
