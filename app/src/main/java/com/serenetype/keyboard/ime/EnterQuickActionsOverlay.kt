package com.serenetype.keyboard.ime

import java.util.Locale
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupProperties
import com.serenetype.keyboard.data.AnimationPreset
import com.serenetype.keyboard.data.KeyboardConfig
import com.serenetype.keyboard.data.LocalAppStrings
import com.serenetype.keyboard.data.TopBarButton
import com.serenetype.keyboard.data.cdReturn
import com.serenetype.keyboard.data.labelFor
import com.serenetype.keyboard.theme.KeyboardPalette
import com.serenetype.keyboard.theme.PrismPopupPhysics
import com.serenetype.keyboard.theme.SereneDockPhysics
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/**
 * Resolves the hovered quick-action slot index in Enter-key local coordinates.
 * Returns -1 when the pointer is dragged sufficiently above the popup or below the Enter key.
 */
internal fun resolveEnterQuickActionIndex(
    pointerXInKey: Float,
    pointerYInKey: Float,
    keyWidthPx: Float,
    keyHeightPx: Float,
    popupWidthPx: Float,
    popupHeightPx: Float,
    popupGapPx: Float,
    popupPadPx: Float,
    slotStepPx: Float,
    itemCount: Int,
    verticalCancelMarginPx: Float,
): Int {
    if (itemCount <= 0) return -1
    val popupTopY = -(popupHeightPx + popupGapPx)
    val isVerticallyCancelled = pointerYInKey < popupTopY - verticalCancelMarginPx ||
        pointerYInKey > keyHeightPx + verticalCancelMarginPx
    if (isVerticallyCancelled) return -1

    val popupLeftInKey = keyWidthPx - popupWidthPx
    val localX = pointerXInKey - popupLeftInKey - popupPadPx
    return (localX / slotStepPx.coerceAtLeast(1f)).toInt().coerceIn(0, itemCount - 1)
}

/**
 * Enter key with hold + slide-to-select quick actions popup.
 * Shares the exact same unified Liquid Glass popup chrome (`16.dp` card, `11.dp` translucent
 * pill with rim, soft non-flashing `keyText` tint) and `SereneDockPhysics` sticky pill
 * animation as `AltCharsPopup` and `QuickSymbolOverlay`.
 */
