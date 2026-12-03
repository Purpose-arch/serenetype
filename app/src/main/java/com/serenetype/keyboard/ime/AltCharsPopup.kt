package com.serenetype.keyboard.ime

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.serenetype.keyboard.theme.KeyboardPalette
import com.serenetype.keyboard.theme.SereneMotion
import kotlin.math.abs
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
    touchRootX: Float = Float.NaN,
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
    val altCellPx = with(density) { 40.dp.toPx() }
    val altGapPx = with(density) { 4.dp.toPx() }
    val altPadPx = with(density) { 6.dp.toPx() }
    val altMarginPx = with(density) { 4.dp.toPx() }
    val altOffsetY = with(density) { (-58).dp.roundToPx() }
    val pillRadiusPx = with(density) { 11.dp.toPx() }
    val pillStrokePx = with(density) { 0.9.dp.toPx() }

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

    val stepPx = altCellPx + altGapPx
    val contentStartX = clampedLeft + altPadPx
    val safeSelectedIdx = selectedIdx.coerceIn(0, alts.lastIndex)

    // Continuous iOS-style sticky/stretchy liquid-glass pill tracking
    val rawFloatIdx = if (touchRootX.isFinite() && hasValidAnchor && alts.size > 1) {
        ((touchRootX - contentStartX - altCellPx / 2f) / stepPx).coerceIn(0f, alts.lastIndex.toFloat())
    } else {
        safeSelectedIdx.toFloat()
    }
    val delta = (rawFloatIdx - safeSelectedIdx.toFloat()).coerceIn(-0.92f, 0.92f)
    val stickyPull = delta * 0.36f
    val targetCenterX = safeSelectedIdx * stepPx + altCellPx / 2f + stickyPull * stepPx
    val targetWidth = altCellPx + abs(delta) * (altCellPx * 0.36f)

    val pillCenterX by animateFloatAsState(
        targetValue = targetCenterX,
        animationSpec = spring(dampingRatio = 0.68f, stiffness = 560f),
        label = "AltLiquidPillX"
    )
    val pillWidth by animateFloatAsState(
        targetValue = targetWidth,
        animationSpec = spring(dampingRatio = 0.65f, stiffness = 520f),
        label = "AltLiquidPillW"
    )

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
    val pillRimColor = Color.White.copy(alpha = if (isDark) 0.42f else 0.78f)
    val popupShape = remember { RoundedCornerShape(16.dp) }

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
        Box(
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
                    elevation = 10.dp,
                    shape = popupShape,
                    ambientColor = Color.Black.copy(alpha = 0.26f),
                    spotColor = Color.Black.copy(alpha = 0.32f)
                )
                .clip(popupShape)
                .background(palette.popupBackground)
                .background(glassSheenBrush)
                .border(0.9.dp, outerRimBrush, popupShape)
                .padding(6.dp)
        ) {
            Row(
                modifier = Modifier.drawBehind {
                    if (selectedIdx in alts.indices) {
                        val w = pillWidth.coerceAtLeast(altCellPx)
                        val left = (pillCenterX - w / 2f).coerceIn(0f, (size.width - w).coerceAtLeast(0f))
                        val h = size.height
                        val cr = CornerRadius(pillRadiusPx, pillRadiusPx)
                        drawRoundRect(
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    palette.accent.copy(alpha = 0.94f),
                                    palette.accent
                                ),
                                startY = 0f,
                                endY = h
                            ),
                            topLeft = Offset(left, 0f),
                            size = Size(w, h),
                            cornerRadius = cr
                        )
                        drawRoundRect(
                            brush = Brush.verticalGradient(
                                colors = listOf(
                                    Color.White.copy(alpha = 0.34f),
                                    Color.Transparent
                                ),
                                startY = 0f,
                                endY = h * 0.55f
                            ),
                            topLeft = Offset(left, 0f),
                            size = Size(w, h),
                            cornerRadius = cr
                        )
                        drawRoundRect(
                            color = pillRimColor,
                            topLeft = Offset(left + pillStrokePx / 2f, pillStrokePx / 2f),
                            size = Size(w - pillStrokePx, h - pillStrokePx),
                            cornerRadius = cr,
                            style = Stroke(width = pillStrokePx)
                        )
                    }
                },
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                alts.forEachIndexed { idx, rawAlt ->
                    val alt = if (uppercaseAlts) rawAlt.uppercase() else rawAlt
                    val isSel = idx == selectedIdx
                    val cellScale by animateFloatAsState(
                        targetValue = if (isSel) 1.10f else 1f,
                        animationSpec = spring(dampingRatio = 0.65f, stiffness = Spring.StiffnessMedium),
                        label = "AltCellScale"
                    )
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .graphicsLayer { scaleX = cellScale; scaleY = cellScale }
                            .clip(RoundedCornerShape(11.dp))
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
                            fontWeight = if (isSel) FontWeight.SemiBold else FontWeight.Normal,
                            fontFamily = fontFamily,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }
    }
}
