package com.serenetype.keyboard.ui

import java.util.Locale

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.serenetype.keyboard.data.DictionaryEngine
import com.serenetype.keyboard.data.LocalAppStrings
import com.serenetype.keyboard.data.addUserWordManual
import com.serenetype.keyboard.data.getUserWordsSnapshot
import com.serenetype.keyboard.data.languageDisplayName
import com.serenetype.keyboard.data.removeUserWord
import com.serenetype.keyboard.data.touchCalibCount
import com.serenetype.keyboard.data.touchCalibResetBtn
import com.serenetype.keyboard.data.touchCalibResetDone
import com.serenetype.keyboard.data.touchCalibTitle
import com.serenetype.keyboard.data.userDictAddWordHint
import com.serenetype.keyboard.data.userDictEmpty
import com.serenetype.keyboard.data.userDictSub
import com.serenetype.keyboard.data.userDictTitle
import com.serenetype.keyboard.input.TouchBiasStore
import com.serenetype.keyboard.theme.SereneMotion
import java.io.File
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
internal fun UserDictionarySheet(
    enabledLanguages: List<String>,
    activeLanguage: String,
    dictionary: DictionaryEngine,
    onWordsChanged: () -> Unit,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val s = LocalAppStrings.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val langs = remember(enabledLanguages, activeLanguage) {
        enabledLanguages.ifEmpty { listOf(activeLanguage) }
    }
    var selectedLang by remember(langs) {
        mutableStateOf(if (activeLanguage in langs) activeLanguage else langs.first())
    }
    var refreshTick by remember { mutableIntStateOf(0) }
    var searchQuery by remember { mutableStateOf("") }
    var newWordInput by remember { mutableStateOf("") }

    val touchBiasStore = remember {
        val deCtx = context.createDeviceProtectedStorageContext()
        TouchBiasStore(File(deCtx.filesDir, "touch_bias.json"))
    }
    var calibratedCount by remember { mutableIntStateOf(0) }
    var calibResetDone by remember { mutableStateOf(false) }

    androidx.compose.runtime.LaunchedEffect(Unit) {
        touchBiasStore.loadAsync()
        calibratedCount = touchBiasStore.calibratedKeyCount()
    }

    val words = remember(selectedLang, refreshTick) {
        dictionary.getUserWordsSnapshot(selectedLang)
    }
    val filteredWords = remember(words, searchQuery) {
        val q = searchQuery.trim().lowercase(Locale.ROOT)
        if (q.isEmpty()) words else words.filter { it.first.contains(q) }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        dragHandle = { GlassSheetDragHandle() },
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(topStart = SereneTokens.RadiusOuter, topEnd = SereneTokens.RadiusOuter),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column {
                Text(s.userDictTitle(), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
                Text(
                    s.userDictSub(),
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            // Adaptive Touch Calibration card
            Surface(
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
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text(s.touchCalibTitle(), fontWeight = FontWeight.Medium)
                        Text(
                            text = if (calibResetDone) s.touchCalibResetDone() else s.touchCalibCount(calibratedCount),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    LiquidGlassPillButton(
                        text = s.touchCalibResetBtn(),
                        onClick = {
                            touchBiasStore.resetAll(scope)
                            calibratedCount = 0
                            calibResetDone = true
                        },
                        compact = true,
                        enabled = calibratedCount > 0,
                        contentColor = MaterialTheme.colorScheme.primary,
                    )
                }
            }

            if (langs.size > 1) {
                LiquidGlassSegmentedRow(
                    items = langs,
                    selectedItem = selectedLang,
                    labelProvider = { s.languageDisplayName(it) },
                    onSelect = { selectedLang = it },
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                GlassTextField(
                    value = newWordInput,
                    onValueChange = { raw -> newWordInput = raw.filter { !it.isWhitespace() } },
                    placeholder = s.userDictAddWordHint(),
                    singleLine = true,
                    modifier = Modifier.weight(1f),
                )
                FilledTonalIconButton(
                    enabled = newWordInput.trim().length >= 2,
                    onClick = {
                        if (dictionary.addUserWordManual(newWordInput, selectedLang)) {
                            newWordInput = ""
                            refreshTick++
                            onWordsChanged()
                        }
                    },
                    shape = SereneTokens.InnerShape,
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = s.actionAdd, modifier = Modifier.size(18.dp))
                }
            }

            if (words.size > 6) {
                GlassTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = s.userDictTitle(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            AnimatedContent(
                targetState = filteredWords.isEmpty(),
                transitionSpec = { fadeIn(tween(140)) togetherWith fadeOut(tween(100)) },
                label = "UserDictEmpty",
            ) { isEmpty ->
                if (isEmpty) {
                    Surface(
                        shape = SereneTokens.InnerShape,
                        color = MaterialTheme.colorScheme.surfaceContainer,
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(s.userDictEmpty(), color = MaterialTheme.colorScheme.onSurfaceVariant, fontSize = 13.sp)
                        }
                    }
                } else {
                    FlowRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .animateContentSize(SereneMotion.AppleResize),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        filteredWords.take(120).forEach { (word, count) ->
                            InputChip(
                                selected = false,
                                onClick = {
                                    dictionary.removeUserWord(word, selectedLang)
                                    refreshTick++
                                    onWordsChanged()
                                },
                                label = { Text("$word · $count") },
                                trailingIcon = {
                                    IconButton(
                                        onClick = {
                                            dictionary.removeUserWord(word, selectedLang)
                                            refreshTick++
                                            onWordsChanged()
                                        },
                                        modifier = Modifier.size(18.dp),
                                    ) {
                                        Icon(
                                            Icons.Rounded.Close,
                                            contentDescription = s.actionRemove,
                                            modifier = Modifier.size(14.dp),
                                        )
                                    }
                                },
                                shape = SereneTokens.InnerShape,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun UserDictionaryLinkCard(
    userWordCount: Int,
    onClick: () -> Unit,
) {
    val s = LocalAppStrings.current
    Surface(
        onClick = onClick,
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
                Text("${s.userDictTitle()} ($userWordCount)", fontWeight = FontWeight.Medium)
                Text(
                    text = s.userDictSub(),
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Icon(
                imageVector = Icons.Rounded.ChevronRight,
                contentDescription = s.userDictTitle(),
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
