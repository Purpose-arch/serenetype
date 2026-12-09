package com.serenetype.keyboard.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.inputmethod.InputMethodManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarData
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.border
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLifecycleOwner
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import com.serenetype.keyboard.R
import com.serenetype.keyboard.data.AppLocaleManager
import com.serenetype.keyboard.data.AppStrings
import com.serenetype.keyboard.data.backupExportedMsg
import com.serenetype.keyboard.data.backupExportFailedMsg
import com.serenetype.keyboard.data.backupInvalidMsg
import com.serenetype.keyboard.data.backupRestoredMsg
import com.serenetype.keyboard.data.dictDownloadFailedMsg
import com.serenetype.keyboard.data.emojiFontDownloadFailedMsg
import com.serenetype.keyboard.data.CustomThemeSpec
import com.serenetype.keyboard.data.LocalAppStrings
import com.serenetype.keyboard.data.LocalLocalizedContext
import com.serenetype.keyboard.data.appStringRes
import com.serenetype.keyboard.data.DictionaryEngine
import com.serenetype.keyboard.data.KeyboardLayouts
import com.serenetype.keyboard.data.EmojiFontManager
import com.serenetype.keyboard.data.NeuralModelManager
import com.serenetype.keyboard.data.neuralModelDownloadFailedMsg
import com.serenetype.keyboard.data.KeyboardConfig
import com.serenetype.keyboard.data.SettingsBackupManager
import com.serenetype.keyboard.data.SettingsRepository
import com.serenetype.keyboard.theme.SereneMotion
import com.serenetype.keyboard.plugins.PluginManager
import com.serenetype.keyboard.theme.KeyboardThemeEngine
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale
import kotlin.math.round

internal enum class SettingsRoute(val titleRes: Int) {
    HOME(R.string.route_home),
    THEMES(R.string.route_themes),
    APPEARANCE(R.string.route_appearance),
    LAYOUT(R.string.route_layout),
    ANIMATIONS(R.string.route_animations),
    TYPING(R.string.route_typing),
    PLUGINS(R.string.route_plugins),
    ABOUT(R.string.route_about),
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val repository = SettingsRepository(applicationContext)
        val dictionary = DictionaryEngine.getInstance(applicationContext)
        val pluginManager = PluginManager.getInstance(applicationContext)

        setContent {
            val dark = isSystemInDarkTheme()
            val baseScheme = when {
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
                    if (dark) dynamicDarkColorScheme(this) else dynamicLightColorScheme(this)
                }
                dark -> darkColorScheme()
                else -> lightColorScheme()
            }
            val colorScheme = if (dark) {
                baseScheme.copy(
                    background = Color(0xFF0D0E12),
                    surface = Color(0xFF0D0E12),
                    surfaceContainerLow = Color(0xFF15171E),
                    secondaryContainer = Color(0xFF353A4D),
                    onSecondaryContainer = Color(0xFFE2E6F3),
                )
            } else {
                baseScheme
            }

