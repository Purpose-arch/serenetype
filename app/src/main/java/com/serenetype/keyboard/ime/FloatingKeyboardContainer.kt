package com.serenetype.keyboard.ime

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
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
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FilterCenterFocus
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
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
import android.os.Build
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.toSize
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import com.serenetype.keyboard.data.AnimationPreset
import com.serenetype.keyboard.data.BottomBackdropType
import com.serenetype.keyboard.data.KeyboardConfig
import com.serenetype.keyboard.data.LocalAppStrings
import com.serenetype.keyboard.data.OneHandedMode
import com.serenetype.keyboard.data.SnowLayerMode
import com.serenetype.keyboard.data.imeFullWidthLabel
import com.serenetype.keyboard.data.floatingCenterLabel
import com.serenetype.keyboard.data.floatingDockLabel
import com.serenetype.keyboard.data.oneHandedFlipLabel
import com.serenetype.keyboard.theme.KeyboardPalette
import com.serenetype.keyboard.theme.LocalLiquidGlassBackdrop
import com.serenetype.keyboard.theme.SereneMotion
import com.serenetype.keyboard.theme.liquidGlassBackdropSource
import com.serenetype.keyboard.theme.rememberLiquidGlassBackdropModifier
import com.serenetype.keyboard.theme.rememberLiquidGlassBackdropState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch
import kotlin.math.abs

