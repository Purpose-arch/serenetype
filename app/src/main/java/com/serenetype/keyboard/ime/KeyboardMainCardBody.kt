package com.serenetype.keyboard.ime

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.serenetype.keyboard.data.AnimationPreset
import com.serenetype.keyboard.data.KeyboardConfig
import com.serenetype.keyboard.data.LanguageLayout
import com.serenetype.keyboard.data.OneHandedMode
import com.serenetype.keyboard.data.VoiceDictationStyle
import com.serenetype.keyboard.gesture.GlidePoint
import com.serenetype.keyboard.gesture.KeyGeometry
import com.serenetype.keyboard.input.TypingTimeRecorder
import com.serenetype.keyboard.theme.KeyboardPalette
import com.serenetype.keyboard.theme.SereneMotion
import com.serenetype.keyboard.voice.VoiceEngineState

@Composable
internal fun KeyboardMainCardBody(
    inputSessionId: Int,
    layer: KeyboardLayer,
    prevLayer: KeyboardLayer,
    langLayout: LanguageLayout,
    isFloating: Boolean,
    showBottomStrip: Boolean,
    showBottomSideButtons: Boolean,
    isIncognito: Boolean,
    isSplitActive: Boolean,
    effectiveOneHandedMode: OneHandedMode,
    isEmojiSearchActive: Boolean,
    emojiSearchQuery: String,
    isClipboardSearchActive: Boolean,
    clipboardSearchQuery: String,
    isClipboardEditActive: Boolean = false,
    clipboardEditText: String = "",
    clipboardEditCursor: Int = clipboardEditText.length,
    shiftState: Int,
    config: KeyboardConfig,
    effectiveConfig: KeyboardConfig,
    livePalette: KeyboardPalette,
    fontFamily: FontFamily,
    emojiFontFamily: FontFamily,
    recentEmojis: List<String>,
    clipboardHistory: List<String>,
    pinnedClips: List<String>,
    candidates: List<String>,
    oneTimeSensitiveClip: String?,
    inlineAutofillChips: List<InlineAutofillChip>,
    topPadDp: Float,
    cardBottomPadDp: Float,
    topBarExtraSideDp: Float,
    concentricTopOuterDp: Float,
    concentricBottomStartDp: Float,
    concentricBottomEndDp: Float,
    effectiveBottomDp: Dp,
    navBottomDp: Dp,
    previewController: KeyPreviewController,
    rootWidthPx: Float,
    typingRecorder: TypingTimeRecorder,
    quickSymbols: List<String>,
    showQuickSymOverlay: Boolean,
    quickSymSelectedIdx: Int,
    quickSymOverlayBounds: Rect?,
    showLangMenu: Boolean,
    canTriggerUtilityTap: (Long) -> Boolean,
    nextCharPriorsProvider: () -> Map<Char, Float>,
    touchBiasXProvider: (Char) -> Float,
    touchBiasYProvider: (Char) -> Float,
    onActivePointersChanged: (Int) -> Unit,
    onTouchSample: (Char, Float, Float, Float, Float) -> Unit,
    onKeyGeometryUpdate: (Map<Char, Pair<Float, Float>>, Float) -> Unit,
    onSetEmojiSearch: (Boolean, String) -> Unit,
    onSetClipboardSearch: (Boolean, String) -> Unit,
    onSetClipboardEdit: (Boolean, String) -> Unit = { _, _ -> },
    onClipboardEditCursorChange: (Int) -> Unit = {},
    onShowQuickSymOverlayChange: (Boolean) -> Unit,
    onQuickSymSelectedIdxChange: (Int) -> Unit,
    onQuickSymAnchorXChange: (Float) -> Unit,
    onQuickSymTouchPosChange: (Offset) -> Unit = {},
    onShowLangMenuChange: (Boolean) -> Unit,
    onSwitchLayer: (KeyboardLayer) -> Unit,
    onSetOneHandedMode: (OneHandedMode) -> Unit,
    onToggleOneHanded: () -> Unit,
    onToggleSplit: () -> Unit,
    onToggleFloating: () -> Unit,
    onChar: (String) -> Unit,
    onCharWithPos: (String, Float?, Float?) -> Unit,
    onEmoji: (String) -> Unit,
    onBackspace: () -> Unit,
    onDeleteWord: () -> Unit,
    onSwipeDeleteStart: () -> Unit,
    onSwipeDeleteStep: () -> Unit,
    onSwipeRestoreStep: () -> Unit,
    onSpace: () -> Unit,
    onEnter: () -> Unit,
    onShiftTap: () -> Unit,
    onCycleLanguage: (Int) -> Unit,
    onSelectLanguage: (String) -> Unit,
    onMoveCursor: (Int) -> Unit,
    onTopAction: (String) -> Unit,
    onHideKeyboard: () -> Unit,
    onPasteSensitiveClip: (String) -> Unit,
    onDismissSensitiveClip: () -> Unit,
    onPasteClip: (String) -> Unit,
    onRemoveClip: (String) -> Unit,
    onClearClips: () -> Unit,
    onTogglePinClip: (String) -> Unit,
    onRemovePinnedClip: (String) -> Unit,
    onClearPinnedClips: () -> Unit,
    onCandidateClick: (String) -> Unit,
    onCandidateLongPress: (String) -> Unit,
    onTextEditCommand: (TextEditCommand, Boolean) -> Unit,
    glideAvailable: Boolean,
    onGlideSwipe: (List<GlidePoint>, Map<Char, KeyGeometry>, Float) -> Unit,
    voiceEngineState: VoiceEngineState,
    showVoiceNoModelPrompt: Boolean,
    onTriggerVoiceInput: () -> Unit,
    onStopVoiceDictation: () -> Unit,
    onDismissVoiceNoModel: () -> Unit,
    onOpenVoiceModelSettings: () -> Unit,
    onUseExternalVoice: () -> Unit,
    onOpenSettings: () -> Unit,
    onHaptic: () -> Unit,
    onLightHaptic: () -> Unit,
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
                val dispatchTopAction: (String) -> Unit = remember(
                    layer,
                    isSplitActive,
                    isEmojiSearchActive,
                    isClipboardSearchActive,
                    onSwitchLayer,
                    onTriggerVoiceInput,
                    onOpenSettings,
                    onToggleOneHanded,
                    onToggleFloating,
                    onToggleSplit,
                    onTopAction,
                    onHaptic,
                    onLightHaptic,
                ) {
                    { actId ->
                        dispatchKeyboardTopAction(
                            actId = actId,
                            layer = layer,
                            isEmojiSearchActive = isEmojiSearchActive,
                            isClipboardSearchActive = isClipboardSearchActive,
                            onSetEmojiSearch = onSetEmojiSearch,
                            onSetClipboardSearch = onSetClipboardSearch,
                            onSwitchLayer = onSwitchLayer,
                            onTriggerVoiceInput = onTriggerVoiceInput,
                            onOpenSettings = onOpenSettings,
                            onToggleOneHanded = onToggleOneHanded,
                            onToggleFloating = onToggleFloating,
                            onToggleSplit = onToggleSplit,
                            onTopAction = onTopAction,
                            onHaptic = onHaptic,
                            onLightHaptic = onLightHaptic,
                        )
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
                    isClipboardEditActive = isClipboardEditActive,
                    clipboardEditText = clipboardEditText,
                    clipboardEditCursor = clipboardEditCursor,
                    onClipboardEditCursorChange = onClipboardEditCursorChange,
                    onClipboardEditTextChange = { updated ->
                        onSetClipboardEdit(isClipboardEditActive, updated)
                        onClipboardEditCursorChange(updated.length)
                    },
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
                        onSetEmojiSearch(false, "")
                    },
                    onCloseEmojiSearch = {
                        onSetEmojiSearch(false, "")
                        onSwitchLayer(KeyboardLayer.EMOJI)
                    },
                    onSelectSearchClip = { clip ->
                        onPasteClip(clip)
                        onSetClipboardSearch(false, "")
                    },
                    onCloseClipboardSearch = {
                        onSetClipboardSearch(false, "")
                        onSwitchLayer(KeyboardLayer.CLIPBOARD)
                    },
                    onPasteEditedClip = { edited ->
                        onPasteClip(edited)
                        onSetClipboardEdit(false, "")
                    },
                    onCancelClipboardEdit = {
                        onSetClipboardEdit(false, "")
                        onSwitchLayer(KeyboardLayer.CLIPBOARD)
                    },
                    onCandidateClick = onCandidateClick,
                    onCandidateLongPress = onCandidateLongPress,
                    onDispatchTopAction = dispatchTopAction,
                    onHideKeyboard = onHideKeyboard,
                    onHaptic = onHaptic,
                    voiceEngineState = voiceEngineState,
                    showVoiceNoModelPrompt = showVoiceNoModelPrompt,
                    onRetryVoiceInput = onTriggerVoiceInput,
                    onStopVoiceDictation = onStopVoiceDictation,
                    onDismissVoiceNoModel = onDismissVoiceNoModel,
                    onOpenVoiceModelSettings = onOpenVoiceModelSettings,
                    onUseExternalVoice = onUseExternalVoice,
                )

                val showIos15VoiceOverlay = config.voiceDictationStyle == VoiceDictationStyle.IOS_15_WAVEFORM &&
                    voiceEngineState !is VoiceEngineState.Idle
                AnimatedContent(
                    targetState = showIos15VoiceOverlay,
                    transitionSpec = {
                        if (effectiveConfig.animPreset == AnimationPreset.OFF) {
                            EnterTransition.None togetherWith ExitTransition.None
                        } else {
                            (fadeIn(tween(180, easing = SereneMotion.ButterEase)) +
                                scaleIn(tween(190, easing = SereneMotion.ButterEase), initialScale = 0.97f))
                                .togetherWith(
                                    fadeOut(tween(120, easing = SereneMotion.AppleEase)) +
                                        scaleOut(tween(120, easing = SereneMotion.AppleEase), targetScale = 0.98f)
                                )
                                .using(
                                    SizeTransform(clip = false) { _, _ -> SereneMotion.PanelResize }
                                )
                        }
                    },
                    label = "VoiceOverlaySwitch"
                ) { showVoice ->
                if (showVoice) {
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
                } else {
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
                        isClipboardEditActive = isClipboardEditActive,
                        clipboardEditText = clipboardEditText,
                        clipboardEditCursor = clipboardEditCursor,
                        onClipboardEditCursorChange = onClipboardEditCursorChange,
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
                        onActivePointersChanged = onActivePointersChanged,
                        onTouchSample = onTouchSample,
                        onKeyGeometryUpdate = onKeyGeometryUpdate,
                        onEmojiSearchQueryChange = { q -> onSetEmojiSearch(isEmojiSearchActive, q) },
                        onOpenEmojiSearch = { onSetEmojiSearch(true, "") },
                        onCloseEmojiSearch = {
                            onSetEmojiSearch(false, "")
                            onSwitchLayer(KeyboardLayer.EMOJI)
                        },
                        onClipboardSearchQueryChange = { q -> onSetClipboardSearch(isClipboardSearchActive, q) },
                        onOpenClipboardSearch = {
                            onSetEmojiSearch(false, "")
                            onSetClipboardEdit(false, "")
                            onSetClipboardSearch(true, "")
                        },
                        onCloseClipboardSearch = {
                            onSetClipboardSearch(false, "")
                            onSwitchLayer(KeyboardLayer.CLIPBOARD)
                        },
                        onClipboardEditTextChange = { t -> onSetClipboardEdit(isClipboardEditActive, t) },
                        onOpenClipboardEdit = { text ->
                            onSetEmojiSearch(false, "")
                            onSetClipboardSearch(false, "")
                            onSetClipboardEdit(true, text)
                        },
                        onCloseClipboardEdit = {
                            onSetClipboardEdit(false, "")
                            onSwitchLayer(KeyboardLayer.CLIPBOARD)
                        },
                        onShowQuickSymOverlayChange = onShowQuickSymOverlayChange,
                        onQuickSymSelectedIdxChange = onQuickSymSelectedIdxChange,
                        onQuickSymAnchorXChange = onQuickSymAnchorXChange,
                        onQuickSymTouchPosChange = onQuickSymTouchPosChange,
                        onShowLangMenuChange = onShowLangMenuChange,
                        onSwitchLayer = onSwitchLayer,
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
                        onToggleSplit = onToggleSplit,
                        onToggleFloating = onToggleFloating,
                        onToggleOneHanded = onToggleOneHanded,
                        onTriggerVoice = onTriggerVoiceInput,
                        onPasteClip = onPasteClip,
                        onRemoveClip = onRemoveClip,
                        onClearClips = onClearClips,
                        onTogglePinClip = onTogglePinClip,
                        onRemovePinnedClip = onRemovePinnedClip,
                        onClearPinnedClips = onClearPinnedClips,
                        onTextEditCommand = onTextEditCommand,
                        glideAvailable = glideAvailable,
                        onGlideSwipe = onGlideSwipe,
                        onTopAction = dispatchTopAction,
                        onHaptic = onHaptic,
                        onLightHaptic = onLightHaptic,
                    )
                }
                }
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
            val sideExtraBottom = if (config.bottomSideFollowBottomPad) {
                maxOf(config.bottomPaddingDp.dp, navBottomDp + config.bottomSideBottomPaddingDp.dp)
            } else {
                navBottomDp + config.bottomSideBottomPaddingDp.dp
            }
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(
                        top = config.bottomSideTopGapDp.dp,
                        bottom = sideExtraBottom,
                    )
            ) {
                BottomSideButtonsBar(
                    config = effectiveConfig,
                    palette = livePalette,
                    heightDp = config.bottomSideBarHeightDp.dp,
                    voiceEngineState = voiceEngineState,
                    onAction = { action ->
                        dispatchBottomSideAction(
                            action = action,
                            layer = layer,
                            onSetEmojiSearch = onSetEmojiSearch,
                            onSetClipboardSearch = onSetClipboardSearch,
                            onSwitchLayer = onSwitchLayer,
                            onCycleLanguage = onCycleLanguage,
                            onTriggerVoiceInput = onTriggerVoiceInput,
                            onTopAction = onTopAction,
                            onToggleOneHanded = onToggleOneHanded,
                            onToggleFloating = onToggleFloating,
                            onToggleSplit = onToggleSplit,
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
