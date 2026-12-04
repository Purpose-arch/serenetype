package com.serenetype.keyboard.ime

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material3.Icon
import androidx.compose.ui.viewinterop.AndroidView
import com.serenetype.keyboard.data.OneHandedMode
import com.serenetype.keyboard.data.SplitKeyboardMode
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import com.serenetype.keyboard.data.EmojiSearchIndex
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.serenetype.keyboard.data.AnimationPreset
import com.serenetype.keyboard.data.CandidateBarMode
import com.serenetype.keyboard.data.CardBorderMode
import androidx.compose.runtime.CompositionLocalProvider
import com.serenetype.keyboard.data.AppLocaleManager
import com.serenetype.keyboard.data.AppStrings
import com.serenetype.keyboard.data.KeyboardConfig
import com.serenetype.keyboard.data.LocalAppStrings
import com.serenetype.keyboard.data.imeFullWidthLabel
import com.serenetype.keyboard.data.KeyboardLayouts
import com.serenetype.keyboard.input.TypingTimeRecorder
import com.serenetype.keyboard.theme.KeyboardPalette
import com.serenetype.keyboard.theme.SereneMotion
import kotlinx.coroutines.launch

private val WHITESPACE_REGEX = Regex("\\s+")

enum class KeyboardLayer { LETTERS, SYM1, SYM2, NUMPAD, EMOJI, CLIPBOARD }
enum class PanelGroup { KEYS, EMOJI, CLIPBOARD }

