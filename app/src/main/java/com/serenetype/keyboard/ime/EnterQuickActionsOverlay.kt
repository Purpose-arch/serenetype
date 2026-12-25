package com.serenetype.keyboard.ime

import java.util.Locale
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.graphicsLayer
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
import com.serenetype.keyboard.theme.DockSpring
import com.serenetype.keyboard.theme.KeyboardPalette
import com.serenetype.keyboard.theme.PrismPopupPhysics
import com.serenetype.keyboard.theme.SereneDockPhysics
import com.serenetype.keyboard.theme.SereneGlassTokens
import com.serenetype.keyboard.theme.sereneGlass
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Enter key with hold + slide-to-select quick actions popup.
 * Uses Serenity-inspired `PrismPopupPhysics` droplet morph (fast IME preset)
 * and `DockSpring` jelly pill with `LensMagnify` and `rubberBand()` edges.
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

    val latestOnEnter by rememberUpdatedState(onEnter)
    val latestOnQuickAction by rememberUpdatedState(onQuickAction)
    val latestOnHaptic by rememberUpdatedState(onHaptic)
    val latestOnLightHaptic by rememberUpdatedState(onLightHaptic)
    val latestActions by rememberUpdatedState(actions)
    val latestDelayMs by rememberUpdatedState(config.enterQuickActionsDelayMs.toLong().coerceIn(160L, 450L))

    var pressed by remember { mutableStateOf(false) }
    var showOverlay by remember { mutableStateOf(false) }
    var selectedIdx by remember { mutableIntStateOf(-1) }
    var dragFingerX by remember { mutableFloatStateOf(0f) }
    var keyWidthPx by remember { mutableFloatStateOf(1f) }
    var keyRootOrigin by remember { mutableStateOf(Offset.Zero) }
    var keyRootCenter by remember { mutableStateOf(Offset.Zero) }

    val slotWidthDp = 42.dp
    val slotGapDp = SereneDockPhysics.SlotGap
    val popupPadDp = 5.dp
    val slotWidthPx = with(density) { slotWidthDp.toPx() }
    val slotGapPx = with(density) { slotGapDp.toPx() }
    val slotStepPx = (slotWidthPx + slotGapPx).coerceAtLeast(1f)
    val popupPadPx = with(density) { popupPadDp.toPx() }
    val popupWidthDp = slotWidthDp * actions.size + slotGapDp * (actions.size - 1).coerceAtLeast(0) + popupPadDp * 2
    val popupWidthPx = with(density) { popupWidthDp.toPx() }
    val popupHeightDp = 44.dp
    val popupGapPx = with(density) { 10.dp.toPx() }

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

    // Visual hold -> open morph state
    val bgColor = if (pressed) androidx.compose.ui.graphics.lerp(palette.enterBackground, Color.White, 0.14f)
    else palette.enterBackground

    Box(
        modifier = modifier
            .height(height)
            .onPlaced {
                keyRootOrigin = it.positionInRoot()
                keyRootCenter = it.boundsInRoot().center
                keyWidthPx = it.size.width.toFloat().coerceAtLeast(1f)
            }
            .sereneTactileCapsule(
                enabled = animEnabled && !showOverlay,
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
                    var lastIdx = -1
                    val list = latestActions
                    try {
                        coroutineScope {
                            val holdJob = if (quickEnabled) {
                                launch {
                                    delay(latestDelayMs)
                                    opened = true
                                    latestOnHaptic()
                                    val defaultIdx = list.lastIndex.coerceAtLeast(0)
                                    lastIdx = defaultIdx
                                    selectedIdx = defaultIdx
                                    dragFingerX = down.position.x
                                    showOverlay = true
                                }
                            } else null

                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                if (!change.pressed) {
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
                                    dragFingerX = change.position.x
                                    // Map pointer X relative to right-aligned popup over the Enter key
                                    val popupLeftInKey = keyWidthPx - popupWidthPx
                                    val localX = change.position.x - popupLeftInKey - popupPadPx
                                    val rawIdx = (localX / slotStepPx).toInt().coerceIn(0, list.lastIndex)
                                    if (rawIdx != lastIdx) {
                                        lastIdx = rawIdx
                                        selectedIdx = rawIdx
                                        latestOnLightHaptic()
                                    }
                                }
                            }
                        }
                    } finally {
                        pressed = false
                        showOverlay = false
                        selectedIdx = -1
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
                selectedIdx = selectedIdx.coerceIn(0, actions.lastIndex),
                slotWidthDp = slotWidthDp,
                slotGapDp = slotGapDp,
                popupPadDp = popupPadDp,
                popupWidthDp = popupWidthDp,
                popupHeightDp = popupHeightDp,
                popupHeightPx = with(density) { popupHeightDp.roundToPx() },
                popupGapPx = popupGapPx.roundToInt(),
                animEnabled = animEnabled,
                palette = palette,
            )
        }
    }
}