@Composable
internal fun EnterQuickActionsKeyCap(
    modifier: Modifier = Modifier,
    height: Dp,
    radius: Dp,
    config: KeyboardConfig,
    palette: KeyboardPalette,
    isIncognito: Boolean = false,
    bottomStartOverrideDp: Float? = null,
    bottomEndOverrideDp: Float? = null,
    onEnter: () -> Unit,
    onQuickAction: (String) -> Unit,
    onHaptic: () -> Unit,
    onLightHaptic: () -> Unit,
) {
    val actions = remember(config.enterQuickActions, isIncognito) {
        config.enterQuickActions
            .ifEmpty { KeyboardActionRegistry.DEFAULT_ENTER_QUICK_ACTIONS }
            .filter { !isIncognito || KeyboardActionRegistry.isIncognitoSafe(it) }
    }
    val animEnabled = config.animPreset != AnimationPreset.OFF
    val quickEnabled = config.enterQuickActionsEnabled && actions.isNotEmpty()
    val density = LocalDensity.current
    val gestureScope = rememberCoroutineScope()

    val latestOnEnter by rememberUpdatedState(onEnter)
    val latestOnQuickAction by rememberUpdatedState(onQuickAction)
    val latestOnHaptic by rememberUpdatedState(onHaptic)
    val latestOnLightHaptic by rememberUpdatedState(onLightHaptic)
    val latestActions by rememberUpdatedState(actions)
    val latestDelayMs by rememberUpdatedState(config.enterQuickActionsDelayMs.toLong().coerceIn(160L, 450L))

    var pressed by remember { mutableStateOf(false) }
    var showOverlay by remember { mutableStateOf(false) }
    var selectedIdx by remember { mutableIntStateOf(-1) }
    var touchContentX by remember { mutableFloatStateOf(Float.NaN) }
    var keyWidthPx by remember { mutableFloatStateOf(1f) }
    var keyHeightPx by remember { mutableFloatStateOf(with(density) { height.toPx() }) }
    var keyRootOrigin by remember { mutableStateOf(Offset.Zero) }
    var keyRootCenter by remember { mutableStateOf(Offset.Zero) }

    val slotWidthDp = 42.dp
    val slotGapDp = SereneDockPhysics.SlotGap
    val popupPadDp = 6.dp
    val slotWidthPx = with(density) { slotWidthDp.toPx() }
    val slotGapPx = with(density) { slotGapDp.toPx() }
    val slotStepPx = (slotWidthPx + slotGapPx).coerceAtLeast(1f)
    val popupPadPx = with(density) { popupPadDp.toPx() }
    val popupWidthDp = slotWidthDp * actions.size + slotGapDp * (actions.size - 1).coerceAtLeast(0) + popupPadDp * 2
    val popupWidthPx = with(density) { popupWidthDp.toPx() }
    val popupHeightDp = 52.dp
    val popupHeightPx = with(density) { popupHeightDp.toPx() }
    val popupGapPx = with(density) { 10.dp.toPx() }
    val verticalCancelMarginPx = with(density) { 44.dp.toPx() }

    val shape = remember(radius, bottomStartOverrideDp, bottomEndOverrideDp) {
        RoundedCornerShape(
            topStart = radius,
            topEnd = radius,
            bottomStart = bottomStartOverrideDp?.dp ?: radius,
            bottomEnd = bottomEndOverrideDp?.dp ?: radius,
        )
    }
    val sheenBrush = remember(palette.keyInnerHighlight, palette.glassBottomCaustic) {
        buildLiquidGlassSheenBrush(palette)
    }
    val shadowOffsetPx = with(density) { 1.5.dp.toPx() }
    val shadowScratchPath = remember { Path() }
    val tapEffectController = LocalKeyTapEffectController.current

    val bgColor = if (pressed) androidx.compose.ui.graphics.lerp(palette.enterBackground, Color.White, 0.14f)
    else palette.enterBackground

    Box(
        modifier = modifier
            .height(height)
            .onPlaced {
                keyRootOrigin = it.positionInRoot()
                keyRootCenter = it.boundsInRoot().center
                keyWidthPx = it.size.width.toFloat().coerceAtLeast(1f)
                keyHeightPx = it.size.height.toFloat().coerceAtLeast(1f)
            }
            .sereneTactileCapsule(
                enabled = animEnabled,
                shape = shape,
                pressScale = 1.04f,
                maxDragDp = 2.5f,
                glowAlpha = 0.22f,
            )
            .keyTapWaveReaction(
                shape = shape,
                config = config,
                palette = palette,
                keyCenterProvider = { keyRootCenter },
            )
            .drawBehind {
                val outline = shape.createOutline(size, layoutDirection, this)
                if (config.showKeyShadow) {
                    drawKeyShadowOutline(
                        shadowColor = palette.keyShadow,
                        keyBgAlpha = bgColor.alpha,
                        outline = outline,
                        offsetPx = shadowOffsetPx,
                        scratchPath = shadowScratchPath,
                    )
                }
                drawOutline(outline = outline, color = bgColor)
                drawLiquidGlassKeySheenOutline(
                    sheenBrush = sheenBrush,
                    innerHighlightColor = palette.keyInnerHighlight,
                    outline = outline,
                    isPressed = pressed,
                )
            }
            .then(
                if ((config.showKeyBorder || config.glassSpecularRim) && palette.keyBorder != Color.Transparent) {
                    val rimBrush = remember(config.glassSpecularRim, palette.glassRimTop, palette.glassRimBottom, palette.keyBorder) {
                        if (config.glassSpecularRim) buildLiquidGlassRimBrush(palette)
                        else Brush.verticalGradient(listOf(palette.keyBorder, palette.keyBorder))
                    }
                    Modifier.border(0.85.dp, rimBrush, shape)
                } else Modifier
            )
            .pointerInput(quickEnabled, actions.size) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false)
                    pressed = true
                    tapEffectController?.emitTap(
                        keyRootOrigin.x + down.position.x,
                        keyRootOrigin.y + down.position.y,
                    )
                    var opened = false
                    var released = false
                    var lastIdx = -1
                    var lastPos = down.position
                    val list = latestActions
                    val holdJob = if (quickEnabled) {
                        gestureScope.launch {
                            delay(latestDelayMs)
                            if (released || !pressed) return@launch
                            opened = true
                            latestOnHaptic()
                            val defaultIdx = list.lastIndex.coerceAtLeast(0)
                            lastIdx = defaultIdx
                            selectedIdx = defaultIdx
                            val popupLeftInKey = keyWidthPx - popupWidthPx
                            touchContentX = lastPos.x - popupLeftInKey - popupPadPx
                            showOverlay = true
                        }
                    } else null
                    try {
                        while (true) {
                            val event = awaitPointerEvent()
                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                            lastPos = change.position
                            if (!change.pressed) {
                                released = true
                                holdJob?.cancel()
                                if (opened && lastIdx in list.indices) {
                                    latestOnHaptic()
                                    latestOnQuickAction(list[lastIdx])
                                } else if (!opened) {
                                    latestOnEnter()
                                }
                                break
                            }
                            if (opened) {
                                change.consume()
                                val popupLeftInKey = keyWidthPx - popupWidthPx
                                touchContentX = change.position.x - popupLeftInKey - popupPadPx
                                val rawIdx = resolveEnterQuickActionIndex(
                                    pointerXInKey = change.position.x,
                                    pointerYInKey = change.position.y,
                                    keyWidthPx = keyWidthPx,
                                    keyHeightPx = keyHeightPx,
                                    popupWidthPx = popupWidthPx,
                                    popupHeightPx = popupHeightPx,
                                    popupGapPx = popupGapPx,
                                    popupPadPx = popupPadPx,
                                    slotStepPx = slotStepPx,
                                    itemCount = list.size,
                                    verticalCancelMarginPx = verticalCancelMarginPx,
                                )
                                if (rawIdx != lastIdx) {
                                    lastIdx = rawIdx
                                    selectedIdx = rawIdx
                                    if (rawIdx >= 0) latestOnLightHaptic()
                                }
                            }
                        }
                    } finally {
                        released = true
                        holdJob?.cancel()
                        pressed = false
                        showOverlay = false
                        selectedIdx = -1
                        touchContentX = Float.NaN
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = KeyboardIcons.returnIcon(),
            contentDescription = LocalAppStrings.current.cdReturn,
            tint = palette.enterText,
            modifier = Modifier.size(23.dp),
        )

        if (showOverlay) {
            EnterQuickActionsPopup(
                actions = actions,
                selectedIdx = selectedIdx,
                touchContentX = touchContentX,
                slotWidthDp = slotWidthDp,
                slotGapDp = slotGapDp,
                popupPadDp = popupPadDp,
                popupWidthDp = popupWidthDp,
                popupHeightDp = popupHeightDp,
                popupHeightPx = popupHeightPx.roundToInt(),
                popupGapPx = popupGapPx.roundToInt(),
                animEnabled = animEnabled,
                glassRimEnabled = config.glassSpecularRim,
                showKeyBorder = config.showKeyBorder,
                palette = palette,
            )
        }
    }
}

