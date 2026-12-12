package com.serenetype.keyboard.ime

import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathOperation
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.serenetype.keyboard.data.AppLocaleManager
import com.serenetype.keyboard.data.AppStrings
import com.serenetype.keyboard.data.BottomBackdropType
import com.serenetype.keyboard.data.CardBorderMode
import com.serenetype.keyboard.data.KeyboardConfig
import com.serenetype.keyboard.data.KeyboardLayouts
import com.serenetype.keyboard.data.LocalAppStrings
import com.serenetype.keyboard.data.OneHandedMode
import com.serenetype.keyboard.data.SplitKeyboardMode
import com.serenetype.keyboard.gesture.GlidePoint
import com.serenetype.keyboard.gesture.KeyGeometry
import com.serenetype.keyboard.input.TypingTimeRecorder
import com.serenetype.keyboard.data.floatingDockLabel
import com.serenetype.keyboard.theme.KeyboardPalette
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.luminance
import com.serenetype.keyboard.theme.KeyboardThemeEngine
import com.serenetype.keyboard.theme.rememberLiquidGlassBackdropModifier
import com.serenetype.keyboard.theme.SereneMotion

private val WHITESPACE_REGEX = Regex("\\s+")

enum class KeyboardLayer { LETTERS, SYM1, SYM2, NUMPAD, EMOJI, CLIPBOARD, TEXT_EDIT }
enum class PanelGroup { KEYS, EMOJI, CLIPBOARD, TEXT_EDIT }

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
    glideAvailable: Boolean = false,
    onGlideSwipe: (List<GlidePoint>, Map<Char, KeyGeometry>, Float) -> Unit = { _, _, _ -> },
    onTextEditCommand: (TextEditCommand, Boolean) -> Unit = { _, _ -> },
    onFloatingCardBoundsChanged: (Rect?) -> Unit = {}
) {
    var layer by remember { mutableStateOf(KeyboardLayer.LETTERS) }
    var prevLayer by remember { mutableStateOf(KeyboardLayer.LETTERS) }
    var showLangMenu by remember { mutableStateOf(false) }
    var isEmojiSearchActive by remember { mutableStateOf(false) }
    var emojiSearchQuery by remember { mutableStateOf("") }
    var isClipboardSearchActive by remember { mutableStateOf(false) }
    var clipboardSearchQuery by remember { mutableStateOf("") }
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
    var lastOneHandedSide by remember { mutableStateOf(OneHandedMode.RIGHT) }
    LaunchedEffect(config.oneHandedMode) {
        if (config.oneHandedMode != OneHandedMode.OFF) lastOneHandedSide = config.oneHandedMode
    }
    val effectiveOneHandedMode = if (isFloating) OneHandedMode.OFF else config.oneHandedMode
    val toggleOneHanded: () -> Unit = {
        if (effectiveOneHandedMode == OneHandedMode.OFF) {
            onSetOneHandedMode(lastOneHandedSide)
        } else {
            onSetOneHandedMode(OneHandedMode.OFF)
        }
    }
    val isSplitActive = !isFloating && effectiveOneHandedMode == OneHandedMode.OFF && when (config.splitKeyboardMode) {
        SplitKeyboardMode.ON -> true
        SplitKeyboardMode.AUTO -> screenWidthDp >= 600
        SplitKeyboardMode.OFF -> false
    }
    val minFloatingWidthDp = minOf(240f, screenWidthDp * 0.68f)
    val floatingCardWidthDp = (screenWidthDp * config.floatingWidthFraction).coerceIn(minFloatingWidthDp, screenWidthDp * 0.96f)
    val effectiveConfig = remember(config, isFloating, floatingCardWidthDp) {
        if (!isFloating) config
        else config.copy(
            sidePaddingDp = minOf(config.sidePaddingDp, 5f),
            horizontalGapDp = (config.horizontalGapDp * 0.60f).coerceIn(1.5f, 3.0f),
            verticalGapDp = (config.verticalGapDp * 0.80f).coerceIn(2f, 6f),
            keyHeightDp = config.keyHeightDp.coerceIn(36f, 46f),
            keyTextSizeSp = if (floatingCardWidthDp < 330f) (config.keyTextSizeSp - 1.5f).coerceAtLeast(15.5f) else config.keyTextSizeSp,
        )
    }
    var dragOffsetYDp by remember(isFloating) { mutableFloatStateOf(config.floatingOffsetY) }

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
        isClipboardSearchActive = false
        clipboardSearchQuery = ""
        previewController.clear()
    }
    var isFloatingDraggingLocal by remember { mutableStateOf(false) }
    val floatingNeedsFullFrame = isFloatingDraggingLocal || showQuickSymOverlay || showLangMenu
    LaunchedEffect(isFloating, floatingNeedsFullFrame) {
        if (isFloating) {
            onFloatingDraggingChanged(floatingNeedsFullFrame)
        }
    }
    var quickSymOverlayBounds by remember { mutableStateOf<Rect?>(null) }
    var quickSymAnchorX by remember { mutableFloatStateOf(0f) }
    var rootWidthPx by remember { mutableFloatStateOf(0f) }
    var rootHeightPx by remember { mutableFloatStateOf(0f) }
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
    val floatingBottomRestDp = (navBottomDp.value + 24f).coerceAtLeast(36f)
    val concentricBottomOuterDp = if (cardRadiusDp > 0f && showBottomStrip && !isFloating) {
        (cardRadiusDp - maxOf(config.sidePaddingDp, cardBottomPadDp)).coerceAtLeast(config.funcCornerRadiusDp)
    } else {
        config.funcCornerRadiusDp
    }
    val concentricBottomStartDp = if (effectiveOneHandedMode != OneHandedMode.RIGHT) concentricBottomOuterDp else config.funcCornerRadiusDp
    val concentricBottomEndDp = if (effectiveOneHandedMode != OneHandedMode.LEFT) concentricBottomOuterDp else config.funcCornerRadiusDp
    val concentricTopOuterDp = if (config.topCornerRadiusDp > 0f) {
        (config.topCornerRadiusDp - topPadDp).coerceAtLeast(config.topBarCornerRadiusDp)
    } else {
        config.topBarCornerRadiusDp
    }

    val resolvedLang = remember(config.appLanguage) { AppLocaleManager.resolveCode(config.appLanguage) }
    val appStrings = remember(resolvedLang) { AppStrings.forCode(resolvedLang) }
    val uiContext = LocalContext.current
    val systemDark = isSystemInDarkTheme()
    var backdropSample by remember { mutableStateOf(BackdropLightSample.Empty) }
    LaunchedEffect(config.cardBackdropType) {
        if (config.cardBackdropType == BottomBackdropType.NONE) {
            backdropSample = BackdropLightSample.Empty
        }
    }
    val animBackdropTint by animateColorAsState(
        targetValue = if (backdropSample.isActive) backdropSample.tint else palette.keyBackground,
        animationSpec = tween(360),
        label = "BackdropTint"
    )
    val animBackdropLum by animateFloatAsState(
        targetValue = if (backdropSample.isActive) backdropSample.luminance else 0.5f,
        animationSpec = tween(360),
        label = "BackdropLum"
    )
    val livePalette = if (config.realLiquidGlassEnabled || config.keyOpacity < 0.99f) {
        remember(config, systemDark, palette, animBackdropTint, animBackdropLum, backdropSample.isActive) {
            KeyboardThemeEngine.resolve(
                context = uiContext,
                config = config,
                isSystemDark = systemDark,
                backdropTint = animBackdropTint,
                backdropLuminance = animBackdropLum,
                hasBackdropSample = backdropSample.isActive,
                preResolvedBase = palette
            )
        }
    } else {
        palette
    }
    val cardRimBrush = remember(
        config.cardBorderMode,
        livePalette.topSpecularHighlight,
        livePalette.glassRimTop,
        livePalette.glassRimBottom,
        livePalette.glassIridescentTint,
        livePalette.glassBottomCaustic,
    ) {
        if (config.cardBorderMode == CardBorderMode.GLASS_RIM) {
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
        } else null
    }

    CompositionLocalProvider(LocalAppStrings provides appStrings) {
        var rootCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (isFloating) Modifier.height(screenHeightDp.dp) else Modifier)
                .onGloballyPositioned { rootCoords = it }
                .onSizeChanged { rootWidthPx = it.width.toFloat(); rootHeightPx = it.height.toFloat() }
        ) {
            var topStripSize by remember { mutableStateOf(Size.Zero) }
            var bottomStripSize by remember { mutableStateOf(Size.Zero) }
            val stripIsDark = livePalette.keyBackground.luminance() < 0.48f
            val topStripGlassMod = if (config.realLiquidGlassEnabled && config.topBackdropType != BottomBackdropType.NONE) {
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
            val bottomStripGlassMod = if (config.realLiquidGlassEnabled && config.bottomBackdropType != BottomBackdropType.NONE) {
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

                FloatingKeyboardContainer(
                    isFloating = isFloating,
                    showBottomStrip = showBottomStrip,
                    screenWidthDp = screenWidthDp,
                    screenHeightDp = screenHeightDp,
                    rootHeightPx = rootHeightPx,
                    floatingBottomRestDp = floatingBottomRestDp,
                    cardRadiusDp = cardRadiusDp,
                    cardRadiusPx = cardRadiusPx,
                    cardShape = cardShape,
                    cardRimBrush = cardRimBrush,
                    config = config,
                    palette = livePalette,
                    rootCoords = rootCoords,
                    uiScope = uiScope,
                    dragOffsetYDp = dragOffsetYDp,
                    onDragOffsetYDpChange = { dragOffsetYDp = it },
                    onHaptic = onHaptic,
                    onLightHaptic = onLightHaptic,
                    onToggleFloating = onToggleFloating,
                    onUpdateFloatingPosition = onUpdateFloatingPosition,
                    onFloatingDraggingChanged = { dragging ->
                        isFloatingDraggingLocal = dragging
                        onFloatingDraggingChanged(dragging || showQuickSymOverlay || showLangMenu)
                    },
                    onFloatingCardBoundsChanged = onFloatingCardBoundsChanged,
                    onBackdropLightSample = { backdropSample = it }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(
                                start = effectiveConfig.sidePaddingDp.dp,
                                end = effectiveConfig.sidePaddingDp.dp,
                                top = topPadDp.dp,
                                bottom = if (!showBottomStrip && !isFloating) effectiveBottomDp else cardBottomPadDp.dp
                            ),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (effectiveOneHandedMode == OneHandedMode.RIGHT) {
                            OneHandedSideHandle(
                                mode = effectiveOneHandedMode,
                                palette = livePalette,
                                onExpand = { onHaptic(); onSetOneHandedMode(OneHandedMode.OFF) },
                                onFlipSide = { onHaptic(); onSetOneHandedMode(OneHandedMode.LEFT) },
                                modifier = Modifier.weight(0.14f)
                            )
                        }

                        Column(
                            modifier = if (effectiveOneHandedMode == OneHandedMode.OFF) Modifier.fillMaxWidth() else Modifier.weight(0.86f)
                        ) {
                            val latestLayer by rememberUpdatedState(layer)
                            val latestIsSplitActive by rememberUpdatedState(isSplitActive)
                            val latestSwitchLayer by rememberUpdatedState(switchLayer)
                            val latestToggleOneHanded by rememberUpdatedState(toggleOneHanded)
                            val latestOnHaptic by rememberUpdatedState(onHaptic)
                            val latestOnHideKeyboard by rememberUpdatedState(onHideKeyboard)
                            val latestOnToggleFloating by rememberUpdatedState(onToggleFloating)
                            val latestOnToggleSplit by rememberUpdatedState(onToggleSplit)
                            val latestOnTopAction by rememberUpdatedState(onTopAction)
                            val dispatchTopAction: (String) -> Unit = remember {
                                { actId ->
                                    when (actId) {
                                        "EMOJI" -> {
                                            latestOnHaptic()
                                            isEmojiSearchActive = false
                                            isClipboardSearchActive = false
                                            latestSwitchLayer(if (latestLayer == KeyboardLayer.EMOJI) KeyboardLayer.LETTERS else KeyboardLayer.EMOJI)
                                        }
                                        "CLIPBOARD" -> {
                                            latestOnHaptic()
                                            isEmojiSearchActive = false
                                            isClipboardSearchActive = false
                                            latestSwitchLayer(if (latestLayer == KeyboardLayer.CLIPBOARD) KeyboardLayer.LETTERS else KeyboardLayer.CLIPBOARD)
                                        }
                                        "TEXT_EDIT" -> {
                                            latestOnHaptic()
                                            isEmojiSearchActive = false
                                            isClipboardSearchActive = false
                                            latestSwitchLayer(if (latestLayer == KeyboardLayer.TEXT_EDIT) KeyboardLayer.LETTERS else KeyboardLayer.TEXT_EDIT)
                                        }
                                        "HIDE_KEYBOARD" -> {
                                            latestOnHaptic()
                                            latestOnHideKeyboard()
                                        }
                                        "FLOATING" -> {
                                            latestOnHaptic()
                                            latestOnToggleFloating()
                                        }
                                        "SPLIT" -> {
                                            latestOnHaptic()
                                            latestOnToggleSplit(!latestIsSplitActive)
                                        }
                                        "ONE_HANDED" -> {
                                            latestOnHaptic()
                                            latestToggleOneHanded()
                                        }
                                        else -> latestOnTopAction(actId)
                                    }
                                }
                            }

                            KeyboardTopSection(
                                layer = layer,
                                isFloating = isFloating,
                                isSplitActive = isSplitActive,
                                isOneHandedActive = effectiveOneHandedMode != OneHandedMode.OFF,
                                isEmojiSearchActive = isEmojiSearchActive,
                                emojiSearchQuery = emojiSearchQuery,
                                isClipboardSearchActive = isClipboardSearchActive,
                                clipboardSearchQuery = clipboardSearchQuery,
                                clipboardHistory = clipboardHistory,
                                pinnedClips = pinnedClips,
                                oneTimeSensitiveClip = oneTimeSensitiveClip,
                                inlineAutofillChips = inlineAutofillChips,
                                candidates = candidates,
                                recentEmojis = recentEmojis,
                                emojiFontFamily = emojiFontFamily,
                                fontFamily = fontFamily,
                                config = effectiveConfig,
                                palette = livePalette,
                                topBarExtraSideDp = topBarExtraSideDp,
                                concentricTopOuterDp = concentricTopOuterDp,
                                canTriggerUtilityTap = canTriggerUtilityTap,
                                onPasteSensitiveClip = onPasteSensitiveClip,
                                onDismissSensitiveClip = onDismissSensitiveClip,
                                onSelectSearchEmoji = { emoji ->
                                    onEmoji(emoji)
                                    isEmojiSearchActive = false
                                    emojiSearchQuery = ""
                                },
                                onCloseEmojiSearch = {
                                    isEmojiSearchActive = false
                                    emojiSearchQuery = ""
                                    switchLayer(KeyboardLayer.EMOJI)
                                },
                                onSelectSearchClip = { clip ->
                                    onPasteClip(clip)
                                    isClipboardSearchActive = false
                                    clipboardSearchQuery = ""
                                },
                                onCloseClipboardSearch = {
                                    isClipboardSearchActive = false
                                    clipboardSearchQuery = ""
                                    switchLayer(KeyboardLayer.CLIPBOARD)
                                },
                                onCandidateClick = onCandidateClick,
                                onCandidateLongPress = onCandidateLongPress,
                                onDispatchTopAction = dispatchTopAction,
                                onHideKeyboard = onHideKeyboard,
                                onHaptic = onHaptic
                            )

                            KeyboardLayersContent(
                                inputSessionId = inputSessionId,
                                layer = layer,
                                prevLayer = prevLayer,
                                langLayout = langLayout,
                                isIncognito = isIncognito,
                                isSplitActive = isSplitActive,
                                isEmojiSearchActive = isEmojiSearchActive,
                                emojiSearchQuery = emojiSearchQuery,
                                isClipboardSearchActive = isClipboardSearchActive,
                                clipboardSearchQuery = clipboardSearchQuery,
                                shiftState = shiftState,
                                config = effectiveConfig,
                                palette = livePalette,
                                fontFamily = fontFamily,
                                emojiFontFamily = emojiFontFamily,
                                recentEmojis = recentEmojis,
                                clipboardHistory = clipboardHistory,
                                pinnedClips = pinnedClips,
                                concentricBottomStartDp = concentricBottomStartDp,
                                concentricBottomEndDp = concentricBottomEndDp,
                                previewController = previewController,
                                rootWidthPx = rootWidthPx,
                                typingRecorder = typingRecorder,
                                quickSymbols = quickSymbols,
                                showQuickSymOverlay = showQuickSymOverlay,
                                quickSymSelectedIdx = quickSymSelectedIdx,
                                quickSymOverlayBounds = quickSymOverlayBounds,
                                showLangMenu = showLangMenu,
                                canTriggerUtilityTap = canTriggerUtilityTap,
                                nextCharPriorsProvider = nextCharPriorsProvider,
                                touchBiasXProvider = touchBiasXProvider,
                                touchBiasYProvider = touchBiasYProvider,
                                onActivePointersChanged = { gridTouchState.activeCount = it },
                                onTouchSample = onTouchSample,
                                onKeyGeometryUpdate = onKeyGeometryUpdate,
                                onEmojiSearchQueryChange = { emojiSearchQuery = it },
                                onOpenEmojiSearch = {
                                    emojiSearchQuery = ""
                                    isEmojiSearchActive = true
                                },
                                onCloseEmojiSearch = {
                                    isEmojiSearchActive = false
                                    emojiSearchQuery = ""
                                    switchLayer(KeyboardLayer.EMOJI)
                                },
                                onClipboardSearchQueryChange = { clipboardSearchQuery = it },
                                onOpenClipboardSearch = {
                                    clipboardSearchQuery = ""
                                    isEmojiSearchActive = false
                                    isClipboardSearchActive = true
                                },
                                onCloseClipboardSearch = {
                                    isClipboardSearchActive = false
                                    clipboardSearchQuery = ""
                                    switchLayer(KeyboardLayer.CLIPBOARD)
                                },
                                onShowQuickSymOverlayChange = { showQuickSymOverlay = it },
                                onQuickSymSelectedIdxChange = { quickSymSelectedIdx = it },
                                onQuickSymAnchorXChange = { quickSymAnchorX = it },
                                onShowLangMenuChange = { showLangMenu = it },
                                onSwitchLayer = switchLayer,
                                onChar = onChar,
                                onCharWithPos = onCharWithPos,
                                onEmoji = onEmoji,
                                onBackspace = onBackspace,
                                onDeleteWord = onDeleteWord,
                                onSwipeDeleteStart = onSwipeDeleteStart,
                                onSwipeDeleteStep = onSwipeDeleteStep,
                                onSwipeRestoreStep = onSwipeRestoreStep,
                                onSpace = onSpace,
                                onEnter = onEnter,
                                onShiftTap = onShiftTap,
                                onCycleLanguage = onCycleLanguage,
                                onSelectLanguage = onSelectLanguage,
                                onMoveCursor = onMoveCursor,
                                onToggleSplit = { onToggleSplit(!isSplitActive) },
                                onToggleFloating = onToggleFloating,
                                onToggleOneHanded = toggleOneHanded,
                                onPasteClip = onPasteClip,
                                onRemoveClip = onRemoveClip,
                                onClearClips = onClearClips,
                                onTogglePinClip = onTogglePinClip,
                                onRemovePinnedClip = onRemovePinnedClip,
                                onClearPinnedClips = onClearPinnedClips,
                                onTextEditCommand = onTextEditCommand,
                                glideAvailable = glideAvailable,
                                onGlideSwipe = onGlideSwipe,
                                onHaptic = onHaptic,
                                onLightHaptic = onLightHaptic
                            )
                        }

                        if (effectiveOneHandedMode == OneHandedMode.LEFT) {
                            OneHandedSideHandle(
                                mode = effectiveOneHandedMode,
                                palette = livePalette,
                                onExpand = { onHaptic(); onSetOneHandedMode(OneHandedMode.OFF) },
                                onFlipSide = { onHaptic(); onSetOneHandedMode(OneHandedMode.RIGHT) },
                                modifier = Modifier.weight(0.14f)
                            )
                        }
                    }
                }

                if (showBottomStrip) {
                    Spacer(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(effectiveBottomDp)
                    )
                } else if (isFloating) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(floatingBottomRestDp.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        val inDock = dragOffsetYDp <= FLOATING_DOCK_SNAP_THRESHOLD_DP
                        androidx.compose.animation.AnimatedVisibility(
                            visible = isFloatingDraggingLocal,
                            enter = androidx.compose.animation.fadeIn(tween(140)) + androidx.compose.animation.scaleIn(SereneMotion.AppleSnappy, initialScale = 0.88f),
                            exit = androidx.compose.animation.fadeOut(tween(110)) + androidx.compose.animation.scaleOut(SereneMotion.AppleSnappy, targetScale = 0.88f),
                        ) {
                            Row(
                                modifier = Modifier
                                    .clip(androidx.compose.foundation.shape.CircleShape)
                                    .background(if (inDock) livePalette.accent else livePalette.funcKeyBackground.copy(alpha = 0.86f))
                                    .padding(horizontal = 14.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                androidx.compose.material3.Icon(
                                    imageVector = androidx.compose.material.icons.Icons.Rounded.KeyboardArrowDown,
                                    contentDescription = null,
                                    tint = if (inDock) livePalette.accentText else livePalette.secondaryText,
                                    modifier = Modifier.size(16.dp)
                                )
                                androidx.compose.material3.Text(
                                    text = appStrings.floatingDockLabel(),
                                    color = if (inDock) livePalette.accentText else livePalette.secondaryText,
                                    fontSize = 12.sp,
                                    fontWeight = androidx.compose.ui.text.font.FontWeight.Medium
                                )
                            }
                        }
                    }
                }
            }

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
                onBoundsChange = { quickSymOverlayBounds = it },
                bottomClearanceDp = (if (isFloating) cardBottomPadDp + FLOATING_HANDLE_HEIGHT_DP + floatingBottomRestDp + dragOffsetYDp.coerceAtLeast(0f) else effectiveBottomDp.value) + effectiveConfig.keyHeightDp + effectiveConfig.verticalGapDp + 8f,
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .zIndex(50f)
            )
        }
    }
}
