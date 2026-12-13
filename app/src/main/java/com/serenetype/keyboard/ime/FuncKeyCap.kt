package com.serenetype.keyboard.ime

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.serenetype.keyboard.data.AnimationPreset
import com.serenetype.keyboard.data.KeyboardConfig
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.luminance
import com.serenetype.keyboard.theme.KeyboardPalette
import com.serenetype.keyboard.theme.LocalLiquidGlassBackdrop
import com.serenetype.keyboard.theme.SereneMotion
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
internal fun FuncKeyCap(
    modifier: Modifier,
    height: Dp,
    radius: Dp,
    config: KeyboardConfig,
    palette: KeyboardPalette,
    isActive: Boolean = false,
    activeColor: Color = palette.accent,
    commitOnRelease: Boolean = false,
    canTrigger: (Long) -> Boolean = { true },
    waveDelayMs: Int = 0,
    waveKey: Any? = null,
    bottomStartOverrideDp: Float? = null,
    bottomEndOverrideDp: Float? = null,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    content: @Composable BoxScope.() -> Unit
) {
    val scope = rememberCoroutineScope()
    var pressed by remember { mutableStateOf(false) }
    val bs = (bottomStartOverrideDp ?: radius.value).dp
    val be = (bottomEndOverrideDp ?: radius.value).dp
    val shape = remember(radius, bs, be) {
        RoundedCornerShape(topStart = radius, topEnd = radius, bottomStart = bs, bottomEnd = be)
    }
    val animEnabled = config.animPreset != AnimationPreset.OFF
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.93f else 1f,
        animationSpec = if (animEnabled) SereneMotion.PressSpring else tween(0),
        label = "FuncPressScale"
    )
    val bgState = animateColorAsState(
        targetValue = when {
            isActive && pressed -> androidx.compose.ui.graphics.lerp(activeColor, Color.White, 0.24f)
                .copy(alpha = (activeColor.alpha + 0.18f).coerceAtMost(0.95f))
            isActive -> activeColor
            pressed -> palette.funcKeyPressedBackground
            else -> palette.funcKeyBackground
        },
        animationSpec = if (animEnabled) tween(85) else tween(0),
        label = "FuncPressBg"
    )
    val waveProgress = remember(waveKey) { Animatable(if (waveKey != null) 0f else 1f) }
    LaunchedEffect(waveKey) {
        if (waveKey != null) {
            waveProgress.snapTo(0f)
            if (waveDelayMs > 0) delay(waveDelayMs.toLong())
            waveProgress.animateTo(1f, SereneMotion.WaveSpring)
        } else {
            waveProgress.snapTo(1f)
        }
    }
    val latestOnClick by rememberUpdatedState(onClick)
    val latestOnLongClick by rememberUpdatedState(onLongClick)
    val latestCanTrigger by rememberUpdatedState(canTrigger)
    val rimBrush = remember(
        palette.glassRimTop, palette.glassRimBottom, palette.keyBorder,
        palette.glassIridescentTint, palette.glassBottomCaustic,
    ) {
        buildLiquidGlassRimBrush(palette)
    }
    val sheenBrush = remember(palette.keyInnerHighlight, palette.glassBottomCaustic) {
        buildLiquidGlassSheenBrush(palette)
    }

    val shadowOffsetPx = with(LocalDensity.current) { 1.5.dp.toPx() }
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
            .graphicsLayer {
                val wp = waveProgress.value
                val waveScale = 0.80f + 0.20f * wp
                scaleX = scale * waveScale
                scaleY = scale * waveScale
                alpha = wp.coerceIn(0f, 1f)
                translationX = (1f - wp) * -14f
                translationY = (1f - wp) * 18f
            }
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
                        val seed = (if (isActive) 131 else 37) +
                            ((bottomStartOverrideDp ?: 0f).toBits() * 17) +
                            ((bottomEndOverrideDp ?: 0f).toBits() * 31)
                        KeySnowCapRenderer.drawSnowCap(
                            drawScope = this,
                            width = size.width,
                            height = size.height,
                            topLeftRadiusPx = rPx,
                            topRightRadiusPx = rPx,
                            seed = seed,
                            isDarkKey = palette.keyBackground.luminance() < 0.48f,
                        )
                    }
                    drawContent()
                }
                .pointerInput(onLongClick != null, commitOnRelease) {
                    if (onLongClick == null) {
                        if (!commitOnRelease) {
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                down.consume()
                                pressed = true
                                tapEffectController?.emitTap(keyRootOrigin.x + down.position.x, keyRootOrigin.y + down.position.y)
                                latestOnClick()
                                waitForUpOrCancellation()
                                pressed = false
                            }
                        } else {
                            val touchSlop = viewConfiguration.touchSlop
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                val downTimeMs = android.os.SystemClock.uptimeMillis()
                                if (!latestCanTrigger(downTimeMs)) {
                                    waitForUpOrCancellation()
                                    return@awaitEachGesture
                                }
                                down.consume()
                                pressed = true
                                tapEffectController?.emitTap(keyRootOrigin.x + down.position.x, keyRootOrigin.y + down.position.y)
                                val downPos = down.position
                                var upInside = false
                                try {
                                    while (true) {
                                        val event = awaitPointerEvent()
                                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                        val pos = change.position
                                        val movedTooFar = (pos - downPos).getDistance() > touchSlop * 1.5f
                                        val inBounds = pos.x in -12f..(size.width + 12f) &&
                                            pos.y in -12f..(size.height + 12f)
                                        if (!change.pressed) {
                                            upInside = !movedTooFar && inBounds
                                            break
                                        }
                                        if (movedTooFar || !inBounds) {
                                            pressed = false
                                            break
                                        }
                                    }
                                } finally {
                                    pressed = false
                                }
                                if (upInside && latestCanTrigger(downTimeMs)) {
                                    latestOnClick()
                                }
                            }
                        }
                    } else {
                        val touchSlop = viewConfiguration.touchSlop
                        awaitEachGesture {
                            val down = awaitFirstDown(requireUnconsumed = false)
                            val downTimeMs = android.os.SystemClock.uptimeMillis()
                            if (!latestCanTrigger(downTimeMs)) {
                                waitForUpOrCancellation()
                                return@awaitEachGesture
                            }
                            down.consume()
                            pressed = true
                            tapEffectController?.emitTap(keyRootOrigin.x + down.position.x, keyRootOrigin.y + down.position.y)
                            val downPos = down.position
                            var longTriggered = false
                            var upInside = false
                            val holdJob = scope.launch {
                                delay(350L)
                                longTriggered = true
                                pressed = false
                                latestOnLongClick?.invoke()
                            }
                            try {
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                    val pos = change.position
                                    val movedTooFar = (pos - downPos).getDistance() > touchSlop * 1.5f
                                    val inBounds = pos.x in -12f..(size.width + 12f) &&
                                        pos.y in -12f..(size.height + 12f)
                                    if (!change.pressed) {
                                        upInside = !movedTooFar && inBounds
                                        break
                                    }
                                    if (movedTooFar || !inBounds) {
                                        holdJob.cancel()
                                        pressed = false
                                        break
                                    }
                                }
                                holdJob.cancel()
                                if (upInside && !longTriggered && latestCanTrigger(downTimeMs)) {
                                    latestOnClick()
                                }
                            } finally {
                                holdJob.cancel()
                                pressed = false
                            }
                        }
                    }
                },
            contentAlignment = Alignment.Center,
            content = content
        )
    }
}
