package com.serenetype.keyboard.ime

import com.serenetype.keyboard.data.isUserStorageUnlocked

import java.util.Locale
import com.serenetype.keyboard.data.*
import android.content.res.Configuration

import android.content.Context
import android.content.Intent
import android.graphics.PixelFormat
import android.graphics.drawable.ColorDrawable
import android.os.UserManager
import android.text.InputType
import android.view.View
import android.view.Window
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputConnection
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.serenetype.keyboard.data.CandidateBarMode
import com.serenetype.keyboard.data.IncognitoMode
import com.serenetype.keyboard.data.KeyboardConfig
import com.serenetype.keyboard.input.TouchBiasStore
import com.serenetype.keyboard.ui.VoiceBridgeEvent
import com.serenetype.keyboard.ui.VoiceBridgeEvents
import com.serenetype.keyboard.ui.VoicePermissionActivity
import com.serenetype.keyboard.voice.VoiceAudioRecorder
import com.serenetype.keyboard.voice.VoiceTranscriptPostProcessor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

internal data class InputSessionFlags(
    val isPasswordField: Boolean,
    val isNoSuggestions: Boolean,
    val isAppNoPersonalized: Boolean,
    val forceNumpad: Boolean,
)

internal object ImeServiceHelpers {

    fun createServiceVoiceRecorder(
        service: SereneInputMethodService,
        serviceScope: CoroutineScope,
        dictionary: DictionaryEngine,
        latestConfigProvider: () -> KeyboardConfig,
        isNoSuggestionsProvider: () -> Boolean,
        inputConnectionProvider: () -> InputConnection?,
        onNoModelFound: () -> Unit,
    ): VoiceAudioRecorder {
        val recorder = VoiceAudioRecorder(
            context = service.applicationContext,
            onPartialText = { partial ->
                serviceScope.launch(Dispatchers.Main) {
                    inputConnectionProvider()?.setComposingText(partial, 1)
                }
            },
            onFinalSegment = { finalText ->
                serviceScope.launch(Dispatchers.Main) {
                    val ic = inputConnectionProvider() ?: return@launch
                    val cfg = latestConfigProvider()
                    val beforeText = runCatching { ic.getTextBeforeCursor(120, 0) }.getOrNull()
                    val enablePostProcess = (cfg.neuralT9Enabled || cfg.autocorrectEnabled) && !isNoSuggestionsProvider()
                    val processed = withContext(Dispatchers.Default) {
                        val priorWords = VoiceTranscriptPostProcessor.extractPriorWords(beforeText)
                        val lang = cfg.activeLanguage.lowercase(Locale.ROOT).substringBefore('-').substringBefore('_')
                        VoiceTranscriptPostProcessor.process(
                            rawText = finalText,
                            priorWords = priorWords,
                            lang = lang,
                            enableNeural = enablePostProcess,
                            bigramScore = { p, c ->
                                val userBg = dictionary.wordBigramsByLang[lang]?.get(p)?.get(c) ?: 0
                                val neuralBg = NeuralModelManager.loadedModel?.scoreBigram(p, c) ?: 0
                                userBg * 25 + neuralBg
                            },
                        )
                    }
                    val finalOut = processed.ifBlank { finalText }
                    val spaced = if (finalOut.endsWith(" ")) finalOut else "$finalOut "
                    inputConnectionProvider()?.commitText(spaced, 1)
                }
            },
            onNoModelFound = {
                serviceScope.launch(Dispatchers.Main) { onNoModelFound() }
            },
            onPermissionRequired = {
                val permIntent = Intent(service, VoicePermissionActivity::class.java).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    putExtra(VoicePermissionActivity.EXTRA_MODE, VoicePermissionActivity.MODE_PERMISSION)
                }
                runCatching { service.startActivity(permIntent) }
            },
            onFinishComposing = {
                serviceScope.launch(Dispatchers.Main) {
                    inputConnectionProvider()?.finishComposingText()
                }
            }
        )
        return recorder
    }

    fun observeVoiceBridgeEvents(
        serviceScope: CoroutineScope,
        voiceRecorder: VoiceAudioRecorder,
        latestConfigProvider: () -> KeyboardConfig,
        inputConnectionProvider: () -> InputConnection?,
    ) {
        serviceScope.launch {
            VoiceBridgeEvents.events.collect { event ->
                when (event) {
                    is VoiceBridgeEvent.PermissionResult -> {
                        if (event.granted) voiceRecorder.start(latestConfigProvider())
                    }
                    is VoiceBridgeEvent.SpeechResult -> {
                        if (event.text.isNotEmpty()) {
                            inputConnectionProvider()?.commitText("${event.text} ", 1)
                        }
                    }
                }
            }
        }
    }

    fun configureImeWindowAndDecor(
        win: Window?,
        lifecycleOwner: LifecycleOwner,
        vmStoreOwner: ViewModelStoreOwner,
        savedStateOwner: SavedStateRegistryOwner,
    ) {
        win?.let { w ->
            WindowCompat.setDecorFitsSystemWindows(w, false)
            w.setFormat(PixelFormat.TRANSLUCENT)
            w.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
            w.setBackgroundDrawable(ColorDrawable(android.graphics.Color.TRANSPARENT))
            w.decorView.let { decor ->
                decor.elevation = 0f
                decor.findViewById<View>(android.R.id.inputArea)?.apply {
                    background = null
                    elevation = 0f
                }
                decor.setViewTreeLifecycleOwner(lifecycleOwner)
                decor.setViewTreeViewModelStoreOwner(vmStoreOwner)
                decor.setViewTreeSavedStateRegistryOwner(savedStateOwner)
            }
        }
    }

    fun parseInputSessionFlags(info: EditorInfo?): InputSessionFlags {
        val inputType = info?.inputType ?: InputType.TYPE_NULL
        val inputClass = inputType and InputType.TYPE_MASK_CLASS
        val variation = inputType and InputType.TYPE_MASK_VARIATION
        val isPassword = (inputClass == InputType.TYPE_CLASS_TEXT && (
            variation == InputType.TYPE_TEXT_VARIATION_PASSWORD ||
                variation == InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD ||
                variation == InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
            )) || (inputClass == InputType.TYPE_CLASS_NUMBER && variation == InputType.TYPE_NUMBER_VARIATION_PASSWORD)
        val isNoSuggestVariation = inputClass == InputType.TYPE_CLASS_TEXT && (
            variation == InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS ||
                variation == InputType.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS ||
                variation == InputType.TYPE_TEXT_VARIATION_URI
            )
        val isAppNoPersonalized = (info?.imeOptions?.and(EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING) ?: 0) != 0
        val forceNumpad = (inputClass == InputType.TYPE_CLASS_NUMBER || inputClass == InputType.TYPE_CLASS_PHONE) && !isPassword
        return InputSessionFlags(
            isPasswordField = isPassword,
            isNoSuggestions = isPassword || isNoSuggestVariation,
            isAppNoPersonalized = isAppNoPersonalized,
            forceNumpad = forceNumpad,
        )
    }

    fun prepareSessionData(
        context: Context,
        serviceScope: CoroutineScope,
        config: KeyboardConfig,
        isIncognitoActive: Boolean,
        clipboardHistoryManager: ClipboardHistoryManager,
        dictionary: DictionaryEngine,
        touchBiasStore: TouchBiasStore,
        inputProcessor: TextInputProcessor,
    ) {
        if (!isIncognitoActive) {
            clipboardHistoryManager.captureClipboard(fromListener = false)
        }
        if (context.isUserStorageUnlocked()) {
            if (dictionary.getUserWordCount() == 0) {
                serviceScope.launch { dictionary.reloadUserData() }
            }
            touchBiasStore.reloadIfModifiedAsync(serviceScope)
        }
        inputProcessor.resetSession(clearUndo = true)
        inputProcessor.syncContextFromCursor()
        if (config.candidateBarMode == CandidateBarMode.SEPARATE || config.candidateBarMode == CandidateBarMode.INLINE) {
            inputProcessor.refreshCandidates()
        }
    }

    fun handleWindowShown(
        win: Window?,
        config: KeyboardConfig,
        lifecycleRegistry: LifecycleRegistry,
        scheduleInsetsRefresh: () -> Unit,
    ) {
        win?.let { w ->
            w.setFormat(PixelFormat.TRANSLUCENT)
            w.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
        }
        if (config.floatingModeEnabled) {
            scheduleInsetsRefresh()
        }
        if (lifecycleRegistry.currentState != Lifecycle.State.DESTROYED) {
            if (lifecycleRegistry.currentState == Lifecycle.State.CREATED) {
                lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START)
            }
            if (lifecycleRegistry.currentState != Lifecycle.State.RESUMED) {
                lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
            }
        }
    }

    fun handleWindowHidden(
        lifecycleRegistry: LifecycleRegistry,
        inputProcessor: TextInputProcessor,
        onClearFloatingDragging: () -> Unit,
    ) {
        onClearFloatingDragging()
        inputProcessor.cancelCandidateJob()
        if (lifecycleRegistry.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
        }
        if (lifecycleRegistry.currentState.isAtLeast(Lifecycle.State.STARTED)) {
            lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
        }
    }

    fun buildInstantEndChars(config: KeyboardConfig): Set<Char> {
        if (!config.textExpanderEnabled) return emptySet()
        return buildSet {
            config.textSnippets.forEach { s ->
                if (!s.requireSpace && s.trigger.isNotEmpty()) {
                    val last = s.trigger.last()
                    add(last)
                    add(last.lowercaseChar())
                }
            }
        }
    }

    fun resolveIncognito(
        mode: IncognitoMode,
        isPasswordField: Boolean,
        isAppNoPersonalized: Boolean,
    ): Boolean = when (mode) {
        IncognitoMode.ALWAYS_ON -> true
        IncognitoMode.ALWAYS_OFF -> isPasswordField
        IncognitoMode.AUTO -> isPasswordField || isAppNoPersonalized
    }

    fun isHardwareKeyboardActive(cfg: Configuration): Boolean {
        return cfg.keyboard != Configuration.KEYBOARD_NOKEYS &&
            cfg.hardKeyboardHidden == Configuration.HARDKEYBOARDHIDDEN_NO
    }

    fun handleFinishInputView(
        serviceScope: CoroutineScope,
        voiceRecorder: VoiceAudioRecorder,
        clipboardHistoryManager: ClipboardHistoryManager,
        inputProcessor: TextInputProcessor,
        dictionary: DictionaryEngine,
        touchBiasStore: TouchBiasStore,
    ) {
        voiceRecorder.stop()
        clipboardHistoryManager.dismissOneTimeSensitiveClip()
        inputProcessor.resetSession(clearUndo = true)
        dictionary.flushUserDictAsync()
        touchBiasStore.saveAsync(serviceScope)
    }
}

