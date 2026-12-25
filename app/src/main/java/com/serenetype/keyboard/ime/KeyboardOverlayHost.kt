package com.serenetype.keyboard.ime

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawOutline
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.serenetype.keyboard.data.AnimationPreset
import com.serenetype.keyboard.data.BottomSideButtonAction
import com.serenetype.keyboard.data.KeyboardConfig
import com.serenetype.keyboard.data.LocalAppStrings
import com.serenetype.keyboard.data.floatingDockLabel
import com.serenetype.keyboard.data.labelFor
import com.serenetype.keyboard.data.CopyPasteAnimStyle
import com.serenetype.keyboard.data.TranslateDoneAnim
import com.serenetype.keyboard.theme.KeyboardPalette
import com.serenetype.keyboard.theme.SereneGlassTokens
import com.serenetype.keyboard.theme.SereneMotion
import com.serenetype.keyboard.voice.VoiceEngineState

@Composable
internal fun BottomSideButtonsBar(
    config: KeyboardConfig,
    palette: KeyboardPalette,
    heightDp: Dp,
    voiceEngineState: VoiceEngineState,
    onAction: (BottomSideButtonAction) -> Unit,
) {
    val leftAction = config.bottomLeftButtonAction
    val rightAction = config.bottomRightButtonAction
    if (leftAction == BottomSideButtonAction.OFF && rightAction == BottomSideButtonAction.OFF) {
        Spacer(
            modifier = Modifier
                .fillMaxWidth()
                .height(heightDp)
        )
        return
    }

    val isDictating = voiceEngineState is VoiceEngineState.Listening ||
        voiceEngineState is VoiceEngineState.LoadingModel ||
        voiceEngineState is VoiceEngineState.Processing
    val rms = (voiceEngineState as? VoiceEngineState.Listening)?.rms ?: 0f

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(heightDp)
            .padding(horizontal = config.bottomSideHorizontalPaddingDp.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        BottomSideIconButton(
            action = leftAction,
            config = config,
            palette = palette,
            isDictating = isDictating,
            rms = rms,
            onClick = { onAction(leftAction) }
        )
        BottomSideIconButton(
            action = rightAction,
            config = config,
            palette = palette,
            isDictating = isDictating,
            rms = rms,
            onClick = { onAction(rightAction) }
        )
    }
}

