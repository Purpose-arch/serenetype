package com.serenetype.keyboard.ime

import android.content.ComponentCallbacks2
import android.content.res.Configuration
import android.graphics.PixelFormat
import android.os.Build
import android.os.Bundle
import android.util.Size
import android.view.inputmethod.InlineSuggestionsRequest
import android.view.inputmethod.InlineSuggestionsResponse
import android.widget.inline.InlinePresentationSpec
import androidx.annotation.RequiresApi
import android.graphics.drawable.ColorDrawable
import android.inputmethodservice.InputMethodService
import android.os.UserManager
import android.text.InputType
import android.view.View
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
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
import androidx.compose.ui.graphics.toArgb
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
import com.serenetype.keyboard.data.CandidateBarMode
import com.serenetype.keyboard.data.DictionaryEngine
import com.serenetype.keyboard.data.EmojiFontManager
import com.serenetype.keyboard.data.NeuralModelManager
import com.serenetype.keyboard.data.IncognitoMode
import com.serenetype.keyboard.data.KeyboardConfig
import com.serenetype.keyboard.data.OneHandedMode
import com.serenetype.keyboard.data.SettingsRepository
import com.serenetype.keyboard.gesture.GlidePoint
import com.serenetype.keyboard.gesture.KeyGeometry
import com.serenetype.keyboard.input.TouchBiasStore
import android.content.Intent
import android.view.inputmethod.InputMethodManager
import android.widget.Toast
import com.serenetype.keyboard.plugins.PluginManager
import com.serenetype.keyboard.ui.MainActivity
import com.serenetype.keyboard.data.SplitKeyboardMode
import com.serenetype.keyboard.theme.KeyboardThemeEngine
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.io.File

