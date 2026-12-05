package com.serenetype.keyboard.ime

import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.serenetype.keyboard.data.KeyboardConfig
import com.serenetype.keyboard.data.LocalAppStrings
import com.serenetype.keyboard.data.imeFullWidthLabel
import com.serenetype.keyboard.theme.KeyboardPalette
import com.serenetype.keyboard.theme.SereneMotion
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlin.math.abs

internal const val FLOATING_HANDLE_HEIGHT_DP = 32f
internal const val FLOATING_DOCK_SNAP_THRESHOLD_DP = -20f
private const val FLOATING_MIN_RUBBER_BAND_Y_DP = -34f

@Composable
internal fun FloatingKeyboardContainer(
    isFloating: Boolean,
    showBottomStrip: Boolean,
    screenWidthDp: Int,
    screenHeightDp: Int,
    rootHeightPx: Float,
    floatingBottomRestDp: Float,
    cardRadiusDp: Float,
    cardRadiusPx: Float,
    cardShape: Shape,
    cardRimBrush: Brush?,
    config: KeyboardConfig,
    palette: KeyboardPalette,
    rootCoords: LayoutCoordinates?,
    uiScope: CoroutineScope,
    dragOffsetYDp: Float,
    onDragOffsetYDpChange: (Float) -> Unit,
    onHaptic: () -> Unit,
    onLightHaptic: () -> Unit,
    onToggleFloating: () -> Unit,
    onUpdateFloatingPosition: (Float, Float) -> Unit,
    onFloatingDraggingChanged: (Boolean) -> Unit,
    onFloatingCardBoundsChanged: (Rect?) -> Unit,
    content: @Composable BoxScope.() -> Unit
) {
    val densityForFloat = LocalDensity.current
    var dragOffsetXDp by remember(isFloating) { mutableFloatStateOf(config.floatingOffsetX) }
    var floatingCardHeightPx by remember { mutableFloatStateOf(0f) }
    var isDraggingFloating by remember { mutableStateOf(false) }
    var floatingCardCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var handleCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }

    val statusTopDp = WindowInsets.statusBars.asPaddingValues().calculateTopPadding().value
    val effectiveHeightDp = if (rootHeightPx > 0f) with(densityForFloat) { rootHeightPx.toDp().value } else screenHeightDp.toFloat()
    val minFloatingWidthDp = minOf(300f, screenWidthDp * 0.92f)
    val floatingCardWidthDp = (screenWidthDp * config.floatingWidthFraction).coerceIn(minFloatingWidthDp, screenWidthDp * 0.96f)
    val cardHeightDp = with(densityForFloat) { floatingCardHeightPx.toDp().value }.coerceAtLeast(220f)
    val maxFloatX = ((screenWidthDp - floatingCardWidthDp) * 0.5f).coerceAtLeast(0f)
    val maxFloatY = (effectiveHeightDp - cardHeightDp - floatingBottomRestDp - statusTopDp - 12f).coerceAtLeast(48f)

    val latestMaxFloatX by rememberUpdatedState(maxFloatX)
    val latestMaxFloatY by rememberUpdatedState(maxFloatY)
    val latestRootCoords by rememberUpdatedState(rootCoords)
    val latestDragOffsetYDp by rememberUpdatedState(dragOffsetYDp)
    val latestOnHaptic by rememberUpdatedState(onHaptic)
    val latestOnToggleFloating by rememberUpdatedState(onToggleFloating)
    val latestOnUpdateFloatingPosition by rememberUpdatedState(onUpdateFloatingPosition)
    val latestOnFloatingDraggingChanged by rememberUpdatedState(onFloatingDraggingChanged)
    val latestOnFloatingCardBoundsChanged by rememberUpdatedState(onFloatingCardBoundsChanged)

    val isInDockZone = isFloating && isDraggingFloating && dragOffsetYDp <= FLOATING_DOCK_SNAP_THRESHOLD_DP
    val floatingDragScale by animateFloatAsState(
        targetValue = when {
            isInDockZone -> 0.972f
            isFloating && isDraggingFloating -> 1.016f
            else -> 1f
        },
        animationSpec = SereneMotion.AppleSnappy,
        label = "FloatingDragScale",
    )
    val dockBorderAlpha by animateFloatAsState(
        targetValue = if (isInDockZone) 1f else 0f,
        animationSpec = tween(130, easing = SereneMotion.AppleEase),
        label = "FloatingDockBorderAlpha",
    )
    val handleScaleX by animateFloatAsState(
        targetValue = if (isInDockZone) 1.25f else 1f,
        animationSpec = SereneMotion.AppleSnappy,
        label = "FloatingHandleScale",
    )

    LaunchedEffect(isInDockZone) {
        if (isInDockZone) {
            latestOnHaptic()
        } else if (isFloating && isDraggingFloating) {
            onLightHaptic()
        }
    }
    LaunchedEffect(isFloating) {
        if (!isFloating) {
            isDraggingFloating = false
            floatingCardCoords = null
            latestOnFloatingCardBoundsChanged(null)
        }
    }
    LaunchedEffect(config.floatingOffsetX, config.floatingOffsetY, isFloating) {
        if (isFloating && !isDraggingFloating) {
            dragOffsetXDp = config.floatingOffsetX.coerceIn(-maxFloatX, maxFloatX)
            onDragOffsetYDpChange(config.floatingOffsetY.coerceIn(0f, maxFloatY))
        }
    }
    LaunchedEffect(
        isDraggingFloating,
        isFloating,
        dragOffsetXDp,
        dragOffsetYDp,
        floatingDragScale,
        floatingCardHeightPx,
        screenWidthDp,
        screenHeightDp,
        rootHeightPx,
    ) {
        if (isFloating && !isDraggingFloating && dragOffsetYDp >= 0f && abs(floatingDragScale - 1f) < 0.002f) {
            withFrameNanos { }
            floatingCardCoords?.takeIf { it.isAttached }?.let {
                latestOnFloatingCardBoundsChanged(it.boundsInWindow())
            }
        }
    }
    LaunchedEffect(maxFloatX, maxFloatY, isFloating) {
        if (isFloating && !isDraggingFloating) {
            val clampedX = dragOffsetXDp.coerceIn(-maxFloatX, maxFloatX)
            val clampedY = dragOffsetYDp.coerceIn(0f, maxFloatY)
            if (clampedX != dragOffsetXDp) dragOffsetXDp = clampedX
            if (clampedY != dragOffsetYDp) onDragOffsetYDpChange(clampedY)
        }
    }

    val cardModifier = (if (isFloating) {
        Modifier
            .width(floatingCardWidthDp.dp)
            .graphicsLayer {
                val maxXPx = maxFloatX * density
                translationX = (dragOffsetXDp * density).coerceIn(-maxXPx, maxXPx)
                translationY = -(dragOffsetYDp.coerceIn(FLOATING_MIN_RUBBER_BAND_Y_DP, maxFloatY) * density)
                scaleX = floatingDragScale
                scaleY = floatingDragScale
                shadowElevation = (if (isDraggingFloating) 20f else 12f) * density
                shape = cardShape
                clip = cardRadiusDp > 0f
            }
            .onSizeChanged { floatingCardHeightPx = it.height.toFloat() }
            .onGloballyPositioned { coords ->
                floatingCardCoords = coords
                if (!isDraggingFloating && abs(floatingDragScale - 1f) < 0.002f) {
                    latestOnFloatingCardBoundsChanged(coords.boundsInWindow())
                }
            }
    } else {
        Modifier.fillMaxWidth()
    })
        .then(if (!isFloating && cardRadiusDp > 0f) Modifier.clip(cardShape) else Modifier)
        .background(palette.trayBackground, cardShape)
        .then(
            if (cardRimBrush != null) {
                if (showBottomStrip || isFloating) {
                    Modifier.border(config.cardBorderWidthDp.coerceIn(0.5f, 3.0f).dp, cardRimBrush, cardShape)
                } else {
                    Modifier.drawWithContent {
                        drawContent()
                        val strokePx = config.cardBorderWidthDp.coerceIn(0.5f, 3.0f).dp.toPx()
                        val half = strokePx * 0.5f
                        val r = cardRadiusPx.coerceAtMost(minOf(size.width, size.height) * 0.5f)
                        val rimPath = Path().apply {
                            moveTo(half, size.height)
                            lineTo(half, r)
                            if (r > 0.5f) {
                                arcTo(
                                    rect = Rect(half, half, r * 2f - half, r * 2f - half),
                                    startAngleDegrees = 180f,
                                    sweepAngleDegrees = 90f,
                                    forceMoveTo = false,
                                )
                            } else {
                                lineTo(half, half)
                            }
                            lineTo(size.width - r, half)
                            if (r > 0.5f) {
                                arcTo(
                                    rect = Rect(size.width - r * 2f + half, half, size.width - half, r * 2f - half),
                                    startAngleDegrees = 270f,
                                    sweepAngleDegrees = 90f,
                                    forceMoveTo = false,
                                )
                            } else {
                                lineTo(size.width - half, half)
                            }
                            lineTo(size.width - half, size.height)
                        }
                        drawPath(
                            path = rimPath,
                            brush = cardRimBrush,
                            style = Stroke(width = strokePx, cap = StrokeCap.Butt),
                        )
                    }
                }
            } else Modifier
        )

    Box(modifier = cardModifier) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Box(modifier = Modifier.fillMaxWidth()) {
                content()
            }
            if (isFloating) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(FLOATING_HANDLE_HEIGHT_DP.dp)
                        .onGloballyPositioned { handleCoords = it }
                        .pointerInput(isFloating) {
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                fun toRoot(localPos: Offset): Offset {
                                    val rCoords = latestRootCoords
                                    val hCoords = handleCoords
                                    return if (rCoords != null && rCoords.isAttached && hCoords != null && hCoords.isAttached) {
                                        rCoords.localPositionOf(hCoords, localPos)
                                    } else {
                                        localPos
                                    }
                                }

                                var prevRootPos = toRoot(down.position)
                                val touchSlop = viewConfiguration.touchSlop
                                var totalMovePx = 0f
                                var started = false

                                try {
                                    while (true) {
                                        val event = awaitPointerEvent()
                                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                        if (!change.pressed) {
                                            if (started) {
                                                val currentY = latestDragOffsetYDp
                                                val shouldDock = currentY <= FLOATING_DOCK_SNAP_THRESHOLD_DP
                                                isDraggingFloating = false
                                                latestOnFloatingDraggingChanged(false)
                                                if (shouldDock) {
                                                    dragOffsetXDp = 0f
                                                    onDragOffsetYDpChange(0f)
                                                    latestOnUpdateFloatingPosition(0f, 0f)
                                                    latestOnToggleFloating()
                                                } else {
                                                    val targetY = currentY.coerceIn(0f, latestMaxFloatY)
                                                    if (currentY < 0f) {
                                                        val startY = currentY
                                                        uiScope.launch {
                                                            animate(
                                                                initialValue = startY,
                                                                targetValue = 0f,
                                                                animationSpec = SereneMotion.AppleSnappy,
                                                            ) { value, _ ->
                                                                onDragOffsetYDpChange(value)
                                                            }
                                                            floatingCardCoords?.takeIf { it.isAttached }?.let {
                                                                latestOnFloatingCardBoundsChanged(it.boundsInWindow())
                                                            }
                                                        }
                                                    } else {
                                                        floatingCardCoords?.takeIf { it.isAttached }?.let {
                                                            latestOnFloatingCardBoundsChanged(it.boundsInWindow())
                                                        }
                                                    }
                                                    latestOnUpdateFloatingPosition(dragOffsetXDp, targetY)
                                                }
                                            }
                                            break
                                        }
                                        val curRootPos = toRoot(change.position)
                                        val delta = curRootPos - prevRootPos
                                        prevRootPos = curRootPos
                                        if (!started) {
                                            totalMovePx += delta.getDistance()
                                            if (totalMovePx > touchSlop) {
                                                started = true
                                                isDraggingFloating = true
                                                latestOnFloatingDraggingChanged(true)
                                            }
                                        }
                                        if (started) {
                                            change.consume()
                                            val dxDp = with(densityForFloat) { delta.x.toDp().value }
                                            val dyDp = with(densityForFloat) { delta.y.toDp().value }
                                            dragOffsetXDp = (dragOffsetXDp + dxDp).coerceIn(-latestMaxFloatX, latestMaxFloatX)
                                            val curY = latestDragOffsetYDp
                                            val nextRawY = curY - dyDp
                                            val updatedY = when {
                                                nextRawY >= 0f -> nextRawY.coerceAtMost(latestMaxFloatY)
                                                dyDp > 0f -> (curY - dyDp * 0.72f).coerceIn(FLOATING_MIN_RUBBER_BAND_Y_DP, latestMaxFloatY)
                                                else -> (curY - dyDp * 0.85f).coerceIn(FLOATING_MIN_RUBBER_BAND_Y_DP, latestMaxFloatY)
                                            }
                                            onDragOffsetYDpChange(updatedY)
                                        }
                                    }
                                } finally {
                                    if (isDraggingFloating) {
                                        isDraggingFloating = false
                                        latestOnFloatingDraggingChanged(false)
                                    }
                                }
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    Box(
                        modifier = Modifier
                            .width(48.dp)
                            .height(4.5.dp)
                            .graphicsLayer { scaleX = handleScaleX }
                            .clip(CircleShape)
                            .background(
                                if (isInDockZone) palette.keyText.copy(alpha = 0.9f)
                                else palette.secondaryText.copy(alpha = 0.45f)
                            )
                    )
                }
            }
        }

        if (isFloating) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .graphicsLayer { alpha = dockBorderAlpha }
                    .border(2.5.dp, palette.keyText, cardShape)
            )
        }
    }
}

@Composable
internal fun OneHandedSideHandle(
    palette: KeyboardPalette,
    onExpand: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (isPressed) 0.92f else 1f,
        animationSpec = SereneMotion.PressSpring,
        label = "OneHandedHandleScale"
    )
    Box(
        modifier = modifier
            .padding(horizontal = 4.dp)
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .clip(RoundedCornerShape(16.dp))
            .background(palette.funcKeyBackground.copy(alpha = 0.7f))
            .clickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                onClick = onExpand
            )
            .padding(vertical = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Rounded.OpenInFull,
            contentDescription = LocalAppStrings.current.imeFullWidthLabel(),
            tint = palette.secondaryText
        )
    }
}