@Composable
private fun BottomSideIconButton(
    action: BottomSideButtonAction,
    config: KeyboardConfig,
    palette: KeyboardPalette,
    isDictating: Boolean,
    rms: Float,
    onClick: () -> Unit,
) {
    val btnW = config.bottomSideButtonWidthDp.dp
    val btnH = config.bottomSideButtonHeightDp.dp
    val hitW = btnW + 8.dp
    val hitH = maxOf(btnH + 8.dp, config.bottomSideBarHeightDp.dp)
    val icon = KeyboardIcons.bottomSideIcon(action)
    if (icon == null) {
        Spacer(modifier = Modifier.size(hitW, hitH))
        return
    }
    val s = LocalAppStrings.current
    val animEnabled = config.animPreset != AnimationPreset.OFF
    val activeVoicePill = action == BottomSideButtonAction.VOICE && isDictating
    val actionId = remember(action) { action.id.uppercase(java.util.Locale.ROOT) }
    val actionSpec = remember(actionId) { KeyboardActionRegistry.specFor(actionId) }
    val translateState = if (actionSpec.supportsTranslateFeedback) TranslateStateBus.state.collectAsState().value else TranslateUiState.Idle
    val externalCopyTick = if (actionSpec.supportsClipboardVacuum) ClipFeedbackBus.copyTick.collectAsState().value else 0
    val externalPasteTick = if (actionSpec.supportsPastePour) ClipFeedbackBus.pasteTick.collectAsState().value else 0
    var localCopyTick by remember { mutableIntStateOf(0) }
    val isDark = remember(palette.keyBackground) {
        (palette.keyBackground.red * 0.299f + palette.keyBackground.green * 0.587f + palette.keyBackground.blue * 0.114f) < 0.5f
    }
    val translateDone = if (actionSpec.supportsTranslateFeedback) translateState as? TranslateUiState.Done else null
    val translateWaiting = actionSpec.supportsTranslateFeedback && translateState is TranslateUiState.Waiting && animEnabled
    val copyStyle = if (animEnabled) config.copyPasteAnimStyle else CopyPasteAnimStyle.NONE
    val iconAlpha by animateFloatAsState(
        targetValue = if (translateDone != null && animEnabled && config.translateDoneAnim != TranslateDoneAnim.NONE) 0f else 1f,
        animationSpec = tween(130),
        label = "BottomBtnIconAlpha",
    )
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (isPressed) config.bottomSidePressScale else 1f,
        animationSpec = if (animEnabled) SereneMotion.PressSpring else tween(0),
        label = "BottomBtnScale"
    )
    val haloScale by animateFloatAsState(
        targetValue = if (activeVoicePill) 1.0f + rms * 0.32f else 1.0f,
        animationSpec = if (animEnabled) SereneMotion.PressSpring else tween(0),
        label = "BottomMicHalo"
    )
    val baseAlpha = config.bottomSideOpacity.coerceIn(0.15f, 1.0f)
    val pressedAlpha = (baseAlpha + 0.22f).coerceAtMost(0.98f)
    val pillBackground by animateColorAsState(
        targetValue = when {
            activeVoicePill && isPressed -> androidx.compose.ui.graphics.lerp(palette.accent, Color.White, 0.18f)
            activeVoicePill -> palette.accent
            isPressed -> palette.funcKeyPressedBackground.copy(alpha = pressedAlpha)
            else -> palette.funcKeyBackground.copy(alpha = baseAlpha)
        },
        animationSpec = if (animEnabled) tween(durationMillis = 85) else tween(0),
        label = "BottomBtnBg"
    )
    val maxCorner = config.bottomSideButtonHeightDp * 0.5f
    val pillShape = remember(config.bottomSideCornerRadiusDp, maxCorner) {
        if (config.bottomSideCornerRadiusDp >= maxCorner - 0.5f) CircleShape
        else RoundedCornerShape(config.bottomSideCornerRadiusDp.dp)
    }
    val rimModifier = when {
        activeVoicePill -> Modifier
        config.glassSpecularRim -> Modifier.border(
            width = SereneGlassTokens.RimWidthDefault,
            brush = Brush.verticalGradient(
                listOf(
                    SereneGlassTokens.rimTop(isDark),
                    SereneGlassTokens.rimBottom(isDark),
                )
            ),
            shape = pillShape
        )
        config.showKeyBorder -> Modifier.border(
            width = 0.7.dp,
            color = palette.keyBorder.copy(alpha = 0.45f),
            shape = pillShape
        )
        else -> Modifier
    }
    val sheenBrush = remember(palette.keyInnerHighlight, palette.glassBottomCaustic) {
        buildLiquidGlassSheenBrush(palette)
    }
    val shadowOffsetPx = with(LocalDensity.current) { 1.4.dp.toPx() }
    val shadowScratchPath = remember { Path() }

    val tapEffectController = LocalKeyTapEffectController.current
    var btnRootOrigin by remember { mutableStateOf(Offset.Zero) }
    var btnRootCenter by remember { mutableStateOf(Offset.Zero) }
    Box(
        modifier = Modifier
            .size(width = hitW, height = hitH)
            .onPlaced {
                btnRootOrigin = it.positionInRoot()
                btnRootCenter = it.boundsInRoot().center
            }
            .pointerInput(tapEffectController) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    tapEffectController?.emitTap(
                        btnRootOrigin.x + down.position.x,
                        btnRootOrigin.y + down.position.y,
                    )
                }
            }
            .sereneTactileCapsule(
                enabled = animEnabled && config.bottomSidePressGlowEnabled,
                shape = pillShape,
                pressScale = if (config.bottomSidePressScale > 1.0f) 1.03f else 1.0f,
                maxDragDp = 4f,
                glowAlpha = 0.24f,
            )
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = {
                    if (actionSpec.supportsCopyGhost) localCopyTick++
                    onClick()
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        if (activeVoicePill) {
            Box(
                modifier = Modifier
                    .size(width = btnW + 2.dp, height = btnH + 2.dp)
                    .graphicsLayer {
                        scaleX = haloScale
                        scaleY = haloScale
                        alpha = 0.28f
                    }
                    .clip(pillShape)
                    .background(palette.accent)
            )
        }
        Box(
            modifier = Modifier
                .size(width = btnW, height = btnH)
                .graphicsLayer {
                    scaleX = pressScale
                    scaleY = pressScale
                }
                .keyTapWaveReaction(
                    shape = pillShape,
                    config = config,
                    palette = palette,
                    keyCenterProvider = { btnRootCenter },
                )
                .drawBehind {
                    val outline = pillShape.createOutline(size, layoutDirection, this)
                    if (config.showKeyShadow && !activeVoicePill) {
                        drawKeyShadowOutline(
                            shadowColor = palette.keyShadow,
                            keyBgAlpha = pillBackground.alpha,
                            outline = outline,
                            offsetPx = shadowOffsetPx,
                            scratchPath = shadowScratchPath,
                        )
                    }
                    drawOutline(outline = outline, color = pillBackground)
                    drawLiquidGlassKeySheenOutline(
                        sheenBrush = sheenBrush,
                        innerHighlightColor = palette.keyInnerHighlight,
                        outline = outline,
                        isPressed = isPressed,
                    )
                }
                .then(rimModifier),
            contentAlignment = Alignment.Center
        ) {
            if (actionSpec.supportsTranslateFeedback && animEnabled) {
                TranslateWaitOverlay(
                    active = translateWaiting,
                    style = config.translateWaitAnim,
                    accent = palette.accent,
                    shape = pillShape,
                )
            }
            if (actionSpec.supportsPastePour && animEnabled) {
                PasteLiquidPourOverlay(
                    tick = externalPasteTick,
                    style = copyStyle,
                    accent = palette.accent,
                    shape = pillShape,
                )
            }
            Icon(
                imageVector = icon,
                contentDescription = s.labelFor(action),
                tint = if (activeVoicePill) palette.accentText else palette.keyText.copy(alpha = 0.92f),
                modifier = Modifier
                    .size(config.bottomSideIconSizeDp.dp)
                    .graphicsLayer { alpha = iconAlpha }
            )
            if (actionSpec.supportsTranslateFeedback && animEnabled) {
                TranslateDoneOverlay(
                    doneState = translateDone,
                    errorTick = (translateState as? TranslateUiState.Error)?.tick ?: 0,
                    style = config.translateDoneAnim,
                    palette = palette,
                    shape = pillShape,
                )
            }
            if (actionSpec.supportsClipboardVacuum && animEnabled) {
                ClipboardVacuumPulseOverlay(
                    tick = externalCopyTick,
                    style = copyStyle,
                    accent = palette.accent,
                )
            }
            if (actionSpec.supportsCopyGhost && animEnabled) {
                CopyGhostOverlay(
                    tick = localCopyTick,
                    style = copyStyle,
                    accent = palette.accent,
                    targetDeltaX = 0f,
                )
            }
        }
    }
}

