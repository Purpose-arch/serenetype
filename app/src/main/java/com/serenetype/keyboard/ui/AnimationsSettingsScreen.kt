package com.serenetype.keyboard.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.serenetype.keyboard.data.*
import kotlinx.coroutines.launch

@Composable
fun AnimationsSettingsScreen(
    config: KeyboardConfig,
    repository: SettingsRepository
) {
    val scope = rememberCoroutineScope()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        contentPadding = PaddingValues(vertical = 8.dp)
    ) {
        item(contentType = "preset") {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = SereneTokens.OuterShape,
                color = MaterialTheme.colorScheme.surfaceContainerLow
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("preset", fontWeight = FontWeight.Medium)
                    Text(
                        text = when (config.animPreset) {
                            AnimationPreset.OFF -> "all keyboard animations disabled"
                            AnimationPreset.BALANCED -> "clean, fast fades & minimal motion"
                            AnimationPreset.FLUID -> "signature radial wave, slide & fly-out physics"
                            AnimationPreset.CUSTOM -> "custom per-transition configuration"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    LiquidGlassSegmentedRow(
                        items = AnimationPreset.entries,
                        selectedItem = config.animPreset,
                        labelProvider = { it.label },
                        onSelect = { preset ->
                            scope.launch { repository.applyAnimationPreset(preset) }
                        }
                    )
                }
            }
        }

        item(contentType = "sym_header") {
            Text("symbols & layers", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
        }

        item(contentType = "sym_enter") {
            AnimOptionCard(
                title = "123 enter",
                subtitle = "opening numbers & symbols",
                items = SymEnterAnim.entries,
                selected = config.symEnterAnim,
                labelProvider = { it.label },
                onSelect = { scope.launch { repository.setCustomAnimation(symEnter = it) } }
            )
        }

        item(contentType = "sym_return") {
            AnimOptionCard(
                title = "abc return",
                subtitle = "returning back to letters",
                items = SymReturnAnim.entries,
                selected = config.symReturnAnim,
                labelProvider = { it.label },
                onSelect = { scope.launch { repository.setCustomAnimation(symReturn = it) } }
            )
        }

        item(contentType = "sym_switch") {
            AnimOptionCard(
                title = "123 ↔ #+= switch",
                subtitle = "switching between symbol pages",
                items = SymSwitchAnim.entries,
                selected = config.symSwitchAnim,
                labelProvider = { it.label },
                onSelect = { scope.launch { repository.setCustomAnimation(symSwitch = it) } }
            )
        }

        item(contentType = "panels_header") {
            Text("panels & popups", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
        }

        item(contentType = "emoji_panel") {
            AnimOptionCard(
                title = "emoji panel",
                subtitle = "opening & grid wave",
                items = PanelAnim.entries,
                selected = config.emojiPanelAnim,
                labelProvider = { it.label },
                onSelect = { scope.launch { repository.setCustomAnimation(emojiPanel = it) } }
            )
        }

        item(contentType = "clip_panel") {
            AnimOptionCard(
                title = "clipboard panel",
                subtitle = "opening & card cascade",
                items = PanelAnim.entries,
                selected = config.clipboardPanelAnim,
                labelProvider = { it.label },
                onSelect = { scope.launch { repository.setCustomAnimation(clipboardPanel = it) } }
            )
        }

        item(contentType = "clip_del") {
            AnimOptionCard(
                title = "clipboard delete",
                subtitle = "swipe-to-delete card exit",
                items = ClipDeleteAnim.entries,
                selected = config.clipboardDeleteAnim,
                labelProvider = { it.label },
                onSelect = { scope.launch { repository.setCustomAnimation(clipboardDelete = it) } }
            )
        }

        item(contentType = "quick_popup") {
            AnimOptionCard(
                title = "hold 123 popup",
                subtitle = "quick symbol tray when holding 123",
                items = QuickPopupAnim.entries,
                selected = config.quickSymbolPopupAnim,
                labelProvider = { it.label },
                onSelect = { scope.launch { repository.setCustomAnimation(quickPopup = it) } }
            )
        }

        item(contentType = "emoji_scroll") {
            AnimOptionCard(
                title = "emoji scroll",
                subtitle = "animating emojis while scrolling",
                items = ScrollAnim.entries,
                selected = config.emojiScrollAnim,
                labelProvider = { it.label },
                onSelect = { scope.launch { repository.setCustomAnimation(emojiScroll = it) } }
            )
        }

        item(contentType = "clip_scroll") {
            AnimOptionCard(
                title = "clipboard scroll",
                subtitle = "animating cards while scrolling",
                items = ScrollAnim.entries,
                selected = config.clipboardScrollAnim,
                labelProvider = { it.label },
                onSelect = { scope.launch { repository.setCustomAnimation(clipboardScroll = it) } }
            )
        }
    }
}

@Composable
private fun <T> AnimOptionCard(
    title: String,
    subtitle: String,
    items: List<T>,
    selected: T,
    labelProvider: (T) -> String,
    onSelect: (T) -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = SereneTokens.OuterShape,
        color = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Column {
                Text(title, fontWeight = FontWeight.Medium)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            LiquidGlassSegmentedRow(
                items = items,
                selectedItem = selected,
                labelProvider = labelProvider,
                onSelect = onSelect
            )
        }
    }
}
