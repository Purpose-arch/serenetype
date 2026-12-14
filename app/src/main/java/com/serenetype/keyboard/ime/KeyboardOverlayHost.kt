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
internal fun rememberKeyboardCutoutShapes(cardRadiusPx: Float): Pair<Shape, Shape> {
    val backdropShape = remember(cardRadiusPx) {
        if (cardRadiusPx <= 0f) {
            RoundedCornerShape(0.dp)
        } else {
            GenericShape { size, _ ->
                val full = Path().apply {
                    addRect(Rect(0f, 0f, size.width, size.height))
                }
                val cardCutout = Path().apply {
                    addRoundRect(
                        RoundRect(
                            left = 0f,
                            top = -cardRadiusPx,
                            right = size.width,
                            bottom = cardRadiusPx,
                            cornerRadius = CornerRadius(cardRadiusPx, cardRadiusPx)
                        )
                    )
                }
                op(full, cardCutout, PathOperation.Difference)
            }
        }
    }
    val topBackdropShape = remember(cardRadiusPx) {
        if (cardRadiusPx <= 0f) {
            RoundedCornerShape(0.dp)
        } else {
            GenericShape { size, _ ->
                val full = Path().apply {
                    addRoundRect(
                        RoundRect(
                            left = 0f,
                            top = 0f,
                            right = size.width,
                            bottom = size.height,
                            topLeftCornerRadius = CornerRadius(cardRadiusPx, cardRadiusPx),
                            topRightCornerRadius = CornerRadius(cardRadiusPx, cardRadiusPx),
                            bottomLeftCornerRadius = CornerRadius.Zero,
                            bottomRightCornerRadius = CornerRadius.Zero
                        )
                    )
                }
                val cardCutout = Path().apply {
                    addRoundRect(
                        RoundRect(
                            left = 0f,
                            top = size.height - cardRadiusPx,
                            right = size.width,
                            bottom = size.height + cardRadiusPx,
                            cornerRadius = CornerRadius(cardRadiusPx, cardRadiusPx)
                        )
                    )
                }
                op(full, cardCutout, PathOperation.Difference)
            }
        }
    }
    return backdropShape to topBackdropShape
}

@Composable
internal fun rememberKeyboardCardRimBrush(
    cardBorderMode: CardBorderMode,
    livePalette: KeyboardPalette,
    animated: Boolean = false,
): Brush? {
    val shimmerPhase = if (cardBorderMode == CardBorderMode.GLASS_RIM && animated) {
        val transition = androidx.compose.animation.core.rememberInfiniteTransition(label = "CardRimShimmer")
        transition.animateFloat(
            initialValue = 0f,
            targetValue = 360f,
            animationSpec = androidx.compose.animation.core.infiniteRepeatable(
                animation = androidx.compose.animation.core.tween(durationMillis = 4800, easing = androidx.compose.animation.core.LinearEasing),
                repeatMode = androidx.compose.animation.core.RepeatMode.Restart,
            ),
            label = "CardRimHue",
        ).value
    } else 0f

    return remember(
        cardBorderMode,
        animated,
        shimmerPhase,
        livePalette.topSpecularHighlight,
        livePalette.glassRimTop,
        livePalette.glassRimBottom,
        livePalette.glassIridescentTint,
        livePalette.glassBottomCaustic,
    ) {
        if (cardBorderMode != CardBorderMode.GLASS_RIM) return@remember null
        if (animated) {
            val c1 = Color.hsv(shimmerPhase % 360f, 0.55f, 1.0f).copy(alpha = 0.72f)
            val c2 = Color.hsv((shimmerPhase + 110f) % 360f, 0.60f, 1.0f).copy(alpha = 0.54f)
            val c3 = Color.hsv((shimmerPhase + 220f) % 360f, 0.55f, 1.0f).copy(alpha = 0.68f)
            return@remember Brush.linearGradient(
                0.0f to c1,
                0.5f to c2,
                1.0f to c3,
            )
        }
        val topRim = when {
            livePalette.topSpecularHighlight != Color.Transparent -> livePalette.topSpecularHighlight
            livePalette.glassRimTop != Color.Transparent -> livePalette.glassRimTop
            else -> Color.White.copy(alpha = 0.28f)
        }
        val bottomRim = if (livePalette.glassRimBottom != Color.Transparent) {
            livePalette.glassRimBottom
        } else {
            Color.White.copy(alpha = 0.14f)
        }
        if (livePalette.glassIridescentTint != Color.Transparent && livePalette.glassBottomCaustic != Color.Transparent) {
            Brush.linearGradient(
                0.0f to topRim,
                0.32f to livePalette.glassIridescentTint,
                0.68f to bottomRim,
                1.0f to livePalette.glassBottomCaustic,
            )
        } else {
            val midRim = topRim.copy(alpha = topRim.alpha * 0.22f)
            Brush.verticalGradient(
                0.0f to topRim,
                0.28f to midRim,
                0.72f to midRim,
                1.0f to bottomRim
            )
        }
    }
}