internal const val FLOATING_HANDLE_HEIGHT_DP = 34f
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
    onBackdropLightSample: ((BackdropLightSample) -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val densityForFloat = LocalDensity.current
    var dragOffsetXDp by remember(isFloating) { mutableFloatStateOf(config.floatingOffsetX) }
    var floatingCardHeightPx by remember { mutableFloatStateOf(0f) }
    var isDraggingFloating by remember { mutableStateOf(false) }
    var floatingCardCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var handleCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var cardSizePx by remember { mutableStateOf(Size.Zero) }
    var dragVelX by remember { mutableFloatStateOf(0f) }
    var dragVelY by remember { mutableFloatStateOf(0f) }

    val statusTopDp = WindowInsets.statusBars.asPaddingValues().calculateTopPadding().value
    val effectiveHeightDp = if (rootHeightPx > 0f) with(densityForFloat) { rootHeightPx.toDp().value } else screenHeightDp.toFloat()
    val animEnabled = config.animPreset != AnimationPreset.OFF
    val animDragVelX by animateFloatAsState(
        targetValue = if (isDraggingFloating) dragVelX else 0f,
        animationSpec = if (animEnabled) SereneMotion.AppleSnappy else tween(0),
        label = "FloatingGlassVelX",
    )
    val animDragVelY by animateFloatAsState(
        targetValue = if (isDraggingFloating) dragVelY else 0f,
        animationSpec = if (animEnabled) SereneMotion.AppleSnappy else tween(0),
        label = "FloatingGlassVelY",
    )
    val minFloatingWidthDp = minOf(240f, screenWidthDp * 0.68f)
    val floatingCardWidthDp = (screenWidthDp * config.floatingWidthFraction).coerceIn(minFloatingWidthDp, screenWidthDp * 0.96f)
    val cardHeightDp = with(densityForFloat) { floatingCardHeightPx.toDp().value }.coerceAtLeast(220f)
    val maxFloatX = ((screenWidthDp - floatingCardWidthDp) * 0.5f).coerceAtLeast(0f)
    val maxFloatY = (effectiveHeightDp - cardHeightDp - floatingBottomRestDp - statusTopDp - 12f).coerceAtLeast(48f)

    val latestMaxFloatX by rememberUpdatedState(maxFloatX)
    val latestMaxFloatY by rememberUpdatedState(maxFloatY)
    val latestRootCoords by rememberUpdatedState(rootCoords)
    val latestDragOffsetYDp by rememberUpdatedState(dragOffsetYDp)
    val latestOnHaptic by rememberUpdatedState(onHaptic)
    val latestOnLightHaptic by rememberUpdatedState(onLightHaptic)
    val latestOnToggleFloating by rememberUpdatedState(onToggleFloating)
    val latestOnUpdateFloatingPosition by rememberUpdatedState(onUpdateFloatingPosition)
    val latestOnFloatingDraggingChanged by rememberUpdatedState(onFloatingDraggingChanged)
    val latestOnDragOffsetYDpChange by rememberUpdatedState(onDragOffsetYDpChange)
    val latestOnFloatingCardBoundsChanged by rememberUpdatedState(onFloatingCardBoundsChanged)

    val enterScale = remember { Animatable(1f) }
    val enterAlpha = remember { Animatable(1f) }
    LaunchedEffect(isFloating) {
        if (isFloating && animEnabled) {
            enterScale.snapTo(0.94f)
            enterAlpha.snapTo(0.65f)
            launch { enterScale.animateTo(1f, SereneMotion.AppleSnappy) }
            launch { enterAlpha.animateTo(1f, tween(150, easing = SereneMotion.AppleEase)) }
        } else {
            enterScale.snapTo(1f)
            enterAlpha.snapTo(1f)
            if (!isFloating) {
                isDraggingFloating = false
                floatingCardCoords = null
                latestOnFloatingCardBoundsChanged(null)
            }
        }
    }

    val isInDockZone = isFloating && isDraggingFloating && dragOffsetYDp <= FLOATING_DOCK_SNAP_THRESHOLD_DP
    val floatingDragScale by animateFloatAsState(
        targetValue = when {
            isInDockZone -> 0.965f
            isFloating && isDraggingFloating -> 1.018f
            else -> 1f
        },
        animationSpec = if (animEnabled) SereneMotion.AppleSnappy else tween(0),
        label = "FloatingDragScale",
    )
    val floatingShadowDp by animateFloatAsState(
        targetValue = if (isFloating && isDraggingFloating) 22f else 12f,
        animationSpec = if (animEnabled) SereneMotion.AppleSnappy else tween(0),
        label = "FloatingShadowDp",
    )
    val dockBorderAlpha by animateFloatAsState(
        targetValue = if (isInDockZone) 1f else 0f,
        animationSpec = tween(130, easing = SereneMotion.AppleEase),
        label = "FloatingDockBorderAlpha",
    )
    val handleScaleX by animateFloatAsState(
        targetValue = if (isInDockZone) 1.28f else 1f,
        animationSpec = if (animEnabled) SereneMotion.AppleSnappy else tween(0),
        label = "FloatingHandleScale",
    )

    LaunchedEffect(isInDockZone) {
        if (isInDockZone) {
            latestOnHaptic()
        } else if (isFloating && isDraggingFloating) {
            latestOnLightHaptic()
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
        floatingCardWidthDp,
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
                scaleX = floatingDragScale * enterScale.value
                scaleY = floatingDragScale * enterScale.value
                alpha = enterAlpha.value
                shadowElevation = floatingShadowDp * density
                shape = cardShape
                clip = cardRadiusDp > 0f
            }
            .onSizeChanged { floatingCardHeightPx = it.height.toFloat(); cardSizePx = it.toSize() }
            .onGloballyPositioned { coords ->
                floatingCardCoords = coords
                if (!isDraggingFloating && abs(floatingDragScale - 1f) < 0.002f) {
                    latestOnFloatingCardBoundsChanged(coords.boundsInWindow())
                }
            }
    } else {
        Modifier
            .fillMaxWidth()
            .onSizeChanged { cardSizePx = it.toSize() }
    })
        .then(if (!isFloating && cardRadiusDp > 0f) Modifier.clip(cardShape) else Modifier)
        .then(if (config.cardBackdropType == BottomBackdropType.NONE) Modifier.background(palette.trayBackground, cardShape) else Modifier)
        .then(
            if (cardRimBrush != null) {
                if (showBottomStrip || isFloating) {
                    Modifier.border(config.cardBorderWidthDp.coerceIn(0.5f, 3.0f).dp, cardRimBrush, cardShape)
                } else {
                    val rimStrokePx = with(densityForFloat) { config.cardBorderWidthDp.coerceIn(0.5f, 3.0f).dp.toPx() }
                    val rimPath = remember { Path() }
                    val rimStroke = remember(rimStrokePx) { Stroke(width = rimStrokePx, cap = StrokeCap.Butt) }
                    Modifier.drawWithContent {
                        drawContent()
                        val half = rimStrokePx * 0.5f
                        val r = cardRadiusPx.coerceAtMost(minOf(size.width, size.height) * 0.5f)
                        rimPath.rewind()
                        rimPath.apply {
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
                            style = rimStroke,
                        )
                    }
                }
            } else Modifier
        )

    val useRealLiquidGlass = config.realLiquidGlassEnabled && config.cardBackdropType != BottomBackdropType.NONE
    val backdropState = if (useRealLiquidGlass) rememberLiquidGlassBackdropState() else null
    val cardIsDark = palette.keyBackground.luminance() < 0.48f
    val snowfallState = rememberKeyboardSnowfallState(
        enabled = config.snowfallEnabled,
        layerMode = config.snowfallLayer,
        speed = config.snowfallSpeed,
        directionDeg = config.snowfallDirectionDeg,
    )

    Box(modifier = cardModifier) {
        if (config.cardBackdropType != BottomBackdropType.NONE) {
            val glassMod = if (useRealLiquidGlass) {
                rememberLiquidGlassBackdropModifier(
                    enabled = true,
                    size = cardSizePx,
                    cornerRadiusPx = cardRadiusPx,
                    blurDp = config.cardBackdropBlurDp.dp,
                    shape = cardShape,
                    isDark = cardIsDark,
                    touchPos = Offset(-1f, -1f),
                    touchStrength = 0f,
                    thickness = (0.75f + 0.50f * config.liquidGlassTransparency.coerceIn(0f, 1f)),
                    velocity = Offset(animDragVelX, animDragVelY),
                )
            } else if (config.cardBackdropBlurDp > 0.5f && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                Modifier.blur(config.cardBackdropBlurDp.dp, edgeTreatment = BlurredEdgeTreatment.Rectangle)
            } else {
                Modifier
            }
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .then(if (backdropState != null) Modifier.liquidGlassBackdropSource(backdropState) else Modifier)
            ) {
                Box(
                    modifier = Modifier
                        .matchParentSize()
                        .then(glassMod)
                ) {
                    BackdropLayer(
                        backdropType = config.cardBackdropType,
                        colorArgb = config.cardBackdropColorArgb,
                        path = config.cardBackdropPath,
                        palette = palette,
                        smoothVideoLoop = config.smoothVideoLoop,
                        onLightSample = onBackdropLightSample,
                        modifier = Modifier.matchParentSize()
                    )
                    if (config.cardBackdropDimAlpha > 0.01f) {
                        Box(
                            modifier = Modifier
                                .matchParentSize()
                                .background((if (config.realLiquidGlassEnabled) (if (cardIsDark) Color.Black else Color.White) else palette.trayBackground).copy(alpha = config.cardBackdropDimAlpha.coerceIn(0f, 0.85f)))
                        )
                    }
                }
            }
        }
        if (config.snowfallEnabled && (config.snowfallLayer == SnowLayerMode.BACKGROUND || config.snowfallLayer == SnowLayerMode.BOTH)) {
            KeyboardSnowfallCanvas(
                state = snowfallState,
                plane = SnowfallPlane.BACKGROUND,
                isLightSurface = !cardIsDark,
                modifier = Modifier.matchParentSize(),
            )
        }
        CompositionLocalProvider(LocalLiquidGlassBackdrop provides backdropState) {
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
                                                dragVelX = 0f
                                                dragVelY = 0f
                                                latestOnFloatingDraggingChanged(false)
                                                if (shouldDock) {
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
                                                                latestOnDragOffsetYDpChange(value)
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
                                            dragVelX = (dragVelX * 0.55f + (dxDp / 10f).coerceIn(-1.4f, 1.4f) * 0.45f)
                                            dragVelY = (dragVelY * 0.55f + (dyDp / 10f).coerceIn(-1.4f, 1.4f) * 0.45f)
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
                    val s = LocalAppStrings.current
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Box(modifier = Modifier.size(28.dp), contentAlignment = Alignment.Center) {
                            androidx.compose.animation.AnimatedVisibility(
                                visible = abs(dragOffsetXDp) > 8f && !isDraggingFloating,
                                enter = fadeIn(tween(120)) + scaleIn(SereneMotion.AppleSnappy, initialScale = 0.8f),
                                exit = fadeOut(tween(100)) + scaleOut(SereneMotion.AppleSnappy, targetScale = 0.8f),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(26.dp)
                                        .clip(CircleShape)
                                        .background(palette.funcKeyBackground.copy(alpha = 0.7f))
                                        .clickable {
                                            latestOnLightHaptic()
                                            val startX = dragOffsetXDp
                                            uiScope.launch {
                                                animate(
                                                    initialValue = startX,
                                                    targetValue = 0f,
                                                    animationSpec = SereneMotion.AppleSnappy,
                                                ) { v, _ -> dragOffsetXDp = v }
                                                latestOnUpdateFloatingPosition(0f, latestDragOffsetYDp.coerceIn(0f, latestMaxFloatY))
                                            }
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.FilterCenterFocus,
                                        contentDescription = s.floatingCenterLabel(),
                                        tint = palette.secondaryText,
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                            }
                        }

                        Box(
                            modifier = Modifier
                                .width(50.dp)
                                .height(4.5.dp)
                                .graphicsLayer { scaleX = handleScaleX }
                                .clip(CircleShape)
                                .background(
                                    if (isInDockZone) palette.accent
                                    else palette.secondaryText.copy(alpha = 0.45f)
                                )
                        )

                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .clip(CircleShape)
                                .background(palette.funcKeyBackground.copy(alpha = 0.7f))
                                .clickable {
                                    latestOnHaptic()
                                    latestOnToggleFloating()
                                },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.OpenInFull,
                                contentDescription = s.floatingDockLabel(),
                                tint = palette.secondaryText,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                }
            }
        }
        }

        if (config.snowfallEnabled && (config.snowfallLayer == SnowLayerMode.FOREGROUND || config.snowfallLayer == SnowLayerMode.BOTH)) {
            KeyboardSnowfallCanvas(
                state = snowfallState,
                plane = SnowfallPlane.FOREGROUND,
                isLightSurface = !cardIsDark,
                modifier = Modifier.matchParentSize(),
            )
        }

        if (isFloating) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .graphicsLayer { alpha = dockBorderAlpha }
                    .border(2.dp, palette.accent, cardShape)
            )
        }
    }
}

