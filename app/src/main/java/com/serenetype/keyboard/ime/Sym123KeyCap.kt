package com.serenetype.keyboard.ime

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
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
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.serenetype.keyboard.data.AnimationPreset
import com.serenetype.keyboard.data.KeyboardConfig
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.luminance
import com.serenetype.keyboard.theme.KeyboardPalette
import com.serenetype.keyboard.theme.LocalLiquidGlassBackdrop
import com.serenetype.keyboard.theme.liquidGlassLens
import com.serenetype.keyboard.theme.SereneMotion
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
internal fun Sym123KeyCap(
    modifier: Modifier,
    label: String,
    isLettersLayer: Boolean,
    height: Dp,
    radius: Dp,
    fontFamily: FontFamily,
    config: KeyboardConfig,
    palette: KeyboardPalette,
    quickSymbols: List<String>,
    showOverlay: Boolean,
    selectedIdx: Int,
    overlayBounds: Rect?,
    bottomStartOverrideDp: Float? = null,
    onShowOverlayChange: (Boolean) -> Unit,
    onSelectedIdxChange: (Int) -> Unit,
    onAnchorXChange: (Float) -> Unit,
    onHaptic: () -> Unit,
    onTapSwitch: () -> Unit,
    onCommitSymbol: (String) -> Unit
) {
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val bs = (bottomStartOverrideDp ?: radius.value).dp
    val shape = remember(radius, bs) {
        RoundedCornerShape(topStart = radius, topEnd = radius, bottomStart = bs, bottomEnd = radius)
    }

    val latestShowOverlay by rememberUpdatedState(showOverlay)
    val latestSelectedIdx by rememberUpdatedState(selectedIdx)
    val latestOverlayBounds by rememberUpdatedState(overlayBounds)

    var pressed by remember { mutableStateOf(false) }
    var keyRootOrigin by remember { mutableStateOf(Offset.Zero) }
    var lastTrackedRootPos by remember { mutableStateOf(Offset.Zero) }

    val latestIsLettersLayer by rememberUpdatedState(isLettersLayer)
    val latestPopupEnabled by rememberUpdatedState(config.quickSymbolPopupEnabled)
    val latestDelayMs by rememberUpdatedState(config.quickSymbolPopupDelayMs)
    val latestQuickSymbols by rememberUpdatedState(quickSymbols)
    val latestOnTapSwitch by rememberUpdatedState(onTapSwitch)
    val latestOnCommitSymbol by rememberUpdatedState(onCommitSymbol)
    val latestOnHaptic by rememberUpdatedState(onHaptic)
    val latestOnShowOverlayChange by rememberUpdatedState(onShowOverlayChange)
    val latestOnSelectedIdxChange by rememberUpdatedState(onSelectedIdxChange)

    val padPx = with(density) { 6.dp.toPx() }
    val tapSlopPx = with(density) { 18.dp.toPx() }

    val cancelMarginPx = with(density) { 44.dp.toPx() }

    fun computeSelection(rootPos: Offset, rect: Rect?, syms: List<String>): Int {
        if (syms.isEmpty()) return -1
        if (rect == null) return 0
        if (rootPos.x < rect.left - cancelMarginPx ||
            rootPos.x > rect.right + cancelMarginPx ||
            rootPos.y < rect.top - cancelMarginPx ||
            rootPos.y > rect.bottom + cancelMarginPx * 1.4f
        ) {
            return -1
        }
        val curCols = syms.size.coerceIn(1, 8)
        val curRows = ((syms.size + curCols - 1) / curCols).coerceAtLeast(1)
        val innerW = (rect.width - padPx * 2).coerceAtLeast(1f)
        val innerH = (rect.height - padPx * 2).coerceAtLeast(1f)
        val c = ((rootPos.x - rect.left - padPx) / innerW * curCols).toInt().coerceIn(0, curCols - 1)
        val r = ((rootPos.y - rect.top - padPx) / innerH * curRows).toInt().coerceIn(0, curRows - 1)
        return (r * curCols + c).coerceIn(0, syms.lastIndex)
    }

    LaunchedEffect(showOverlay, overlayBounds) {
        if (showOverlay && overlayBounds != null) {
            val newIdx = computeSelection(lastTrackedRootPos, overlayBounds, latestQuickSymbols)
            if (newIdx != latestSelectedIdx) {
                onSelectedIdxChange(newIdx)
                if (newIdx >= 0) onHaptic()
            }
        }
    }

    val animEnabled = config.animPreset != AnimationPreset.OFF
    val scale by animateFloatAsState(
        targetValue = if (pressed) 0.93f else 1f,
        animationSpec = if (animEnabled) SereneMotion.PressSpring else tween(0),
        label = "Sym123PressScale"
    )
    val bg by animateColorAsState(
        targetValue = if (pressed) palette.funcKeyPressedBackground else palette.funcKeyBackground,
        animationSpec = if (animEnabled) tween(75) else tween(0),
        label = "Sym123PressBg"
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

    val backdropState = LocalLiquidGlassBackdrop.current
    val useRealGlass = config.realLiquidGlassEnabled && backdropState != null
    val glassIsDark = palette.keyBackground.luminance() < 0.48f
    val shadowOffsetPx = with(LocalDensity.current) { 1.5.dp.toPx() }
    val shadowScratchPath = remember { Path() }
    Box(
        modifier = modifier
            .height(height)
            .onPlaced { coords ->
                keyRootOrigin = coords.positionInRoot()
                onAnchorXChange(keyRootOrigin.x)
            }
            .graphicsLayer { scaleX = scale; scaleY = scale }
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
                                tintColor = bg,
                                refractionHeightDp = 11.dp,
                                refractionAmountDp = if (pressed) 18.dp else 13.dp,
                                domeZoom = if (pressed) 0.085f else 0.045f,
                                dispersion = 0.014f,
                            )
                    } else Modifier
                )
                .drawBehind {
                    val outline = shape.createOutline(size, layoutDirection, this)
                    if (config.showKeyShadow) {
                        drawKeyShadowOutline(
                            shadowColor = palette.keyShadow,
                            keyBgAlpha = bg.alpha,
                            outline = outline,
                            offsetPx = shadowOffsetPx,
                            scratchPath = shadowScratchPath,
                        )
                    }
                    if (!useRealGlass) drawOutline(outline = outline, color = bg)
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
                            seed = label.hashCode() xor 0x313233,
                            isDarkKey = glassIsDark,
                        )
                    }
                    drawContent()
                }
                .pointerInput(Unit) {
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        pressed = true
                        val syms = latestQuickSymbols
                        val enablePopup = latestIsLettersLayer && latestPopupEnabled && syms.isNotEmpty()
                        if (!enablePopup) {
                            try {
                                val up = waitForUpOrCancellation()
                                if (up != null) {
                                    latestOnHaptic()
                                    latestOnTapSwitch()
                                }
                            } finally {
                                pressed = false
                            }
                        } else {
                            var overlayOpenedInGesture = false
                            latestOnShowOverlayChange(false)
                            latestOnSelectedIdxChange(-1)
                            val downRootPos = keyRootOrigin + down.position
                            lastTrackedRootPos = downRootPos

                            val holdJob = scope.launch {
                                delay(latestDelayMs.toLong())
                                overlayOpenedInGesture = true
                                latestOnHaptic()
                                latestOnShowOverlayChange(true)
                                val newIdx = computeSelection(lastTrackedRootPos, latestOverlayBounds, syms)
                                if (newIdx != latestSelectedIdx) {
                                    latestOnSelectedIdxChange(newIdx)
                                }
                            }

                            try {
                                while (true) {
                                    val event = awaitPointerEvent()
                                    val change = event.changes.firstOrNull { it.id == down.id } ?: event.changes.firstOrNull()
                                    if (change == null || !change.pressed) break
                                    lastTrackedRootPos = keyRootOrigin + change.position
                                    if (latestShowOverlay) {
                                        val newIdx = computeSelection(lastTrackedRootPos, latestOverlayBounds, syms)
                                        if (newIdx != latestSelectedIdx) {
                                            latestOnSelectedIdxChange(newIdx)
                                            if (newIdx >= 0) latestOnHaptic()
                                        }
                                    }
                                }
                                val wasOverlay = overlayOpenedInGesture || latestShowOverlay
                                val chosenIdx = latestSelectedIdx
                                val chosen = if (wasOverlay && chosenIdx in syms.indices) syms[chosenIdx] else null
                                if (!wasOverlay) {
                                    latestOnHaptic()
                                    latestOnTapSwitch()
                                } else if (chosen != null) {
                                    latestOnCommitSymbol(chosen)
                                } else if ((lastTrackedRootPos - downRootPos).getDistance() < tapSlopPx) {
                                    latestOnTapSwitch()
                                }
                            } finally {
                                holdJob.cancel()
                                latestOnShowOverlayChange(false)
                                latestOnSelectedIdxChange(-1)
                                pressed = false
                            }
                        }
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            AnimatedContent(
                targetState = label,
                transitionSpec = {
                    if (animEnabled) {
                        fadeIn(tween(110)) togetherWith fadeOut(tween(80))
                    } else {
                        EnterTransition.None togetherWith ExitTransition.None
                    }
                },
                label = "Sym123Label"
            ) { currentLabel ->
                Text(
                    text = currentLabel,
                    color = palette.keyText,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Medium,
                    fontFamily = fontFamily,
                    letterSpacing = 0.5.sp,
                    maxLines = 1,
                    softWrap = false
                )
            }
        }
    }
}
