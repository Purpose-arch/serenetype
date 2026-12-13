package com.serenetype.keyboard.ime
import com.serenetype.keyboard.data.*

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.padding
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.serenetype.keyboard.data.AnimationPreset
import com.serenetype.keyboard.data.KeyboardConfig
import com.serenetype.keyboard.data.LocalAppStrings
import com.serenetype.keyboard.data.SpacebarLongPressAction
import com.serenetype.keyboard.data.spacebarCursorLabel
import androidx.compose.ui.graphics.luminance
import com.serenetype.keyboard.theme.KeyboardPalette
import com.serenetype.keyboard.theme.LocalLiquidGlassBackdrop
import com.serenetype.keyboard.theme.SereneMotion
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.sign

@Composable
internal fun SpacebarKeyCap(
    modifier: Modifier,
    label: String,
    height: Dp,
    radius: Dp,
    fontFamily: FontFamily,
    config: KeyboardConfig,
    palette: KeyboardPalette,
    bottomStartOverrideDp: Float? = null,
    bottomEndOverrideDp: Float? = null,
    onSpace: () -> Unit,
    onSwipeLanguage: (Int) -> Unit,
    onMoveCursor: (Int) -> Unit = {},
    onToggleSplit: () -> Unit = {},
    onToggleFloating: () -> Unit = {},
    onToggleOneHanded: () -> Unit = {},
    onTriggerVoice: () -> Unit = {},
    onLightHaptic: () -> Unit = {}
) {
    val scope = rememberCoroutineScope()
    var pressed by remember { mutableStateOf(false) }
    var cursorMode by remember { mutableStateOf(false) }
    val bs = (bottomStartOverrideDp ?: radius.value).dp
    val be = (bottomEndOverrideDp ?: radius.value).dp
    val shape = remember(radius, bs, be) {
        RoundedCornerShape(topStart = radius, topEnd = radius, bottomStart = bs, bottomEnd = be)
    }
    val latestSwipeEnabled by rememberUpdatedState(config.spacebarSwipeLang)
    val latestLongPressAction by rememberUpdatedState(config.spacebarLongPressAction)
    val latestOnSpace by rememberUpdatedState(onSpace)
    val latestOnSwipeLanguage by rememberUpdatedState(onSwipeLanguage)
    val latestOnMoveCursor by rememberUpdatedState(onMoveCursor)
    val latestOnToggleSplit by rememberUpdatedState(onToggleSplit)
    val latestOnToggleFloating by rememberUpdatedState(onToggleFloating)
    val latestOnToggleOneHanded by rememberUpdatedState(onToggleOneHanded)
    val latestOnTriggerVoice by rememberUpdatedState(onTriggerVoice)
    val latestOnLightHaptic by rememberUpdatedState(onLightHaptic)
    val density = LocalDensity.current
    val swipeThresholdPx = with(density) { 16.dp.toPx() }
    val moveCancelHoldPx = with(density) { 6.dp.toPx() }
    val cursorStepPx = with(density) { 10.dp.toPx() }
    val animEnabled = config.animPreset != AnimationPreset.OFF
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.97f else 1f,
        animationSpec = if (animEnabled) SereneMotion.PressSpring else tween(0),
        label = "SpacePressScale"
    )
    val bgState = animateColorAsState(
        targetValue = if (pressed) palette.keyPressedBackground else palette.keyBackground,
        animationSpec = if (animEnabled) tween(75) else tween(0),
        label = "SpacePressBg"
    )
    val rimBrush = remember(
        palette.glassRimTop, palette.glassRimBottom, palette.keyBorder,
        palette.glassIridescentTint, palette.glassBottomCaustic,
    ) {
        buildLiquidGlassRimBrush(palette)
    }
    val sheenBrush = remember(palette.keyInnerHighlight, palette.glassBottomCaustic) {
        buildLiquidGlassSheenBrush(palette)
    }

    val shadowOffsetPx = with(density) { 1.5.dp.toPx() }
    val shadowScratchPath = remember { Path() }
    val tapEffectController = LocalKeyTapEffectController.current
    var keyRootOrigin by remember { mutableStateOf(Offset.Zero) }
    var keyRootCenter by remember { mutableStateOf(Offset.Zero) }
    Box(
        modifier = modifier
            .height(height)
            .onPlaced {
                keyRootOrigin = it.positionInRoot()
                keyRootCenter = it.boundsInRoot().center
            }
            .graphicsLayer { scaleX = scale; scaleY = scale }
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .keyTapWaveReaction(
                    shape = shape,
                    config = config,
                    palette = palette,
                    keyCenterProvider = { keyRootCenter },
                )
                .drawBehind {
                    val outline = shape.createOutline(size, layoutDirection, this)
                    val bgColor = bgState.value
                    if (config.showKeyShadow) {
                        drawKeyShadowOutline(
                            shadowColor = palette.keyShadow,
                            keyBgAlpha = bgColor.alpha,
                            outline = outline,
                            offsetPx = shadowOffsetPx,
                            scratchPath = shadowScratchPath,
                        )
                    }
                                            drawOutline(
                            outline = outline,
                            color = bgColor
                        )
                    drawLiquidGlassKeySheenOutline(
                        sheenBrush = sheenBrush,
                        innerHighlightColor = palette.keyInnerHighlight,
                        outline = outline,
                        isPressed = pressed,
                    )
                }
                .then(
                    if ((config.showKeyBorder || config.glassSpecularRim) && palette.keyBorder != Color.Transparent) {
                        Modifier.border(0.75.dp, rimBrush, shape)
                    } else Modifier
                )
                .drawWithContent {
                    if (config.keySnowCapsEnabled) {
                        val rPx = radius.toPx()
                        KeySnowCapRenderer.drawSnowCap(
                            drawScope = this,
                            width = size.width,
                            height = size.height,
                            topLeftRadiusPx = rPx,
                            topRightRadiusPx = rPx,
                            seed = 0x53504143,
                            isDarkKey = palette.keyBackground.luminance() < 0.48f,
                        )
                    }
                    drawContent()
                }
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        pressed = true
                        tapEffectController?.emitTap(
                            keyRootOrigin.x + down.position.x,
                            keyRootOrigin.y + down.position.y,
                        )
                        cursorMode = false
                        var totalDx = 0f
                        var totalDy = 0f
                        var cursorAccumX = 0f
                        var swiped = false
                        var longPressHandled = false
                        var movedBeforeHold = false
                        var prevPos = down.position
                        val holdAction = latestLongPressAction
                        val holdJob = if (holdAction != SpacebarLongPressAction.NONE) {
                            scope.launch {
                                delay(420L)
                                if (!swiped && !movedBeforeHold) {
                                    when (holdAction) {
                                        SpacebarLongPressAction.CURSOR -> {
                                            cursorMode = true
                                            latestOnLightHaptic()
                                        }
                                        SpacebarLongPressAction.SPLIT_KEYBOARD -> {
                                            longPressHandled = true
                                            pressed = false
                                            latestOnLightHaptic()
                                            latestOnToggleSplit()
                                        }
                                        SpacebarLongPressAction.FLOATING_MODE -> {
                                            longPressHandled = true
                                            pressed = false
                                            latestOnLightHaptic()
                                            latestOnToggleFloating()
                                        }
                                        SpacebarLongPressAction.ONE_HANDED -> {
                                            longPressHandled = true
                                            pressed = false
                                            latestOnLightHaptic()
                                            latestOnToggleOneHanded()
                                        }
                                        SpacebarLongPressAction.SWITCH_LANGUAGE -> {
                                            longPressHandled = true
                                            pressed = false
                                            latestOnLightHaptic()
                                            latestOnSwipeLanguage(1)
                                        }
                                        SpacebarLongPressAction.VOICE_INPUT -> {
                                            longPressHandled = true
                                            pressed = false
                                            latestOnLightHaptic()
                                            latestOnTriggerVoice()
                                        }
                                        SpacebarLongPressAction.NONE -> Unit
                                    }
                                }
                            }
                        } else null
                        try {
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                if (!change.pressed) {
                                    val finalDx = change.position.x - down.position.x
                                    val finalDy = change.position.y - down.position.y
                                    if (!swiped && !cursorMode && !longPressHandled) {
                                        if (latestSwipeEnabled && hypot(finalDx, finalDy) >= swipeThresholdPx) {
                                            swiped = true
                                            val dir = if (abs(finalDx) >= abs(finalDy)) {
                                                finalDx.sign.toInt().let { if (it == 0) 1 else it }
                                            } else {
                                                if (finalDy < 0f) 1 else -1
                                            }
                                            latestOnSwipeLanguage(dir)
                                        } else {
                                            latestOnSpace()
                                        }
                                    }
                                    break
                                }
                                if (longPressHandled) {
                                    change.consume()
                                    continue
                                }
                                val delta = change.position - prevPos
                                prevPos = change.position
                                totalDx = change.position.x - down.position.x
                                totalDy = change.position.y - down.position.y
                                if (cursorMode) {
                                    change.consume()
                                    // Velocity-based acceleration for long-line navigation
                                    val absDx = abs(delta.x)
                                    val accel = when {
                                        absDx > cursorStepPx * 1.8f -> 2.2f
                                        absDx > cursorStepPx * 0.9f -> 1.45f
                                        else -> 1.0f
                                    }
                                    cursorAccumX += delta.x * accel
                                    var steps = 0
                                    while (cursorAccumX >= cursorStepPx) {
                                        cursorAccumX -= cursorStepPx
                                        steps++
                                    }
                                    while (cursorAccumX <= -cursorStepPx) {
                                        cursorAccumX += cursorStepPx
                                        steps--
                                    }
                                    if (steps != 0) {
                                        latestOnMoveCursor(steps.coerceIn(-6, 6))
                                        latestOnLightHaptic()
                                    }
                                } else {
                                    if (hypot(totalDx, totalDy) >= moveCancelHoldPx) {
                                        movedBeforeHold = true
                                        holdJob?.cancel()
                                    }
                                    val totalDist = hypot(totalDx, totalDy)
                                    if (latestSwipeEnabled && !swiped && totalDist > moveCancelHoldPx) {
                                        change.consume()
                                    }
                                    if (latestSwipeEnabled && !swiped && totalDist >= swipeThresholdPx) {
                                        swiped = true
                                        holdJob?.cancel()
                                        pressed = false
                                        val dir = if (abs(totalDx) >= abs(totalDy)) {
                                            totalDx.sign.toInt().let { if (it == 0) 1 else it }
                                        } else {
                                            if (totalDy < 0f) 1 else -1
                                        }
                                        latestOnSwipeLanguage(dir)
                                        change.consume()
                                    }
                                }
                            }
                        } finally {
                            holdJob?.cancel()
                            pressed = false
                            cursorMode = false
                        }
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            val s = LocalAppStrings.current
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                val cursorText = s.spacebarCursorLabel()
                val shownLabel = when {
                    cursorMode && maxWidth >= 104.dp -> "◀  $cursorText  ▶"
                    cursorMode && maxWidth >= 72.dp -> "◀ $cursorText ▶"
                    cursorMode -> "◀  ▶"
                    else -> label
                }
                val labelFontSize = when {
                    cursorMode && maxWidth < 104.dp -> 11.sp
                    maxWidth < 90.dp -> 12.sp
                    else -> 14.sp
                }
                if (shownLabel.isNotEmpty()) {
                    AnimatedContent(
                        targetState = shownLabel,
                        transitionSpec = { fadeIn(tween(140)) togetherWith fadeOut(tween(100)) },
                        label = "SpaceLangLabel"
                    ) { text ->
                        Text(
                            text = text,
                            color = palette.secondaryText,
                            fontSize = labelFontSize,
                            fontFamily = fontFamily,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}