@Composable
internal fun BoxScope.KeyboardEdgeBackdropStrips(
    isFloating: Boolean,
    showBottomStrip: Boolean,
    config: KeyboardConfig,
    livePalette: KeyboardPalette,
    cardRadiusPx: Float,
    cardRadiusDp: Float,
    effectiveTopDp: Dp,
    effectiveBottomDp: Dp,
    topBackdropShape: Shape,
    backdropShape: Shape,
) {
    var topStripSize by remember { mutableStateOf(Size.Zero) }
    var bottomStripSize by remember { mutableStateOf(Size.Zero) }
    val stripIsDark = livePalette.keyBackground.luminance() < 0.48f
    val topStripGlassMod = if (config.borderGlassStretchEnabled && config.topBackdropType != BottomBackdropType.NONE) {
        rememberLiquidGlassBackdropModifier(
            enabled = true,
            size = topStripSize,
            cornerRadiusPx = cardRadiusPx,
            blurDp = config.cardBackdropBlurDp.dp,
            shape = topBackdropShape,
            isDark = stripIsDark,
            touchPos = Offset(-1f, -1f),
            touchStrength = 0f,
            thickness = 1.0f,
        )
    } else if (config.cardBackdropBlurDp > 0.5f && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        Modifier.blur(config.cardBackdropBlurDp.dp, edgeTreatment = BlurredEdgeTreatment.Rectangle)
    } else Modifier
    val bottomStripGlassMod = if (config.borderGlassStretchEnabled && config.bottomBackdropType != BottomBackdropType.NONE) {
        rememberLiquidGlassBackdropModifier(
            enabled = true,
            size = bottomStripSize,
            cornerRadiusPx = cardRadiusPx,
            blurDp = config.cardBackdropBlurDp.dp,
            shape = backdropShape,
            isDark = stripIsDark,
            touchPos = Offset(-1f, -1f),
            touchStrength = 0f,
            thickness = 1.0f,
        )
    } else if (config.cardBackdropBlurDp > 0.5f && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        Modifier.blur(config.cardBackdropBlurDp.dp, edgeTreatment = BlurredEdgeTreatment.Rectangle)
    } else Modifier

    if (!isFloating && config.topStripEnabled) {
        BackdropLayer(
            backdropType = config.topBackdropType,
            colorArgb = config.topBackdropColorArgb,
            path = config.topBackdropPath,
            palette = livePalette,
            smoothVideoLoop = config.smoothVideoLoop,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .height(effectiveTopDp + cardRadiusDp.dp)
                .onSizeChanged { topStripSize = Size(it.width.toFloat(), it.height.toFloat()) }
                .clip(topBackdropShape)
                .clipToBounds()
                .then(if (config.topBackdropType != BottomBackdropType.NONE) topStripGlassMod else Modifier)
        )
    }

    if (showBottomStrip) {
        BottomBackdropLayer(
            config = config,
            palette = livePalette,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(effectiveBottomDp + cardRadiusDp.dp)
                .onSizeChanged { bottomStripSize = Size(it.width.toFloat(), it.height.toFloat()) }
                .clip(backdropShape)
                .clipToBounds()
                .then(if (config.bottomBackdropType != BottomBackdropType.NONE) bottomStripGlassMod else Modifier)
        )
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

@Composable
internal fun rememberKeyboardLivePalette(
    config: KeyboardConfig,
    systemDark: Boolean,
    palette: KeyboardPalette,
    uiContext: Context,
    backdropSample: BackdropLightSample,
    onClearBackdropSample: () -> Unit,
): KeyboardPalette {
    LaunchedEffect(config.cardBackdropType) {
        if (config.cardBackdropType == BottomBackdropType.NONE) {
            onClearBackdropSample()
        }
    }
    val useBackdropSampling = config.keyOpacity < 0.99f && backdropSample.isActive
    val animBackdropTint by animateColorAsState(
        targetValue = if (useBackdropSampling) backdropSample.tint else palette.keyBackground,
        animationSpec = tween(360),
        label = "BackdropTint"
    )
    val animBackdropLum by animateFloatAsState(
        targetValue = if (useBackdropSampling) backdropSample.luminance else 0.5f,
        animationSpec = tween(360),
        label = "BackdropLum"
    )
    return if (config.keyOpacity < 0.99f) {
        val effectiveTint = if (useBackdropSampling) animBackdropTint else Color.Transparent
        val effectiveLum = if (useBackdropSampling) animBackdropLum else 0.5f
        remember(config, systemDark, palette, effectiveTint, effectiveLum, useBackdropSampling) {
            KeyboardThemeEngine.resolve(
                context = uiContext,
                config = config,
                isSystemDark = systemDark,
                backdropTint = effectiveTint,
                backdropLuminance = effectiveLum,
                hasBackdropSample = useBackdropSampling,
                preResolvedBase = palette
            )
        }
    } else {
        palette
    }
}

@androidx.compose.runtime.Immutable
internal data class KeyboardLayoutMetrics(
    val cardRadiusDp: Float,
    val showBottomStrip: Boolean,
    val cardShape: Shape,
    val topPadDp: Float,
    val cardBottomPadDp: Float,
    val topBarExtraSideDp: Float,
    val cardRadiusPx: Float,
    val backdropShape: Shape,
    val topBackdropShape: Shape,
    val effectiveBottomDp: Dp,
    val effectiveTopDp: Dp,
    val floatingBottomRestDp: Float,
    val concentricBottomStartDp: Float,
    val concentricBottomEndDp: Float,
    val concentricTopOuterDp: Float,
)

@Composable
internal fun rememberKeyboardLayoutMetrics(
    config: KeyboardConfig,
    effectiveConfig: KeyboardConfig,
    isFloating: Boolean,
    effectiveOneHandedMode: com.serenetype.keyboard.data.OneHandedMode,
): KeyboardLayoutMetrics {
    val cardRadiusDp = config.topCornerRadiusDp.coerceAtLeast(0f)
    val showBottomStrip = !config.floatingModeEnabled && config.bottomStripEnabled
    val cardShape = remember(cardRadiusDp, showBottomStrip, isFloating) {
        when {
            cardRadiusDp <= 0f -> RoundedCornerShape(0.dp)
            showBottomStrip || isFloating -> RoundedCornerShape(cardRadiusDp.dp)
            else -> RoundedCornerShape(
                topStart = cardRadiusDp.dp,
                topEnd = cardRadiusDp.dp,
                bottomStart = 0.dp,
                bottomEnd = 0.dp,
            )
        }
    }
    val topPadDp = when {
        cardRadiusDp <= 0f -> 6f
        isFloating -> maxOf(effectiveConfig.sidePaddingDp, 7f)
        else -> maxOf(effectiveConfig.sidePaddingDp, 10f)
    }
    val cardBottomPadDp = if (cardRadiusDp > 0f) maxOf(effectiveConfig.sidePaddingDp, 3f) else 3f
    val topBarExtraSideDp = if (cardRadiusDp > 0f) (topPadDp - effectiveConfig.sidePaddingDp).coerceAtLeast(0f) else 0f
    val navBottomDp = androidx.compose.foundation.layout.WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val cardRadiusPx = with(androidx.compose.ui.platform.LocalDensity.current) { cardRadiusDp.dp.toPx() }
    val (backdropShape, topBackdropShape) = rememberKeyboardCutoutShapes(cardRadiusPx)
    val effectiveBottomDp = maxOf(config.bottomPaddingDp.dp, navBottomDp + 6.dp)
    val effectiveTopDp = config.topPaddingDp.coerceAtLeast(2f).dp
    val floatingBottomRestDp = (navBottomDp.value + 24f).coerceAtLeast(36f)
    val concentricBottomOuterDp = if (cardRadiusDp > 0f && showBottomStrip && !isFloating) {
        (cardRadiusDp - maxOf(config.sidePaddingDp, cardBottomPadDp)).coerceAtLeast(config.funcCornerRadiusDp)
    } else {
        config.funcCornerRadiusDp
    }
    val concentricBottomStartDp = if (effectiveOneHandedMode != com.serenetype.keyboard.data.OneHandedMode.RIGHT) concentricBottomOuterDp else config.funcCornerRadiusDp
    val concentricBottomEndDp = if (effectiveOneHandedMode != com.serenetype.keyboard.data.OneHandedMode.LEFT) concentricBottomOuterDp else config.funcCornerRadiusDp
    val concentricTopOuterDp = if (config.topCornerRadiusDp > 0f) {
        (config.topCornerRadiusDp - topPadDp).coerceAtLeast(config.topBarCornerRadiusDp)
    } else {
        config.topBarCornerRadiusDp
    }
    return KeyboardLayoutMetrics(
        cardRadiusDp = cardRadiusDp,
        showBottomStrip = showBottomStrip,
        cardShape = cardShape,
        topPadDp = topPadDp,
        cardBottomPadDp = cardBottomPadDp,
        topBarExtraSideDp = topBarExtraSideDp,
        cardRadiusPx = cardRadiusPx,
        backdropShape = backdropShape,
        topBackdropShape = topBackdropShape,
        effectiveBottomDp = effectiveBottomDp,
        effectiveTopDp = effectiveTopDp,
        floatingBottomRestDp = floatingBottomRestDp,
        concentricBottomStartDp = concentricBottomStartDp,
        concentricBottomEndDp = concentricBottomEndDp,
        concentricTopOuterDp = concentricTopOuterDp,
    )
}
