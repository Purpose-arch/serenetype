package com.serenetype.keyboard.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.IconButton
import androidx.compose.ui.platform.LocalContext
import com.serenetype.keyboard.BuildConfig
import com.serenetype.keyboard.data.NeuralModelManager
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.serenetype.keyboard.data.CandidateBarMode
import com.serenetype.keyboard.data.DictionaryEngine
import com.serenetype.keyboard.data.IncognitoMode
import com.serenetype.keyboard.data.LocalAppStrings
import com.serenetype.keyboard.data.allLanguagesToggleLabel
import com.serenetype.keyboard.data.labelFor
import com.serenetype.keyboard.data.moreDictionariesToggleLabel
import com.serenetype.keyboard.data.languageDisplayName
import com.serenetype.keyboard.data.KeyboardConfig
import com.serenetype.keyboard.data.SpacebarLongPressAction
import com.serenetype.keyboard.data.labelFor
import com.serenetype.keyboard.data.KeyboardLayouts
import com.serenetype.keyboard.data.SettingsRepository
import com.serenetype.keyboard.theme.SereneMotion
import com.serenetype.keyboard.data.AutocorrectMode
import com.serenetype.keyboard.data.SmartTapMode
import kotlinx.coroutines.launch

@Composable
internal fun TypingSettingsScreen(
    config: KeyboardConfig,
    repository: SettingsRepository,
    dictionary: DictionaryEngine,
    userWordCount: Int,
    extDictDownloaded: Map<String, Boolean>,
    downloadingLang: String?,
    dictProgress: Float?,
    hasNeuralModel: Boolean,
    downloadingNeuralModel: Boolean,
    neuralModelProgress: Float?,
    onStartNeuralDownload: () -> Unit,
    onNeuralDeleted: () -> Unit,
    onDownloadDict: (code: String, title: String) -> Unit,
    onDeleteDict: (code: String) -> Unit,
    onOpenTextExpander: () -> Unit,
    onOpenBlacklist: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val s = LocalAppStrings.current

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        contentPadding = PaddingValues(vertical = 8.dp),
    ) {
        item {
            Text(
                text = s.typingLanguages,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
            )
            Spacer(modifier = Modifier.height(6.dp))
            val langs = KeyboardLayouts.languages.values.toList()
            val enabledLangs = remember(langs, config.enabledLanguages) {
                langs.filter { it.code in config.enabledLanguages }
            }
            val otherLangs = remember(langs, config.enabledLanguages) {
                langs.filter { it.code !in config.enabledLanguages }
            }
            var allLangsExpanded by remember { mutableStateOf(false) }

            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                enabledLangs.forEachIndexed { idx, lang ->
                    Surface(
                        onClick = { scope.launch { repository.toggleLanguage(lang.code) } },
                        shape = expressiveShape(idx, enabledLangs.size),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(s.languageDisplayName(lang.code), fontWeight = FontWeight.Medium)
                            LiquidGlassCheckbox(
                                checked = true,
                                onCheckedChange = { scope.launch { repository.toggleLanguage(lang.code) } },
                            )
                        }
                    }
                }
            }
            if (otherLangs.isNotEmpty()) {
                Spacer(modifier = Modifier.height(6.dp))
                ExpandableGlassSection(
                    title = s.allLanguagesToggleLabel(otherLangs.size),
                    summary = "${config.enabledLanguages.size}/${langs.size}",
                    expanded = allLangsExpanded,
                    onToggle = { allLangsExpanded = !allLangsExpanded },
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        otherLangs.forEachIndexed { idx, lang ->
                            Surface(
                                onClick = { scope.launch { repository.toggleLanguage(lang.code) } },
                                shape = expressiveShape(idx, otherLangs.size),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Text(s.languageDisplayName(lang.code), fontWeight = FontWeight.Medium)
                                    LiquidGlassCheckbox(
                                        checked = false,
                                        onCheckedChange = { scope.launch { repository.toggleLanguage(lang.code) } },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                AutoShrinkSingleLineText(
                    text = s.typingSection,
                    color = MaterialTheme.colorScheme.primary,
                    maxFontSize = 14.sp,
                    minFontSize = 10.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.weight(1f, fill = false).padding(end = 8.dp),
                )
                LiquidGlassPillButton(
                    text = s.disableAll,
                    onClick = { scope.launch { repository.disableAllHelpers() } },
                    compact = true,
                    contentColor = MaterialTheme.colorScheme.primary,
                )
            }
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                ExpressiveSwitchRow(s.t9Autocorrect, config.autocorrectEnabled, expressiveShape(0, 5)) {
                    scope.launch { repository.setBool("autocorrect", it) }
                }
                ExpressiveSwitchRow(s.glideTyping, config.glideTypingEnabled, expressiveShape(1, 5)) {
                    scope.launch { repository.setBool("glideTyping", it) }
                }
                ExpressiveSwitchRow(s.autoCaps, config.autoCap, expressiveShape(2, 5)) {
                    scope.launch { repository.setBool("autoCap", it) }
                }
                ExpressiveSwitchRow(s.doubleSpacePeriod, config.doubleSpacePeriod, expressiveShape(3, 5)) {
                    scope.launch { repository.setBool("doubleSpaceDot", it) }
                }
                ExpressiveSwitchRow(s.smartPunctuation, config.smartPunctuation, expressiveShape(4, 5)) {
                    scope.launch { repository.setBool("smartPunctuation", it) }
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = SereneTokens.OuterShape,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    AnimatedVisibility(
                        visible = config.autocorrectEnabled,
                        enter = expandVertically(SereneMotion.AppleResize) + fadeIn(),
                        exit = shrinkVertically(SereneMotion.AppleResize) + fadeOut(),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(s.autocorrectStrength, fontWeight = FontWeight.Medium)
                            Text(
                                text = s.autocorrectStrengthSub,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            LiquidGlassSegmentedRow(
                                items = AutocorrectMode.entries,
                                selectedItem = config.autocorrectMode,
                                labelProvider = { s.labelFor(it) },
                                onSelect = { mode -> scope.launch { repository.setAutocorrectMode(mode) } },
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            if (!BuildConfig.IS_OFFLINE_BUILD || BuildConfig.HAS_BUNDLED_PRO_NEURAL_MODELS) {
                                Surface(
                                    onClick = {
                                        if (!hasNeuralModel && !downloadingNeuralModel && !BuildConfig.IS_OFFLINE_BUILD) {
                                            onStartNeuralDownload()
                                        }
                                    },
                                    enabled = !hasNeuralModel && !downloadingNeuralModel && !BuildConfig.IS_OFFLINE_BUILD,
                                    shape = SereneTokens.InnerShape,
                                    color = MaterialTheme.colorScheme.surfaceContainer,
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 14.dp, vertical = 10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(s.neuralT9Title, fontWeight = FontWeight.Medium)
                                            Text(
                                                text = when {
                                                    downloadingNeuralModel && neuralModelProgress != null ->
                                                        String.format(s.neuralT9DownloadingPct, (neuralModelProgress * 100).toInt())
                                                    downloadingNeuralModel -> s.neuralT9Downloading
                                                    BuildConfig.HAS_BUNDLED_PRO_NEURAL_MODELS && config.neuralT9Enabled -> s.neuralT9BundledActive
                                                    BuildConfig.HAS_BUNDLED_PRO_NEURAL_MODELS -> s.neuralT9BundledDisabled
                                                    hasNeuralModel && config.neuralT9Enabled -> s.neuralT9Active
                                                    hasNeuralModel -> s.neuralT9DownloadedDisabled
                                                    else -> s.neuralT9OptionalDownload
                                                },
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        when {
                                            downloadingNeuralModel -> {
                                                val p = neuralModelProgress
                                                if (p != null) {
                                                    CircularProgressIndicator(
                                                        progress = { p },
                                                        modifier = Modifier.size(22.dp),
                                                        strokeWidth = 2.4.dp,
                                                    )
                                                } else {
                                                    CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.4.dp)
                                                }
                                            }
                                            hasNeuralModel -> Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                            ) {
                                                LiquidGlassSwitch(
                                                    checked = config.neuralT9Enabled,
                                                    onCheckedChange = { enabled ->
                                                        scope.launch {
                                                            repository.setNeuralT9Enabled(enabled)
                                                            NeuralModelManager.setEnabled(context, enabled)
                                                        }
                                                    },
                                                )
                                                if (!BuildConfig.IS_OFFLINE_BUILD) {
                                                    IconButton(
                                                        onClick = {
                                                            scope.launch {
                                                                NeuralModelManager.deleteNeuralModel(context)
                                                                onNeuralDeleted()
                                                            }
                                                        },
                                                    ) {
                                                        Icon(
                                                            imageVector = Icons.Rounded.DeleteOutline,
                                                            contentDescription = s.neuralT9RemoveDesc,
                                                            modifier = Modifier.size(19.dp),
                                                        )
                                                    }
                                                }
                                            }
                                            else -> Icon(
                                                imageVector = Icons.Rounded.Download,
                                                contentDescription = s.neuralT9DownloadDesc,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(20.dp),
                                            )
                                        }
                                    }
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                            }
                        }
                    }
                    Text(s.smartTapZones, fontWeight = FontWeight.Medium)
                    Text(
                        text = s.smartTapZonesSub,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    LiquidGlassSegmentedRow(
                        items = SmartTapMode.entries,
                        selectedItem = config.smartTapMode,
                        labelProvider = { s.labelFor(it) },
                        onSelect = { mode -> scope.launch { repository.setSmartTapMode(mode) } },
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(s.suggestionsBar, fontWeight = FontWeight.Medium)
                    Text(
                        text = s.suggestionsBarSub,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    LiquidGlassSegmentedRow(
                        items = CandidateBarMode.entries,
                        selectedItem = config.candidateBarMode,
                        labelProvider = { s.labelFor(it) },
                        onSelect = { mode -> scope.launch { repository.setCandidateBarMode(mode) } },
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    var quickDelaySlider by remember(config.quickSymbolPopupDelayMs) {
                        mutableFloatStateOf(config.quickSymbolPopupDelayMs.toFloat())
                    }
                    var altDelaySlider by remember(config.altCharPopupDelayMs) {
                        mutableFloatStateOf(config.altCharPopupDelayMs.toFloat())
                    }
                    var quickExpanded by remember { mutableStateOf(false) }
                    var altExpanded by remember { mutableStateOf(false) }

                    ExpandableGlassSection(
                        title = s.quick123PopupDelay,
                        summary = "${quickDelaySlider.toInt()} ms",
                        expanded = quickExpanded,
                        onToggle = { quickExpanded = !quickExpanded },
                    ) {
                        LiquidGlassSlider(
                            value = quickDelaySlider,
                            onValueChange = { quickDelaySlider = it },
                            valueRange = 80f..500f,
                            onValueChangeFinished = {
                                scope.launch { repository.setQuickSymbolDelay(quickDelaySlider.toInt()) }
                            },
                        )
                    }

                    ExpandableGlassSection(
                        title = s.altCharDelay,
                        summary = "${altDelaySlider.toInt()} ms",
                        expanded = altExpanded,
                        onToggle = { altExpanded = !altExpanded },
                    ) {
                        LiquidGlassSlider(
                            value = altDelaySlider,
                            onValueChange = { altDelaySlider = it },
                            valueRange = 80f..600f,
                            onValueChangeFinished = {
                                scope.launch { repository.setAltCharPopupDelay(altDelaySlider.toInt()) }
                            },
                        )
                    }
                }
            }
        }

        item {
            Text(
                text = s.textExpander,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                ExpressiveSwitchRow(s.enableSnippets, config.textExpanderEnabled, expressiveShape(0, 2)) {
                    scope.launch { repository.setBool("textExpander", it) }
                }
                Surface(
                    onClick = onOpenTextExpander,
                    shape = expressiveShape(1, 2),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(String.format(s.snippetsCount, config.textSnippets.size), fontWeight = FontWeight.Medium)
                            Text(
                                text = s.snippetsSub,
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = s.openSnippets,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        item {
            Text(
                text = s.privacyAndBlacklist,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = SereneTokens.OuterShape,
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(s.incognitoMode, fontWeight = FontWeight.Medium)
                        Text(
                            text = when (config.incognitoMode) {
                                IncognitoMode.AUTO -> s.incognitoAutoSub
                                IncognitoMode.ALWAYS_ON -> s.incognitoOnSub
                                IncognitoMode.ALWAYS_OFF -> s.incognitoOffSub
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        LiquidGlassSegmentedRow(
                            items = IncognitoMode.entries,
                            selectedItem = config.incognitoMode,
                            labelProvider = { s.labelFor(it) },
                            onSelect = { mode -> scope.launch { repository.setIncognitoMode(mode) } },
                        )
                    }
                }
                Surface(
                    onClick = onOpenBlacklist,
                    shape = SereneTokens.OuterShape,
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(String.format(s.wordBlacklistCount, config.wordBlacklist.size), fontWeight = FontWeight.Medium)
                            Text(
                                text = s.wordBlacklistSub,
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = s.openBlacklist,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        item {
            val dictEntries = KeyboardLayouts.languages.keys.map { code ->
                Triple(code, s.languageDisplayName(code), extDictDownloaded[code] == true)
            }
            val downloadedCount = dictEntries.count { it.third }
            val primaryDicts = dictEntries.filter { (code, _, downloaded) ->
                downloaded || code in config.enabledLanguages
            }
            val otherDicts = dictEntries.filter { (code, _, downloaded) ->
                !downloaded && code !in config.enabledLanguages
            }
            var dictsExpanded by remember { mutableStateOf(false) }
            var moreDictsExpanded by remember { mutableStateOf(false) }

            ExpandableGlassSection(
                title = String.format(s.dictionariesCount, userWordCount),
                summary = "$downloadedCount/${dictEntries.size}",
                expanded = dictsExpanded,
                onToggle = { dictsExpanded = !dictsExpanded },
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    primaryDicts.forEachIndexed { idx, (code, title, downloaded) ->
                        val isDictEnabled = code !in config.disabledExtendedDicts
                        DictDownloadRow(
                            title = title,
                            isDownloaded = downloaded,
                            isEnabled = isDictEnabled,
                            isLoading = downloadingLang == code,
                            progress = if (downloadingLang == code) dictProgress else null,
                            shape = expressiveShape(idx, primaryDicts.size),
                            onDownload = { onDownloadDict(code, title) },
                            onToggleEnabled = { enabled ->
                                scope.launch {
                                    repository.setExtendedDictDisabled(code, !enabled)
                                    dictionary.setExtendedDictEnabled(code, enabled)
                                }
                            },
                            onDelete = { onDeleteDict(code) },
                        )
                    }
                    if (otherDicts.isNotEmpty()) {
                        Spacer(modifier = Modifier.height(6.dp))
                        ExpandableGlassSection(
                            title = s.moreDictionariesToggleLabel(otherDicts.size),
                            summary = "${primaryDicts.size}/${dictEntries.size}",
                            expanded = moreDictsExpanded,
                            onToggle = { moreDictsExpanded = !moreDictsExpanded },
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                otherDicts.forEachIndexed { idx, (code, title, downloaded) ->
                                    val isDictEnabled = code !in config.disabledExtendedDicts
                                    DictDownloadRow(
                                        title = title,
                                        isDownloaded = downloaded,
                                        isEnabled = isDictEnabled,
                                        isLoading = downloadingLang == code,
                                        progress = if (downloadingLang == code) dictProgress else null,
                                        shape = expressiveShape(idx, otherDicts.size),
                                        onDownload = { onDownloadDict(code, title) },
                                        onToggleEnabled = { enabled ->
                                            scope.launch {
                                                repository.setExtendedDictDisabled(code, !enabled)
                                                dictionary.setExtendedDictEnabled(code, enabled)
                                            }
                                        },
                                        onDelete = { onDeleteDict(code) },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        item {
            Text(
                text = s.keysAndHaptics,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                ExpressiveSwitchRow(s.instantKeyCommit, config.instantKeyCommit, expressiveShape(0, 8)) {
                    scope.launch { repository.setBool("instantKeyCommit", it) }
                }
                ExpressiveSwitchRow(s.spacebarLabel, config.showSpacebarLabel, expressiveShape(1, 8)) {
                    scope.launch { repository.setBool("showSpaceLabel", it) }
                }
                ExpressiveSwitchRow(s.swipeSpaceLang, config.spacebarSwipeLang, expressiveShape(2, 8)) {
                    scope.launch { repository.setBool("spaceSwipe", it) }
                }
                ExpressiveSwitchRow(s.swipeBackspaceDelete, config.backspaceSwipeDelete, expressiveShape(3, 8)) {
                    scope.launch { repository.setBool("backspaceSwipeDel", it) }
                }
                ExpressiveSwitchRow(s.swipeDownHide, config.swipeDownToHide, expressiveShape(4, 8)) {
                    scope.launch { repository.setBool("swipeDownHide", it) }
                }
                ExpressiveSwitchRow(s.otpPasteChip, config.sensitiveOneTimePaste, expressiveShape(5, 8)) {
                    scope.launch { repository.setBool("sensitiveOneTimePaste", it) }
                }
                ExpressiveSwitchRow(s.numberRow, config.showNumberRow, expressiveShape(6, 8)) {
                    scope.launch { repository.setBool("showNumRow", it) }
                }
                ExpressiveSwitchRow(s.hapticsTitle, config.hapticEnabled, expressiveShape(7, 8)) {
                    scope.launch { repository.setBool("hapticEnabled", it) }
                }
            }
        }

        item {
            Surface(
                shape = SereneTokens.OuterShape,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(s.spacebarLongPressTitle, fontWeight = FontWeight.Medium)
                    val actions = SpacebarLongPressAction.entries
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        actions.forEachIndexed { idx, action ->
                            ExpressiveRadioRow(
                                title = s.labelFor(action),
                                selected = config.spacebarLongPressAction == action,
                                shape = expressiveShape(idx, actions.size),
                                onSelect = { scope.launch { repository.setSpacebarLongPressAction(action) } }
                            )
                        }
                    }
                }
            }
        }

        if (config.hapticEnabled) {
            item {
                Surface(
                    shape = SereneTokens.OuterShape,
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier
                        .fillMaxWidth()
                        .animateContentSize(SereneMotion.AppleResize),
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(s.hapticStrength, fontWeight = FontWeight.Medium)
                        val levels = listOf(1 to s.hapticLight, 2 to s.hapticMedium, 3 to s.hapticCrisp)
                        val selectedPair = levels.find { it.first == config.hapticStrength } ?: levels[1]
                        LiquidGlassSegmentedRow(
                            items = levels,
                            selectedItem = selectedPair,
                            labelProvider = { it.second },
                            onSelect = { pair -> scope.launch { repository.setHapticStrength(pair.first) } },
                        )
                    }
                }
            }
        }
    }
}
