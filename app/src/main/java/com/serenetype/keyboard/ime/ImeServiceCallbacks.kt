package com.serenetype.keyboard.ime
import com.serenetype.keyboard.data.*

import com.serenetype.keyboard.data.KeyboardConfig
import com.serenetype.keyboard.data.OneHandedMode
import com.serenetype.keyboard.data.SplitKeyboardMode
import com.serenetype.keyboard.data.SettingsRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

internal class ServiceUiActions(
    val onCycleLanguage: (Int) -> Unit,
    val onSelectLanguage: (String) -> Unit,
    val onTopAction: (String) -> Unit,
    val onHaptic: () -> Unit,
    val onPasteClip: (String) -> Unit,
    val onRemoveClip: (String) -> Unit,
    val onClearClips: () -> Unit,
    val onTogglePinClip: (String) -> Unit,
    val onRemovePinnedClip: (String) -> Unit,
    val onClearPinnedClips: () -> Unit,
    val onCandidateClick: (String) -> Unit,
    val onCandidateLongPress: (String) -> Unit,
    val onSetOneHandedMode: (OneHandedMode) -> Unit,
    val onToggleSplit: (Boolean) -> Unit,
    val onToggleFloating: () -> Unit,
)

internal fun createServiceUiActions(
    serviceScope: CoroutineScope,
    repository: SettingsRepository,
    dictionary: DictionaryEngine,
    inputProcessor: TextInputProcessor,
    clipboardHistoryManager: ClipboardHistoryManager,
    hapticHelper: HapticHelper,
    latestConfigProvider: () -> KeyboardConfig,
    onUpdateLatestConfig: (KeyboardConfig) -> Unit,
    instantActiveLangProvider: () -> String?,
    onUpdateInstantActiveLang: (String?) -> Unit,
    onClearFloatingState: () -> Unit,
    scheduleInsetsRefresh: () -> Unit,
): ServiceUiActions = ServiceUiActions(
    onCycleLanguage = { delta ->
        val cfg = latestConfigProvider()
        hapticHelper.perform(cfg)
        inputProcessor.resetSession(clearUndo = false)
        val list = cfg.enabledLanguages
        if (list.size > 1) {
            val current = instantActiveLangProvider()?.takeIf { it in list } ?: cfg.activeLanguage
            val idx = list.indexOf(current).coerceAtLeast(0)
            val next = list[(idx + delta + list.size) % list.size]
            onUpdateInstantActiveLang(next)
            onUpdateLatestConfig(cfg.copy(activeLanguage = next))
            dictionary.ensureLanguageLoadedAsync(next)
            serviceScope.launch(Dispatchers.IO) { repository.setActiveLanguage(next) }
        }
    },
    onSelectLanguage = { lang ->
        val cfg = latestConfigProvider()
        hapticHelper.perform(cfg)
        inputProcessor.resetSession(clearUndo = false)
        onUpdateInstantActiveLang(lang)
        onUpdateLatestConfig(cfg.copy(activeLanguage = lang))
        dictionary.ensureLanguageLoadedAsync(lang)
        serviceScope.launch(Dispatchers.IO) { repository.setActiveLanguage(lang) }
    },
    onTopAction = { actionId ->
        val cfg = latestConfigProvider()
        hapticHelper.perform(cfg)
        inputProcessor.onWordFinishedByExternal()
        if (actionId == "TRANSLATE") {
            inputProcessor.handleTranslateOrUndo(serviceScope, cfg)
        } else {
            inputProcessor.handleTopAction(actionId)
            when (actionId) {
                "COPY", "CUT" -> ClipFeedbackBus.emitCopy()
                "PASTE" -> ClipFeedbackBus.emitPaste()
            }
        }
    },
    onHaptic = { hapticHelper.perform(latestConfigProvider()) },
    onPasteClip = { text ->
        hapticHelper.perform(latestConfigProvider())
        inputProcessor.onPasteText(text)
        ClipFeedbackBus.emitPaste()
    },
    onRemoveClip = { text -> clipboardHistoryManager.removeClip(text) },
    onClearClips = { clipboardHistoryManager.clearAll() },
    onTogglePinClip = { text ->
        hapticHelper.perform(latestConfigProvider())
        clipboardHistoryManager.onTogglePin(text)
        serviceScope.launch { repository.togglePinnedClip(text) }
    },
    onRemovePinnedClip = { text ->
        hapticHelper.perform(latestConfigProvider())
        if (clipboardHistoryManager.onRemovePinned(text)) {
            serviceScope.launch { repository.togglePinnedClip(text) }
        }
    },
    onClearPinnedClips = {
        hapticHelper.perform(latestConfigProvider())
        clipboardHistoryManager.onClearPinned()
        serviceScope.launch { repository.clearPinnedClips() }
    },
    onCandidateClick = { cand -> inputProcessor.handleCandidateClick(cand) },
    onCandidateLongPress = { cand ->
        val cfg = latestConfigProvider()
        hapticHelper.perform(cfg)
        dictionary.rejectWord(cand, cfg.activeLanguage)
        serviceScope.launch(Dispatchers.IO) { repository.addBlacklistedWord(cand) }
        inputProcessor.refreshCandidates()
    },
    onSetOneHandedMode = { mode ->
        val cfg = latestConfigProvider()
        if (mode != OneHandedMode.OFF && cfg.floatingModeEnabled) {
            onUpdateLatestConfig(cfg.copy(floatingModeEnabled = false, oneHandedMode = mode))
            onClearFloatingState()
            scheduleInsetsRefresh()
            serviceScope.launch(Dispatchers.IO) {
                repository.setFloatingModeEnabled(false)
                repository.setOneHandedMode(mode)
            }
        } else {
            onUpdateLatestConfig(cfg.copy(oneHandedMode = mode))
            serviceScope.launch(Dispatchers.IO) { repository.setOneHandedMode(mode) }
        }
    },
    onToggleSplit = { enable ->
        val nextMode = if (enable) SplitKeyboardMode.ON else SplitKeyboardMode.OFF
        serviceScope.launch(Dispatchers.IO) { repository.setSplitKeyboardMode(nextMode) }
    },
    onToggleFloating = {
        val cfg = latestConfigProvider()
        val next = !cfg.floatingModeEnabled
        onUpdateLatestConfig(cfg.copy(floatingModeEnabled = next))
        if (!next) onClearFloatingState()
        scheduleInsetsRefresh()
        serviceScope.launch(Dispatchers.IO) { repository.setFloatingModeEnabled(next) }
    },
)
