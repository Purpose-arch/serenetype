package com.serenetype.keyboard.ui

import androidx.compose.animation.animateContentSize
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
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
import com.serenetype.keyboard.data.KeyboardConfig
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
    hasEnExt: Boolean,
    hasRuExt: Boolean,
    hasUkExt: Boolean,
    downloadingLang: String?,
    dictProgress: Float?,
    onDownloadDict: (code: String, title: String) -> Unit,
    onDeleteDict: (code: String) -> Unit,
    onOpenTextExpander: () -> Unit,
    onOpenBlacklist: () -> Unit,
) {
    val scope = rememberCoroutineScope()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        contentPadding = PaddingValues(vertical = 8.dp),
    ) {
        item {
            Text(
                text = "languages",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
            )
            Spacer(modifier = Modifier.height(6.dp))
            val langs = KeyboardLayouts.languages.values.toList()
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                langs.forEachIndexed { idx, lang ->
                    val checked = lang.code in config.enabledLanguages
                    Surface(
                        onClick = { scope.launch { repository.toggleLanguage(lang.code) } },
                        shape = expressiveShape(idx, langs.size),
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(lang.displayName, fontWeight = FontWeight.Medium)
                            LiquidGlassCheckbox(
                                checked = checked,
                                onCheckedChange = { scope.launch { repository.toggleLanguage(lang.code) } },
                            )
                        }
                    }
                }
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "typing & t9",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
                TextButton(onClick = { scope.launch { repository.disableAllHelpers() } }) {
                    Text("disable all")
                }
            }
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                ExpressiveSwitchRow("t9 autocorrect", config.autocorrectEnabled, expressiveShape(0, 4)) {
                    scope.launch { repository.setBool("autocorrect", it) }
                }
                if (config.autocorrectEnabled) {
                    Surface(
                        shape = SereneTokens.InnerShape,
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            AutocorrectMode.entries.forEach { mode ->
                                val selected = config.autocorrectMode == mode
                                Surface(
                                    onClick = { scope.launch { repository.setAutocorrectMode(mode) } },
                                    modifier = Modifier.weight(1f),
                                    shape = SereneTokens.SmallShape,
                                    color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                                ) {
                                    Text(
                                        text = mode.label,
                                        modifier = Modifier.padding(vertical = 8.dp),
                                        style = MaterialTheme.typography.labelMedium,
                                        color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                    )
                                }
                            }
                        }
                    }
                }
                ExpressiveSwitchRow("auto-caps", config.autoCap, expressiveShape(1, 4)) {
                    scope.launch { repository.setBool("autoCap", it) }
                }
                ExpressiveSwitchRow("double-space period", config.doubleSpacePeriod, expressiveShape(2, 4)) {
                    scope.launch { repository.setBool("doubleSpaceDot", it) }
                }
                ExpressiveSwitchRow("smart punctuation", config.smartPunctuation, expressiveShape(3, 4)) {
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
                    Text("smart tap zones", fontWeight = FontWeight.Medium)
                    Text(
                        text = "expands hitboxes of likely next letters",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    LiquidGlassSegmentedRow(
                        items = SmartTapMode.entries,
                        selectedItem = config.smartTapMode,
                        labelProvider = { it.label },
                        onSelect = { mode -> scope.launch { repository.setSmartTapMode(mode) } },
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text("suggestions bar", fontWeight = FontWeight.Medium)
                    Text(
                        text = "word candidates above keyboard",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    LiquidGlassSegmentedRow(
                        items = CandidateBarMode.entries,
                        selectedItem = config.candidateBarMode,
                        labelProvider = { it.label },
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
                        title = "123 quick popup delay",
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
                        title = "special chars hold delay",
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
                text = "text expander",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                ExpressiveSwitchRow("enable snippets", config.textExpanderEnabled, expressiveShape(0, 2)) {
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
                            Text("snippets (${config.textSnippets.size})", fontWeight = FontWeight.Medium)
                            Text(
                                text = "custom triggers & phrases",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = "open snippets",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        item {
            Text(
                text = "privacy & blacklist",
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
                        Text("incognito mode", fontWeight = FontWeight.Medium)
                        Text(
                            text = when (config.incognitoMode) {
                                IncognitoMode.AUTO -> "auto: activates in password & private browser fields"
                                IncognitoMode.ALWAYS_ON -> "always on: never learns words, touch bias or clips"
                                IncognitoMode.ALWAYS_OFF -> "always off: only password fields stay protected"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        LiquidGlassSegmentedRow(
                            items = IncognitoMode.entries,
                            selectedItem = config.incognitoMode,
                            labelProvider = { it.label },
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
                            Text("word blacklist (${config.wordBlacklist.size})", fontWeight = FontWeight.Medium)
                            Text(
                                text = "hide unwanted words from t9 & autocorrect",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Icon(
                            imageVector = Icons.Rounded.ChevronRight,
                            contentDescription = "open blacklist",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        item {
            Text(
                text = "dictionaries ($userWordCount local)",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                val dictEntries = listOf(
                    Triple("en", "english", hasEnExt),
                    Triple("ru", "russian", hasRuExt),
                    Triple("uk", "ukrainian", hasUkExt),
                )
                dictEntries.forEachIndexed { idx, (code, title, downloaded) ->
                    val isDictEnabled = code !in config.disabledExtendedDicts
                    DictDownloadRow(
                        title = title,
                        isDownloaded = downloaded,
                        isEnabled = isDictEnabled,
                        isLoading = downloadingLang == code,
                        progress = if (downloadingLang == code) dictProgress else null,
                        shape = expressiveShape(idx, dictEntries.size),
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

        item {
            Text(
                text = "keys & haptics",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
            )
            Spacer(modifier = Modifier.height(6.dp))
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                ExpressiveSwitchRow("instant key commit", config.instantKeyCommit, expressiveShape(0, 9)) {
                    scope.launch { repository.setBool("instantKeyCommit", it) }
                }
                ExpressiveSwitchRow("spacebar label", config.showSpacebarLabel, expressiveShape(1, 9)) {
                    scope.launch { repository.setBool("showSpaceLabel", it) }
                }
                ExpressiveSwitchRow("swipe space for language", config.spacebarSwipeLang, expressiveShape(2, 9)) {
                    scope.launch { repository.setBool("spaceSwipe", it) }
                }
                ExpressiveSwitchRow("hold spacebar for cursor", config.spacebarCursorControl, expressiveShape(3, 9)) {
                    scope.launch { repository.setBool("spacebarCursor", it) }
                }
                ExpressiveSwitchRow("swipe backspace to delete words", config.backspaceSwipeDelete, expressiveShape(4, 9)) {
                    scope.launch { repository.setBool("backspaceSwipeDel", it) }
                }
                ExpressiveSwitchRow("swipe down top bar to hide", config.swipeDownToHide, expressiveShape(5, 9)) {
                    scope.launch { repository.setBool("swipeDownHide", it) }
                }
                ExpressiveSwitchRow("one-time password paste chip", config.sensitiveOneTimePaste, expressiveShape(6, 9)) {
                    scope.launch { repository.setBool("sensitiveOneTimePaste", it) }
                }
                ExpressiveSwitchRow("number row", config.showNumberRow, expressiveShape(7, 9)) {
                    scope.launch { repository.setBool("showNumRow", it) }
                }
                ExpressiveSwitchRow("haptics", config.hapticEnabled, expressiveShape(8, 9)) {
                    scope.launch { repository.setBool("hapticEnabled", it) }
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
                        Text("haptic strength", fontWeight = FontWeight.Medium)
                        val levels = listOf(1 to "light", 2 to "medium", 3 to "crisp")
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