class SereneInputMethodService : InputMethodService(),
    LifecycleOwner,
    ViewModelStoreOwner,
    SavedStateRegistryOwner {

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

    private var shiftState by mutableIntStateOf(0)
    private var lastShiftTap = 0L
    private var latestConfig = KeyboardConfig()
    private var inputSessionId by mutableIntStateOf(0)
    private var instantActiveLanguage by mutableStateOf<String?>(null)
    private var currentCandidates by mutableStateOf<List<String>>(emptyList())
    private var instantEndChars: Set<Char> = emptySet()

    private var isPasswordField = false
    private var isNoSuggestions = false
    private var isAppNoPersonalized = false
    private var isIncognitoActive by mutableStateOf(false)
    private var hasActiveSelection = false
    private var forceNumpad by mutableStateOf(false)
    private var isHardwareKeyboardConnected by mutableStateOf(false)
    private var inlineAutofillChips by mutableStateOf<List<InlineAutofillChip>>(emptyList())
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
    private fun resolveIncognito(mode: IncognitoMode): Boolean = when (mode) {
        IncognitoMode.ALWAYS_ON -> true
        IncognitoMode.ALWAYS_OFF -> isPasswordField
        IncognitoMode.AUTO -> isPasswordField || isAppNoPersonalized
    }

    override val lifecycle: Lifecycle get() = lifecycleRegistry
    override val viewModelStore: ViewModelStore get() = store
    override val savedStateRegistry: SavedStateRegistry get() = savedStateRegistryController.savedStateRegistry

    private fun isHardwareKeyboardActive(cfg: Configuration): Boolean {
        return cfg.keyboard != Configuration.KEYBOARD_NOKEYS &&
            cfg.hardKeyboardHidden == Configuration.HARDKEYBOARDHIDDEN_NO
    }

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

        serviceScope.launch { touchBiasStore.loadAsync() }
    }

    override fun onCreateInputView(): View {
        window?.window?.let { w ->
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
                decor.setViewTreeLifecycleOwner(this@SereneInputMethodService)
                decor.setViewTreeViewModelStoreOwner(this@SereneInputMethodService)
                decor.setViewTreeSavedStateRegistryOwner(this@SereneInputMethodService)
            }
        }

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
                val emojiFontFamily by EmojiFontManager.fontFamilyFlow.collectAsState()
                val pluginManager = remember { PluginManager.getInstance(applicationContext) }
                val pluginStates by pluginManager.states.collectAsState()
                val isGlideAvailable = remember(pluginStates) { pluginManager.isGlideAvailable() }
                val activeLang = instantActiveLanguage?.takeIf { it in storedConfig.enabledLanguages } ?: storedConfig.activeLanguage
                val config = remember(storedConfig, activeLang) {
                    if (storedConfig.activeLanguage == activeLang) storedConfig else storedConfig.copy(activeLanguage = activeLang)
                }
                SideEffect {
                    latestConfig = config
                }
                LaunchedEffect(config.floatingModeEnabled) {
                    if (!config.floatingModeEnabled) {
                        isFloatingDragging = false
                        floatingCardBounds = null
                    }
                    scheduleInsetsRefresh()
                }
                LaunchedEffect(pinnedClips) {
                    clipboardHistoryManager.updatePinnedClips(pinnedClips)
                }
                LaunchedEffect(config.sensitiveOneTimePaste) {
                    clipboardHistoryManager.setSensitiveOneTimeEnabled(config.sensitiveOneTimePaste)
                }
                LaunchedEffect(config.appleEmojiFontEnabled) {
                    EmojiFontManager.setEnabled(applicationContext, config.appleEmojiFontEnabled)
                }
                LaunchedEffect(config.neuralT9Enabled) {
                    NeuralModelManager.setEnabled(applicationContext, config.neuralT9Enabled)
                }
                LaunchedEffect(config.disabledExtendedDicts) {
                    dictionary.syncDisabledExtendedLangs(config.disabledExtendedDicts)
                }
                LaunchedEffect(config.wordBlacklist) {
                    dictionary.syncBlacklist(config.wordBlacklist)
                }
                LaunchedEffect(config.incognitoMode) {
                    isIncognitoActive = resolveIncognito(config.incognitoMode)
                    clipboardHistoryManager.setIncognito(isIncognitoActive)
                }
                LaunchedEffect(config.textExpanderEnabled, config.textSnippets) {
                    instantEndChars = if (config.textExpanderEnabled) {
                        buildSet {
                            config.textSnippets.forEach { s ->
                                if (!s.requireSpace && s.trigger.isNotEmpty()) {
                                    val last = s.trigger.last()
                                    add(last)
                                    add(last.lowercaseChar())
                                }
                            }
                        }
                    } else emptySet()
                }

                val isDark = isSystemInDarkTheme()
                val palette = remember(
                    config.themeMode,
                    config.themeBrightnessMode,
                    config.activeCustomThemeId,
                    config.customThemes,
                    config.glassSpecularRim,
                    config.realLiquidGlassEnabled,
                    config.liquidGlassTransparency,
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
                        shiftState = when {
                            shiftState == 1 && now - lastShiftTap < 350 -> 2
                            shiftState == 2 -> 0
                            shiftState == 1 -> 0
                            else -> 1
                        }
                        lastShiftTap = now
                    }
                }
                val onCycleLangCb = remember {
                    { delta: Int ->
                        hapticHelper.perform(latestConfig)
                        inputProcessor.resetSession(clearUndo = false)
                        val list = latestConfig.enabledLanguages
                        if (list.size > 1) {
                            val current = instantActiveLanguage?.takeIf { it in list } ?: latestConfig.activeLanguage
                            val idx = list.indexOf(current).coerceAtLeast(0)
                            val next = list[(idx + delta + list.size) % list.size]
                            instantActiveLanguage = next
                            latestConfig = latestConfig.copy(activeLanguage = next)
                            dictionary.ensureLanguageLoadedAsync(next)
                            serviceScope.launch(Dispatchers.IO) { repository.setActiveLanguage(next) }
                        }
                    }
                }
                val onSelectLangCb = remember {
                    { lang: String ->
                        hapticHelper.perform(latestConfig)
                        inputProcessor.resetSession(clearUndo = false)
                        instantActiveLanguage = lang
                        latestConfig = latestConfig.copy(activeLanguage = lang)
                        dictionary.ensureLanguageLoadedAsync(lang)
                        serviceScope.launch(Dispatchers.IO) { repository.setActiveLanguage(lang) }
                        Unit
                    }
                }
                val onTopActionCb = remember {
                    { actionId: String ->
                        hapticHelper.perform(latestConfig)
                        inputProcessor.onWordFinishedByExternal()
                        inputProcessor.handleTopAction(actionId)
                    }
                }
                val onHapticCb = remember { { hapticHelper.perform(latestConfig) } }
                val onPasteClipCb = remember {
                    { text: String ->
                        hapticHelper.perform(latestConfig)
                        inputProcessor.onPasteText(text)
                    }
                }
                val onRemoveClipCb = remember { { text: String -> clipboardHistoryManager.removeClip(text) } }
                val onClearClipsCb = remember { { clipboardHistoryManager.clearAll() } }
                val onTogglePinClipCb = remember {
                    { text: String ->
                        hapticHelper.perform(latestConfig)
                        clipboardHistoryManager.onTogglePin(text)
                        serviceScope.launch { repository.togglePinnedClip(text) }
                        Unit
                    }
                }
                val onRemovePinnedClipCb = remember {
                    { text: String ->
                        hapticHelper.perform(latestConfig)
                        if (clipboardHistoryManager.onRemovePinned(text)) {
                            serviceScope.launch { repository.togglePinnedClip(text) }
                        }
                        Unit
                    }
                }
                val onClearPinnedClipsCb = remember {
                    {
                        hapticHelper.perform(latestConfig)
                        clipboardHistoryManager.onClearPinned()
                        serviceScope.launch { repository.clearPinnedClips() }
                        Unit
                    }
                }
                val onCandidateClickCb = remember { { cand: String -> inputProcessor.handleCandidateClick(cand) } }
                val onCandidateLongPressCb = remember {
                    { cand: String ->
                        hapticHelper.perform(latestConfig)
                        dictionary.rejectWord(cand, latestConfig.activeLanguage)
                        serviceScope.launch(Dispatchers.IO) { repository.addBlacklistedWord(cand) }
                        inputProcessor.refreshCandidates()
                    }
                }

                KeyboardUI(
                    inputSessionId = inputSessionId,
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
                    onCycleLanguage = onCycleLangCb,
                    onSelectLanguage = onSelectLangCb,
                    onTopAction = onTopActionCb,
                    onHaptic = onHapticCb,
                    onLightHaptic = onLightHapticCb,
                    onPasteSensitiveClip = onPasteSensitiveClipCb,
                    onDismissSensitiveClip = onDismissSensitiveClipCb,
                    onPasteClip = onPasteClipCb,
                    onRemoveClip = onRemoveClipCb,
                    onClearClips = onClearClipsCb,
                    onTogglePinClip = onTogglePinClipCb,
                    onRemovePinnedClip = onRemovePinnedClipCb,
                    onClearPinnedClips = onClearPinnedClipsCb,
                    onCandidateClick = onCandidateClickCb,
                    onCandidateLongPress = onCandidateLongPressCb,
                    inlineAutofillChips = inlineAutofillChips,
                    forceNumpad = forceNumpad,
                    onTextEditCommand = { cmd, sel ->
                        hapticHelper.perform(latestConfig)
                        inputProcessor.handleTextEditCommand(cmd, sel)
                    },
                    glideAvailable = isGlideAvailable,
                    onGlideSwipe = remember {
                        { pts: List<GlidePoint>, geom: Map<Char, KeyGeometry>, avgW: Float ->
                            inputProcessor.handleGlideSwipe(pts, geom, avgW)
                        }
                    },
                    onSetOneHandedMode = remember {
                        { mode ->
                            if (mode != OneHandedMode.OFF && latestConfig.floatingModeEnabled) {
                                latestConfig = latestConfig.copy(floatingModeEnabled = false, oneHandedMode = mode)
                                isFloatingDragging = false
                                floatingCardBounds = null
                                scheduleInsetsRefresh()
                                serviceScope.launch(Dispatchers.IO) {
                                    repository.setFloatingModeEnabled(false)
                                    repository.setOneHandedMode(mode)
                                }
                            } else {
                                latestConfig = latestConfig.copy(oneHandedMode = mode)
                                serviceScope.launch(Dispatchers.IO) { repository.setOneHandedMode(mode) }
                            }
                        }
                    },
                    onToggleSplit = remember {
                        { enable ->
                            val nextMode = if (enable) SplitKeyboardMode.ON else SplitKeyboardMode.OFF
                            serviceScope.launch(Dispatchers.IO) { repository.setSplitKeyboardMode(nextMode) }
                        }
                    },
                    onToggleFloating = remember {
                        {
                            val next = !latestConfig.floatingModeEnabled
                            latestConfig = latestConfig.copy(floatingModeEnabled = next)
                            if (!next) {
                                isFloatingDragging = false
                                floatingCardBounds = null
                            }
                            scheduleInsetsRefresh()
                            serviceScope.launch(Dispatchers.IO) { repository.setFloatingModeEnabled(next) }
                        }
                    },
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
                    }
                )
            }
        }
    }

    override fun onStartInputView(info: EditorInfo?, restarting: Boolean) {
        super.onStartInputView(info, restarting)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            runCatching {
                val win = window?.window ?: return@runCatching
                val hasWallpaper = latestConfig.cardBackdropType != com.serenetype.keyboard.data.BottomBackdropType.NONE
                val blurPx = if ((latestConfig.themeMode == com.serenetype.keyboard.data.ThemeMode.IOS_26_GLASS || latestConfig.realLiquidGlassEnabled) &&
                    !latestConfig.floatingModeEnabled &&
                    !hasWallpaper
                ) {
                    (28 * resources.displayMetrics.density).toInt().coerceIn(0, 64)
                } else 0
                win.setBackgroundBlurRadius(blurPx)
            }
        }
        if (lifecycleRegistry.currentState != Lifecycle.State.DESTROYED) {
            if (lifecycleRegistry.currentState == Lifecycle.State.CREATED) {
                lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_START)
            }
            if (lifecycleRegistry.currentState != Lifecycle.State.RESUMED) {
                lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
            }
        }

        val inputType = info?.inputType ?: InputType.TYPE_NULL
        val inputClass = inputType and InputType.TYPE_MASK_CLASS
        val variation = inputType and InputType.TYPE_MASK_VARIATION
        isPasswordField = (inputClass == InputType.TYPE_CLASS_TEXT && (
            variation == InputType.TYPE_TEXT_VARIATION_PASSWORD ||
                variation == InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD ||
                variation == InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
            )) || (inputClass == InputType.TYPE_CLASS_NUMBER && variation == InputType.TYPE_NUMBER_VARIATION_PASSWORD)
        val isNoSuggestVariation = inputClass == InputType.TYPE_CLASS_TEXT && (
            variation == InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS ||
                variation == InputType.TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS ||
                variation == InputType.TYPE_TEXT_VARIATION_URI
            )
        isNoSuggestions = isPasswordField || isNoSuggestVariation
        isAppNoPersonalized = (info?.imeOptions?.and(EditorInfo.IME_FLAG_NO_PERSONALIZED_LEARNING) ?: 0) != 0
        isIncognitoActive = resolveIncognito(latestConfig.incognitoMode)
        clipboardHistoryManager.setIncognito(isIncognitoActive)

        if (!restarting) {
            inputSessionId++
        }
        if (!isIncognitoActive) {
            clipboardHistoryManager.captureClipboard(fromListener = false)
        }
        if (applicationContext.getSystemService(UserManager::class.java)?.isUserUnlocked != false) {
            if (dictionary.getUserWordCount() == 0) {
                serviceScope.launch { dictionary.reloadUserData() }
            }
            touchBiasStore.reloadIfModifiedAsync(serviceScope)
        }
        forceNumpad = (inputClass == InputType.TYPE_CLASS_NUMBER || inputClass == InputType.TYPE_CLASS_PHONE) && !isPasswordField
        inlineAutofillChips = emptyList()
        hasActiveSelection = false
        inputProcessor.resetSession(clearUndo = true)
        inputProcessor.syncContextFromCursor()
        if (latestConfig.candidateBarMode == CandidateBarMode.SEPARATE || latestConfig.candidateBarMode == CandidateBarMode.INLINE) {
            inputProcessor.refreshCandidates()
        }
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
        window?.window?.let { w ->
            w.setFormat(PixelFormat.TRANSLUCENT)
            w.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
        }
        if (latestConfig.floatingModeEnabled) {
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

    override fun onWindowHidden() {
        super.onWindowHidden()
        isFloatingDragging = false
        inputProcessor.cancelCandidateJob()
        if (lifecycleRegistry.currentState.isAtLeast(Lifecycle.State.RESUMED)) {
            lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE)
        }
        if (lifecycleRegistry.currentState.isAtLeast(Lifecycle.State.STARTED)) {
            lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_STOP)
        }
    }

    override fun onFinishInputView(finishingInput: Boolean) {
        super.onFinishInputView(finishingInput)
        forceNumpad = false
        inlineAutofillChips = emptyList()
        hasActiveSelection = false
        clipboardHistoryManager.dismissOneTimeSensitiveClip()
        inputProcessor.resetSession(clearUndo = true)
        dictionary.flushUserDictAsync()
        touchBiasStore.saveAsync(serviceScope)
    }


    @RequiresApi(Build.VERSION_CODES.R)
    override fun onCreateInlineSuggestionsRequest(uiExtras: Bundle): InlineSuggestionsRequest? {
        if (!latestConfig.inlineAutofillEnabled || isPasswordField) return null
        val density = resources.displayMetrics.density
        val minSize = Size((48 * density).toInt(), (32 * density).toInt())
        val maxSize = Size((220 * density).toInt(), (36 * density).toInt())
        val spec = InlinePresentationSpec.Builder(minSize, maxSize).build()
        return InlineSuggestionsRequest.Builder(listOf(spec))
            .setMaxSuggestionCount(4)
            .build()
    }

    @RequiresApi(Build.VERSION_CODES.R)
    override fun onInlineSuggestionsResponse(response: InlineSuggestionsResponse): Boolean {
        if (!latestConfig.inlineAutofillEnabled) {
            inlineAutofillChips = emptyList()
            return false
        }
        val suggestions = response.inlineSuggestions
        if (suggestions.isEmpty()) {
            inlineAutofillChips = emptyList()
            return true
        }
        val density = resources.displayMetrics.density
        val size = Size((180 * density).toInt(), (34 * density).toInt())
        val slots = arrayOfNulls<InlineAutofillChip>(suggestions.size)
        val sessionGen = inputSessionId
        suggestions.forEachIndexed { index, suggestion ->
            runCatching {
                suggestion.inflate(this, size, mainExecutor) { view ->
                    if (view != null && sessionGen == inputSessionId) {
                        slots[index] = InlineAutofillChip(id = "autofill_$index", view = view)
                        inlineAutofillChips = slots.filterNotNull()
                    }
                }
            }
        }
        return true
    }

    override fun onComputeInsets(outInsets: Insets) {
        super.onComputeInsets(outInsets)
        if (latestConfig.floatingModeEnabled) {
            val decorH = window?.window?.decorView?.height ?: 0
            if (decorH > 0) {
                outInsets.contentTopInsets = decorH
                outInsets.visibleTopInsets = decorH
            }
            val bounds = floatingCardBounds
            if (!isFloatingDragging && bounds != null && !bounds.isEmpty) {
                outInsets.touchableInsets = Insets.TOUCHABLE_INSETS_REGION
                outInsets.touchableRegion.set(bounds)
            } else {
                outInsets.touchableInsets = Insets.TOUCHABLE_INSETS_FRAME
            }
        }
    }

    @Suppress("DEPRECATION")
    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        if (level >= ComponentCallbacks2.TRIM_MEMORY_RUNNING_LOW) {
            if (!isInputViewShown) {
                currentCandidates = emptyList()
                inlineAutofillChips = emptyList()
                inputProcessor.clearCandidates()
            }
        }
    }

    override fun onDestroy() {
        window?.window?.decorView?.removeCallbacks(refreshInsetsRunnable)
        clipboardHistoryManager.destroy()
        if (lifecycleRegistry.currentState.isAtLeast(Lifecycle.State.CREATED)) {
            lifecycleRegistry.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY)
        }
        store.clear()
        serviceScope.cancel()
        hapticHelper.close()
        super.onDestroy()
    }
}
