package com.serenetype.keyboard.ime
import com.serenetype.keyboard.data.*
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import android.content.Context
import androidx.compose.animation.animateColorAsState
import androidx.compose.runtime.LaunchedEffect
import com.serenetype.keyboard.theme.KeyboardThemeEngine
import android.os.Build
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.luminance
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.zIndex
import com.serenetype.keyboard.data.BottomBackdropType
import com.serenetype.keyboard.data.CardBorderMode
import com.serenetype.keyboard.theme.rememberLiquidGlassBackdropModifier

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.serenetype.keyboard.data.BottomSideButtonAction
import com.serenetype.keyboard.data.KeyboardConfig
import com.serenetype.keyboard.data.LocalAppStrings
import com.serenetype.keyboard.data.floatingDockLabel
import com.serenetype.keyboard.theme.KeyboardPalette
import com.serenetype.keyboard.theme.SereneMotion
import com.serenetype.keyboard.voice.VoiceEngineState

internal const val BOTTOM_SIDE_BUTTONS_BAR_HEIGHT_DP = 44f
internal const val BOTTOM_SIDE_BUTTONS_TOP_GAP_DP = 4f
internal const val BOTTOM_SIDE_BUTTONS_BOTTOM_EXTRA_DP = 4f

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

    val isDictating = voiceEngineState is VoiceEngineState.Listening || voiceEngineState is VoiceEngineState.LoadingModel || voiceEngineState is VoiceEngineState.Processing
    val rms = (voiceEngineState as? VoiceEngineState.Listening)?.rms ?: 0f

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(heightDp)
            .padding(horizontal = maxOf(config.sidePaddingDp, 10f).dp),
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
    val icon = KeyboardIcons.bottomSideIcon(action)
    if (icon == null) {
        Spacer(modifier = Modifier.size(48.dp, 40.dp))
        return
    }
    val activeVoicePill = action == BottomSideButtonAction.VOICE && isDictating
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (isPressed) 0.90f else 1f,
        animationSpec = SereneMotion.PressSpring,
        label = "BottomBtnScale"
    )
    val haloScale by animateFloatAsState(
        targetValue = if (activeVoicePill) 1.0f + rms * 0.32f else 1.0f,
        animationSpec = SereneMotion.PressSpring,
        label = "BottomMicHalo"
    )
    val pillBackground by animateColorAsState(
        targetValue = when {
            activeVoicePill -> palette.accent
            isPressed -> palette.funcKeyPressedBackground.copy(alpha = 0.92f)
            else -> palette.funcKeyBackground.copy(alpha = 0.68f)
        },
        animationSpec = tween(durationMillis = 120),
        label = "BottomBtnBg"
    )
    val rimModifier = when {
        activeVoicePill -> Modifier
        config.glassSpecularRim -> Modifier.border(
            width = 0.65.dp,
            brush = Brush.verticalGradient(
                listOf(
                    palette.glassRimTop.copy(alpha = 0.55f),
                    palette.glassRimBottom.copy(alpha = 0.16f)
                )
            ),
            shape = CircleShape
        )
        config.showKeyBorder -> Modifier.border(
            width = 0.65.dp,
            color = palette.keyBorder.copy(alpha = 0.45f),
            shape = CircleShape
        )
        else -> Modifier
    }

    val tapEffectController = LocalKeyTapEffectController.current
    var btnRootOrigin by remember { mutableStateOf(Offset.Zero) }
    var btnRootCenter by remember { mutableStateOf(Offset.Zero) }
    Box(
        modifier = Modifier
            .size(width = 48.dp, height = 40.dp)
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
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        if (activeVoicePill) {
            Box(
                modifier = Modifier
                    .size(width = 44.dp, height = 34.dp)
                    .graphicsLayer {
                        scaleX = haloScale
                        scaleY = haloScale
                        alpha = 0.28f
                    }
                    .clip(CircleShape)
                    .background(palette.accent)
            )
        }
        Box(
            modifier = Modifier
                .size(width = 42.dp, height = 32.dp)
                .graphicsLayer { scaleX = pressScale; scaleY = pressScale }
                .keyTapWaveReaction(
                    shape = CircleShape,
                    config = config,
                    palette = palette,
                    keyCenterProvider = { btnRootCenter },
                )
                .clip(CircleShape)
                .background(pillBackground)
                .then(rimModifier),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = action.id,
                tint = if (activeVoicePill) palette.accentText else palette.keyText.copy(alpha = 0.88f),
                modifier = Modifier.size(19.dp)
            )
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


