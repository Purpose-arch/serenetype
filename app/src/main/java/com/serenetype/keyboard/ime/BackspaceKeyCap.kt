package com.serenetype.keyboard.ime

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.serenetype.keyboard.data.AnimationPreset
import com.serenetype.keyboard.data.KeyboardConfig
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.luminance
import com.serenetype.keyboard.theme.KeyboardPalette
import com.serenetype.keyboard.theme.LocalLiquidGlassBackdrop
import com.serenetype.keyboard.theme.liquidGlassLens
import com.serenetype.keyboard.theme.SereneMotion
import kotlinx.coroutines.delay

@Composable
internal fun BackspaceKeyCap(
    modifier: Modifier,
    height: Dp,
    radius: Dp,
    config: KeyboardConfig,
    palette: KeyboardPalette,
    waveDelayMs: Int = 0,
    waveKey: Any? = null,
    swipeDeleteEnabled: Boolean = config.backspaceSwipeDelete,
    onSwipeDeleteStart: () -> Unit = {},
    onSwipeDeleteStep: () -> Unit = {},
    onSwipeRestoreStep: () -> Unit = {},
    bottomStartOverrideDp: Float? = null,
    bottomEndOverrideDp: Float? = null,
    onBackspace: () -> Unit,
    onDeleteWord: () -> Unit
) {
    var pressed by remember { mutableStateOf(false) }
    var swipeDeleteActive by remember { mutableStateOf(false) }
    val latestSwipeEnabled by rememberUpdatedState(swipeDeleteEnabled)
    val latestOnSwipeStart by rememberUpdatedState(onSwipeDeleteStart)
    val latestOnSwipeStep by rememberUpdatedState(onSwipeDeleteStep)
    val latestOnSwipeRestore by rememberUpdatedState(onSwipeRestoreStep)
    val latestOnBackspace by rememberUpdatedState(onBackspace)
    val latestOnDeleteWord by rememberUpdatedState(onDeleteWord)
    val swipeStepPx = with(LocalDensity.current) { 28.dp.toPx() }
    val bs = (bottomStartOverrideDp ?: radius.value).dp
    val be = (bottomEndOverrideDp ?: radius.value).dp
    val shape = remember(radius, bs, be) {
        RoundedCornerShape(topStart = radius, topEnd = radius, bottomStart = bs, bottomEnd = be)
    }
    val animEnabled = config.animPreset != AnimationPreset.OFF
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.93f else 1f,
        animationSpec = if (animEnabled) SereneMotion.PressSpring else tween(0),
        label = "BackPressScale"
    )
    val bgState = animateColorAsState(
        targetValue = if (pressed) palette.funcKeyPressedBackground else palette.funcKeyBackground,
        animationSpec = if (animEnabled) tween(75) else tween(0),
        label = "BackPressBg"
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

    var didRepeat by remember { mutableStateOf(false) }
    LaunchedEffect(pressed, swipeDeleteActive) {
        if (pressed && !swipeDeleteActive) {
            delay(320)
            var elapsed = 320L
            while (pressed && !swipeDeleteActive) {
                didRepeat = true
                if (elapsed < 950L) {
                    latestOnBackspace()
                    delay(35)
                    elapsed += 35L
                } else {
                    latestOnDeleteWord()
                    delay(65)
                }
            }
        }
    }

    val rimBrush = remember(
        palette.glassRimTop, palette.glassRimBottom, palette.keyBorder,
        palette.glassIridescentTint, palette.glassBottomCaustic,
    ) {
        buildLiquidGlassRimBrush(palette)
    }
    val sheenBrush = remember(palette.keyInnerHighlight, palette.glassBottomCaustic) {
        buildLiquidGlassSheenBrush(palette)
    }

    val backdropState = LocalLiquidGlassBackdrop.current
    val useRealGlass = config.realLiquidGlassEnabled && backdropState != null
    val glassIsDark = palette.keyBackground.luminance() < 0.48f
    val shadowOffsetPx = with(LocalDensity.current) { 1.5.dp.toPx() }
    val shadowScratchPath = remember { Path() }
    Box(
        modifier = modifier
            .height(height)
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
                .then(
                    if (useRealGlass) {
                        Modifier
                            .clip(shape)
                            .liquidGlassLens(
                                backdropState = backdropState,
                                enabled = true,
                                cornerRadiusDp = radius,
                                isDark = glassIsDark,
                                tintColor = bgState.value,
                                refractionHeightDp = 11.dp,
                                refractionAmountDp = if (pressed) 18.dp else 13.dp,
                                domeZoom = if (pressed) 0.085f else 0.045f,
                                dispersion = 0.014f,
                            )
                    } else Modifier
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
                    if (!useRealGlass) {
                        drawOutline(
                            outline = outline,
                            color = bgColor
                        )
                    }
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
                            seed = 0x4241434B,
                            isDarkKey = glassIsDark,
                        )
                    }
                    drawContent()
                }
                .pointerInput(Unit) {
                    val touchSlop = viewConfiguration.touchSlop
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        down.consume()
                        pressed = true
                        didRepeat = false
                        swipeDeleteActive = false
                        var totalDx = 0f
                        var prevX = down.position.x
                        var accumDx = 0f
                        var tapped = false
                        try {
                            while (true) {
                                val event = awaitPointerEvent()
                                val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                if (!change.pressed) {
                                    if (!swipeDeleteActive && !tapped && !didRepeat && !change.isConsumed) {
                                        latestOnBackspace()
                                        tapped = true
                                    }
                                    break
                                }
                                val dx = change.position.x - prevX
                                prevX = change.position.x
                                totalDx += dx
                                if (latestSwipeEnabled && !swipeDeleteActive && -totalDx > touchSlop) {
                                    swipeDeleteActive = true
                                    latestOnSwipeStart()
                                    latestOnSwipeStep()
                                    accumDx = 0f
                                    change.consume()
                                } else if (swipeDeleteActive) {
                                    change.consume()
                                    accumDx += dx
                                    while (accumDx <= -swipeStepPx) {
                                        accumDx += swipeStepPx
                                        latestOnSwipeStep()
                                    }
                                    while (accumDx >= swipeStepPx) {
                                        accumDx -= swipeStepPx
                                        latestOnSwipeRestore()
                                    }
                                }
                            }
                        } finally {
                            pressed = false
                            swipeDeleteActive = false
                        }
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = KeyboardIcons.backspaceIcon(),
                contentDescription = "backspace",
                tint = palette.keyText,
                modifier = Modifier.size(23.dp)
            )
        }
    }
}