@Composable
private fun EnterQuickActionsPopup(
    actions: List<String>,
    selectedIdx: Int,
    touchContentX: Float,
    slotWidthDp: Dp,
    slotGapDp: Dp,
    popupPadDp: Dp,
    popupWidthDp: Dp,
    popupHeightDp: Dp,
    popupHeightPx: Int,
    popupGapPx: Int,
    animEnabled: Boolean,
    glassRimEnabled: Boolean,
    showKeyBorder: Boolean,
    palette: KeyboardPalette,
) {
    val densityObj = LocalDensity.current
    val density = densityObj.density
    val slotWidthPx = with(densityObj) { slotWidthDp.toPx() }
    val slotGapPx = with(densityObj) { slotGapDp.toPx() }
    val slotStepPx = (slotWidthPx + slotGapPx).coerceAtLeast(1f)
    val rowWidthPx = (actions.size * slotWidthPx + (actions.size - 1).coerceAtLeast(0) * slotGapPx)
        .coerceAtLeast(slotWidthPx)
    val pillHeightPx = with(densityObj) { (popupHeightDp - popupPadDp * 2).toPx() }
    val cornerRadPx = with(densityObj) { 16.dp.toPx() }
    val rimWidthPx = with(densityObj) { 0.9.dp.toPx() }
    val shadowDropPx = with(densityObj) { 2.5.dp.toPx() }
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
    val showOuterRim = (glassRimEnabled || showKeyBorder) &&
        (palette.glassRimTop != Color.Transparent || palette.glassRimBottom != Color.Transparent || palette.keyBorder != Color.Transparent)
    val outerRimBrush = remember(palette.glassRimTop, palette.glassRimBottom, palette.keyBorder) {
        val top = if (palette.glassRimTop != Color.Transparent) palette.glassRimTop else palette.keyBorder
        val bot = if (palette.glassRimBottom != Color.Transparent) palette.glassRimBottom else palette.keyBorder
        Brush.verticalGradient(listOf(top, bot))
    }
    val showPillRim = glassRimEnabled && (palette.glassRimTop != Color.Transparent || palette.glassRimBottom != Color.Transparent)
    val pillRimBrush = outerRimBrush
    val pillShape = remember { RoundedCornerShape(11.dp) }

    // Morph open frame via PrismPopupPhysics (fast IME preset)
    var openTimeS by remember { mutableFloatStateOf(if (animEnabled) 0f else 1f) }
    LaunchedEffect(animEnabled) {
        if (!animEnabled) {
            openTimeS = 1f
            return@LaunchedEffect
        }
        val startNanos = withFrameNanos { it }
        while (openTimeS < PrismPopupPhysics.POPUP_OPEN_DURATION_S.toFloat() * 1.4f) {
            withFrameNanos { now ->
                openTimeS = ((now - startNanos) / 1_000_000_000.0).toFloat()
            }
        }
    }

    val cardW = with(densityObj) { popupWidthDp.toPx() }
    val cardH = popupHeightPx.toFloat()
    val cardRect = remember(cardW, cardH) { Rect(0f, 0f, cardW, cardH) }
    val anchorRect = remember(cardW, cardH, slotWidthPx, popupGapPx, pillHeightPx) {
        Rect(cardW - slotWidthPx, cardH + popupGapPx, cardW, cardH + popupGapPx + pillHeightPx)
    }
    val morph = PrismPopupPhysics.computeOpenFrame(
        timeS = if (animEnabled) openTimeS.toDouble() else 1.0,
        card = cardRect,
        anchor = anchorRect,
        cardRadiusPx = cornerRadPx,
        density = density,
        fastPopup = true,
    )

    // Standard sticky pill animation (shared with AltCharsPopup & QuickSymbolOverlay)
    val isInBar = selectedIdx in actions.indices
    val initialIdx = if (isInBar) selectedIdx else actions.lastIndex.coerceAtLeast(0)
    val pillIndexAnim = remember(actions) { Animatable(initialIdx.toFloat()) }
    var wasInBar by remember(actions) { mutableStateOf(isInBar) }
    LaunchedEffect(selectedIdx, actions, animEnabled) {
        if (selectedIdx in actions.indices) {
            if (!wasInBar || !animEnabled) {
                pillIndexAnim.snapTo(selectedIdx.toFloat())
                wasInBar = true
            } else {
                pillIndexAnim.animateTo(
                    targetValue = selectedIdx.toFloat(),
                    animationSpec = SereneDockPhysics.StickyPillSpring,
                )
            }
        } else {
            wasInBar = false
        }
    }

    val pillAlpha by animateFloatAsState(
        targetValue = if (isInBar) 1f else 0f,
        animationSpec = if (animEnabled) tween(85) else tween(0),
        label = "EnterStickyPillAlpha",
    )
    val isDragging = !touchContentX.isNaN() && isInBar
    val pressScale by animateFloatAsState(
        targetValue = if (isDragging && animEnabled) SereneDockPhysics.StickyDragPressScale else 1f,
        animationSpec = if (animEnabled) SereneDockPhysics.StickyPressSpring else tween(0),
        label = "EnterStickyPressScale",
    )

    Popup(
        alignment = Alignment.TopEnd,
        offset = IntOffset(0, -(popupHeightPx + popupGapPx)),
        properties = PopupProperties(focusable = false, clippingEnabled = false),
    ) {
        // Popup container stays firmly anchored (no horizontal jerking on swipe)
        Box(
            modifier = Modifier
                .width(popupWidthDp)
                .height(popupHeightDp)
                .graphicsLayer {
                    val s = morph.contentScale.coerceIn(0.65f, 1.04f)
                    transformOrigin = TransformOrigin(0.88f, 1.0f)
                    scaleX = s
                    scaleY = s
                    alpha = morph.contentAlpha.coerceIn(0f, 1f)
                    translationY = (1f - morph.progress.toFloat().coerceIn(0f, 1f)) * 14f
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
                        cornerRadius = cr,
                    )
                    if (glassRimEnabled) {
                        drawRoundRect(
                            brush = glassSheenBrush,
                            topLeft = Offset.Zero,
                            size = size,
                            cornerRadius = cr,
                        )
                    }
                    if (showOuterRim) {
                        drawRoundRect(
                            brush = outerRimBrush,
                            topLeft = Offset.Zero,
                            size = size,
                            cornerRadius = cr,
                            style = Stroke(width = rimWidthPx),
                        )
                    }
                }
                .padding(popupPadDp),
        ) {
            val baseLeft = pillIndexAnim.value * slotStepPx
            val stickyPullPx = if (animEnabled && isInBar && actions.size > 1) {
                SereneDockPhysics.stickyPullPx(
                    touchPos = touchContentX,
                    pillCenterPos = baseLeft + slotWidthPx / 2f,
                    cellSizePx = slotWidthPx,
                )
            } else {
                0f
            }
            val pillLeftPx = (baseLeft + stickyPullPx).coerceIn(0f, (rowWidthPx - slotWidthPx).coerceAtLeast(0f))
            val (stretchX, squashY) = if (animEnabled) {
                SereneDockPhysics.stickyPillScale(
                    velocity = pillIndexAnim.velocity,
                    pressScale = pressScale,
                )
            } else {
                1f to 1f
            }

            if (pillAlpha > 0.01f) {
                Box(
                    modifier = Modifier
                        .offset { IntOffset(pillLeftPx.roundToInt(), 0) }
                        .size(width = slotWidthDp, height = popupHeightDp - popupPadDp * 2)
                        .graphicsLayer {
                            scaleX = stretchX
                            scaleY = squashY
                            alpha = pillAlpha
                        }
                        .clip(pillShape)
                        .background(palette.accent.copy(alpha = 0.24f), pillShape)
                        .then(
                            if (showPillRim) Modifier.border(0.85.dp, pillRimBrush, pillShape)
                            else Modifier
                        )
                )
            }

            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(slotGapDp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                actions.forEachIndexed { idx, actionId ->
                    val isSelected = idx == selectedIdx
                    val iconScale by animateFloatAsState(
                        targetValue = if (isSelected) 1f + SereneDockPhysics.LensMagnify else 1f,
                        animationSpec = if (animEnabled) SereneDockPhysics.StickyLensSpring else tween(0),
                        label = "EnterActionIconScale",
                    )
                    val iconTint by animateColorAsState(
                        targetValue = if (isSelected) palette.keyText else palette.keyText.copy(alpha = 0.80f),
                        animationSpec = if (animEnabled) tween(90) else tween(0),
                        label = "EnterActionIconTint",
                    )
                    Box(
                        modifier = Modifier
                            .width(slotWidthDp)
                            .fillMaxHeight(),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = KeyboardIcons.topBarIcon(actionId),
                            contentDescription = TopBarButton.entries.find { it.id == actionId }
                                ?.let { LocalAppStrings.current.labelFor(it) }
                                ?: actionId.replace('_', ' ').lowercase(Locale.ROOT),
                            tint = iconTint,
                            modifier = Modifier
                                .size(19.dp)
                                .graphicsLayer {
                                    scaleX = iconScale
                                    scaleY = iconScale
                                },
                        )
                    }
                }
            }
        }
    }
}