@Composable
internal fun SereneServiceConfigEffects(
    appContext: Context,
    config: KeyboardConfig,
    pinnedClips: List<String>,
    clipboardHistoryManager: ClipboardHistoryManager,
    dictionary: DictionaryEngine,
    resolveIncognito: (IncognitoMode) -> Boolean,
    onIncognitoResolved: (Boolean) -> Unit,
    onInstantEndCharsChanged: (Set<Char>) -> Unit,
) {
    LaunchedEffect(pinnedClips) {
        clipboardHistoryManager.updatePinnedClips(pinnedClips)
    }
    LaunchedEffect(config.sensitiveOneTimePaste) {
        clipboardHistoryManager.setSensitiveOneTimeEnabled(config.sensitiveOneTimePaste)
    }
    LaunchedEffect(config.appleEmojiFontEnabled) {
        EmojiFontManager.setEnabled(appContext, config.appleEmojiFontEnabled)
    }
    LaunchedEffect(config.neuralT9Enabled) {
        NeuralModelManager.setEnabled(appContext, config.neuralT9Enabled)
    }
    LaunchedEffect(config.disabledExtendedDicts) {
        dictionary.syncDisabledExtendedLangs(config.disabledExtendedDicts)
    }
    LaunchedEffect(config.wordBlacklist) {
        dictionary.syncBlacklist(config.wordBlacklist)
    }
    LaunchedEffect(config.incognitoMode) {
        val incog = resolveIncognito(config.incognitoMode)
        onIncognitoResolved(incog)
        clipboardHistoryManager.setIncognito(incog)
    }
    LaunchedEffect(config.textExpanderEnabled, config.textSnippets) {
        onInstantEndCharsChanged(ImeServiceHelpers.buildInstantEndChars(config))
    }
}