@Composable
fun KeyboardUI(
    inputSessionId: Int = 0,
    config: KeyboardConfig,
    palette: KeyboardPalette,
    shiftState: Int,
    isIncognito: Boolean = false,
    oneTimeSensitiveClip: String? = null,
    clipboardHistory: List<String>,
    pinnedClips: List<String> = emptyList(),
    candidates: List<String> = emptyList(),
    recentEmojis: List<String>,
    emojiFontFamily: FontFamily,
    nextCharPriorsProvider: () -> Map<Char, Float> = { emptyMap() },
    touchBiasXProvider: (Char) -> Float = { 0f },
    touchBiasYProvider: (Char) -> Float = { 0f },
    onTouchSample: (Char, Float, Float, Float, Float) -> Unit = { _, _, _, _, _ -> },
    onKeyGeometryUpdate: (Map<Char, Pair<Float, Float>>, Float) -> Unit = { _, _ -> },
    onChar: (String) -> Unit,
    onCharWithPos: (String, Float?, Float?) -> Unit = { c, _, _ -> onChar(c) },
    onEmoji: (String) -> Unit,
    onBackspace: () -> Unit,
    onDeleteWord: () -> Unit,
    onSwipeDeleteStart: () -> Unit = {},
    onSwipeDeleteStep: () -> Unit = {},
    onSwipeRestoreStep: () -> Unit = {},
    onSpace: () -> Unit,
    onEnter: () -> Unit,
    onMoveCursor: (Int) -> Unit = {},
    onHideKeyboard: () -> Unit = {},
    onShiftTap: () -> Unit,
    onCycleLanguage: (Int) -> Unit,
    onSelectLanguage: (String) -> Unit,
    onTopAction: (String) -> Unit,
    onHaptic: () -> Unit = {},
    onLightHaptic: () -> Unit = {},
    onPasteSensitiveClip: (String) -> Unit = {},
    onDismissSensitiveClip: () -> Unit = {},
    onPasteClip: (String) -> Unit,
    onRemoveClip: (String) -> Unit,
    onClearClips: () -> Unit = {},
    onTogglePinClip: (String) -> Unit = {},
    onRemovePinnedClip: (String) -> Unit = {},
    onClearPinnedClips: () -> Unit = {},
    onCandidateClick: (String) -> Unit = {},
    onCandidateLongPress: (String) -> Unit = {},
    inlineAutofillChips: List<InlineAutofillChip> = emptyList(),
    forceNumpad: Boolean = false,
    onToggleNumberRow: () -> Unit = {},
    onSetOneHandedMode: (OneHandedMode) -> Unit = {},
    onToggleSplit: (Boolean) -> Unit = {},
    onToggleFloating: () -> Unit = {},
    onUpdateFloatingPosition: (Float, Float) -> Unit = { _, _ -> },
    onFloatingDraggingChanged: (Boolean) -> Unit = {},
    onFloatingCardBoundsChanged: (Rect?) -> Unit = {}
) {
    var layer by remember { mutableStateOf(KeyboardLayer.LETTERS) }
    var prevLayer by remember { mutableStateOf(KeyboardLayer.LETTERS) }
    var showLangMenu by remember { mutableStateOf(false) }
    var isEmojiSearchActive by remember { mutableStateOf(false) }
    var emojiSearchQuery by remember { mutableStateOf("") }
    val switchLayer: (KeyboardLayer) -> Unit = remember {
        { next ->
            if (next != layer) {
                prevLayer = layer
                layer = next
            }
        }
    }

    val fontFamily = FontFamily.SansSerif
    val screenWidthDp = LocalConfiguration.current.screenWidthDp
    val screenHeightDp = LocalConfiguration.current.screenHeightDp
    val isFloating = config.floatingModeEnabled
    val isSplitActive = config.oneHandedMode == OneHandedMode.OFF && when (config.splitKeyboardMode) {
        SplitKeyboardMode.ON -> true
        SplitKeyboardMode.AUTO -> screenWidthDp >= 600
        SplitKeyboardMode.OFF -> false
    }
    var dragOffsetXDp by remember(config.floatingOffsetX, isFloating) { mutableFloatStateOf(config.floatingOffsetX) }
    var dragOffsetYDp by remember(config.floatingOffsetY, isFloating) { mutableFloatStateOf(config.floatingOffsetY) }
    var floatingCardHeightPx by remember { mutableFloatStateOf(0f) }
    var isDraggingFloating by remember { mutableStateOf(false) }
    var floatingCardCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    val dockSnapThresholdDp = -8f
    val minRubberBandYDp = -28f
    val isInDockZone = isFloating && isDraggingFloating && dragOffsetYDp <= dockSnapThresholdDp
    val floatingDragScale by animateFloatAsState(
        targetValue = when {
            isInDockZone -> 0.972f
            isFloating && isDraggingFloating -> 1.016f
            else -> 1f
        },
        animationSpec = SereneMotion.AppleSnappy,
        label = "FloatingDragScale",
    )
    val dockBorderAlpha by animateFloatAsState(
        targetValue = if (isInDockZone) 1f else 0f,
        animationSpec = tween(130, easing = SereneMotion.AppleEase),
        label = "FloatingDockBorderAlpha",
    )
    LaunchedEffect(isInDockZone) {
        if (isInDockZone) {
            onHaptic()
        } else if (isFloating && isDraggingFloating) {
            onLightHaptic()
        }
    }
    LaunchedEffect(isFloating) {
        if (!isFloating) {
            isDraggingFloating = false
            floatingCardCoords = null
            onFloatingCardBoundsChanged(null)
        }
    }
    LaunchedEffect(isDraggingFloating, isFloating, floatingCardHeightPx, screenWidthDp, screenHeightDp) {
        if (isFloating && !isDraggingFloating) {
            kotlinx.coroutines.yield()
            floatingCardCoords?.takeIf { it.isAttached }?.let {
                onFloatingCardBoundsChanged(it.boundsInRoot())
            }
        }
    }

    val langLayout = KeyboardLayouts.languages[config.activeLanguage]
        ?: KeyboardLayouts.languages.getValue("en")

    val quickSymbols = remember(config.quickSymbolPopupChars) {
        config.quickSymbolPopupChars.trim().split(WHITESPACE_REGEX).filter { it.isNotEmpty() }
    }
    val uiScope = rememberCoroutineScope()
    val previewController = remember(uiScope) { KeyPreviewController(uiScope) }
    var showQuickSymOverlay by remember { mutableStateOf(false) }
    var quickSymSelectedIdx by remember { mutableIntStateOf(-1) }

    LaunchedEffect(inputSessionId, forceNumpad) {
        val initialLayer = if (forceNumpad) KeyboardLayer.NUMPAD else KeyboardLayer.LETTERS
        prevLayer = initialLayer
        layer = initialLayer
        showLangMenu = false
        showQuickSymOverlay = false
        quickSymSelectedIdx = -1
        isEmojiSearchActive = false
        emojiSearchQuery = ""
        previewController.clear()
    }
    var quickSymOverlayBounds by remember { mutableStateOf<Rect?>(null) }
    var quickSymAnchorX by remember { mutableFloatStateOf(0f) }
    var rootWidthPx by remember { mutableFloatStateOf(0f) }
    val typingRecorder = remember { TypingTimeRecorder() }
    val gridTouchState = remember {
        object {
            var activeCount = 0
        }
    }
    val canTriggerUtilityTap: (Long) -> Boolean = remember {
        { downTimeMs ->
            gridTouchState.activeCount == 0 && (downTimeMs - typingRecorder.lastInputTimeMs) >= 200L
        }
    }

    val cardRadiusDp = config.topCornerRadiusDp.coerceAtLeast(0f)
    val showBottomStrip = !config.floatingModeEnabled && config.bottomStripEnabled
    val cardShape = remember(cardRadiusDp, showBottomStrip, isFloating) {
        when {
            cardRadiusDp <= 0f -> RoundedCornerShape(0.dp)
            showBottomStrip || config.floatingModeEnabled -> RoundedCornerShape(cardRadiusDp.dp)
            else -> RoundedCornerShape(
                topStart = cardRadiusDp.dp,
                topEnd = cardRadiusDp.dp,
                bottomStart = 0.dp,
                bottomEnd = 0.dp,
            )
        }
    }
    val cardRimBrush = remember(
        config.cardBorderMode,
        palette.topSpecularHighlight,
        palette.glassRimTop,
        palette.glassRimBottom
    ) {
        if (config.cardBorderMode == CardBorderMode.GLASS_RIM) {
            val topRim = when {
                palette.topSpecularHighlight != Color.Transparent -> palette.topSpecularHighlight
                palette.glassRimTop != Color.Transparent -> palette.glassRimTop
                else -> Color.White.copy(alpha = 0.28f)
            }
            val bottomRim = if (palette.glassRimBottom != Color.Transparent) {
                palette.glassRimBottom
            } else {
                Color.White.copy(alpha = 0.14f)
            }
            val midRim = topRim.copy(alpha = topRim.alpha * 0.22f)
            Brush.verticalGradient(
                0.0f to topRim,
                0.28f to midRim,
                0.72f to midRim,
                1.0f to bottomRim
            )
        } else null
    }
    val topPadDp = if (cardRadiusDp > 0f) maxOf(config.sidePaddingDp, 10f) else 6f
    val cardBottomPadDp = if (cardRadiusDp > 0f) maxOf(config.sidePaddingDp, 3f) else 3f
    val topBarExtraSideDp = if (cardRadiusDp > 0f) (topPadDp - config.sidePaddingDp).coerceAtLeast(0f) else 0f
    val navBottomDp = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val cardRadiusPx = with(LocalDensity.current) { cardRadiusDp.dp.toPx() }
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
    val effectiveBottomDp = maxOf(config.bottomPaddingDp.dp, navBottomDp + 6.dp)
    val effectiveTopDp = config.topPaddingDp.coerceAtLeast(2f).dp
    val concentricBottomOuterDp = if (cardRadiusDp > 0f && (showBottomStrip || config.floatingModeEnabled)) {
        (cardRadiusDp - maxOf(config.sidePaddingDp, cardBottomPadDp)).coerceAtLeast(config.funcCornerRadiusDp)
    } else {
        config.funcCornerRadiusDp
    }
    val concentricBottomStartDp = if (config.oneHandedMode != OneHandedMode.RIGHT) concentricBottomOuterDp else config.funcCornerRadiusDp
    val concentricBottomEndDp = if (config.oneHandedMode != OneHandedMode.LEFT) concentricBottomOuterDp else config.funcCornerRadiusDp

    val resolvedLang = remember(config.appLanguage) { AppLocaleManager.resolveCode(config.appLanguage) }
    val appStrings = remember(resolvedLang) { AppStrings.forCode(resolvedLang) }
    CompositionLocalProvider(LocalAppStrings provides appStrings) {
    var rootCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    var handleCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .then(if (isFloating) Modifier.height(screenHeightDp.dp) else Modifier)
            .onGloballyPositioned { rootCoords = it }
            .onSizeChanged { rootWidthPx = it.width.toFloat() }
    ) {
        if (!isFloating && config.topStripEnabled) {
            BackdropLayer(
                backdropType = config.topBackdropType,
                colorArgb = config.topBackdropColorArgb,
                path = config.topBackdropPath,
                palette = palette,
                smoothVideoLoop = config.smoothVideoLoop,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .height(effectiveTopDp + cardRadiusDp.dp)
                    .clip(topBackdropShape)
                    .clipToBounds()
            )
        }

        if (showBottomStrip) {
            BottomBackdropLayer(
                config = config,
                palette = palette,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .height(effectiveBottomDp + cardRadiusDp.dp)
                    .clip(backdropShape)
                    .clipToBounds()
            )
        }

        val densityForFloat = LocalDensity.current
        val floatingBottomRestDp = (navBottomDp.value + 16f).coerceAtLeast(28f)
        val cardHeightDp = with(densityForFloat) { floatingCardHeightPx.toDp().value }.coerceAtLeast(220f)
        val maxFloatX = ((screenWidthDp * (1f - config.floatingWidthFraction)) * 0.5f).coerceAtLeast(0f)
        val maxFloatY = (screenHeightDp - cardHeightDp - floatingBottomRestDp - 24f).coerceAtLeast(48f)
        val latestMaxFloatX by rememberUpdatedState(maxFloatX)
        val latestMaxFloatY by rememberUpdatedState(maxFloatY)
        LaunchedEffect(maxFloatX, maxFloatY, isFloating) {
            if (isFloating && !isDraggingFloating) {
                val clampedX = dragOffsetXDp.coerceIn(-maxFloatX, maxFloatX)
                val clampedY = dragOffsetYDp.coerceIn(0f, maxFloatY)
                if (clampedX != dragOffsetXDp) dragOffsetXDp = clampedX
                if (clampedY != dragOffsetYDp) dragOffsetYDp = clampedY
            }
        }
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomCenter),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (!isFloating && config.topStripEnabled) {
                Spacer(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(effectiveTopDp)
                )
            }
            Box(
                modifier = (if (isFloating) {
                    Modifier
                        .width((screenWidthDp * config.floatingWidthFraction).dp)
                        .graphicsLayer {
                            val maxXPx = maxFloatX * density
                            translationX = (dragOffsetXDp * density).coerceIn(-maxXPx, maxXPx)
                            translationY = -(dragOffsetYDp.coerceIn(minRubberBandYDp, maxFloatY) * density)
                            scaleX = floatingDragScale
                            scaleY = floatingDragScale
                            shadowElevation = (if (isDraggingFloating) 20f else 12f) * density
                            shape = cardShape
                            clip = cardRadiusDp > 0f
                        }
                        .onSizeChanged { floatingCardHeightPx = it.height.toFloat() }
                        .onGloballyPositioned { coords ->
                            floatingCardCoords = coords
                            if (!isDraggingFloating) {
                                onFloatingCardBoundsChanged(coords.boundsInRoot())
                            }
                        }
                } else {
                    Modifier.fillMaxWidth()
                })
                    .then(if (!isFloating && cardRadiusDp > 0f) Modifier.clip(cardShape) else Modifier)
                    .background(palette.trayBackground, cardShape)
                    .then(
                        if (cardRimBrush != null) {
                            if (showBottomStrip || isFloating) {
                                Modifier.border(config.cardBorderWidthDp.coerceIn(0.5f, 3.0f).dp, cardRimBrush, cardShape)
                            } else {
                                Modifier.drawWithContent {
                                    drawContent()
                                    val strokePx = config.cardBorderWidthDp.coerceIn(0.5f, 3.0f).dp.toPx()
                                    val half = strokePx * 0.5f
                                    val r = cardRadiusPx.coerceAtMost(minOf(size.width, size.height) * 0.5f)
                                    val rimPath = Path().apply {
                                        moveTo(half, size.height)
                                        lineTo(half, r)
                                        if (r > 0.5f) {
                                            arcTo(
                                                rect = Rect(half, half, r * 2f - half, r * 2f - half),
                                                startAngleDegrees = 180f,
                                                sweepAngleDegrees = 90f,
                                                forceMoveTo = false,
                                            )
                                        } else {
                                            lineTo(half, half)
                                        }
                                        lineTo(size.width - r, half)
                                        if (r > 0.5f) {
                                            arcTo(
                                                rect = Rect(size.width - r * 2f + half, half, size.width - half, r * 2f - half),
                                                startAngleDegrees = 270f,
                                                sweepAngleDegrees = 90f,
                                                forceMoveTo = false,
                                            )
                                        } else {
                                            lineTo(size.width - half, half)
                                        }
                                        lineTo(size.width - half, size.height)
                                    }
                                    drawPath(
                                        path = rimPath,
                                        brush = cardRimBrush,
                                        style = Stroke(width = strokePx, cap = StrokeCap.Butt),
                                    )
                                }
                            }
                        } else Modifier
                    )
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            start = config.sidePaddingDp.dp,
                            end = config.sidePaddingDp.dp,
                            top = topPadDp.dp,
                            bottom = if (!showBottomStrip && !isFloating) effectiveBottomDp else cardBottomPadDp.dp
                        ),
                    verticalAlignment = Alignment.CenterVertically
                ) {
            if (config.oneHandedMode == OneHandedMode.RIGHT) {
                OneHandedSideHandle(
                    palette = palette,
                    onExpand = { onHaptic(); onSetOneHandedMode(OneHandedMode.OFF) },
                    modifier = Modifier.weight(0.14f)
                )
            }

        Column(
            modifier = if (config.oneHandedMode == OneHandedMode.OFF) Modifier.fillMaxWidth() else Modifier.weight(0.86f)
        ) {
            val showCandsInLetters = layer == KeyboardLayer.LETTERS && candidates.isNotEmpty()
            val showTopUtility = config.showTopBar && config.topBarButtons.isNotEmpty()
            val showTopBorder = config.showKeyBorder || config.glassSpecularRim
            val concentricTopOuterDp = if (config.topCornerRadiusDp > 0f) {
                (config.topCornerRadiusDp - topPadDp).coerceAtLeast(config.topBarCornerRadiusDp)
            } else {
                config.topBarCornerRadiusDp
            }
            val density = LocalDensity.current
            val hideThresholdPx = with(density) { 28.dp.toPx() }
            val dispatchTopAction: (String) -> Unit = { actId ->
                when (actId) {
                    "EMOJI" -> {
                        onHaptic()
                        isEmojiSearchActive = false
                        switchLayer(if (layer == KeyboardLayer.EMOJI) KeyboardLayer.LETTERS else KeyboardLayer.EMOJI)
                    }
                    "CLIPBOARD" -> {
                        onHaptic()
                        isEmojiSearchActive = false
                        switchLayer(if (layer == KeyboardLayer.CLIPBOARD) KeyboardLayer.LETTERS else KeyboardLayer.CLIPBOARD)
                    }
                    "HIDE_KEYBOARD" -> {
                        onHaptic()
                        onHideKeyboard()
                    }
                    "FLOATING" -> {
                        onHaptic()
                        onToggleFloating()
                    }
                    "SPLIT" -> {
                        onHaptic()
                        onToggleSplit(!isSplitActive)
                    }
                    else -> onTopAction(actId)
                }
            }

            AnimatedVisibility(
                visible = oneTimeSensitiveClip != null && config.sensitiveOneTimePaste,
                enter = if (config.animPreset == AnimationPreset.OFF) EnterTransition.None else expandVertically(tween(160, easing = SereneMotion.SmoothEase)) + fadeIn(tween(140)),
                exit = if (config.animPreset == AnimationPreset.OFF) ExitTransition.None else shrinkVertically(tween(120)) + fadeOut(tween(90))
            ) {
                if (oneTimeSensitiveClip != null) {
                    Column {
                        OneTimeSensitivePasteChip(
                            palette = palette,
                            showBorder = showTopBorder,
                            onPaste = {
                                onHaptic()
                                onPasteSensitiveClip(oneTimeSensitiveClip)
                            },
                            onDismiss = {
                                onHaptic()
                                onDismissSensitiveClip()
                            },
                            modifier = Modifier.padding(horizontal = topBarExtraSideDp.dp)
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                    }
                }
            }

            AnimatedVisibility(
                visible = config.inlineAutofillEnabled && inlineAutofillChips.isNotEmpty() && layer == KeyboardLayer.LETTERS,
                enter = if (config.animPreset == AnimationPreset.OFF) EnterTransition.None else expandVertically(tween(150, easing = SereneMotion.SmoothEase)) + fadeIn(tween(130)),
                exit = if (config.animPreset == AnimationPreset.OFF) ExitTransition.None else shrinkVertically(tween(115)) + fadeOut(tween(90))
            ) {
                Column {
                    LazyRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = topBarExtraSideDp.dp, vertical = 2.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        items(inlineAutofillChips, key = { it.id }) { chip ->
                            AndroidView(
                                factory = { chip.view },
                                modifier = Modifier.height(34.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                }
            }

            val topSectionState = when {
                isEmojiSearchActive && layer == KeyboardLayer.LETTERS -> 1
                showTopUtility -> 2
                else -> 0
            }
            AnimatedContent(
                targetState = topSectionState,
                transitionSpec = {
                    if (config.animPreset == AnimationPreset.OFF) {
                        EnterTransition.None togetherWith ExitTransition.None
                    } else {
                        (fadeIn(tween(170, easing = SereneMotion.AppleEase)) +
                            scaleIn(SereneMotion.AppleSmooth, initialScale = 0.965f))
                            .togetherWith(
                                fadeOut(tween(120, easing = SereneMotion.AppleEase)) +
                                    scaleOut(SereneMotion.AppleSmooth, targetScale = 0.965f)
                            )
                            .using(androidx.compose.animation.SizeTransform(clip = false) { _, _ -> SereneMotion.AppleResize })
                    }
                },
                label = "TopSectionTransition"
            ) { section ->
                when (section) {
                    1 -> Column {
                        val emojiMatches = remember(emojiSearchQuery, recentEmojis) {
                            EmojiSearchIndex.search(emojiSearchQuery, recentEmojis)
                        }
                        EmojiSearchBarStrip(
                            query = emojiSearchQuery,
                            results = emojiMatches,
                            emojiFontFamily = emojiFontFamily,
                            palette = palette,
                            showBorder = showTopBorder,
                            onSelectEmoji = { emoji ->
                                onEmoji(emoji)
                                isEmojiSearchActive = false
                                emojiSearchQuery = ""
                            },
                            onClose = {
                                onHaptic()
                                isEmojiSearchActive = false
                                emojiSearchQuery = ""
                            },
                            modifier = Modifier.padding(horizontal = topBarExtraSideDp.dp)
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                    }
                    2 -> Column {
                val topMode = when {
                    config.candidateBarMode == CandidateBarMode.DYNAMIC && showCandsInLetters -> 1
                    config.candidateBarMode == CandidateBarMode.INLINE && layer == KeyboardLayer.LETTERS -> 2
                    else -> 0
                }
                val swipeHideMod = if (config.swipeDownToHide) {
                    Modifier.pointerInput(Unit) {
                        var totalDy = 0f
                        detectVerticalDragGestures(
                            onDragStart = { totalDy = 0f },
                            onVerticalDrag = { _, dragAmount ->
                                totalDy += dragAmount
                                if (totalDy > hideThresholdPx) {
                                    totalDy = -9999f
                                    onHaptic()
                                    onHideKeyboard()
                                }
                            }
                        )
                    }
                } else Modifier
                Box(modifier = Modifier.fillMaxWidth().then(swipeHideMod)) {
                AnimatedContent(
                    targetState = topMode,
                    transitionSpec = {
                        if (config.animPreset == AnimationPreset.OFF) {
                            EnterTransition.None togetherWith ExitTransition.None
                        } else {
                            (fadeIn(tween(150, easing = SereneMotion.SmoothEase)) +
                                scaleIn(tween(160, easing = SereneMotion.SmoothEase), initialScale = 0.96f))
                                .togetherWith(
                                    fadeOut(tween(105)) +
                                        scaleOut(tween(110), targetScale = 0.96f)
                                )
                        }
                    },
                    label = "TopBarMode"
                ) { mode ->
                    when (mode) {
                        1 -> CandidateStrip(
                            candidates = candidates,
                            palette = palette,
                            fontFamily = fontFamily,
                            baseCornerDp = config.topBarCornerRadiusDp,
                            firstTopStartDp = concentricTopOuterDp,
                            lastTopEndDp = concentricTopOuterDp,
                            showBorder = showTopBorder,
                            animEnabled = config.animPreset != AnimationPreset.OFF,
                            onCandidateClick = onCandidateClick,
                            onCandidateLongPress = onCandidateLongPress,
                            modifier = Modifier.padding(horizontal = topBarExtraSideDp.dp)
                        )
                        2 -> Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = topBarExtraSideDp.dp)
                                .height(34.dp),
                            horizontalArrangement = Arrangement.spacedBy(config.horizontalGapDp.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                config.topBarButtons.take(3).forEachIndexed { idx, id ->
                                    key(id) {
                                        CompactTopBarButton(
                                            id = id,
                                            selected = (id == "EMOJI" && layer == KeyboardLayer.EMOJI) ||
                                                (id == "CLIPBOARD" && layer == KeyboardLayer.CLIPBOARD) ||
                                                (id == "FLOATING" && isFloating) ||
                                                (id == "SPLIT" && isSplitActive),
                                            config = config,
                                            palette = palette,
                                            topStartOverrideDp = if (idx == 0) concentricTopOuterDp else null,
                                            canTriggerAction = canTriggerUtilityTap,
                                            onClick = { dispatchTopAction(id) }
                                        )
                                    }
                                }
                            }
                            CandidateStrip(
                                candidates = candidates,
                                palette = palette,
                                fontFamily = fontFamily,
                                baseCornerDp = config.topBarCornerRadiusDp,
                                lastTopEndDp = concentricTopOuterDp,
                                showBorder = showTopBorder,
                                animEnabled = config.animPreset != AnimationPreset.OFF,
                                onCandidateClick = onCandidateClick,
                            onCandidateLongPress = onCandidateLongPress,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        else -> TopUtilityBar(
                            buttons = config.topBarButtons,
                            activeLayer = layer,
                            config = config,
                            palette = palette,
                            isSplitActive = isSplitActive,
                            concentricOuterDp = concentricTopOuterDp,
                            modifier = Modifier.padding(horizontal = topBarExtraSideDp.dp),
                            canTriggerAction = canTriggerUtilityTap,
                            onButtonClick = dispatchTopAction
                        )
                    }
                }
                }
                Spacer(modifier = Modifier.height(6.dp))
                    }
                    else -> Unit
                }
            }

            AnimatedVisibility(
                visible = config.candidateBarMode == CandidateBarMode.SEPARATE && layer == KeyboardLayer.LETTERS,
                enter = if (config.animPreset == AnimationPreset.OFF) EnterTransition.None else expandVertically(SereneMotion.AppleResize) + fadeIn(tween(160, easing = SereneMotion.AppleEase)),
                exit = if (config.animPreset == AnimationPreset.OFF) ExitTransition.None else shrinkVertically(SereneMotion.AppleResize) + fadeOut(tween(115, easing = SereneMotion.AppleEase))
            ) {
                Column {
                    CandidateStrip(
                        candidates = candidates,
                        palette = palette,
                        fontFamily = fontFamily,
                        baseCornerDp = config.topBarCornerRadiusDp,
                        firstTopStartDp = if (!showTopUtility) concentricTopOuterDp else config.topBarCornerRadiusDp,
                        lastTopEndDp = if (!showTopUtility) concentricTopOuterDp else config.topBarCornerRadiusDp,
                        showBorder = showTopBorder,
                        animEnabled = config.animPreset != AnimationPreset.OFF,
                        onCandidateClick = onCandidateClick,
                            onCandidateLongPress = onCandidateLongPress,
                        modifier = Modifier.padding(horizontal = if (!showTopUtility) topBarExtraSideDp.dp else 0.dp)
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                }
            }

            val panelGroup = when (layer) {
                KeyboardLayer.EMOJI -> PanelGroup.EMOJI
                KeyboardLayer.CLIPBOARD -> PanelGroup.CLIPBOARD
                else -> PanelGroup.KEYS
            }
            AnimatedContent(
                targetState = panelGroup,
                transitionSpec = { SereneMotion.panelGroupTransition(initialState, targetState, config) },
                label = "KeyboardPanelSwitch"
            ) { activeGroup ->
                when (activeGroup) {
                    PanelGroup.EMOJI -> {
                        IosEmojiPickerPanel(
                            config = config,
                            palette = palette,
                            recentEmojis = recentEmojis,
                            emojiFontFamily = emojiFontFamily,
                            concentricBottomStartDp = concentricBottomStartDp,
                            concentricBottomEndDp = concentricBottomEndDp,
                            onOpenSearch = {
                                onHaptic()
                                emojiSearchQuery = ""
                                isEmojiSearchActive = true
                                switchLayer(KeyboardLayer.LETTERS)
                            },
                            onEmojiClick = onEmoji,
                            onBackspace = onBackspace,
                            onDeleteWord = onDeleteWord,
                            onBackToLetters = { onHaptic(); switchLayer(KeyboardLayer.LETTERS) }
                        )
                    }

                    PanelGroup.CLIPBOARD -> {
                        ClipboardPanel(
                            config = config,
                            palette = palette,
                            clips = clipboardHistory,
                            pinnedClips = pinnedClips,
                            onPaste = {
                                onPasteClip(it)
                                switchLayer(KeyboardLayer.LETTERS)
                            },
                            onRemove = onRemoveClip,
                            onTogglePin = onTogglePinClip,
                            onRemovePinned = onRemovePinnedClip,
                            onClearAll = { onHaptic(); onClearClips() },
                            onClearPinned = { onHaptic(); onClearPinnedClips() },
                            onBackToLetters = { onHaptic(); switchLayer(KeyboardLayer.LETTERS) }
                        )
                    }

                    PanelGroup.KEYS -> {
                        val keysLayer = if (layer == KeyboardLayer.SYM1 || layer == KeyboardLayer.SYM2 || layer == KeyboardLayer.NUMPAD) layer else KeyboardLayer.LETTERS
                        val sym1Rows = remember(config.sym1Row1, config.sym1Row2, config.sym1Row3) {
                            fun parseRow(raw: String, fallback: List<String>): List<String> =
                                raw.trim().split(WHITESPACE_REGEX).filter { it.isNotEmpty() }.ifEmpty { fallback }
                            listOf(
                                parseRow(config.sym1Row1, KeyboardLayouts.symbolsPage1[0]),
                                parseRow(config.sym1Row2, KeyboardLayouts.symbolsPage1[1]),
                                listOf("ALT_SYM") + parseRow(config.sym1Row3, listOf("*", "\"", "‘", ".", ",", "!", "?")) + listOf("BACK")
                            )
                        }
                        val sym2Rows = remember(config.sym2Row1, config.sym2Row2, config.sym2Row3) {
                            fun parseRow(raw: String, fallback: List<String>): List<String> =
                                raw.trim().split(WHITESPACE_REGEX).filter { it.isNotEmpty() }.ifEmpty { fallback }
                            listOf(
                                parseRow(config.sym2Row1, KeyboardLayouts.symbolsPage2[0]),
                                parseRow(config.sym2Row2, KeyboardLayouts.symbolsPage2[1]),
                                listOf("ALT_123") + parseRow(config.sym2Row3, listOf("`", "√", "π", "÷", "×", "¶", "∆", "°")) + listOf("BACK")
                            )
                        }
                        val bottomUniformFontSp = config.keyTextSizeSp

                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(config.verticalGapDp.dp)
                        ) {
                            AnimatedContent(
                                targetState = keysLayer,
                                transitionSpec = { SereneMotion.keysLayerTransition(initialState, targetState, config) },
                                label = "KeyboardKeysLayerSwitch"
                            ) { currentLayer ->
                                val rows = remember(currentLayer, langLayout, config.showNumberRow, sym1Rows, sym2Rows) {
                                    when (currentLayer) {
                                        KeyboardLayer.LETTERS -> buildList {
                                            if (config.showNumberRow) add(KeyboardLayouts.numberRow)
                                            addAll(langLayout.rows)
                                        }
                                        KeyboardLayer.SYM1 -> sym1Rows
                                        KeyboardLayer.SYM2 -> sym2Rows
                                        KeyboardLayer.NUMPAD -> KeyboardLayouts.numpadRows
                                        else -> emptyList()
                                    }
                                }
                                val rowMeta = remember(rows) {
                                    rows.map { r ->
                                        r.map { k ->
                                            val lower = k.lowercase()
                                            LetterKeyMeta(
                                                raw = k,
                                                lower = lower,
                                                upper = k.uppercase(),
                                                alts = KeyboardLayouts.altChars[lower].orEmpty()
                                            )
                                        }
                                    }
                                }
                                val maxRowLen = rows.maxOfOrNull { it.size } ?: 10
                                val uniformFontSp = when {
                                    maxRowLen >= 12 -> (config.keyTextSizeSp - 2.5f).coerceAtLeast(16f)
                                    maxRowLen == 11 -> (config.keyTextSizeSp - 1.0f).coerceAtLeast(17f)
                                    else -> config.keyTextSizeSp
                                }

                                KeyRowsGrid(
                                    currentLayer = currentLayer,
                                    prevLayer = prevLayer,
                                    rowMeta = rowMeta,
                                    maxRowLen = maxRowLen,
                                    uniformFontSp = uniformFontSp,
                                    shiftState = shiftState,
                                    config = config,
                                    palette = palette,
                                    fontFamily = fontFamily,
                                    previewController = previewController,
                                    rootWidthPx = rootWidthPx,
                                    isSplit = isSplitActive,
                                    typingRecorder = typingRecorder,
                                    onActivePointersChanged = { gridTouchState.activeCount = it },
                                    nextCharPriorsProvider = nextCharPriorsProvider,
                                    touchBiasXProvider = touchBiasXProvider,
                                    touchBiasYProvider = touchBiasYProvider,
                                    onTouchSample = onTouchSample,
                                    onKeyGeometryUpdate = onKeyGeometryUpdate,
                                    onChar = { ch ->
                                        if (isEmojiSearchActive && currentLayer == KeyboardLayer.LETTERS) {
                                            onHaptic()
                                            emojiSearchQuery += ch
                                        } else {
                                            onChar(ch)
                                        }
                                    },
                                    onCharWithPos = { ch, tx, ty ->
                                        if (isEmojiSearchActive && currentLayer == KeyboardLayer.LETTERS) {
                                            onHaptic()
                                            emojiSearchQuery += ch
                                        } else {
                                            onCharWithPos(ch, tx, ty)
                                        }
                                    },
                                    onBackspace = {
                                        if (isEmojiSearchActive && currentLayer == KeyboardLayer.LETTERS) {
                                            onHaptic()
                                            if (emojiSearchQuery.isNotEmpty()) {
                                                emojiSearchQuery = emojiSearchQuery.dropLast(1)
                                            }
                                        } else {
                                            onBackspace()
                                        }
                                    },
                                    onDeleteWord = {
                                        if (isEmojiSearchActive) {
                                            onHaptic()
                                            emojiSearchQuery = ""
                                        } else {
                                            onDeleteWord()
                                        }
                                    },
                                    onSwipeDeleteStart = {
                                        if (!isEmojiSearchActive) onSwipeDeleteStart()
                                    },
                                    onSwipeDeleteStep = {
                                        if (!isEmojiSearchActive) onSwipeDeleteStep()
                                    },
                                    onSwipeRestoreStep = {
                                        if (!isEmojiSearchActive) onSwipeRestoreStep()
                                    },
                                    onShiftTap = onShiftTap,
                                    onSwitchLayer = switchLayer,
                                    onHaptic = onHaptic
                                )
                            }

                            KeyboardBottomRow(
                                currentLayer = keysLayer,
                                langLayout = langLayout,
                                isIncognito = isIncognito,
                                config = config,
                                palette = palette,
                                fontFamily = fontFamily,
                                uniformFontSp = bottomUniformFontSp,
                                concentricBottomStartDp = concentricBottomStartDp,
                                concentricBottomEndDp = concentricBottomEndDp,
                                previewController = previewController,
                                rootWidthPx = rootWidthPx,
                                isSplit = isSplitActive,
                                quickSymbols = quickSymbols,
                                showQuickSymOverlay = showQuickSymOverlay,
                                quickSymSelectedIdx = quickSymSelectedIdx,
                                quickSymOverlayBounds = quickSymOverlayBounds,
                                showLangMenu = showLangMenu,
                                onShowQuickSymOverlayChange = { showQuickSymOverlay = it },
                                onQuickSymSelectedIdxChange = { quickSymSelectedIdx = it },
                                onQuickSymAnchorXChange = { quickSymAnchorX = it },
                                onShowLangMenuChange = { showLangMenu = it },
                                canTriggerUtilityTap = canTriggerUtilityTap,
                                onSwitchLayer = switchLayer,
                                onHaptic = onHaptic,
                                onChar = { ch ->
                                    if (isEmojiSearchActive) {
                                        onHaptic()
                                        emojiSearchQuery += ch
                                    } else {
                                        onChar(ch)
                                    }
                                },
                                onSpace = {
                                    if (isEmojiSearchActive) {
                                        onHaptic()
                                        emojiSearchQuery += " "
                                    } else {
                                        onSpace()
                                    }
                                },
                                onEnter = {
                                    if (isEmojiSearchActive) {
                                        val first = EmojiSearchIndex.search(emojiSearchQuery, recentEmojis).firstOrNull()
                                        if (first != null) {
                                            onEmoji(first)
                                        }
                                        isEmojiSearchActive = false
                                        emojiSearchQuery = ""
                                    } else {
                                        onEnter()
                                    }
                                },
                                onCycleLanguage = onCycleLanguage,
                                onSelectLanguage = onSelectLanguage,
                                onMoveCursor = onMoveCursor,
                                onToggleSplit = { onToggleSplit(!isSplitActive) },
                                onToggleFloating = onToggleFloating,
                                onLightHaptic = onLightHaptic,
                                onMarkTypingActivity = {
                                    typingRecorder.markActivity(android.os.SystemClock.uptimeMillis())
                                }
                            )
                        }
                    }
                }
            }
        }
            if (config.oneHandedMode == OneHandedMode.LEFT) {
                OneHandedSideHandle(
                    palette = palette,
                    onExpand = { onHaptic(); onSetOneHandedMode(OneHandedMode.OFF) },
                    modifier = Modifier.weight(0.14f)
                )
            }
                }
                if (isFloating) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(28.dp)
                            .onGloballyPositioned { handleCoords = it }
                            .pointerInput(isFloating) {
                                awaitEachGesture {
                                    val down = awaitFirstDown(requireUnconsumed = false)
                                    val rCoords = rootCoords
                                    val hCoords = handleCoords
                                    fun toRoot(localPos: Offset): Offset =
                                        if (rCoords != null && rCoords.isAttached && hCoords != null && hCoords.isAttached) {
                                            rCoords.localPositionOf(hCoords, localPos)
                                        } else {
                                            localPos
                                        }

                                    var prevRootPos = toRoot(down.position)
                                    val touchSlop = viewConfiguration.touchSlop
                                    var totalMovePx = 0f
                                    var started = false

                                    try {
                                        while (true) {
                                            val event = awaitPointerEvent()
                                            val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                            if (!change.pressed) {
                                                if (started) {
                                                    val shouldDock = dragOffsetYDp <= dockSnapThresholdDp
                                                    isDraggingFloating = false
                                                    onFloatingDraggingChanged(false)
                                                    if (shouldDock) {
                                                        dragOffsetXDp = 0f
                                                        dragOffsetYDp = 0f
                                                        onUpdateFloatingPosition(0f, 0f)
                                                        onToggleFloating()
                                                    } else {
                                                        val targetY = dragOffsetYDp.coerceIn(0f, latestMaxFloatY)
                                                        if (dragOffsetYDp < 0f) {
                                                            val startY = dragOffsetYDp
                                                            uiScope.launch {
                                                                animate(
                                                                    initialValue = startY,
                                                                    targetValue = 0f,
                                                                    animationSpec = SereneMotion.AppleSnappy,
                                                                ) { value, _ ->
                                                                    dragOffsetYDp = value
                                                                }
                                                                floatingCardCoords?.takeIf { it.isAttached }?.let {
                                                                    onFloatingCardBoundsChanged(it.boundsInRoot())
                                                                }
                                                            }
                                                        } else {
                                                            floatingCardCoords?.takeIf { it.isAttached }?.let {
                                                                onFloatingCardBoundsChanged(it.boundsInRoot())
                                                            }
                                                        }
                                                        onUpdateFloatingPosition(dragOffsetXDp, targetY)
                                                    }
                                                }
                                                break
                                            }
                                            val curRootPos = toRoot(change.position)
                                            val delta = curRootPos - prevRootPos
                                            prevRootPos = curRootPos
                                            if (!started) {
                                                totalMovePx += delta.getDistance()
                                                if (totalMovePx > touchSlop) {
                                                    started = true
                                                    isDraggingFloating = true
                                                    onFloatingDraggingChanged(true)
                                                }
                                            }
                                            if (started) {
                                                change.consume()
                                                val dxDp = with(densityForFloat) { delta.x.toDp().value }
                                                val dyDp = with(densityForFloat) { delta.y.toDp().value }
                                                dragOffsetXDp = (dragOffsetXDp + dxDp).coerceIn(-latestMaxFloatX, latestMaxFloatX)
                                                val curY = dragOffsetYDp
                                                val nextRawY = curY - dyDp
                                                dragOffsetYDp = when {
                                                    nextRawY >= 0f -> nextRawY.coerceAtMost(latestMaxFloatY)
                                                    dyDp > 0f -> (curY - dyDp * 0.72f).coerceIn(minRubberBandYDp, latestMaxFloatY)
                                                    else -> (curY - dyDp * 0.85f).coerceIn(minRubberBandYDp, latestMaxFloatY)
                                                }
                                            }
                                        }
                                    } finally {
                                        if (isDraggingFloating) {
                                            isDraggingFloating = false
                                            onFloatingDraggingChanged(false)
                                        }
                                    }
                                }
                            },
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .width(44.dp)
                                .height(4.5.dp)
                                .clip(CircleShape)
                                .background(
                                    if (isInDockZone) palette.keyText.copy(alpha = 0.9f)
                                    else palette.secondaryText.copy(alpha = 0.45f)
                                )
                        )
                    }
                }
                }
                if (isFloating) {
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .graphicsLayer { alpha = dockBorderAlpha }
                            .border(2.5.dp, palette.keyText, cardShape)
                    )
                }
            }

            if (showBottomStrip) {
                Spacer(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(effectiveBottomDp)
                )
            } else if (isFloating) {
                Spacer(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(floatingBottomRestDp.dp)
                )
            }
        }

        if (config.showKeyPopup) {
            KeyPreviewOverlay(
                controller = previewController,
                palette = palette,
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
            config = config,
            palette = palette,
            fontFamily = fontFamily,
            onBoundsChange = { quickSymOverlayBounds = it },
            extraBottomOffsetDp = if (isFloating) (floatingBottomRestDp + dragOffsetYDp.coerceAtLeast(0f) + 28f - config.bottomPaddingDp).coerceAtLeast(0f) else 0f,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .zIndex(50f)
        )
    }
    }
}

@Composable
private fun OneHandedSideHandle(
    palette: KeyboardPalette,
    onExpand: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .padding(horizontal = 4.dp)
            .clip(RoundedCornerShape(14.dp))
            .background(palette.funcKeyBackground.copy(alpha = 0.7f))
            .clickable(onClick = onExpand)
            .padding(vertical = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Rounded.OpenInFull,
            contentDescription = LocalAppStrings.current.imeFullWidthLabel(),
            tint = palette.secondaryText
        )
    }
}
