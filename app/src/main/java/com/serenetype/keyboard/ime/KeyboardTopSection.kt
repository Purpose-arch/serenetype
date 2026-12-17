package com.serenetype.keyboard.ime

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.serenetype.keyboard.data.AnimationPreset
import com.serenetype.keyboard.data.CandidateBarMode
import com.serenetype.keyboard.data.EmojiSearchIndex
import com.serenetype.keyboard.data.KeyboardConfig
import com.serenetype.keyboard.data.VoiceDictationStyle
import com.serenetype.keyboard.voice.VoiceEngineState
import com.serenetype.keyboard.theme.KeyboardPalette
import com.serenetype.keyboard.theme.SereneMotion

@Composable
internal fun KeyboardTopSection(
    layer: KeyboardLayer,
    isFloating: Boolean,
    isSplitActive: Boolean,
    isOneHandedActive: Boolean = false,
    isEmojiSearchActive: Boolean,
    emojiSearchQuery: String,
    isClipboardSearchActive: Boolean = false,
    clipboardSearchQuery: String = "",
    isClipboardEditActive: Boolean = false,
    clipboardEditText: String = "",
    clipboardEditCursor: Int = clipboardEditText.length,
    clipboardHistory: List<String> = emptyList(),
    pinnedClips: List<String> = emptyList(),
    oneTimeSensitiveClip: String?,
    inlineAutofillChips: List<InlineAutofillChip>,
    candidates: List<String>,
    recentEmojis: List<String>,
    emojiFontFamily: FontFamily,
    fontFamily: FontFamily,
    config: KeyboardConfig,
    palette: KeyboardPalette,
    topBarExtraSideDp: Float,
    concentricTopOuterDp: Float,
    canTriggerUtilityTap: (Long) -> Boolean,
    onPasteSensitiveClip: (String) -> Unit,
    onDismissSensitiveClip: () -> Unit,
    onSelectSearchEmoji: (String) -> Unit,
    onCloseEmojiSearch: () -> Unit,
    onSelectSearchClip: (String) -> Unit = {},
    onCloseClipboardSearch: () -> Unit = {},
    onPasteEditedClip: (String) -> Unit = {},
    onCancelClipboardEdit: () -> Unit = {},
    onClipboardEditCursorChange: (Int) -> Unit = {},
    onCandidateClick: (String) -> Unit,
    onCandidateLongPress: (String) -> Unit,
    onDispatchTopAction: (String) -> Unit,
    onHideKeyboard: () -> Unit,
    onHaptic: () -> Unit,
    voiceEngineState: VoiceEngineState = VoiceEngineState.Idle,
    showVoiceNoModelPrompt: Boolean = false,
    onRetryVoiceInput: (() -> Unit)? = null,
    onStopVoiceDictation: () -> Unit = {},
    onDismissVoiceNoModel: () -> Unit = {},
    onOpenVoiceModelSettings: () -> Unit = {},
    onUseExternalVoice: () -> Unit = {},
) {
    val showCandsInLetters = layer == KeyboardLayer.LETTERS && candidates.isNotEmpty()
    val showTopUtility = config.showTopBar && config.topBarButtons.isNotEmpty()
    val showTopBorder = config.showKeyBorder || config.glassSpecularRim
    val density = LocalDensity.current
    val hideThresholdPx = with(density) { 28.dp.toPx() }
    val latestHideThresholdPx by rememberUpdatedState(hideThresholdPx)
    val latestOnHaptic by rememberUpdatedState(onHaptic)
    val latestOnHideKeyboard by rememberUpdatedState(onHideKeyboard)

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
                items(inlineAutofillChips, key = { it.id }, contentType = { "autofill_chip" }) { chip ->
                    AndroidView(
                        factory = { chip.view },
                        modifier = Modifier.height(34.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(4.dp))
        }
    }

    val showVoiceTopBar = showVoiceNoModelPrompt ||
        (config.voiceDictationStyle == VoiceDictationStyle.IOS_18_KEYBOARD &&
            voiceEngineState !is VoiceEngineState.Idle)
    var lastEditText by remember { mutableStateOf(clipboardEditText) }
    var lastEditCursor by remember { mutableIntStateOf(clipboardEditCursor) }
    if (isClipboardEditActive) {
        lastEditText = clipboardEditText
        lastEditCursor = clipboardEditCursor
    }
    val topSectionState = when {
        isClipboardEditActive && layer != KeyboardLayer.EMOJI && layer != KeyboardLayer.CLIPBOARD && layer != KeyboardLayer.TEXT_EDIT -> 4
        isEmojiSearchActive && layer == KeyboardLayer.LETTERS -> 1
        isClipboardSearchActive && layer == KeyboardLayer.LETTERS -> 3
        showVoiceTopBar || showTopUtility -> 2
        else -> 0
    }
    AnimatedContent(
        targetState = topSectionState,
        contentAlignment = Alignment.BottomCenter,
        transitionSpec = {
            if (config.animPreset == AnimationPreset.OFF) {
                EnterTransition.None togetherWith ExitTransition.None
            } else if (initialState == 4 || targetState == 4) {
                // Keep ClipboardEditBarStrip enter/exit lightweight: fade + deterministic tween resize
                // so it does not compete with KeyboardLayersContent's PanelResize spring or scale glass layers.
                fadeIn(tween(160, easing = SereneMotion.ButterEase))
                    .togetherWith(fadeOut(tween(110, easing = SereneMotion.AppleEase)))
                    .using(
                        SizeTransform(clip = true) { _, _ ->
                            tween(180, easing = SereneMotion.ButterEase)
                        }
                    )
            } else {
                (fadeIn(tween(190, easing = SereneMotion.ButterEase)) +
                    scaleIn(tween(210, easing = SereneMotion.ButterEase), initialScale = 0.98f))
                    .togetherWith(
                        fadeOut(tween(150, easing = SereneMotion.AppleEase)) +
                            scaleOut(tween(150, easing = SereneMotion.AppleEase), targetScale = 0.98f)
                    )
                    .using(
                        SizeTransform(clip = true) { _, _ -> SereneMotion.PanelResize }
                    )
            }
        },
        label = "TopSectionTransition"
    ) { section ->
        when (section) {
            4 -> Column {
                val displayText = if (isClipboardEditActive) clipboardEditText else lastEditText
                val displayCursor = if (isClipboardEditActive) clipboardEditCursor else lastEditCursor
                ClipboardEditBarStrip(
                    text = displayText,
                    cursorIndex = displayCursor,
                    onCursorChange = onClipboardEditCursorChange,
                    palette = palette,
                    showBorder = showTopBorder,
                    onCancel = {
                        onHaptic()
                        onCancelClipboardEdit()
                    },
                    onPaste = { edited ->
                        onHaptic()
                        onPasteEditedClip(edited)
                    },
                    modifier = Modifier.padding(horizontal = topBarExtraSideDp.dp),
                )
                Spacer(modifier = Modifier.height(6.dp))
            }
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
                    onSelectEmoji = onSelectSearchEmoji,
                    onClose = {
                        onHaptic()
                        onCloseEmojiSearch()
                    },
                    modifier = Modifier.padding(horizontal = topBarExtraSideDp.dp)
                )
                Spacer(modifier = Modifier.height(6.dp))
            }
            3 -> Column {
                val clipMatches = remember(clipboardSearchQuery, pinnedClips, clipboardHistory) {
                    val all = (pinnedClips + clipboardHistory).distinct()
                    val q = clipboardSearchQuery.trim()
                    if (q.isEmpty()) all else all.filter { it.contains(q, ignoreCase = true) }
                }
                ClipboardSearchBarStrip(
                    query = clipboardSearchQuery,
                    results = clipMatches,
                    palette = palette,
                    showBorder = showTopBorder,
                    onSelectClip = onSelectSearchClip,
                    onClose = {
                        onHaptic()
                        onCloseClipboardSearch()
                    },
                    modifier = Modifier.padding(horizontal = topBarExtraSideDp.dp)
                )
                Spacer(modifier = Modifier.height(6.dp))
            }
            2 -> Column {
                val topMode = when {
                    showVoiceTopBar -> 3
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
                                if (totalDy > latestHideThresholdPx) {
                                    totalDy = -9999f
                                    latestOnHaptic()
                                    latestOnHideKeyboard()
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
                                (fadeIn(tween(160, easing = SereneMotion.ButterEase)) +
                                    scaleIn(tween(170, easing = SereneMotion.ButterEase), initialScale = 0.97f))
                                    .togetherWith(
                                        fadeOut(tween(110, easing = SereneMotion.AppleEase)) +
                                            scaleOut(tween(110, easing = SereneMotion.AppleEase), targetScale = 0.97f)
                                    )
                            }
                        },
                        label = "TopBarMode"
                    ) { mode ->
                        when (mode) {
                            3 -> IosDictationTopBar(
                                engineState = voiceEngineState,
                                showNoModelPrompt = showVoiceNoModelPrompt,
                                palette = palette,
                                modifier = Modifier.padding(horizontal = topBarExtraSideDp.dp),
                                onStop = onStopVoiceDictation,
                                onRetry = onRetryVoiceInput,
                                onDismissNoModel = onDismissVoiceNoModel,
                                onOpenModelImport = onOpenVoiceModelSettings,
                                onUseExternalVoice = onUseExternalVoice,
                            )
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
                                                    (id == "TEXT_EDIT" && layer == KeyboardLayer.TEXT_EDIT) ||
                                                    (id == "FLOATING" && isFloating) ||
                                                    (id == "SPLIT" && isSplitActive) ||
                                                    (id == "ONE_HANDED" && isOneHandedActive),
                                                config = config,
                                                palette = palette,
                                                topStartOverrideDp = if (idx == 0) concentricTopOuterDp else null,
                                                canTriggerAction = canTriggerUtilityTap,
                                                onClick = { onDispatchTopAction(id) }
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
                                isOneHandedActive = isOneHandedActive,
                                concentricOuterDp = concentricTopOuterDp,
                                modifier = Modifier.padding(horizontal = topBarExtraSideDp.dp),
                                canTriggerAction = canTriggerUtilityTap,
                                onButtonClick = onDispatchTopAction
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
        val separateSwipeHideMod = if (config.swipeDownToHide) {
            Modifier.pointerInput(Unit) {
                var totalDy = 0f
                detectVerticalDragGestures(
                    onDragStart = { totalDy = 0f },
                    onVerticalDrag = { _, dragAmount ->
                        totalDy += dragAmount
                        if (totalDy > latestHideThresholdPx) {
                            totalDy = -9999f
                            latestOnHaptic()
                            latestOnHideKeyboard()
                        }
                    }
                )
            }
        } else Modifier
        Column(modifier = separateSwipeHideMod) {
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
}
