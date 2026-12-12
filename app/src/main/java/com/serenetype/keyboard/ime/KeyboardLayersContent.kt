package com.serenetype.keyboard.ime

import android.os.SystemClock
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.serenetype.keyboard.data.EmojiSearchIndex
import com.serenetype.keyboard.data.KeyboardConfig
import com.serenetype.keyboard.data.VoiceDictationStyle
import com.serenetype.keyboard.voice.VoiceEngineState
import com.serenetype.keyboard.data.KeyboardLayouts
import com.serenetype.keyboard.data.LanguageLayout
import com.serenetype.keyboard.gesture.GlidePoint
import com.serenetype.keyboard.gesture.KeyGeometry
import com.serenetype.keyboard.input.TypingTimeRecorder
import com.serenetype.keyboard.theme.KeyboardPalette
import com.serenetype.keyboard.theme.SereneMotion

private val SYM_WHITESPACE_REGEX = Regex("\\s+")

@Composable
internal fun KeyboardLayersContent(
    inputSessionId: Int = 0,
    layer: KeyboardLayer,
    prevLayer: KeyboardLayer,
    langLayout: LanguageLayout,
    isIncognito: Boolean,
    isSplitActive: Boolean,
    isEmojiSearchActive: Boolean,
    emojiSearchQuery: String,
    isClipboardSearchActive: Boolean = false,
    clipboardSearchQuery: String = "",
    shiftState: Int,
    config: KeyboardConfig,
    palette: KeyboardPalette,
    fontFamily: FontFamily,
    emojiFontFamily: FontFamily,
    recentEmojis: List<String>,
    clipboardHistory: List<String>,
    pinnedClips: List<String>,
    concentricBottomStartDp: Float,
    concentricBottomEndDp: Float,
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
    onEmojiSearchQueryChange: (String) -> Unit,
    onOpenEmojiSearch: () -> Unit,
    onCloseEmojiSearch: () -> Unit,
    onClipboardSearchQueryChange: (String) -> Unit = {},
    onOpenClipboardSearch: () -> Unit = {},
    onCloseClipboardSearch: () -> Unit = {},
    onShowQuickSymOverlayChange: (Boolean) -> Unit,
    onQuickSymSelectedIdxChange: (Int) -> Unit,
    onQuickSymAnchorXChange: (Float) -> Unit,
    onShowLangMenuChange: (Boolean) -> Unit,
    onSwitchLayer: (KeyboardLayer) -> Unit,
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
    onToggleSplit: () -> Unit,
    onToggleFloating: () -> Unit,
    onToggleOneHanded: () -> Unit = {},
    onTriggerVoice: () -> Unit = {},
    onPasteClip: (String) -> Unit,
    onRemoveClip: (String) -> Unit,
    onClearClips: () -> Unit,
    onTogglePinClip: (String) -> Unit,
    onRemovePinnedClip: (String) -> Unit,
    onClearPinnedClips: () -> Unit,
    onTextEditCommand: (TextEditCommand, Boolean) -> Unit = { _, _ -> },
    glideAvailable: Boolean = false,
    onGlideSwipe: (List<GlidePoint>, Map<Char, KeyGeometry>, Float) -> Unit = { _, _, _ -> },
    onHaptic: () -> Unit,
    onLightHaptic: () -> Unit
) {
    val panelGroup = when (layer) {
        KeyboardLayer.EMOJI -> PanelGroup.EMOJI
        KeyboardLayer.CLIPBOARD -> PanelGroup.CLIPBOARD
        KeyboardLayer.TEXT_EDIT -> PanelGroup.TEXT_EDIT
        else -> PanelGroup.KEYS
    }
    var lastSessionForAnim by remember { mutableIntStateOf(inputSessionId) }
    val snapForSession = lastSessionForAnim != inputSessionId
    if (snapForSession) {
        SideEffect { lastSessionForAnim = inputSessionId }
    }
    AnimatedContent(
        targetState = panelGroup,
        transitionSpec = {
            if (snapForSession) {
                androidx.compose.animation.EnterTransition.None togetherWith androidx.compose.animation.ExitTransition.None
            } else {
                SereneMotion.panelGroupTransition(initialState, targetState, config)
            }
        },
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
                        onOpenEmojiSearch()
                        onSwitchLayer(KeyboardLayer.LETTERS)
                    },
                    onEmojiClick = onEmoji,
                    onBackspace = onBackspace,
                    onDeleteWord = onDeleteWord,
                    onBackToLetters = { onHaptic(); onSwitchLayer(KeyboardLayer.LETTERS) }
                )
            }

            PanelGroup.TEXT_EDIT -> {
                TextEditPanel(
                    config = config,
                    palette = palette,
                    onCommand = onTextEditCommand,
                    onBackToLetters = { onHaptic(); onSwitchLayer(KeyboardLayer.LETTERS) }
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
                        onSwitchLayer(KeyboardLayer.LETTERS)
                    },
                    onRemove = onRemoveClip,
                    onTogglePin = onTogglePinClip,
                    onRemovePinned = onRemovePinnedClip,
                    onClearAll = { onHaptic(); onClearClips() },
                    onClearPinned = { onHaptic(); onClearPinnedClips() },
                    onOpenSearch = {
                        onHaptic()
                        onOpenClipboardSearch()
                        onSwitchLayer(KeyboardLayer.LETTERS)
                    },
                    onBackToLetters = { onHaptic(); onSwitchLayer(KeyboardLayer.LETTERS) }
                )
            }

            PanelGroup.KEYS -> {
                val keysLayer = if (layer == KeyboardLayer.SYM1 || layer == KeyboardLayer.SYM2 || layer == KeyboardLayer.NUMPAD) layer else KeyboardLayer.LETTERS
                val sym1Rows = remember(config.sym1Row1, config.sym1Row2, config.sym1Row3) {
                    fun parseRow(raw: String, fallback: List<String>): List<String> =
                        raw.trim().split(SYM_WHITESPACE_REGEX).filter { it.isNotEmpty() }.ifEmpty { fallback }
                    listOf(
                        parseRow(config.sym1Row1, KeyboardLayouts.symbolsPage1[0]),
                        parseRow(config.sym1Row2, KeyboardLayouts.symbolsPage1[1]),
                        listOf("ALT_SYM") + parseRow(config.sym1Row3, listOf("*", "\"", "‘", ".", ",", "!", "?")) + listOf("BACK")
                    )
                }
                val sym2Rows = remember(config.sym2Row1, config.sym2Row2, config.sym2Row3) {
                    fun parseRow(raw: String, fallback: List<String>): List<String> =
                        raw.trim().split(SYM_WHITESPACE_REGEX).filter { it.isNotEmpty() }.ifEmpty { fallback }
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
                        transitionSpec = {
                            if (snapForSession) {
                                androidx.compose.animation.EnterTransition.None togetherWith androidx.compose.animation.ExitTransition.None
                            } else {
                                SereneMotion.keysLayerTransition(initialState, targetState, config)
                            }
                        },
                        label = "KeyboardKeysLayerSwitch"
                    ) { currentLayer ->
                        val useShiftRows = shiftState > 0 && langLayout.shiftRows != null
                        val rows = remember(currentLayer, langLayout, useShiftRows, config.showNumberRow, sym1Rows, sym2Rows) {
                            when (currentLayer) {
                                KeyboardLayer.LETTERS -> buildList {
                                    if (config.showNumberRow) add(KeyboardLayouts.numberRow)
                                    addAll(if (useShiftRows) langLayout.shiftRows!! else langLayout.rows)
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
                            emojiFontFamily = emojiFontFamily,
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
                            onActivePointersChanged = onActivePointersChanged,
                            nextCharPriorsProvider = nextCharPriorsProvider,
                            touchBiasXProvider = touchBiasXProvider,
                            touchBiasYProvider = touchBiasYProvider,
                            onTouchSample = onTouchSample,
                            onKeyGeometryUpdate = onKeyGeometryUpdate,
                            onChar = run {
                                val latestEmojiSearchActive by rememberUpdatedState(isEmojiSearchActive)
                                val latestEmojiQuery by rememberUpdatedState(emojiSearchQuery)
                                val latestClipSearchActive by rememberUpdatedState(isClipboardSearchActive)
                                val latestClipQuery by rememberUpdatedState(clipboardSearchQuery)
                                val latestCurLayer by rememberUpdatedState(currentLayer)
                                val latestOnHaptic by rememberUpdatedState(onHaptic)
                                val latestOnQueryChange by rememberUpdatedState(onEmojiSearchQueryChange)
                                val latestOnClipQueryChange by rememberUpdatedState(onClipboardSearchQueryChange)
                                val latestOnChar by rememberUpdatedState(onChar)
                                remember {
                                    { ch: String ->
                                        if (latestEmojiSearchActive && latestCurLayer == KeyboardLayer.LETTERS) {
                                            latestOnHaptic()
                                            latestOnQueryChange(latestEmojiQuery + ch)
                                        } else if (latestClipSearchActive && latestCurLayer == KeyboardLayer.LETTERS) {
                                            latestOnHaptic()
                                            latestOnClipQueryChange(latestClipQuery + ch)
                                        } else {
                                            latestOnChar(ch)
                                        }
                                    }
                                }
                            },
                            onCharWithPos = run {
                                val latestEmojiSearchActive by rememberUpdatedState(isEmojiSearchActive)
                                val latestEmojiQuery by rememberUpdatedState(emojiSearchQuery)
                                val latestClipSearchActive by rememberUpdatedState(isClipboardSearchActive)
                                val latestClipQuery by rememberUpdatedState(clipboardSearchQuery)
                                val latestCurLayer by rememberUpdatedState(currentLayer)
                                val latestOnHaptic by rememberUpdatedState(onHaptic)
                                val latestOnQueryChange by rememberUpdatedState(onEmojiSearchQueryChange)
                                val latestOnClipQueryChange by rememberUpdatedState(onClipboardSearchQueryChange)
                                val latestOnCharWithPos by rememberUpdatedState(onCharWithPos)
                                remember {
                                    { ch: String, tx: Float?, ty: Float? ->
                                        if (latestEmojiSearchActive && latestCurLayer == KeyboardLayer.LETTERS) {
                                            latestOnHaptic()
                                            latestOnQueryChange(latestEmojiQuery + ch)
                                        } else if (latestClipSearchActive && latestCurLayer == KeyboardLayer.LETTERS) {
                                            latestOnHaptic()
                                            latestOnClipQueryChange(latestClipQuery + ch)
                                        } else {
                                            latestOnCharWithPos(ch, tx, ty)
                                        }
                                    }
                                }
                            },
                            onBackspace = run {
                                val latestEmojiSearchActive by rememberUpdatedState(isEmojiSearchActive)
                                val latestEmojiQuery by rememberUpdatedState(emojiSearchQuery)
                                val latestClipSearchActive by rememberUpdatedState(isClipboardSearchActive)
                                val latestClipQuery by rememberUpdatedState(clipboardSearchQuery)
                                val latestCurLayer by rememberUpdatedState(currentLayer)
                                val latestOnHaptic by rememberUpdatedState(onHaptic)
                                val latestOnQueryChange by rememberUpdatedState(onEmojiSearchQueryChange)
                                val latestOnClipQueryChange by rememberUpdatedState(onClipboardSearchQueryChange)
                                val latestOnBackspace by rememberUpdatedState(onBackspace)
                                remember {
                                    {
                                        if (latestEmojiSearchActive && latestCurLayer == KeyboardLayer.LETTERS) {
                                            latestOnHaptic()
                                            if (latestEmojiQuery.isNotEmpty()) {
                                                latestOnQueryChange(latestEmojiQuery.dropLast(1))
                                            }
                                        } else if (latestClipSearchActive && latestCurLayer == KeyboardLayer.LETTERS) {
                                            latestOnHaptic()
                                            if (latestClipQuery.isNotEmpty()) {
                                                latestOnClipQueryChange(latestClipQuery.dropLast(1))
                                            }
                                        } else {
                                            latestOnBackspace()
                                        }
                                    }
                                }
                            },
                            onDeleteWord = run {
                                val latestEmojiSearchActive by rememberUpdatedState(isEmojiSearchActive)
                                val latestClipSearchActive by rememberUpdatedState(isClipboardSearchActive)
                                val latestOnHaptic by rememberUpdatedState(onHaptic)
                                val latestOnQueryChange by rememberUpdatedState(onEmojiSearchQueryChange)
                                val latestOnClipQueryChange by rememberUpdatedState(onClipboardSearchQueryChange)
                                val latestOnDeleteWord by rememberUpdatedState(onDeleteWord)
                                remember {
                                    {
                                        if (latestEmojiSearchActive) {
                                            latestOnHaptic()
                                            latestOnQueryChange("")
                                        } else if (latestClipSearchActive) {
                                            latestOnHaptic()
                                            latestOnClipQueryChange("")
                                        } else {
                                            latestOnDeleteWord()
                                        }
                                    }
                                }
                            },
                            onSwipeDeleteStart = run {
                                val latestSearchActive by rememberUpdatedState(isEmojiSearchActive || isClipboardSearchActive)
                                val latestCb by rememberUpdatedState(onSwipeDeleteStart)
                                remember { { if (!latestSearchActive) latestCb() } }
                            },
                            onSwipeDeleteStep = run {
                                val latestSearchActive by rememberUpdatedState(isEmojiSearchActive || isClipboardSearchActive)
                                val latestCb by rememberUpdatedState(onSwipeDeleteStep)
                                remember { { if (!latestSearchActive) latestCb() } }
                            },
                            onSwipeRestoreStep = run {
                                val latestSearchActive by rememberUpdatedState(isEmojiSearchActive || isClipboardSearchActive)
                                val latestCb by rememberUpdatedState(onSwipeRestoreStep)
                                remember { { if (!latestSearchActive) latestCb() } }
                            },
                            glideAvailable = glideAvailable && !isEmojiSearchActive && !isClipboardSearchActive,
                            onGlideSwipe = onGlideSwipe,
                            onShiftTap = onShiftTap,
                            onSwitchLayer = onSwitchLayer,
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
                        onShowQuickSymOverlayChange = onShowQuickSymOverlayChange,
                        onQuickSymSelectedIdxChange = onQuickSymSelectedIdxChange,
                        onQuickSymAnchorXChange = onQuickSymAnchorXChange,
                        onShowLangMenuChange = onShowLangMenuChange,
                        canTriggerUtilityTap = canTriggerUtilityTap,
                        onSwitchLayer = onSwitchLayer,
                        onHaptic = onHaptic,
                        onChar = run {
                            val latestEmojiSearchActive by rememberUpdatedState(isEmojiSearchActive)
                            val latestEmojiQuery by rememberUpdatedState(emojiSearchQuery)
                            val latestClipSearchActive by rememberUpdatedState(isClipboardSearchActive)
                            val latestClipQuery by rememberUpdatedState(clipboardSearchQuery)
                            val latestOnHaptic by rememberUpdatedState(onHaptic)
                            val latestOnQueryChange by rememberUpdatedState(onEmojiSearchQueryChange)
                            val latestOnClipQueryChange by rememberUpdatedState(onClipboardSearchQueryChange)
                            val latestOnChar by rememberUpdatedState(onChar)
                            remember {
                                { ch: String ->
                                    if (latestEmojiSearchActive) {
                                        latestOnHaptic()
                                        latestOnQueryChange(latestEmojiQuery + ch)
                                    } else if (latestClipSearchActive) {
                                        latestOnHaptic()
                                        latestOnClipQueryChange(latestClipQuery + ch)
                                    } else {
                                        latestOnChar(ch)
                                    }
                                }
                            }
                        },
                        onSpace = run {
                            val latestEmojiSearchActive by rememberUpdatedState(isEmojiSearchActive)
                            val latestEmojiQuery by rememberUpdatedState(emojiSearchQuery)
                            val latestClipSearchActive by rememberUpdatedState(isClipboardSearchActive)
                            val latestClipQuery by rememberUpdatedState(clipboardSearchQuery)
                            val latestOnHaptic by rememberUpdatedState(onHaptic)
                            val latestOnQueryChange by rememberUpdatedState(onEmojiSearchQueryChange)
                            val latestOnClipQueryChange by rememberUpdatedState(onClipboardSearchQueryChange)
                            val latestOnSpace by rememberUpdatedState(onSpace)
                            remember {
                                {
                                    if (latestEmojiSearchActive) {
                                        latestOnHaptic()
                                        latestOnQueryChange("$latestEmojiQuery ")
                                    } else if (latestClipSearchActive) {
                                        latestOnHaptic()
                                        latestOnClipQueryChange("$latestClipQuery ")
                                    } else {
                                        latestOnSpace()
                                    }
                                }
                            }
                        },
                        onEnter = run {
                            val latestEmojiSearchActive by rememberUpdatedState(isEmojiSearchActive)
                            val latestEmojiQuery by rememberUpdatedState(emojiSearchQuery)
                            val latestClipSearchActive by rememberUpdatedState(isClipboardSearchActive)
                            val latestClipQuery by rememberUpdatedState(clipboardSearchQuery)
                            val latestPinnedClips by rememberUpdatedState(pinnedClips)
                            val latestClipboardHistory by rememberUpdatedState(clipboardHistory)
                            val latestRecentEmojis by rememberUpdatedState(recentEmojis)
                            val latestOnEmoji by rememberUpdatedState(onEmoji)
                            val latestOnPasteClip by rememberUpdatedState(onPasteClip)
                            val latestOnCloseEmojiSearch by rememberUpdatedState(onCloseEmojiSearch)
                            val latestOnCloseClipboardSearch by rememberUpdatedState(onCloseClipboardSearch)
                            val latestOnEnter by rememberUpdatedState(onEnter)
                            remember {
                                {
                                    if (latestEmojiSearchActive) {
                                        val first = EmojiSearchIndex.search(latestEmojiQuery, latestRecentEmojis).firstOrNull()
                                        if (first != null) {
                                            latestOnEmoji(first)
                                        }
                                        latestOnCloseEmojiSearch()
                                    } else if (latestClipSearchActive) {
                                        val all = (latestPinnedClips + latestClipboardHistory).distinct()
                                        val q = latestClipQuery.trim()
                                        val first = if (q.isEmpty()) all.firstOrNull() else all.firstOrNull { it.contains(q, ignoreCase = true) }
                                        if (first != null) {
                                            latestOnPasteClip(first)
                                        }
                                        latestOnCloseClipboardSearch()
                                    } else {
                                        latestOnEnter()
                                    }
                                }
                            }
                        },
                        onCycleLanguage = onCycleLanguage,
                        onSelectLanguage = onSelectLanguage,
                        onMoveCursor = onMoveCursor,
                        onToggleSplit = onToggleSplit,
                        onToggleFloating = onToggleFloating,
                        onToggleOneHanded = onToggleOneHanded,
                        onTriggerVoice = onTriggerVoice,
                        onLightHaptic = onLightHaptic,
                        onMarkTypingActivity = remember(typingRecorder) {
                            { typingRecorder.markActivity(SystemClock.uptimeMillis()) }
                        }
                    )
                }
            }
        }
    }
}
