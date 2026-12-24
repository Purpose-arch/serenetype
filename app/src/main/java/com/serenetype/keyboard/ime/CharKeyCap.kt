package com.serenetype.keyboard.ime

import java.util.Locale

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.material3.Text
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.serenetype.keyboard.data.AnimationPreset
import com.serenetype.keyboard.data.KeyboardConfig
import androidx.compose.ui.draw.clip
import com.serenetype.keyboard.theme.KeyboardPalette
import com.serenetype.keyboard.theme.LocalLiquidGlassBackdrop
import com.serenetype.keyboard.theme.SereneMotion
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
internal fun CharKeyCap(
    modifier: Modifier,
    label: String,
    alts: List<String>,
    uppercaseAlts: Boolean = false,
    height: Dp,
    radius: Dp,
    fontSizeSp: Float,
    fontFamily: FontFamily,
    config: KeyboardConfig,
    palette: KeyboardPalette,
    previewController: KeyPreviewController,
    containerWidthPx: Float = 0f,
    onHaptic: () -> Unit = {},
    externalTouchEnabled: Boolean = false,
    externalPressed: Boolean = false,
    externalShowAlts: Boolean = false,
    externalAltsSelectedIdx: Int = -1,
    onDismissExternalAlts: () -> Unit = {},
    waveDelayMs: Int = 0,
    waveKey: Any? = null,
    bottomStartOverrideDp: Float? = null,
    bottomEndOverrideDp: Float? = null,
    onBoundsChanged: (Rect) -> Unit = {},
    onCommit: (String) -> Unit
) {
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    var pressed by remember { mutableStateOf(false) }
    var showAlts by remember { mutableStateOf(false) }
    var altsSelectedIdx by remember { mutableIntStateOf(-1) }
    var altsTouchRootX by remember { mutableFloatStateOf(Float.NaN) }
    var keyRootOrigin by remember { mutableStateOf(Offset.Zero) }
    var keySizePx by remember { mutableStateOf(IntSize.Zero) }
    val radiusPx = with(density) { radius.toPx() }
    val shadowOffsetPx = with(density) { 1.5.dp.toPx() }
    val shadowScratchPath = remember { Path() }
    val borderWidthPx = with(density) { 0.75.dp.toPx() }
    val altCellPx = with(density) { 40.dp.toPx() }
    val altGapPx = with(density) { 4.dp.toPx() }
    val altPadPx = with(density) { 6.dp.toPx() }
    val altMarginPx = with(density) { 4.dp.toPx() }
    val altOffsetUpPx = with(density) { 62.dp.toPx() }
    val altCancelMarginPx = with(density) { 44.dp.toPx() }
    val cornerRad = remember(radiusPx) { CornerRadius(radiusPx, radiusPx) }
    val hasAsymmetricCorners = bottomStartOverrideDp != null || bottomEndOverrideDp != null
    val asymmetricShape = remember(radius, bottomStartOverrideDp, bottomEndOverrideDp) {
        if (bottomStartOverrideDp != null || bottomEndOverrideDp != null) {
            RoundedCornerShape(
                topStart = radius,
                topEnd = radius,
                bottomStart = (bottomStartOverrideDp ?: radius.value).dp,
                bottomEnd = (bottomEndOverrideDp ?: radius.value).dp
            )
        } else null
    }
    val borderStroke = remember(borderWidthPx) { Stroke(width = borderWidthPx) }

    val latestLabel by rememberUpdatedState(label)
    val latestAlts by rememberUpdatedState(alts)
    val latestUppercaseAlts by rememberUpdatedState(uppercaseAlts)
    val latestContainerWidthPx by rememberUpdatedState(containerWidthPx)
    val latestOnHaptic by rememberUpdatedState(onHaptic)
    val latestAltDelayMs by rememberUpdatedState(config.altCharPopupDelayMs)
    val latestInstantCommit by rememberUpdatedState(config.instantKeyCommit && alts.isEmpty())
    val latestOnCommit by rememberUpdatedState(onCommit)
    val tapEffectController = LocalKeyTapEffectController.current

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

    val effectivePressed = if (externalTouchEnabled) externalPressed else pressed
    val effectiveShowAlts = if (externalTouchEnabled) externalShowAlts else showAlts
    val animEnabled = config.animPreset != AnimationPreset.OFF
    val scale by animateFloatAsState(
        targetValue = if (effectivePressed) 0.94f else 1f,
        animationSpec = if (animEnabled && !externalTouchEnabled) SereneMotion.PressSpring else tween(0),
        label = "CharPressScale"
    )
    val bg by animateColorAsState(
        targetValue = if (effectivePressed) palette.keyPressedBackground else palette.keyBackground,
        animationSpec = if (animEnabled && !externalTouchEnabled) tween(70) else tween(0),
        label = "CharPressBg"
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

    Box(
        modifier = modifier
            .height(height)
            .onPlaced { coords ->
                keyRootOrigin = coords.positionInRoot()
                keySizePx = coords.size
                onBoundsChanged(coords.boundsInRoot())
            }
            .then(
                if (!externalTouchEnabled) {
                    Modifier.graphicsLayer {
                        val wp = waveProgress.value
                        val waveScale = 0.80f + 0.20f * wp
                        scaleX = scale * waveScale
                        scaleY = scale * waveScale
                        alpha = wp.coerceIn(0f, 1f)
                        translationX = (1f - wp) * -14f
                        translationY = (1f - wp) * 18f
                    }
                } else Modifier
            )
    ) {
        val waveShape = asymmetricShape ?: remember(radius) { RoundedCornerShape(radius) }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (!externalTouchEnabled) {
                        Modifier.keyTapWaveReaction(
                            shape = waveShape,
                            config = config,
                            palette = palette,
                            keyCenterProvider = {
                                Offset(
                                    keyRootOrigin.x + keySizePx.width * 0.5f,
                                    keyRootOrigin.y + keySizePx.height * 0.5f,
                                )
                            },
                        )
                    } else Modifier
                )
                .then(
                    if (!externalTouchEnabled) {
                        Modifier.drawBehind {
                            val asym = asymmetricShape
                            if (hasAsymmetricCorners && asym != null) {
                                val outline = asym.createOutline(size, layoutDirection, this)
                                if (config.showKeyShadow) {
                                    drawKeyShadowOutline(
                                        shadowColor = palette.keyShadow,
                                        keyBgAlpha = bg.alpha,
                                        outline = outline,
                                        offsetPx = shadowOffsetPx,
                                        scratchPath = shadowScratchPath,
                                    )
                                }
                                drawOutline(outline = outline, color = bg)
                                drawLiquidGlassKeySheenOutline(
                                    sheenBrush = sheenBrush,
                                    innerHighlightColor = palette.keyInnerHighlight,
                                    outline = outline,
                                    isPressed = effectivePressed,
                                )
                                if ((config.showKeyBorder || config.glassSpecularRim) && palette.keyBorder != Color.Transparent) {
                                    drawOutline(outline = outline, brush = rimBrush, style = borderStroke)
                                }
                            } else {
                                val cr = cornerRad
                                if (config.showKeyShadow) {
                                    drawKeyShadowRoundRect(
                                        shadowColor = palette.keyShadow,
                                        keyBgAlpha = bg.alpha,
                                        topLeft = Offset.Zero,
                                        size = size,
                                        cornerRadius = cr,
                                        offsetPx = shadowOffsetPx,
                                        scratchPath = shadowScratchPath,
                                    )
                                }
                                                                    drawRoundRect(
                                        color = bg,
                                        topLeft = Offset.Zero,
                                        size = size,
                                        cornerRadius = cr
                                    )
                                drawLiquidGlassKeySheenRoundRect(
                                    sheenBrush = sheenBrush,
                                    innerHighlightColor = palette.keyInnerHighlight,
                                    topLeft = Offset.Zero,
                                    size = size,
                                    cornerRadius = cr,
                                    isPressed = effectivePressed,
                                )
                                if ((config.showKeyBorder || config.glassSpecularRim) && palette.keyBorder != Color.Transparent) {
                                    drawRoundRect(
                                        brush = rimBrush,
                                        topLeft = Offset.Zero,
                                        size = size,
                                        cornerRadius = cr,
                                        style = borderStroke
                                    )
                                }
                            }
                        }
                    } else Modifier
                )
                .then(
                    if (!externalTouchEnabled) {
                        Modifier.pointerInput(Unit) {
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                pressed = true
                                tapEffectController?.emitTap(
                                    keyRootOrigin.x + down.position.x,
                                    keyRootOrigin.y + down.position.y,
                                )
                                previewController.show(
                                    pointerId = down.id,
                                    label = latestLabel,
                                    centerX = keyRootOrigin.x + keySizePx.width / 2f,
                                    topY = keyRootOrigin.y
                                )

                                if (latestInstantCommit) {
                                    latestOnCommit(latestLabel)
                                    try {
                                        waitForUpOrCancellation()
                                    } finally {
                                        pressed = false
                                        previewController.hide(down.id)
                                    }
                                } else {
                                    var altsTriggered = false
                                    var lastPos = down.position
                                    val holdJob = if (latestAlts.isNotEmpty()) {
                                        scope.launch {
                                            delay(latestAltDelayMs.toLong())
                                            altsTriggered = true
                                            pressed = false
                                            previewController.hideImmediate(down.id)
                                            val anchorCenterX = keyRootOrigin.x + keySizePx.width / 2f
                                            altsTouchRootX = keyRootOrigin.x + lastPos.x
                                            altsSelectedIdx = computeAltPopupIndex(
                                                touchRootX = keyRootOrigin.x + lastPos.x,
                                                anchorCenterX = anchorCenterX,
                                                itemCount = latestAlts.size,
                                                cellPx = altCellPx,
                                                gapPx = altGapPx,
                                                padPx = altPadPx,
                                                containerWidthPx = latestContainerWidthPx,
                                                marginPx = altMarginPx
                                            )
                                            showAlts = true
                                            latestOnHaptic()
                                        }
                                    } else null

                                    var released = false
                                    try {
                                        while (true) {
                                            val event = awaitPointerEvent()
                                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                            lastPos = change.position
                                            if (!change.pressed) {
                                                released = !change.isConsumed
                                                break
                                            }
                                            if (altsTriggered && latestAlts.isNotEmpty()) {
                                                val rootPos = keyRootOrigin + lastPos
                                                altsTouchRootX = rootPos.x
                                                val anchorCenterX = keyRootOrigin.x + keySizePx.width / 2f
                                                val keyTopY = keyRootOrigin.y
                                                val keyBottomY = keyRootOrigin.y + keySizePx.height
                                                val isCancelled = rootPos.y < (keyTopY - altOffsetUpPx - altCancelMarginPx) ||
                                                    rootPos.y > (keyBottomY + altCancelMarginPx)
                                                val idx = if (isCancelled) {
                                                    -1
                                                } else {
                                                    computeAltPopupIndex(
                                                        touchRootX = rootPos.x,
                                                        anchorCenterX = anchorCenterX,
                                                        itemCount = latestAlts.size,
                                                        cellPx = altCellPx,
                                                        gapPx = altGapPx,
                                                        padPx = altPadPx,
                                                        containerWidthPx = latestContainerWidthPx,
                                                        marginPx = altMarginPx
                                                    )
                                                }
                                                if (idx != altsSelectedIdx) {
                                                    altsSelectedIdx = idx
                                                    if (idx >= 0) latestOnHaptic()
                                                }
                                            }
                                        }
                                    } finally {
                                        holdJob?.cancel()
                                        pressed = false
                                        previewController.hide(down.id)
                                        val chosenIdx = altsSelectedIdx
                                        showAlts = false
                                        altsSelectedIdx = -1
                                        altsTouchRootX = Float.NaN
                                        if (released && altsTriggered) {
                                            val rawAlt = latestAlts.getOrNull(chosenIdx)
                                            if (rawAlt != null) {
                                                val outAlt = if (latestUppercaseAlts) rawAlt.uppercase(Locale.ROOT) else rawAlt
                                                latestOnCommit(outAlt)
                                            }
                                        }
                                    }

                                    if (released && !altsTriggered) {
                                        val w = keySizePx.width.toFloat().coerceAtLeast(1f)
                                        val h = keySizePx.height.toFloat().coerceAtLeast(1f)
                                        val inBounds = lastPos.x in (-w * 0.45f)..(w * 1.45f) &&
                                            lastPos.y in (-h * 0.6f)..(h * 1.6f)
                                        if (inBounds) {
                                            latestOnCommit(latestLabel)
                                        }
                                    }
                                }
                            }
                        }
                    } else Modifier
                ),
            contentAlignment = Alignment.Center
        ) {
            val fittedFontSp = when {
                label.length <= 1 -> fontSizeSp
                label.length == 2 -> (fontSizeSp * 0.78f).coerceAtLeast(13f)
                label.length == 3 -> (fontSizeSp * 0.62f).coerceAtLeast(11f)
                else -> (fontSizeSp * 0.50f).coerceIn(9.5f, 12.5f)
            }
            Text(
                text = label,
                color = palette.keyText,
                fontSize = fittedFontSp.sp,
                fontWeight = FontWeight.Normal,
                fontFamily = fontFamily,
                textAlign = TextAlign.Center,
                maxLines = 1,
                softWrap = false
            )
        }

        if (effectiveShowAlts && alts.isNotEmpty()) {
            AltCharsPopup(
                alts = alts,
                uppercaseAlts = uppercaseAlts,
                selectedIdx = if (externalTouchEnabled) externalAltsSelectedIdx else altsSelectedIdx,
                touchRootX = if (externalTouchEnabled) Float.NaN else altsTouchRootX,
                anchorCenterX = keyRootOrigin.x + keySizePx.width / 2f,
                hasValidAnchor = keySizePx.width > 0,
                containerWidthPx = containerWidthPx,
                fontFamily = fontFamily,
                palette = palette,
                glassRimEnabled = config.glassSpecularRim,
                showKeyBorder = config.showKeyBorder,
                morphedFromPreview = config.showKeyPopup,
                onDismiss = {
                    showAlts = false
                    onDismissExternalAlts()
                },
                onSelectAlt = { latestOnCommit(it) }
            )
        }
    }
}