@Composable
internal fun OneHandedSideHandle(
    mode: OneHandedMode,
    palette: KeyboardPalette,
    onExpand: () -> Unit,
    onFlipSide: () -> Unit,
    modifier: Modifier = Modifier
) {
    val s = LocalAppStrings.current
    Column(
        modifier = modifier.padding(horizontal = 4.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        OneHandedHandleButton(
            icon = Icons.Rounded.OpenInFull,
            contentDescription = s.imeFullWidthLabel(),
            palette = palette,
            onClick = onExpand
        )
        if (mode != OneHandedMode.OFF) {
            OneHandedHandleButton(
                icon = Icons.Rounded.SwapHoriz,
                contentDescription = s.oneHandedFlipLabel(),
                palette = palette,
                onClick = onFlipSide
            )
        }
    }
}

@Composable
private fun OneHandedHandleButton(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    palette: KeyboardPalette,
    onClick: () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (isPressed) 0.92f else 1f,
        animationSpec = SereneMotion.PressSpring,
        label = "OneHandedHandleScale"
    )
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .sereneGlassSurface(
                shape = RoundedCornerShape(16.dp),
                backgroundColor = palette.funcKeyBackground,
                palette = palette,
                showBorder = palette.keyBorder != Color.Transparent,
                isPressed = isPressed
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            )
            .padding(vertical = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = palette.secondaryText
        )
    }
}
