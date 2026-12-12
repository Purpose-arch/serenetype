package com.serenetype.keyboard.ui
import com.serenetype.keyboard.data.*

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
import androidx.compose.foundation.lazy.LazyListScope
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


internal fun LazyListScope.typingKeysAndHapticsItems(
    config: KeyboardConfig,
    repository: SettingsRepository,
    scope: kotlinx.coroutines.CoroutineScope,
    s: AppStrings,
) {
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