@Composable
internal fun FloatingDockOverlay(
    visible: Boolean,
    inDock: Boolean,
    heightDp: Dp,
    palette: KeyboardPalette,
) {
    val s = LocalAppStrings.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(heightDp),
        contentAlignment = Alignment.Center
    ) {
        AnimatedVisibility(
            visible = visible,
            enter = fadeIn(tween(140)) + scaleIn(SereneMotion.AppleSnappy, initialScale = 0.88f),
            exit = fadeOut(tween(110)) + scaleOut(SereneMotion.AppleSnappy, targetScale = 0.88f),
        ) {
            Row(
                modifier = Modifier
                    .clip(CircleShape)
                    .background(if (inDock) palette.accent else palette.funcKeyBackground.copy(alpha = 0.86f))
                    .padding(horizontal = 14.dp, vertical = 5.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowDown,
                    contentDescription = null,
                    tint = if (inDock) palette.accentText else palette.secondaryText,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = s.floatingDockLabel(),
                    color = if (inDock) palette.accentText else palette.secondaryText,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}

@Composable
internal fun BoxScope.KeyboardFloatingOverlays(
    config: KeyboardConfig,
    effectiveConfig: KeyboardConfig,
    livePalette: KeyboardPalette,
    fontFamily: FontFamily,
    previewController: KeyPreviewController,
    rootWidthPx: Float,
    showQuickSymOverlay: Boolean,
    quickSymbols: List<String>,
    quickSymSelectedIdx: Int,
    quickSymOverlayBounds: Rect?,
    quickSymAnchorX: Float,
    quickSymTouchPos: Offset = Offset.Unspecified,
    onQuickSymBoundsChange: (Rect) -> Unit,
    bottomClearanceDp: Float,
) {
    if (config.showKeyPopup) {
        KeyPreviewOverlay(
            controller = previewController,
            palette = livePalette,
            fontFamily = fontFamily,
            containerWidthPx = rootWidthPx,
            glassRimEnabled = config.glassSpecularRim,
            showKeyBorder = config.showKeyBorder,
            modifier = Modifier
                .align(Alignment.TopStart)
                .zIndex(40f)
        )
    }

    QuickSymbolOverlay(
        visible = showQuickSymOverlay,
        quickSymbols = quickSymbols,
        selectedIdx = quickSymSelectedIdx,
        overlayBounds = quickSymOverlayBounds,
        anchorX = quickSymAnchorX,
        touchRootPos = quickSymTouchPos,
        rootWidthPx = rootWidthPx,
        config = effectiveConfig,
        palette = livePalette,
        fontFamily = fontFamily,
        onBoundsChange = onQuickSymBoundsChange,
        bottomClearanceDp = bottomClearanceDp,
        modifier = Modifier
            .align(Alignment.BottomStart)
            .zIndex(50f)
    )
}
