package com.serenetype.keyboard.ime

import android.os.SystemClock
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import com.serenetype.keyboard.data.EmojiSearchIndex
import com.serenetype.keyboard.data.KeyboardConfig
import com.serenetype.keyboard.data.KeyboardLayouts
import com.serenetype.keyboard.data.LanguageLayout
import com.serenetype.keyboard.input.TypingTimeRecorder
import com.serenetype.keyboard.theme.KeyboardPalette
import com.serenetype.keyboard.theme.SereneMotion

private val SYM_WHITESPACE_REGEX = Regex("\\s+")

@Composable
internal fun KeyboardLayersContent(
    layer: KeyboardLayer,
    prevLayer: KeyboardLayer,
    langLayout: LanguageLayout,
    isIncognito: Boolean,
    isSplitActive: Boolean,
    isEmojiSearchActive: Boolean,
    emojiSearchQuery: String,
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
    onPasteClip: (String) -> Unit,
    onRemoveClip: (String) -> Unit,
    onClearClips: () -> Unit,
    onTogglePinClip: (String) -> Unit,
    onRemovePinnedClip: (String) -> Unit,
    onClearPinnedClips: () -> Unit,
    onHaptic: () -> Unit,
    onLightHaptic: () -> Unit
) {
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
                        onOpenEmojiSearch()
                        onSwitchLayer(KeyboardLayer.LETTERS)
                    },
                    onEmojiClick = onEmoji,
                    onBackspace = onBackspace,
                    onDeleteWord = onDeleteWord,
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
                            onActivePointersChanged = onActivePointersChanged,
                            nextCharPriorsProvider = nextCharPriorsProvider,
                            touchBiasXProvider = touchBiasXProvider,
                            touchBiasYProvider = touchBiasYProvider,
                            onTouchSample = onTouchSample,
                            onKeyGeometryUpdate = onKeyGeometryUpdate,
                            onChar = { ch ->
                                if (isEmojiSearchActive && currentLayer == KeyboardLayer.LETTERS) {
                                    onHaptic()
                                    onEmojiSearchQueryChange(emojiSearchQuery + ch)
                                } else {
                                    onChar(ch)
                                }
                            },
                            onCharWithPos = { ch, tx, ty ->
                                if (isEmojiSearchActive && currentLayer == KeyboardLayer.LETTERS) {
                                    onHaptic()
                                    onEmojiSearchQueryChange(emojiSearchQuery + ch)
                                } else {
                                    onCharWithPos(ch, tx, ty)
                                }
                            },
                            onBackspace = {
                                if (isEmojiSearchActive && currentLayer == KeyboardLayer.LETTERS) {
                                    onHaptic()
                                    if (emojiSearchQuery.isNotEmpty()) {
                                        onEmojiSearchQueryChange(emojiSearchQuery.dropLast(1))
                                    }
                                } else {
                                    onBackspace()
                                }
                            },
                            onDeleteWord = {
                                if (isEmojiSearchActive) {
                                    onHaptic()
                                    onEmojiSearchQueryChange("")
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
                        onChar = { ch ->
                            if (isEmojiSearchActive) {
                                onHaptic()
                                onEmojiSearchQueryChange(emojiSearchQuery + ch)
                            } else {
                                onChar(ch)
                            }
                        },
                        onSpace = {
                            if (isEmojiSearchActive) {
                                onHaptic()
                                onEmojiSearchQueryChange("$emojiSearchQuery ")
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
                                onCloseEmojiSearch()
                            } else {
                                onEnter()
                            }
                        },
                        onCycleLanguage = onCycleLanguage,
                        onSelectLanguage = onSelectLanguage,
                        onMoveCursor = onMoveCursor,
                        onToggleSplit = onToggleSplit,
                        onToggleFloating = onToggleFloating,
                        onToggleOneHanded = onToggleOneHanded,
                        onLightHaptic = onLightHaptic,
                        onMarkTypingActivity = {
                            typingRecorder.markActivity(SystemClock.uptimeMillis())
                        }
                    )
                }
            }
        }
    }
}
