package com.serenetype.keyboard.ime
import com.serenetype.keyboard.data.*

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
import com.serenetype.keyboard.data.BottomSideButtonAction
import com.serenetype.keyboard.data.KeyboardConfig
import com.serenetype.keyboard.voice.VoiceEngineState
import androidx.compose.foundation.systemGestureExclusion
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
    onFloatingCardBoundsChanged: (Rect?) -> Unit = {},
    voiceEngineState: VoiceEngineState = VoiceEngineState.Idle,
    showVoiceNoModelPrompt: Boolean = false,
    onTriggerVoiceInput: () -> Unit = {},
    onStopVoiceDictation: () -> Unit = {},
    onDismissVoiceNoModel: () -> Unit = {},
    onOpenVoiceModelSettings: () -> Unit = {},
    onUseExternalVoice: () -> Unit = {},
    onOpenSettings: () -> Unit = {},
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

    val layoutMetrics = rememberKeyboardLayoutMetrics(
        config = config,
        effectiveConfig = effectiveConfig,
        isFloating = isFloating,
        effectiveOneHandedMode = effectiveOneHandedMode,
    )
    val (cardRadiusDp, showBottomStrip, cardShape, topPadDp, cardBottomPadDp,
        topBarExtraSideDp, cardRadiusPx, backdropShape, topBackdropShape,
        effectiveBottomDp, effectiveTopDp, floatingBottomRestDp,
        concentricBottomStartDp, concentricBottomEndDp, concentricTopOuterDp) = layoutMetrics
    val showBottomSideButtons = !isFloating && config.bottomSideButtonsEnabled &&
        (config.bottomLeftButtonAction != BottomSideButtonAction.OFF ||
            config.bottomRightButtonAction != BottomSideButtonAction.OFF)
    val navBottomDp = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val resolvedLang = remember(config.appLanguage) { AppLocaleManager.resolveCode(config.appLanguage) }
    val appStrings = remember(resolvedLang) { AppStrings.forCode(resolvedLang) }
    val uiContext = LocalContext.current
    val systemDark = isSystemInDarkTheme()
    var backdropSample by remember { mutableStateOf(BackdropLightSample.Empty) }
    val livePalette = rememberKeyboardLivePalette(
        config = config,
        systemDark = systemDark,
        palette = palette,
        uiContext = uiContext,
        backdropSample = backdropSample,
        onClearBackdropSample = { backdropSample = BackdropLightSample.Empty },
    )
    val cardRimBrush = rememberKeyboardCardRimBrush(config.cardBorderMode, livePalette)
    CompositionLocalProvider(LocalAppStrings provides appStrings) {
        var rootCoords by remember { mutableStateOf<LayoutCoordinates?>(null) }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .then(if (isFloating) Modifier.height(screenHeightDp.dp) else Modifier)
                .onGloballyPositioned { rootCoords = it }
                .systemGestureExclusion()
                .onSizeChanged { rootWidthPx = it.width.toFloat(); rootHeightPx = it.height.toFloat() }
        ) {
            KeyboardEdgeBackdropStrips(
                isFloating = isFloating,
                showBottomStrip = showBottomStrip,
                config = config,
                livePalette = livePalette,
                cardRadiusPx = cardRadiusPx,
                cardRadiusDp = cardRadiusDp,
                effectiveTopDp = effectiveTopDp,
                effectiveBottomDp = effectiveBottomDp,
                topBackdropShape = topBackdropShape,
                backdropShape = backdropShape,
            )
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
                    Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(
                                start = effectiveConfig.sidePaddingDp.dp,
                                end = effectiveConfig.sidePaddingDp.dp,
                                top = topPadDp.dp,
                                bottom = if (!showBottomStrip && !isFloating && !showBottomSideButtons) effectiveBottomDp else cardBottomPadDp.dp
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
                            val latestTriggerVoice by rememberUpdatedState(onTriggerVoiceInput)
                            val latestOpenSettings by rememberUpdatedState(onOpenSettings)
                            val latestOnHaptic by rememberUpdatedState(onHaptic)
                            val latestLightHaptic by rememberUpdatedState(onLightHaptic)
                            val latestOnHideKeyboard by rememberUpdatedState(onHideKeyboard)
                            val latestOnToggleFloating by rememberUpdatedState(onToggleFloating)
                            val latestOnToggleSplit by rememberUpdatedState(onToggleSplit)
                            val latestOnTopAction by rememberUpdatedState(onTopAction)
                            val dispatchTopAction: (String) -> Unit = { actId ->
                                dispatchKeyboardTopAction(
                                    actId = actId,
                                    layer = layer,
                                    isEmojiSearchActive = isEmojiSearchActive,
                                    isClipboardSearchActive = isClipboardSearchActive,
                                    onSetEmojiSearch = { a, q -> isEmojiSearchActive = a; emojiSearchQuery = q },
                                    onSetClipboardSearch = { a, q -> isClipboardSearchActive = a; clipboardSearchQuery = q },
                                    onSwitchLayer = switchLayer,
                                    onTriggerVoiceInput = latestTriggerVoice,
                                    onOpenSettings = latestOpenSettings,
                                    onToggleOneHanded = latestToggleOneHanded,
                                    onToggleFloating = latestOnToggleFloating,
                                    onToggleSplit = { latestOnToggleSplit(!latestIsSplitActive) },
                                    onTopAction = latestOnTopAction,
                                    onHaptic = latestOnHaptic,
                                    onLightHaptic = latestLightHaptic,
                                )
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
                                onHaptic = onHaptic,
                                voiceEngineState = voiceEngineState,
                                showVoiceNoModelPrompt = showVoiceNoModelPrompt,
                                onStopVoiceDictation = onStopVoiceDictation,
                                onDismissVoiceNoModel = onDismissVoiceNoModel,
                                onOpenVoiceModelSettings = onOpenVoiceModelSettings,
                                onUseExternalVoice = onUseExternalVoice,
                            )

                            val showIos15VoiceOverlay = config.voiceDictationStyle == VoiceDictationStyle.IOS_15_WAVEFORM &&
                                voiceEngineState !is VoiceEngineState.Idle
                            if (showIos15VoiceOverlay) {
                                val overlayRows = if (effectiveConfig.showNumberRow) 5 else 4
                                val overlayHeightDp = (effectiveConfig.keyHeightDp * overlayRows + effectiveConfig.verticalGapDp * (overlayRows - 1) + effectiveConfig.keyHeightDp + effectiveConfig.verticalGapDp).dp
                                Ios15VoiceOverlay(
                                    engineState = voiceEngineState,
                                    palette = livePalette,
                                    heightDp = overlayHeightDp,
                                    onStopAndReturn = onStopVoiceDictation,
                                    onTogglePause = {
                                        if (voiceEngineState is VoiceEngineState.Listening || voiceEngineState is VoiceEngineState.LoadingModel) {
                                            onStopVoiceDictation()
                                        } else {
                                            onTriggerVoiceInput()
                                        }
                                    },
                                    onDeleteLastWord = onDeleteWord,
                                    onLightHaptic = onLightHaptic,
                                    onHaptic = onHaptic,
                                )
                            } else KeyboardLayersContent(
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
                                onTriggerVoice = latestTriggerVoice,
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
                                onLightHaptic = onLightHaptic,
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
                    if (!showBottomStrip && showBottomSideButtons) {
                        Column(modifier = Modifier.fillMaxWidth().padding(bottom = maxOf(config.bottomPaddingDp.dp, navBottomDp + BOTTOM_SIDE_BUTTONS_BOTTOM_EXTRA_DP.dp))) {
                            BottomSideButtonsBar(
                                config = effectiveConfig,
                                palette = livePalette,
                                heightDp = BOTTOM_SIDE_BUTTONS_BAR_HEIGHT_DP.dp,
                                voiceEngineState = voiceEngineState,
                                onAction = { action ->
                                    dispatchBottomSideAction(
                                        action = action,
                                        layer = layer,
                                        onSetEmojiSearch = { a, q -> isEmojiSearchActive = a; emojiSearchQuery = q },
                                        onSetClipboardSearch = { a, q -> isClipboardSearchActive = a; clipboardSearchQuery = q },
                                        onSwitchLayer = switchLayer,
                                        onCycleLanguage = onCycleLanguage,
                                        onTriggerVoiceInput = onTriggerVoiceInput,
                                        onTopAction = onTopAction,
                                        onToggleOneHanded = toggleOneHanded,
                                        onToggleFloating = onToggleFloating,
                                        onToggleSplit = { onToggleSplit(!isSplitActive) },
                                        onHideKeyboard = onHideKeyboard,
                                        onOpenSettings = onOpenSettings,
                                        onHaptic = onHaptic,
                                        onLightHaptic = onLightHaptic,
                                    )
                                }
                            )
                        }
                    }
                }
                }

                KeyboardBottomHost(
                    showBottomStrip = showBottomStrip,
                    showBottomSideButtons = showBottomSideButtons,
                    isFloating = isFloating,
                    isFloatingDraggingLocal = isFloatingDraggingLocal,
                    dragOffsetYDp = dragOffsetYDp,
                    floatingBottomRestDp = floatingBottomRestDp,
                    effectiveConfig = effectiveConfig,
                    livePalette = livePalette,
                    effectiveBottomDp = effectiveBottomDp,
                    voiceEngineState = voiceEngineState,
                    layer = layer,
                    onSetEmojiSearch = { a, q -> isEmojiSearchActive = a; emojiSearchQuery = q },
                    onSetClipboardSearch = { a, q -> isClipboardSearchActive = a; clipboardSearchQuery = q },
                    onSwitchLayer = switchLayer,
                    onCycleLanguage = onCycleLanguage,
                    onTriggerVoiceInput = onTriggerVoiceInput,
                    onTopAction = onTopAction,
                    onToggleOneHanded = toggleOneHanded,
                    onToggleFloating = onToggleFloating,
                    onToggleSplit = { onToggleSplit(!isSplitActive) },
                    onHideKeyboard = onHideKeyboard,
                    onOpenSettings = onOpenSettings,
                    onHaptic = onHaptic,
                    onLightHaptic = onLightHaptic,
                )
            }

            KeyboardFloatingOverlays(
                config = config,
                effectiveConfig = effectiveConfig,
                livePalette = livePalette,
                fontFamily = fontFamily,
                previewController = previewController,
                rootWidthPx = rootWidthPx,
                showQuickSymOverlay = showQuickSymOverlay,
                quickSymbols = quickSymbols,
                quickSymSelectedIdx = quickSymSelectedIdx,
                quickSymOverlayBounds = quickSymOverlayBounds,
                quickSymAnchorX = quickSymAnchorX,
                onQuickSymBoundsChange = { quickSymOverlayBounds = it },
                bottomClearanceDp = (when {
                    isFloating -> cardBottomPadDp + FLOATING_HANDLE_HEIGHT_DP + floatingBottomRestDp + dragOffsetYDp.coerceAtLeast(0f)
                    !showBottomStrip && showBottomSideButtons -> maxOf(config.bottomPaddingDp, navBottomDp.value + BOTTOM_SIDE_BUTTONS_BOTTOM_EXTRA_DP) + BOTTOM_SIDE_BUTTONS_BAR_HEIGHT_DP + cardBottomPadDp
                    showBottomStrip && showBottomSideButtons -> maxOf(effectiveBottomDp.value, BOTTOM_SIDE_BUTTONS_BAR_HEIGHT_DP) + cardBottomPadDp
                    showBottomStrip -> effectiveBottomDp.value + cardBottomPadDp
                    else -> effectiveBottomDp.value
                }) + effectiveConfig.keyHeightDp + effectiveConfig.verticalGapDp + 8f,
            )
        }
    }
}