@Composable
private fun EnterQuickActionsPopup(
    actions: List<String>,
    selectedIdx: Int,
    slotWidthDp: Dp,
    slotGapDp: Dp,
    popupPadDp: Dp,
    popupWidthDp: Dp,
    popupHeightDp: Dp,
    popupHeightPx: Int,
    popupGapPx: Int,
    animEnabled: Boolean,
    palette: KeyboardPalette,
) {
    val density = LocalDensity.current.density
    val slotStepPx = with(LocalDensity.current) { (slotWidthDp + slotGapDp).toPx() }
    val pillWidthPx = with(LocalDensity.current) { slotWidthDp.toPx() }
    val pillHeightPx = with(LocalDensity.current) { (popupHeightDp - popupPadDp * 2).toPx() }
    val isDark = palette.keyBackground.let { (it.red * 0.299f + it.green * 0.587f + it.blue * 0.114f) < 0.5f }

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

    val cardW = with(LocalDensity.current) { popupWidthDp.toPx() }
    val cardH = popupHeightPx.toFloat()
    val cardRect = Rect(0f, 0f, cardW, cardH)
    val anchorRect = Rect(cardW - pillWidthPx, cardH + popupGapPx, cardW, cardH + popupGapPx + pillHeightPx)
    val morph = PrismPopupPhysics.computeOpenFrame(
        timeS = if (animEnabled) openTimeS.toDouble() else 1.0,
        card = cardRect,
        anchor = anchorRect,
        cardRadiusPx = cardH / 2f,
        density = density,
        fastPopup = true,
    )

    // Analytic DockSpring jelly pill tracking selectedIdx
    val pillX = remember { DockSpring(selectedIdx * slotStepPx) }
    val jelly = remember { DockSpring(0f, positionTolerance = 0.001f, velocityTolerance = 0.005f) }

    LaunchedEffect(selectedIdx, animEnabled) {
        val targetX = selectedIdx * slotStepPx
        if (!animEnabled) {
            pillX.jumpTo(targetX)
            jelly.jumpTo(0f)
        } else {
            pillX.springTo(targetX, SereneDockPhysics.FollowSpring)
        }
    }

    LaunchedEffect(animEnabled) {
        if (!animEnabled) return@LaunchedEffect
        var lastNanos = 0L
        while (true) {
            withFrameNanos { now ->
                val dt = if (lastNanos == 0L) 0.016f else ((now - lastNanos) / 1_000_000_000f).coerceIn(0f, 0.05f)
                lastNanos = now
                pillX.step(dt)
                val targetJelly = SereneDockPhysics.jellyTarget(
                    velocity = pillX.velocity / slotStepPx.coerceAtLeast(1f),
                    acceleration = pillX.acceleration / slotStepPx.coerceAtLeast(1f),
                )
                jelly.springTo(targetJelly, SereneDockPhysics.JellySpring)
                jelly.step(dt)
            }
        }
    }

    val rubberOffsetPx = SereneDockPhysics.rubberBand(
        overshoot = (pillX.value - pillX.target) * 0.14f,
        limit = with(LocalDensity.current) { 6.dp.toPx() },
    )

    Popup(
        alignment = Alignment.TopEnd,
        offset = IntOffset(0, -(popupHeightPx + popupGapPx)),
        properties = PopupProperties(focusable = false, clippingEnabled = false),
    ) {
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
                    translationX = rubberOffsetPx
                    translationY = (1f - morph.progress.toFloat().coerceIn(0f, 1f)) * 14f
                }
                .sereneGlass(
                    shape = CircleShape,
                    fillColor = palette.keyBackground.copy(alpha = if (isDark) 0.90f else 0.95f),
                    rimTop = SereneGlassTokens.rimTop(isDark),
                    rimBottom = SereneGlassTokens.rimBottom(isDark),
                    specularTopAlpha = SereneGlassTokens.SPECULAR_TOP_CONTROL,
                    enabled = true,
                )
                .padding(popupPadDp),
        ) {
            // Sliding jelly selection capsule
            val j = jelly.value
            val jellyScaleX = (1f + j).coerceIn(0.86f, 1.22f)
            val jellyScaleY = (1f - j * 0.55f).coerceIn(0.86f, 1.12f)
            Box(
                modifier = Modifier
                    .offset { IntOffset(pillX.value.roundToInt(), 0) }
                    .size(width = slotWidthDp, height = popupHeightDp - popupPadDp * 2)
                    .graphicsLayer {
                        scaleX = jellyScaleX
                        scaleY = jellyScaleY
                    }
                    .clip(CircleShape)
                    .background(palette.accent)
            )

            Row(
                modifier = Modifier.fillMaxSize(),
                horizontalArrangement = Arrangement.spacedBy(slotGapDp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                actions.forEachIndexed { idx, actionId ->
                    val isSelected = idx == selectedIdx
                    val iconScale = if (isSelected) 1f + SereneDockPhysics.LensMagnify else 1f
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
                            tint = if (isSelected) palette.accentText else palette.keyText,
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