/**
 * Lightweight layout anchor for Canvas-drawn letter keys:
 * avoids 30+ Text composables & graphicsLayer nodes in the composition tree.
 */
@Composable
internal fun GridLetterKeyCap(
    modifier: Modifier,
    accessibilityLabel: String = "",
    alts: List<String>,
    uppercaseAlts: Boolean,
    height: Dp,
    fontFamily: FontFamily,
    palette: KeyboardPalette,
    glassRimEnabled: Boolean = false,
    showKeyBorder: Boolean = false,
    morphedFromPreview: Boolean = false,
    containerWidthPx: Float = 0f,
    showAlts: Boolean,
    altsSelectedIdx: Int,
    altsTouchRootX: Float = Float.NaN,
    onDismissAlts: () -> Unit,
    onBoundsChanged: (Rect) -> Unit,
    onCommitAlt: (String) -> Unit,
    onAccessibilityActivate: () -> Unit = {},
) {
    var keyCenterX by remember { mutableFloatStateOf(0f) }

    Box(
        modifier = modifier
            .height(height)
            .semantics {
                if (accessibilityLabel.isNotEmpty()) {
                    contentDescription = accessibilityLabel
                    role = Role.Button
                    onClick(label = accessibilityLabel) {
                        onAccessibilityActivate()
                        true
                    }
                }
            }
            .onPlaced { coords ->
                val bounds = coords.boundsInRoot()
                keyCenterX = bounds.center.x
                onBoundsChanged(bounds)
            },
        contentAlignment = Alignment.Center
    ) {
        if (showAlts && alts.isNotEmpty()) {
            AltCharsPopup(
                alts = alts,
                uppercaseAlts = uppercaseAlts,
                selectedIdx = altsSelectedIdx,
                touchRootX = altsTouchRootX,
                anchorCenterX = keyCenterX,
                hasValidAnchor = keyCenterX > 0f,
                containerWidthPx = containerWidthPx,
                fontFamily = fontFamily,
                palette = palette,
                glassRimEnabled = glassRimEnabled,
                showKeyBorder = showKeyBorder,
                morphedFromPreview = morphedFromPreview,
                onDismiss = onDismissAlts,
                onSelectAlt = onCommitAlt
            )
        }
    }
}
