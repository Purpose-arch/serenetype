package com.serenetype.keyboard.ime
import com.serenetype.keyboard.data.*

import android.content.res.Configuration
import android.inputmethodservice.InputMethodService
import android.os.Build
import android.os.Bundle
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InlineSuggestionsRequest
import android.view.inputmethod.InlineSuggestionsResponse
import android.view.inputmethod.InputMethodManager
import androidx.annotation.RequiresApi
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.serenetype.keyboard.R
import com.serenetype.keyboard.gesture.GlidePoint
import com.serenetype.keyboard.gesture.KeyGeometry
import com.serenetype.keyboard.input.TouchBiasStore
import com.serenetype.keyboard.theme.KeyboardThemeEngine
import com.serenetype.keyboard.voice.VoiceAudioRecorder
import java.io.File
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class SereneInputMethodService : InputMethodService(),
    LifecycleOwner,
    ViewModelStoreOwner,
    SavedStateRegistryOwner {

    private var uiState by mutableStateOf(ServiceImeUiState())
    private var showVoiceNoModelPrompt: Boolean
        get() = uiState.showVoiceNoModelPrompt
        set(value) { if (uiState.showVoiceNoModelPrompt != value) uiState = uiState.copy(showVoiceNoModelPrompt = value) }
    private var instantActiveLanguage: String?
        get() = uiState.instantActiveLanguage
        set(value) { if (uiState.instantActiveLanguage != value) uiState = uiState.copy(instantActiveLanguage = value) }
    private var currentCandidates: List<String>
        get() = uiState.currentCandidates
        set(value) { if (uiState.currentCandidates != value) uiState = uiState.copy(currentCandidates = value) }
    private var isIncognitoActive: Boolean
        get() = uiState.isIncognitoActive
        set(value) { if (uiState.isIncognitoActive != value) uiState = uiState.copy(isIncognitoActive = value) }
    private var forceNumpad: Boolean
        get() = uiState.forceNumpad
        set(value) { if (uiState.forceNumpad != value) uiState = uiState.copy(forceNumpad = value) }
    private var isHardwareKeyboardConnected: Boolean
        get() = uiState.isHardwareKeyboardConnected
        set(value) { if (uiState.isHardwareKeyboardConnected != value) uiState = uiState.copy(isHardwareKeyboardConnected = value) }
    private var isImeWindowVisible: Boolean
        get() = uiState.isImeWindowVisible
        set(value) { if (uiState.isImeWindowVisible != value) uiState = uiState.copy(isImeWindowVisible = value) }
    private var inlineAutofillChips: List<InlineAutofillChip>
        get() = uiState.inlineAutofillChips
        set(value) { if (uiState.inlineAutofillChips != value) uiState = uiState.copy(inlineAutofillChips = value) }

    private val lifecycleRegistry = LifecycleRegistry(this)
    private val store = ViewModelStore()
    private val savedStateRegistryController = SavedStateRegistryController.create(this)
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private lateinit var hapticHelper: HapticHelper
    private lateinit var repository: SettingsRepository
    private lateinit var dictionary: DictionaryEngine
    private lateinit var touchBiasStore: TouchBiasStore
    private lateinit var clipboardHistoryManager: ClipboardHistoryManager
    private lateinit var inputProcessor: TextInputProcessor
    private lateinit var voiceRecorder: VoiceAudioRecorder

    private var shiftState by mutableIntStateOf(0)
    private var lastShiftTap = 0L
    private var latestConfig = KeyboardConfig()
    private var inputSessionId by mutableIntStateOf(0)
    private var instantEndChars: Set<Char> = emptySet()

    private var isPasswordField = false
    private var isNoSuggestions = false
    private var isAppNoPersonalized = false
    private var hasActiveSelection = false
    private var floatingCardBounds: android.graphics.Rect? = null
    private var isFloatingDragging: Boolean = false
    private val refreshInsetsRunnable = Runnable {
        window?.window?.decorView?.requestLayout()
    }

    private fun scheduleInsetsRefresh() {
        val decor = window?.window?.decorView ?: return
        decor.removeCallbacks(refreshInsetsRunnable)
        decor.post(refreshInsetsRunnable)
    }
    private fun resolveIncognito(mode: IncognitoMode): Boolean = ImeServiceHelpers.resolveIncognito(mode, isPasswordField, isAppNoPersonalized)

    override val lifecycle: Lifecycle get() = lifecycleRegistry
    override val viewModelStore: ViewModelStore get() = store
    override val savedStateRegistry: SavedStateRegistry get() = savedStateRegistryController.savedStateRegistry

    private fun isHardwareKeyboardActive(cfg: Configuration): Boolean = ImeServiceHelpers.isHardwareKeyboardActive(cfg)

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        isHardwareKeyboardConnected = isHardwareKeyboardActive(newConfig)
        if (latestConfig.floatingModeEnabled) {
            scheduleInsetsRefresh()
        }
    }

    override fun onEvaluateInputViewShown(): Boolean {
        if (isHardwareKeyboardConnected && latestConfig.showSoftOnHardwareKeyboard) {
            return true
        }
        return super.onEvaluateInputViewShown()
    }

    override fun onCreate() {
        setTheme(R.style.Theme_SereneType_Ime)
        super.onCreate()
        savedStateRegistryController.performRestore(null)
        isHardwareKeyboardConnected = isHardwareKeyboardActive(resources.configuration)
        lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_CREATE)

        repository = SettingsRepository(applicationContext)
        dictionary = DictionaryEngine.getInstance(applicationContext)
        hapticHelper = HapticHelper(applicationContext)
        val deCtx = applicationContext.createDeviceProtectedStorageContext()
        touchBiasStore = TouchBiasStore(File(deCtx.filesDir, "touch_bias.json"))
        clipboardHistoryManager = ClipboardHistoryManager(applicationContext, serviceScope).apply { init() }

        inputProcessor = TextInputProcessor(
            scope = serviceScope,
            dictionary = dictionary,
            touchBiasStore = touchBiasStore,
            hapticHelper = hapticHelper,
            clipboardHistoryManager = clipboardHistoryManager,
            icProvider = { currentInputConnection },
            editorInfoProvider = { currentInputEditorInfo },
            configProvider = { latestConfig },
            isPasswordProvider = { isPasswordField },
            isNoSuggestionsProvider = { isNoSuggestions },
            isIncognitoProvider = { isIncognitoActive },
            hasSelectionProvider = { hasActiveSelection },
            onClearSelection = { hasActiveSelection = false },
            shiftStateProvider = { shiftState },
            onShiftStateChange = { shiftState = it },
            onCandidatesChanged = { currentCandidates = it },
            instantEndCharsProvider = { instantEndChars }
        )

        serviceScope.launch {
            val cfg = kotlinx.coroutines.withContext(Dispatchers.IO) { repository.configFlow.first() }
            latestConfig = cfg
            dictionary.syncDisabledExtendedLangs(cfg.disabledExtendedDicts)
            dictionary.syncBlacklist(cfg.wordBlacklist)
            isIncognitoActive = resolveIncognito(cfg.incognitoMode)
            clipboardHistoryManager.setIncognito(isIncognitoActive)
            launch(Dispatchers.IO) { dictionary.ensureLoaded(cfg.enabledLanguages) }
            launch(Dispatchers.IO) { EmojiFontManager.ensureLoaded(applicationContext, cfg.appleEmojiFontEnabled) }
            launch(Dispatchers.IO) { NeuralModelManager.ensureLoaded(applicationContext, cfg.neuralT9Enabled) }
        }

        voiceRecorder = ImeServiceHelpers.createServiceVoiceRecorder(
            service = this,
            serviceScope = serviceScope,
            dictionary = dictionary,
            latestConfigProvider = { latestConfig },
            isNoSuggestionsProvider = { isNoSuggestions },
            inputConnectionProvider = { currentInputConnection },
            onNoModelFound = { showVoiceNoModelPrompt = true },
        )
        ImeServiceHelpers.observeVoiceBridgeEvents(
            serviceScope = serviceScope,
            voiceRecorder = voiceRecorder,
            latestConfigProvider = { latestConfig },
            inputConnectionProvider = { currentInputConnection },
        )
        serviceScope.launch { touchBiasStore.loadAsync() }
    }

    override fun onCreateInputView(): View {
        ImeServiceHelpers.configureImeWindowAndDecor(
            win = window?.window,
            lifecycleOwner = this,
            vmStoreOwner = this,
            savedStateOwner = this,
        )
        return ComposeView(this).apply {
            setBackgroundColor(android.graphics.Color.TRANSPARENT)
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setViewTreeLifecycleOwner(this@SereneInputMethodService)
            setViewTreeViewModelStoreOwner(this@SereneInputMethodService)
            setViewTreeSavedStateRegistryOwner(this@SereneInputMethodService)

            setContent {
                val storedConfig by repository.configFlow.collectAsState(initial = latestConfig)
                val defaultRecentEmojis = remember { KeyboardConfig().recentEmojis }
                val recentEmojis by repository.recentEmojisFlow.collectAsState(initial = defaultRecentEmojis)
                val pinnedClips by repository.pinnedClipsFlow.collectAsState(initial = emptyList())
                val voiceEngineState by voiceRecorder.state.collectAsState()
                val emojiFontFamily by EmojiFontManager.fontFamilyFlow.collectAsState()
                val activeLang = instantActiveLanguage?.takeIf { it in storedConfig.enabledLanguages } ?: storedConfig.activeLanguage
                val config = remember(storedConfig, activeLang) {
                    if (storedConfig.activeLanguage == activeLang) storedConfig else storedConfig.copy(activeLanguage = activeLang)
                }
                SideEffect {
                    latestConfig = config
                    val isLandscape = resources.configuration.orientation == Configuration.ORIENTATION_LANDSCAPE
                    val biasProfile = when {
                        config.oneHandedMode != OneHandedMode.OFF -> com.serenetype.keyboard.input.TouchBiasProfile.ONE_HANDED
                        isLandscape -> com.serenetype.keyboard.input.TouchBiasProfile.LANDSCAPE
                        else -> com.serenetype.keyboard.input.TouchBiasProfile.PORTRAIT
                    }
                    touchBiasStore.setActiveProfile(biasProfile)
                }
                LaunchedEffect(config.floatingModeEnabled) {
                    if (!config.floatingModeEnabled) {
                        isFloatingDragging = false
                        floatingCardBounds = null
                    }
                    scheduleInsetsRefresh()
                }
                SereneServiceConfigEffects(
                    appContext = applicationContext,
                    config = config,
                    pinnedClips = pinnedClips,
                    clipboardHistoryManager = clipboardHistoryManager,
                    dictionary = dictionary,
                    resolveIncognito = ::resolveIncognito,
                    onIncognitoResolved = { isIncognitoActive = it },
                    onInstantEndCharsChanged = { instantEndChars = it },
                )
                val isDark = isSystemInDarkTheme()
                val palette = remember(
                    config.themeMode,
                    config.themeBrightnessMode,
                    config.activeCustomThemeId,
                    config.customThemes,
                    config.glassSpecularRim,
                    config.borderGlassStretchEnabled,
                    config.borderGlassIntensity,
                    config.keyOpacity,
                    config.cardBackdropType,
                    isDark
                ) {
                    KeyboardThemeEngine.resolve(applicationContext, config, isDark)
                }

                LaunchedEffect(palette.trayBackground) {
                    window?.window?.let { w ->
                        WindowCompat.getInsetsController(w, w.decorView).isAppearanceLightNavigationBars =
                            palette.trayBackground.luminance() > 0.5f
                    }
                }

                val onCharWithPosCb = remember { { ch: String, tx: Float?, ty: Float? -> inputProcessor.handleCharInput(ch, tx, ty) } }
                val onCharCb = remember { { ch: String -> inputProcessor.handleCharInput(ch, null, null) } }
                val onTouchSampleCb = remember {
                    { ch: Char, dx: Float, dy: Float, keyW: Float, keyH: Float ->
                        if (!isPasswordField && !isIncognitoActive) touchBiasStore.record(ch, dx, dy, keyW, keyH)
                    }
                }
                val onGeometryUpdateCb = remember {
                    { centers: Map<Char, Pair<Float, Float>>, avgW: Float ->
                        inputProcessor.updateGeometry(centers, avgW)
                        val avgH = latestConfig.keyHeightDp * resources.displayMetrics.density
                        touchBiasStore.setCurrentKeySize(avgW, avgH)
                    }
                }
                val nextCharPriorsProvider = remember { { inputProcessor.getNextCharPriors() } }
                val touchBiasXProvider = remember { { ch: Char -> touchBiasStore.getX(ch) } }
                val touchBiasYProvider = remember { { ch: Char -> touchBiasStore.getY(ch) } }
                val onEmojiCb = remember {
                    { emoji: String ->
                        hapticHelper.perform(latestConfig)
                        inputProcessor.onWordFinishedByExternal(commitEmoji = emoji)
                        serviceScope.launch { repository.recordRecentEmoji(emoji) }
                        Unit
                    }
                }
                val onBackspaceCb = remember { { inputProcessor.handleBackspace() } }
                val onDeleteWordCb = remember { { inputProcessor.handleDeleteWord() } }
                val onSwipeDeleteStartCb = remember { { inputProcessor.startSwipeWordDelete() } }
                val onSwipeDeleteStepCb = remember { { hapticHelper.perform(latestConfig, isLightTick = true); inputProcessor.swipeDeleteWordStep() } }
                val onSwipeRestoreStepCb = remember { { hapticHelper.perform(latestConfig, isLightTick = true); inputProcessor.swipeRestoreWordStep() } }
                val onSpaceCb = remember { { inputProcessor.handleSpaceInput() } }
                val onMoveCursorCb = remember { { delta: Int -> inputProcessor.moveCursor(delta) } }
                val onHideKeyboardCb = remember { { requestHideSelf(0) } }
                val onLightHapticCb = remember { { hapticHelper.perform(latestConfig, isLightTick = true) } }
                val onPasteSensitiveClipCb = remember {
                    { text: String ->
                        hapticHelper.perform(latestConfig)
                        inputProcessor.onPasteText(text, isSensitive = true)
                        clipboardHistoryManager.dismissOneTimeSensitiveClip()
                    }
                }
                val onDismissSensitiveClipCb = remember { { clipboardHistoryManager.dismissOneTimeSensitiveClip() } }
                val onEnterCb = remember {
                    {
                        hapticHelper.perform(latestConfig)
                        inputProcessor.commitBeforeEnter()
                        inputProcessor.handleEnterAction()
                    }
                }
                val onShiftTapCb = remember {
                    {
                        hapticHelper.perform(latestConfig)
                        if (inputProcessor.tryCycleSelectedCase()) {
                            return@remember
                        }
                        val now = android.os.SystemClock.uptimeMillis()
                        shiftState = computeNextShiftState(shiftState, now, lastShiftTap)
                        lastShiftTap = now
                    }
                }
                val uiActions = remember {
                    createServiceUiActions(
                        serviceScope = serviceScope,
                        repository = repository,
                        dictionary = dictionary,
                        inputProcessor = inputProcessor,
                        clipboardHistoryManager = clipboardHistoryManager,
                        hapticHelper = hapticHelper,
                        latestConfigProvider = { latestConfig },
                        onUpdateLatestConfig = { latestConfig = it },
                        instantActiveLangProvider = { instantActiveLanguage },
                        onUpdateInstantActiveLang = { instantActiveLanguage = it },
                        onClearFloatingState = { isFloatingDragging = false; floatingCardBounds = null },
                        scheduleInsetsRefresh = ::scheduleInsetsRefresh,
                    )
                }
                val voiceActions = remember {
                    createServiceVoiceAndNavActions(
                        context = this@SereneInputMethodService,
                        voiceRecorder = voiceRecorder,
                        latestConfigProvider = { latestConfig },
                        immProvider = { getSystemService(INPUT_METHOD_SERVICE) as? InputMethodManager },
                        windowTokenProvider = { window?.window?.attributes?.token },
                        onShowNoModelPromptChange = { showVoiceNoModelPrompt = it },
                    )
                }

                KeyboardUI(
                    inputSessionId = inputSessionId,
                    isImeVisible = isImeWindowVisible,
                    config = config,
                    palette = palette,
                    shiftState = shiftState,
                    isIncognito = isIncognitoActive,
                    oneTimeSensitiveClip = clipboardHistoryManager.oneTimeSensitiveClip,
                    clipboardHistory = clipboardHistoryManager.history,
                    pinnedClips = pinnedClips,
                    candidates = currentCandidates,
                    recentEmojis = recentEmojis,
                    emojiFontFamily = emojiFontFamily,
                    nextCharPriorsProvider = nextCharPriorsProvider,
                    touchBiasXProvider = touchBiasXProvider,
                    touchBiasYProvider = touchBiasYProvider,
                    onTouchSample = onTouchSampleCb,
                    onKeyGeometryUpdate = onGeometryUpdateCb,
                    onCharWithPos = onCharWithPosCb,
                    onChar = onCharCb,
                    onEmoji = onEmojiCb,
                    onBackspace = onBackspaceCb,
                    onDeleteWord = onDeleteWordCb,
                    onSwipeDeleteStart = onSwipeDeleteStartCb,
                    onSwipeDeleteStep = onSwipeDeleteStepCb,
                    onSwipeRestoreStep = onSwipeRestoreStepCb,
                    onSpace = onSpaceCb,
                    onEnter = onEnterCb,
                    onMoveCursor = onMoveCursorCb,
                    onHideKeyboard = onHideKeyboardCb,
                    onShiftTap = onShiftTapCb,
                    onCycleLanguage = uiActions.onCycleLanguage,
                    onSelectLanguage = uiActions.onSelectLanguage,
                    onTopAction = uiActions.onTopAction,
                    onHaptic = uiActions.onHaptic,
                    onLightHaptic = onLightHapticCb,
                    onPasteSensitiveClip = onPasteSensitiveClipCb,
                    onDismissSensitiveClip = onDismissSensitiveClipCb,
                    onPasteClip = uiActions.onPasteClip,
                    onRemoveClip = uiActions.onRemoveClip,
                    onClearClips = uiActions.onClearClips,
                    onTogglePinClip = uiActions.onTogglePinClip,
                    onRemovePinnedClip = uiActions.onRemovePinnedClip,
                    onClearPinnedClips = uiActions.onClearPinnedClips,
                    onCandidateClick = uiActions.onCandidateClick,
                    onCandidateLongPress = uiActions.onCandidateLongPress,
                    inlineAutofillChips = inlineAutofillChips,
                    forceNumpad = forceNumpad,
                    onTextEditCommand = remember {
                        { cmd, sel ->
                            hapticHelper.perform(latestConfig)
                            inputProcessor.handleTextEditCommand(cmd, sel)
                        }
                    },
                    glideAvailable = com.serenetype.keyboard.BuildConfig.HAS_BUNDLED_GLIDE,
                    onGlideSwipe = remember {
                        { pts: List<GlidePoint>, geom: Map<Char, KeyGeometry>, avgW: Float ->
                            inputProcessor.handleGlideSwipe(pts, geom, avgW)
                        }
                    },
                    onSetOneHandedMode = uiActions.onSetOneHandedMode,
                    onToggleSplit = uiActions.onToggleSplit,
                    onToggleFloating = uiActions.onToggleFloating,
                    onFloatingDraggingChanged = remember {
                        { dragging ->
                            if (isFloatingDragging != dragging) {
                                isFloatingDragging = dragging
                                scheduleInsetsRefresh()
                            }
                        }
                    },
                    onUpdateFloatingPosition = remember {
                        { ox, oy ->
                            serviceScope.launch(Dispatchers.IO) { repository.setFloatingPosition(ox, oy) }
                        }
                    },
                    onFloatingCardBoundsChanged = remember {
                        { rect ->
                            val androidRect = rect?.let {
                                android.graphics.Rect(
                                    it.left.roundToInt(),
                                    it.top.roundToInt(),
                                    it.right.roundToInt(),
                                    it.bottom.roundToInt(),
                                )
                            }
                            if (floatingCardBounds != androidRect) {
                                floatingCardBounds = androidRect
                                scheduleInsetsRefresh()
                            }
                        }
                    },
                    voiceEngineState = voiceEngineState,
                    showVoiceNoModelPrompt = showVoiceNoModelPrompt,
                    onTriggerVoiceInput = voiceActions.onTriggerVoiceInput,
                    onStopVoiceDictation = voiceActions.onStopVoiceDictation,
                    onDismissVoiceNoModel = voiceActions.onDismissVoiceNoModel,
                    onOpenVoiceModelSettings = voiceActions.onOpenVoiceModelSettings,
                    onUseExternalVoice = voiceActions.onUseExternalVoice,
                    onOpenSettings = voiceActions.onOpenSettings,
                )
            }
        }
    }

    override fun onStartInputView(info: EditorInfo?, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        isImeWindowVisible = true
        ImeInsetsAndLifecycle.applyBackgroundBlurIfSupported(
            win = window?.window,
            config = latestConfig,
            density = resources.displayMetrics.density
        )
        ImeInsetsAndLifecycle.advanceLifecycleOnStartInputView(lifecycleRegistry)
        val flags = ImeServiceHelpers.parseInputSessionFlags(info)
        isPasswordField = flags.isPasswordField
        isNoSuggestions = flags.isNoSuggestions
        isAppNoPersonalized = flags.isAppNoPersonalized
        isIncognitoActive = resolveIncognito(latestConfig.incognitoMode)
        clipboardHistoryManager.setIncognito(isIncognitoActive)
        if (!restarting) inputSessionId++
        forceNumpad = flags.forceNumpad
        inlineAutofillChips = emptyList()
        hasActiveSelection = false
        ImeServiceHelpers.prepareSessionData(
            context = applicationContext,
            serviceScope = serviceScope,
            config = latestConfig,
            isIncognitoActive = isIncognitoActive,
            clipboardHistoryManager = clipboardHistoryManager,
            dictionary = dictionary,
            touchBiasStore = touchBiasStore,
            inputProcessor = inputProcessor,
        )
        shiftState = if (!isPasswordField && latestConfig.autoCap && inputProcessor.shouldAutoCap()) 1 else 0
    }

    override fun onUpdateSelection(
        oldSelStart: Int,
        oldSelEnd: Int,
        newSelStart: Int,
        newSelEnd: Int,
        candidatesStart: Int,
        candidatesEnd: Int
    ) {
        super.onUpdateSelection(oldSelStart, oldSelEnd, newSelStart, newSelEnd, candidatesStart, candidatesEnd)
        val hasSelection = newSelStart != newSelEnd
        hasActiveSelection = hasSelection
        if (hasSelection || inputProcessor.isExternalSelectionMove(newSelStart, newSelEnd)) {
            inputProcessor.onExternalSelectionMoved(newSelStart, newSelEnd)
        } else if (newSelStart == 0 && newSelEnd == 0 && !isPasswordField && latestConfig.autoCap && shiftState == 0) {
            if (inputProcessor.shouldAutoCap()) {
                shiftState = 1
            }
        }
    }

    override fun onWindowShown() {
        super.onWindowShown()
        isImeWindowVisible = true
        ImeServiceHelpers.handleWindowShown(
            win = window?.window,
            config = latestConfig,
            lifecycleRegistry = lifecycleRegistry,
            scheduleInsetsRefresh = ::scheduleInsetsRefresh,
        )
    }

    override fun onWindowHidden() {
        super.onWindowHidden()
        isImeWindowVisible = false
        ImeServiceHelpers.handleWindowHidden(
            lifecycleRegistry = lifecycleRegistry,
            inputProcessor = inputProcessor,
            onClearFloatingDragging = { isFloatingDragging = false },
        )
    }

    override fun onFinishInputView(finishingInput: Boolean) {
        super.onFinishInputView(finishingInput)
        isImeWindowVisible = false
        showVoiceNoModelPrompt = false
        forceNumpad = false
        inlineAutofillChips = emptyList()
        hasActiveSelection = false
        ImeServiceHelpers.handleFinishInputView(serviceScope, voiceRecorder, clipboardHistoryManager, inputProcessor, dictionary, touchBiasStore)
    }

    @RequiresApi(Build.VERSION_CODES.R)
    override fun onCreateInlineSuggestionsRequest(uiExtras: Bundle): InlineSuggestionsRequest? {
        if (!latestConfig.inlineAutofillEnabled || isPasswordField) return null
        return InlineSuggestionsBridge.buildRequest(this)
    }

    @RequiresApi(Build.VERSION_CODES.R)
    override fun onInlineSuggestionsResponse(response: InlineSuggestionsResponse): Boolean {
        if (!latestConfig.inlineAutofillEnabled) {
            inlineAutofillChips = emptyList()
            return false
        }
        return InlineSuggestionsBridge.inflateResponse(
            context = this,
            response = response,
            executor = mainExecutor,
            sessionGen = inputSessionId,
            currentSessionProvider = { inputSessionId },
            onChipsUpdated = { inlineAutofillChips = it }
        )
    }

    override fun onComputeInsets(outInsets: Insets) {
        super.onComputeInsets(outInsets)
        if (latestConfig.floatingModeEnabled) {
            ImeInsetsAndLifecycle.computeFloatingInsets(
                outInsets = outInsets,
                decorHeight = window?.window?.decorView?.height ?: 0,
                floatingCardBounds = floatingCardBounds,
                isFloatingDragging = isFloatingDragging
            )
        }
    }

    @Suppress("DEPRECATION")
    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (ImeInsetsAndLifecycle.shouldTrimImeCaches(level, isInputViewShown)) {
            currentCandidates = emptyList()
            inlineAutofillChips = emptyList()
            inputProcessor.clearCandidates()
            dictionary.trimMemory(latestConfig.enabledLanguages.toSet())
        }
    }

    override fun onDestroy() {
        voiceRecorder.release()
        window?.window?.decorView?.removeCallbacks(refreshInsetsRunnable)
        clipboardHistoryManager.destroy()
        if (lifecycleRegistry.currentState.isAtLeast(Lifecycle.State.CREATED)) lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
        store.clear()
        serviceScope.cancel()
        hapticHelper.close()
        super.onDestroy()
    }
}