            MaterialTheme(colorScheme = colorScheme) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background,
                ) {
                    SereneSettingsApp(repository = repository, dictionary = dictionary, pluginManager = pluginManager)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SereneSettingsApp(
    repository: SettingsRepository,
    dictionary: DictionaryEngine,
    pluginManager: PluginManager,
) {
    val context = LocalContext.current
    val lifecycleOwner = androidx.lifecycle.compose.LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val config by repository.configFlow.collectAsState(initial = KeyboardConfig())
    val resolvedAppLang = remember(config.appLanguage) { AppLocaleManager.resolveCode(config.appLanguage) }
    val localizedContext = remember(context, resolvedAppLang) { AppLocaleManager.localizedContext(context, resolvedAppLang) }
    val appStrings = remember(resolvedAppLang) { AppStrings.forCode(resolvedAppLang) }
    val isDark = isSystemInDarkTheme()
    val previewPalette = remember(
        config.themeMode,
        config.themeBrightnessMode,
        config.activeCustomThemeId,
        config.customThemes,
        config.glassSpecularRim,
        isDark,
    ) {
        KeyboardThemeEngine.resolve(context, config, isDark)
    }

    var route by remember { mutableStateOf(SettingsRoute.HOME) }
    var testText by remember { mutableStateOf("") }
    var editingTheme by remember { mutableStateOf<CustomThemeSpec?>(null) }
    var showEditor by remember { mutableStateOf(false) }
    var showTextExpander by remember { mutableStateOf(false) }
    var showBlacklist by remember { mutableStateOf(false) }
    var showIntro by remember { mutableStateOf(false) }

    val extDictDownloaded = remember {
        mutableStateMapOf<String, Boolean>().apply {
            KeyboardLayouts.languages.keys.forEach { code ->
                put(code, dictionary.hasExtendedDict(code))
            }
        }
    }
    var downloadingLang by remember { mutableStateOf<String?>(null) }
    var dictProgress by remember { mutableStateOf<Float?>(null) }
    var hasEmojiFont by remember { mutableStateOf(EmojiFontManager.isDownloaded(context)) }
    var downloadingEmojiFont by remember { mutableStateOf(false) }
    var emojiFontProgress by remember { mutableStateOf<Float?>(null) }
    var hasNeuralModel by remember { mutableStateOf(NeuralModelManager.isDownloaded(context)) }
    var downloadingNeuralModel by remember { mutableStateOf(false) }
    var neuralModelProgress by remember { mutableStateOf<Float?>(null) }
    var userWordCount by remember { mutableIntStateOf(0) }

    fun setExtDownloaded(lang: String, downloaded: Boolean) {
        extDictDownloaded[lang] = downloaded
    }

    LaunchedEffect(Unit) {
        val initialCfg = repository.configFlow.first()
        if (!initialCfg.hasSeenIntro) {
            showIntro = true
        }
        dictionary.syncDisabledExtendedLangs(initialCfg.disabledExtendedDicts)
        dictionary.ensureLoaded()
        userWordCount = dictionary.getUserWordCount()
    }

    val snackbarHostState = remember { SnackbarHostState() }
    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json"),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val ok = runCatching {
                    val json = SettingsBackupManager.exportBackupJson(context)
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri)?.use { out ->
                            out.write(json.toByteArray(Charsets.UTF_8))
                        } ?: error("Cannot open output stream")
                    }
                }.isSuccess
                snackbarHostState.showSnackbar(if (ok) appStrings.backupExportedMsg() else appStrings.backupExportFailedMsg())
            }
        }
    }
    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val res = runCatching {
                    val raw = withContext(Dispatchers.IO) {
                        context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
                            ?: error("Cannot open input stream")
                    }
                    SettingsBackupManager.importBackupJson(context, raw)
                }.getOrNull()
                if (res != null) {
                    dictionary.reloadUserData()
                    userWordCount = dictionary.getUserWordCount()
                    val msg = appStrings.backupRestoredMsg(res.appliedPreferences, res.skippedPreferences)
                    snackbarHostState.showSnackbar(msg)
                    if (res.shouldDownloadEmojiFont) {
                        downloadingEmojiFont = true
                        emojiFontProgress = 0f
                        hasEmojiFont = EmojiFontManager.downloadAppleEmojiFont(context) {
                            emojiFontProgress = it
                        }
                        downloadingEmojiFont = false
                        emojiFontProgress = null
                    }
                    if (res.dictsToDownload.isNotEmpty()) {
                        for (lang in res.dictsToDownload) {
                            downloadingLang = lang
                            dictProgress = 0f
                            val okDict = dictionary.downloadExtendedDictionary(lang) { dictProgress = it }
                            setExtDownloaded(lang, okDict)
                        }
                        downloadingLang = null
                        dictProgress = null
                    }
                } else {
                    snackbarHostState.showSnackbar(appStrings.backupInvalidMsg())
                }
            }
        }
    }

    val imm = remember { context.getSystemService(InputMethodManager::class.java) }
    val windowInfo = LocalWindowInfo.current
    var isEnabled by remember { mutableStateOf(false) }
    var isSelected by remember { mutableStateOf(false) }

    fun refreshImeStatus() {
        val pkg = context.packageName
        isEnabled = imm?.enabledInputMethodList?.any { it.packageName == pkg } == true
        val defaultIme = Settings.Secure.getString(context.contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD) ?: ""
        isSelected = defaultIme.startsWith(pkg)
    }

    LaunchedEffect(windowInfo.isWindowFocused) {
        if (windowInfo.isWindowFocused) {
            refreshImeStatus()
        }
    }

    DisposableEffect(lifecycleOwner) {
        refreshImeStatus()
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                refreshImeStatus()
                userWordCount = dictionary.getUserWordCount()
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    BackHandler(enabled = route != SettingsRoute.HOME) {
        route = SettingsRoute.HOME
    }

    CompositionLocalProvider(LocalLocalizedContext provides localizedContext, LocalAppStrings provides appStrings) {
    Scaffold(
        snackbarHost = {
            SnackbarHost(hostState = snackbarHostState) { data: SnackbarData ->
                Box(
                    modifier = Modifier
                        .padding(horizontal = 20.dp, vertical = 12.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                        .border(
                            0.85.dp,
                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                            CircleShape,
                        )
                        .padding(horizontal = 18.dp, vertical = 11.dp),
                ) {
                    Text(
                        text = data.visuals.message,
                        color = MaterialTheme.colorScheme.onSurface,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }
        },
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.background,
                ),
                title = {
                    AnimatedContent(
                        targetState = route,
                        contentAlignment = Alignment.CenterStart,
                        transitionSpec = {
                            (fadeIn(tween(180, easing = SereneMotion.AppleEase))) togetherWith
                                (fadeOut(tween(120, easing = SereneMotion.AppleEase))) using SizeTransform(clip = false) { _, _ -> tween(0) }
                        },
                        label = "TopBarTitle",
                    ) { current ->
                        Text(text = appStringRes(current.titleRes), fontWeight = FontWeight.SemiBold, maxLines = 1)
                    }
                },
                navigationIcon = {
                    AnimatedVisibility(
                        visible = route != SettingsRoute.HOME,
                        enter = expandHorizontally(SereneMotion.AppleResize, clip = false) +
                            fadeIn(tween(170, easing = SereneMotion.AppleEase)),
                        exit = shrinkHorizontally(SereneMotion.AppleResize, clip = false) +
                            fadeOut(tween(120, easing = SereneMotion.AppleEase)),
                    ) {
                        IconButton(onClick = { route = SettingsRoute.HOME }) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = appStringRes(R.string.action_back))
                        }
                    }
                },

            )
        },
    ) { padding ->
        AnimatedContent(
            targetState = route,
            modifier = Modifier
                .fillMaxSize()
                .padding(padding),
            transitionSpec = {
                val forward = targetState != SettingsRoute.HOME
                val inOffset: (Int) -> Int = { w -> if (forward) (w * 0.22f).toInt() else -(w * 0.14f).toInt() }
                val outOffset: (Int) -> Int = { w -> if (forward) -(w * 0.14f).toInt() else (w * 0.22f).toInt() }
                (slideInHorizontally(SereneMotion.AppleSmoothOffset, initialOffsetX = inOffset) +
                    fadeIn(tween(200, easing = SereneMotion.AppleEase))) togetherWith
                    (slideOutHorizontally(SereneMotion.AppleSmoothOffset, targetOffsetX = outOffset) +
                        fadeOut(tween(140, easing = SereneMotion.AppleEase))) using SizeTransform(clip = false) { _, _ -> SereneMotion.AppleResize }
            },
            label = "SettingsNavigation",
        ) { currentRoute ->
            when (currentRoute) {
                SettingsRoute.HOME -> HomeSettingsScreen(
                    context = context,
                    config = config,
                    imm = imm,
                    isEnabled = isEnabled,
                    isSelected = isSelected,
                    testText = testText,
                    onTestTextChange = { testText = it },
                    onRefreshImeStatus = ::refreshImeStatus,
                    onNavigate = { route = it },
                )

                SettingsRoute.THEMES -> ThemesSettingsScreen(
                    config = config,
                    previewPalette = previewPalette,
                    repository = repository,
                    onEditTheme = { spec ->
                        editingTheme = spec
                        showEditor = true
                    },
                )

                SettingsRoute.APPEARANCE -> AppearanceSettingsScreen(
                    context = context,
                    config = config,
                    previewPalette = previewPalette,
                    repository = repository,
                    hasEmojiFont = hasEmojiFont,
                    downloadingEmojiFont = downloadingEmojiFont,
                    emojiFontProgress = emojiFontProgress,
                    onStartEmojiDownload = {
                        if (!downloadingEmojiFont) {
                            downloadingEmojiFont = true
                            emojiFontProgress = 0f
                            scope.launch {
                            val ok = EmojiFontManager.downloadAppleEmojiFont(context) { p ->
                                emojiFontProgress = p
                            }
                            hasEmojiFont = ok
                            downloadingEmojiFont = false
                            emojiFontProgress = null
                            if (!ok) {
                                snackbarHostState.showSnackbar(appStrings.emojiFontDownloadFailedMsg())
                            }
                            }
                        }
                    },
                    onEmojiDeleted = { hasEmojiFont = false },
                )

                SettingsRoute.LAYOUT -> LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    contentPadding = PaddingValues(vertical = 8.dp),
                ) {
                    item {
                        InteractiveLayoutEditor(
                            config = config,
                            palette = previewPalette,
                            repository = repository,
                        )
                    }
                    item {
                        InteractiveSymbolEditor(
                            config = config,
                            palette = previewPalette,
                            repository = repository,
                        )
                    }
                }

                SettingsRoute.ANIMATIONS -> AnimationsSettingsScreen(
                    config = config,
                    repository = repository,
                )

                SettingsRoute.TYPING -> TypingSettingsScreen(
                    config = config,
                    repository = repository,
                    dictionary = dictionary,
                    userWordCount = userWordCount,
                    extDictDownloaded = extDictDownloaded,
                    downloadingLang = downloadingLang,
                    dictProgress = dictProgress,
                    hasNeuralModel = hasNeuralModel,
                    downloadingNeuralModel = downloadingNeuralModel,
                    neuralModelProgress = neuralModelProgress,
                    onStartNeuralDownload = {
                        if (!downloadingNeuralModel) {
                            downloadingNeuralModel = true
                            neuralModelProgress = 0f
                            scope.launch {
                                val ok = NeuralModelManager.downloadNeuralModel(context) { p ->
                                    neuralModelProgress = p
                                }
                                hasNeuralModel = ok
                                if (ok) {
                                    repository.setNeuralT9Enabled(true)
                                }
                                downloadingNeuralModel = false
                                neuralModelProgress = null
                                if (!ok) {
                                    snackbarHostState.showSnackbar(appStrings.neuralModelDownloadFailedMsg())
                                }
                            }
                        }
                    },
                    onNeuralDeleted = { hasNeuralModel = false },
                    onDownloadDict = { code, title ->
                        if (downloadingLang == null) {
                            downloadingLang = code
                            dictProgress = 0f
                            scope.launch {
                                val ok = dictionary.downloadExtendedDictionary(code) { p ->
                                    dictProgress = p
                                }
                                setExtDownloaded(code, ok)
                                downloadingLang = null
                                dictProgress = null
                                if (!ok) {
                                    snackbarHostState.showSnackbar(appStrings.dictDownloadFailedMsg(title))
                                }
                            }
                        }
                    },
                    onDeleteDict = { code ->
                        scope.launch {
                            dictionary.deleteExtendedDictionary(code)
                            repository.setExtendedDictDisabled(code, false)
                            setExtDownloaded(code, false)
                        }
                    },
                    onOpenTextExpander = { showTextExpander = true },
                    onOpenBlacklist = { showBlacklist = true },
                )

                SettingsRoute.PLUGINS -> PluginsSettingsScreen(
                    config = config,
                    pluginManager = pluginManager,
                )

                SettingsRoute.ABOUT -> AboutSettingsScreen(
                    context = context,
                    onExportClick = { exportLauncher.launch("serenetype-backup.json") },
                    onImportClick = {
                        importLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                    },
                    onReplayIntroClick = { showIntro = true },
                )
            }
        }
    }

    if (showTextExpander) {
        TextExpanderSheet(
            snippets = config.textSnippets,
            onDismiss = { showTextExpander = false },
            onSaveSnippet = { snippet -> scope.launch { repository.saveTextSnippet(snippet) } },
            onDeleteSnippet = { id -> scope.launch { repository.deleteTextSnippet(id) } },
        )
    }

    if (showBlacklist) {
        BlacklistSheet(
            words = config.wordBlacklist,
            onDismiss = { showBlacklist = false },
            onAddWord = { w -> scope.launch { repository.addBlacklistedWord(w) } },
            onRemoveWord = { w -> scope.launch { repository.removeBlacklistedWord(w) } },
            onClearAll = { scope.launch { repository.clearBlacklist() } },
        )
    }

    if (showEditor) {
        ThemeEditorDialog(
            initial = editingTheme,
            config = config,
            onDismiss = { showEditor = false },
            onSave = { spec ->
                scope.launch { repository.saveCustomTheme(spec) }
                showEditor = false
            },
        )
    }

    IntroductionOverlay(
        visible = showIntro,
        palette = previewPalette,
        onDismiss = {
            showIntro = false
            if (!config.hasSeenIntro) {
                scope.launch { repository.setHasSeenIntro(true) }
            }
        },
    )
    }
}

internal fun formatCleanFloat(v: Float): String {
    val rounded = round(v * 10f) / 10f
    return if (rounded == rounded.toInt().toFloat()) {
        rounded.toInt().toString()
    } else {
        String.format(Locale.US, "%.1f", rounded)
    }
}
