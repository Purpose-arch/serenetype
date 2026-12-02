package com.serenetype.keyboard.ime

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.getValue
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.graphicsLayer
import com.serenetype.keyboard.theme.SereneMotion
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.serenetype.keyboard.theme.KeyboardPalette
import kotlin.math.roundToInt

internal fun computeAltPopupClampedLeft(
    anchorCenterX: Float,
    itemCount: Int,
    cellPx: Float,
    gapPx: Float,
    padPx: Float,
    containerWidthPx: Float,
    marginPx: Float
): Float {
    val popupW = itemCount * cellPx + (itemCount - 1).coerceAtLeast(0) * gapPx + padPx * 2f
    val idealLeft = anchorCenterX - popupW / 2f
    return if (containerWidthPx > 0f) {
        val maxLeft = (containerWidthPx - popupW - marginPx).coerceAtLeast(marginPx)
        idealLeft.coerceIn(marginPx, maxLeft)
    } else {
        idealLeft
    }
}

internal fun computeAltPopupIndex(
    touchRootX: Float,
    anchorCenterX: Float,
    itemCount: Int,
    cellPx: Float,
    gapPx: Float,
    padPx: Float,
    containerWidthPx: Float,
    marginPx: Float
): Int {
    if (itemCount <= 1) return 0
    val stepPx = cellPx + gapPx
    val clampedLeft = computeAltPopupClampedLeft(
        anchorCenterX = anchorCenterX,
        itemCount = itemCount,
        cellPx = cellPx,
        gapPx = gapPx,
        padPx = padPx,
        containerWidthPx = containerWidthPx,
        marginPx = marginPx
    )
    val contentStartX = clampedLeft + padPx
    return ((touchRootX - contentStartX) / stepPx).toInt().coerceIn(0, itemCount - 1)
}

@Composable
internal fun AltCharsPopup(
    alts: List<String>,
    uppercaseAlts: Boolean,
    selectedIdx: Int,
    anchorCenterX: Float,
    hasValidAnchor: Boolean,
    containerWidthPx: Float,
    fontFamily: FontFamily,
    palette: KeyboardPalette,
    onDismiss: () -> Unit,
    onSelectAlt: (String) -> Unit
) {
    if (alts.isEmpty()) return
    val density = LocalDensity.current
    val altCellPx = with(density) { 38.dp.toPx() }
    val altGapPx = with(density) { 4.dp.toPx() }
    val altPadPx = with(density) { 4.dp.toPx() }
    val altMarginPx = with(density) { 4.dp.toPx() }
    val altOffsetY = with(density) { (-52).dp.roundToPx() }
    val popupW = alts.size * altCellPx + (alts.size - 1).coerceAtLeast(0) * altGapPx + altPadPx * 2f
    val idealLeft = anchorCenterX - popupW / 2f
    val clampedLeft = computeAltPopupClampedLeft(
        anchorCenterX = anchorCenterX,
        itemCount = alts.size,
        cellPx = altCellPx,
        gapPx = altGapPx,
        padPx = altPadPx,
        containerWidthPx = containerWidthPx,
        marginPx = altMarginPx
    )
    val altOffsetX = if (hasValidAnchor) (clampedLeft - idealLeft).roundToInt() else 0

    val enterAnim = remember(alts) { Animatable(0f) }
    LaunchedEffect(alts) {
        enterAnim.snapTo(0f)
        enterAnim.animateTo(1f, SereneMotion.PressSpring)
    }

    Popup(
        alignment = Alignment.TopCenter,
        offset = IntOffset(altOffsetX, altOffsetY),
        onDismissRequest = onDismiss,
        properties = PopupProperties(focusable = false, clippingEnabled = false)
    ) {
        Row(
            modifier = Modifier
                .graphicsLayer {
                    val p = enterAnim.value
                    val s = 0.86f + 0.14f * p
                    scaleX = s
                    scaleY = s
                    alpha = p.coerceIn(0f, 1f)
                    translationY = (1f - p) * 14f
                }
                .shadow(
                    elevation = 6.dp,
                    shape = RoundedCornerShape(12.dp),
                    ambientColor = Color.Black.copy(alpha = 0.24f),
                    spotColor = Color.Black.copy(alpha = 0.28f)
                )
                .clip(RoundedCornerShape(12.dp))
                .background(palette.popupBackground)
                .border(0.8.dp, palette.divider, RoundedCornerShape(12.dp))
                .padding(4.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            alts.forEachIndexed { idx, rawAlt ->
                val alt = if (uppercaseAlts) rawAlt.uppercase() else rawAlt
                val isSel = idx == selectedIdx
                val cellBg by animateColorAsState(
                    targetValue = if (isSel) palette.accent else Color.Transparent,
                    animationSpec = tween(75),
                    label = "AltCellBg"
                )
                val cellScale by animateFloatAsState(
                    targetValue = if (isSel) 1.06f else 1f,
                    animationSpec = SereneMotion.PressSpring,
                    label = "AltCellScale"
                )
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .graphicsLayer { scaleX = cellScale; scaleY = cellScale }
                        .clip(RoundedCornerShape(8.dp))
                        .background(cellBg)
                        .pointerInput(alt) {
                            detectTapGestures(onTap = {
                                onSelectAlt(alt)
                                onDismiss()
                            })
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = alt,
                        color = if (isSel) palette.accentText else palette.popupText,
                        fontSize = 20.sp,
                        fontFamily = fontFamily,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }
}
