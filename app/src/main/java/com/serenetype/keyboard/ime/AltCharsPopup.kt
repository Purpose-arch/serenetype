package com.serenetype.keyboard.ime

import java.util.Locale

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import com.serenetype.keyboard.theme.SereneDockPhysics
import com.serenetype.keyboard.theme.SereneMotion
import com.serenetype.keyboard.theme.liquidGlassBackdropSource
import com.serenetype.keyboard.theme.rememberLiquidGlassBackdropState
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.tanh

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
    glassRimEnabled: Boolean = false,
    showKeyBorder: Boolean = false,
    morphedFromPreview: Boolean = false,
    onDismiss: () -> Unit,
    onSelectAlt: (String) -> Unit
) {
    if (alts.isEmpty()) return
    val density = LocalDensity.current
    val altCellPx = with(density) { 40.dp.toPx() }
    val altGapPx = with(density) { 4.dp.toPx() }
    val altPadPx = with(density) { 6.dp.toPx() }
    val altMarginPx = with(density) { 4.dp.toPx() }
    val altOffsetY = with(density) { (-62).dp.roundToPx() }
    val previewWidthPx = with(density) { 50.dp.toPx() }
    val cornerRadPx = with(density) { 16.dp.toPx() }
    val rimWidthPx = with(density) { 0.9.dp.toPx() }
    val shadowDropPx = with(density) { 2.5.dp.toPx() }
    val pillRadiusPx = with(density) { 11.dp.toPx() }
    val pillStrokePx = with(density) { 0.85.dp.toPx() }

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
    val isInBar = selectedIdx in alts.indices
    val initialIdx = if (isInBar) selectedIdx else 0

    // Kyant0/AndroidLiquidGlass-inspired damped spring animation:
    // tracks both continuous index position and instantaneous velocity for volume-preserving squash & stretch.
    // Remember whether the pill was visible so re-entering the bar after dragging down snaps directly
    // to the hovered item instead of flying across from the leftmost cell (index 0).
    val pillIndexAnim = remember(alts) { Animatable(initialIdx.toFloat()) }
    var wasInBar by remember(alts) { mutableStateOf(isInBar) }
    LaunchedEffect(selectedIdx, alts) {
        if (selectedIdx in alts.indices) {
            if (!wasInBar) {
                pillIndexAnim.snapTo(selectedIdx.toFloat())
                wasInBar = true
            } else {
                pillIndexAnim.animateTo(
                    targetValue = selectedIdx.toFloat(),
                    animationSpec = SereneDockPhysics.StickyPillSpring
                )
            }
        } else {
            wasInBar = false
        }
    }

    val isDragging = !touchRootX.isNaN()
    val pressScale by animateFloatAsState(
        targetValue = if (isDragging) SereneDockPhysics.StickyDragPressScale else 1f,
        animationSpec = SereneDockPhysics.StickyPressSpring,
        label = "AltLiquidPressScale"
    )

    val showOuterRim = (glassRimEnabled || showKeyBorder) &&
        (palette.glassRimTop != Color.Transparent || palette.glassRimBottom != Color.Transparent || palette.keyBorder != Color.Transparent)
    val outerRimBrush = remember(palette.glassRimTop, palette.glassRimBottom, palette.keyBorder) {
        val top = if (palette.glassRimTop != Color.Transparent) palette.glassRimTop else palette.keyBorder
        val bot = if (palette.glassRimBottom != Color.Transparent) palette.glassRimBottom else palette.keyBorder
        Brush.verticalGradient(listOf(top, bot))
    }
    val showPillRim = glassRimEnabled && (palette.glassRimTop != Color.Transparent || palette.glassRimBottom != Color.Transparent)
    val pillRimBrush = remember(palette.glassRimTop, palette.glassRimBottom, palette.keyBorder) {
        val top = if (palette.glassRimTop != Color.Transparent) palette.glassRimTop else palette.keyBorder
        val bot = if (palette.glassRimBottom != Color.Transparent) palette.glassRimBottom else palette.keyBorder
        Brush.verticalGradient(listOf(top, bot))
    }
    val shadowScratchPath = remember { Path() }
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

    val morphScaleAnim = remember(alts) { Animatable(0f) }
    val contentAlphaAnim = remember(alts) { Animatable(if (morphedFromPreview) 0.25f else 0f) }
    LaunchedEffect(alts, morphedFromPreview) {
        if (morphedFromPreview) {
            morphScaleAnim.snapTo(0f)
            contentAlphaAnim.snapTo(0.25f)
            coroutineScope {
                launch { morphScaleAnim.animateTo(1f, SereneMotion.AppleSnappy) }
                launch { contentAlphaAnim.animateTo(1f, tween(110, easing = SereneMotion.AppleEase)) }
            }
        } else {
            morphScaleAnim.snapTo(0f)
            contentAlphaAnim.snapTo(0f)
            coroutineScope {
                launch { morphScaleAnim.animateTo(1f, tween(120, easing = SereneMotion.AppleEase)) }
                launch { contentAlphaAnim.animateTo(1f, tween(120, easing = SereneMotion.AppleEase)) }
            }
        }
    }

    val startRatioX = (previewWidthPx / popupW.coerceAtLeast(1f)).coerceIn(0.28f, 0.92f)
    val pivotFractionX = if (hasValidAnchor && popupW > 0f) {
        ((anchorCenterX - clampedLeft) / popupW).coerceIn(0.12f, 0.88f)
    } else 0.5f

    Popup(
        alignment = Alignment.TopCenter,
        offset = IntOffset(altOffsetX, altOffsetY),
        onDismissRequest = onDismiss,
        properties = PopupProperties(focusable = false, clippingEnabled = false)
    ) {
        Box(
            modifier = Modifier
                .graphicsLayer {
                    val p = morphScaleAnim.value.coerceIn(0f, 1.08f)
                    if (morphedFromPreview) {
                        transformOrigin = TransformOrigin(pivotFractionX, 0.5f)
                        scaleX = startRatioX + (1f - startRatioX) * p
                        scaleY = 0.96f + 0.04f * p.coerceIn(0f, 1f)
                        alpha = 1f
                    } else {
                        val s = 0.92f + 0.08f * p
                        scaleX = s
                        scaleY = s
                        alpha = p.coerceIn(0f, 1f)
                    }
                }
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
                    if (glassRimEnabled) {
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
                .padding(horizontal = 6.dp, vertical = 8.dp)
        ) {
            val altBackdropState = rememberLiquidGlassBackdropState()
            val rowWidthPx = (alts.size * altCellPx + (alts.size - 1).coerceAtLeast(0) * altGapPx).coerceAtLeast(altCellPx)
            val baseLeft = pillIndexAnim.value * stepPx
            val stickyPullPx = if (!touchRootX.isNaN() && alts.size > 1) {
                val contentStartX = clampedLeft + altPadPx
                val pillCenterInRoot = contentStartX + baseLeft + altCellPx / 2f
                SereneDockPhysics.stickyPullPx(
                    touchPos = touchRootX,
                    pillCenterPos = pillCenterInRoot,
                    cellSizePx = altCellPx,
                )
            } else {
                0f
            }
            val pillLeftPx = (baseLeft + stickyPullPx).coerceIn(0f, (rowWidthPx - altCellPx).coerceAtLeast(0f))
            val (stretchX, squashY) = SereneDockPhysics.stickyPillScale(
                velocity = pillIndexAnim.velocity,
                pressScale = pressScale,
            )
            val pillShape = remember { RoundedCornerShape(11.dp) }

            Box(modifier = Modifier.graphicsLayer { alpha = contentAlphaAnim.value }) {
                Row(
                    modifier = Modifier.liquidGlassBackdropSource(altBackdropState),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    alts.forEachIndexed { idx, rawAlt ->
                        val alt = if (uppercaseAlts) rawAlt.uppercase(Locale.ROOT) else rawAlt
                        val isSel = idx == selectedIdx
                        val cellScale by animateFloatAsState(
                            targetValue = if (isSel) 1f + SereneDockPhysics.LensMagnify else 1f,
                            animationSpec = SereneDockPhysics.StickyLensSpring,
                            label = "AltCellScale"
                        )
                        val cellColor by animateColorAsState(
                            targetValue = if (isSel) palette.keyText else palette.keyText.copy(alpha = 0.80f),
                            animationSpec = tween(90),
                            label = "AltCellColor"
                        )
                        val latestOnSelectAlt by rememberUpdatedState(onSelectAlt)
                        val latestOnDismiss by rememberUpdatedState(onDismiss)
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .graphicsLayer { scaleX = cellScale; scaleY = cellScale }
                                .clip(RoundedCornerShape(11.dp))
                                .pointerInput(alt) {
                                    detectTapGestures(onTap = {
                                        latestOnSelectAlt(alt)
                                        latestOnDismiss()
                                    })
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = alt,
                                color = cellColor,
                                fontSize = 20.sp,
                                fontWeight = if (isSel) FontWeight.SemiBold else FontWeight.Normal,
                                fontFamily = fontFamily,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }

                if (selectedIdx in alts.indices) {
                    Box(
                        modifier = Modifier
                            .offset { IntOffset(pillLeftPx.roundToInt(), 0) }
                            .size(40.dp)
                            .graphicsLayer {
                                scaleX = stretchX
                                scaleY = squashY
                            }
                            .clip(pillShape)
                            .background(palette.accent.copy(alpha = 0.24f), pillShape)
                            .then(
                                if (showPillRim) Modifier.border(0.85.dp, pillRimBrush, pillShape)
                                else Modifier
                            )
                    )
                }
            }
        }
    }
}
