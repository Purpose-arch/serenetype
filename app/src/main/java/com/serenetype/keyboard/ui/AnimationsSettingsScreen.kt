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
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.sp
import com.serenetype.keyboard.theme.SereneMotion
import kotlinx.coroutines.launch

@Composable
fun AnimationsSettingsScreen(
    config: KeyboardConfig,
    repository: SettingsRepository
) {
    val scope = rememberCoroutineScope()
    val s = LocalAppStrings.current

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
                    Text(s.animPresetTitle, fontWeight = FontWeight.Medium)
                    Text(
                        text = when (config.animPreset) {
                            AnimationPreset.OFF -> s.animDescOff
                            AnimationPreset.BALANCED -> s.animDescMinimal
                            AnimationPreset.FLUID -> s.animDescApple
                            AnimationPreset.CUSTOM -> s.animDescCustom
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    LiquidGlassSegmentedRow(
                        items = AnimationPreset.entries,
                        selectedItem = config.animPreset,
                        labelProvider = { s.labelFor(it) },
                        onSelect = { preset ->
                            scope.launch { repository.applyAnimationPreset(preset) }
                        }
                    )
                    AnimLiveKeyPreview(
                        animPreset = config.animPreset,
                        hint = s.animTapPreviewHint(),
                    )
                }
            }
        }

        item(contentType = "sym_header") {
            Text(s.animSymbolsHeader, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
        }

        item(contentType = "sym_enter") {
            AnimOptionCard(
                title = s.animSymEnter,
                subtitle = s.animSymEnterSub,
                items = SymEnterAnim.entries,
                selected = config.symEnterAnim,
                labelProvider = { s.labelFor(it) },
                onSelect = { scope.launch { repository.setCustomAnimation(symEnter = it) } }
            )
        }

        item(contentType = "sym_return") {
            AnimOptionCard(
                title = s.animSymReturn,
                subtitle = s.animSymReturnSub,
                items = SymReturnAnim.entries,
                selected = config.symReturnAnim,
                labelProvider = { s.labelFor(it) },
                onSelect = { scope.launch { repository.setCustomAnimation(symReturn = it) } }
            )
        }

        item(contentType = "sym_switch") {
            AnimOptionCard(
                title = s.animSymSwitch,
                subtitle = s.animSymSwitchSub,
                items = SymSwitchAnim.entries,
                selected = config.symSwitchAnim,
                labelProvider = { s.labelFor(it) },
                onSelect = { scope.launch { repository.setCustomAnimation(symSwitch = it) } }
            )
        }

        item(contentType = "panels_header") {
            Text(s.animPanelsHeader, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
        }

        item(contentType = "emoji_panel") {
            AnimOptionCard(
                title = s.animEmojiPanel,
                subtitle = s.animEmojiPanelSub,
                items = PanelAnim.entries,
                selected = config.emojiPanelAnim,
                labelProvider = { s.labelFor(it) },
                onSelect = { scope.launch { repository.setCustomAnimation(emojiPanel = it) } }
            )
        }

        item(contentType = "clip_panel") {
            AnimOptionCard(
                title = s.animClipPanel,
                subtitle = s.animClipPanelSub,
                items = PanelAnim.entries,
                selected = config.clipboardPanelAnim,
                labelProvider = { s.labelFor(it) },
                onSelect = { scope.launch { repository.setCustomAnimation(clipboardPanel = it) } }
            )
        }

        item(contentType = "clip_del") {
            AnimOptionCard(
                title = s.animClipDelete,
                subtitle = s.animClipDeleteSub,
                items = ClipDeleteAnim.entries,
                selected = config.clipboardDeleteAnim,
                labelProvider = { s.labelFor(it) },
                onSelect = { scope.launch { repository.setCustomAnimation(clipboardDelete = it) } }
            )
        }

        item(contentType = "quick_popup") {
            AnimOptionCard(
                title = s.animQuickPopup,
                subtitle = s.animQuickPopupSub,
                items = QuickPopupAnim.entries,
                selected = config.quickSymbolPopupAnim,
                labelProvider = { s.labelFor(it) },
                onSelect = { scope.launch { repository.setCustomAnimation(quickPopup = it) } }
            )
        }

        item(contentType = "emoji_scroll") {
            AnimOptionCard(
                title = s.animEmojiScroll,
                subtitle = s.animEmojiScrollSub,
                items = ScrollAnim.entries,
                selected = config.emojiScrollAnim,
                labelProvider = { s.labelFor(it) },
                onSelect = { scope.launch { repository.setCustomAnimation(emojiScroll = it) } }
            )
        }

        item(contentType = "clip_scroll") {
            AnimOptionCard(
                title = s.animClipScroll,
                subtitle = s.animClipScrollSub,
                items = ScrollAnim.entries,
                selected = config.clipboardScrollAnim,
                labelProvider = { s.labelFor(it) },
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

@Composable
private fun AnimLiveKeyPreview(
    animPreset: AnimationPreset,
    hint: String,
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val animEnabled = animPreset != AnimationPreset.OFF
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.90f else 1f,
        animationSpec = when (animPreset) {
            AnimationPreset.OFF -> tween(0)
            AnimationPreset.BALANCED -> tween(70)
            else -> SereneMotion.PressSpring
        },
        label = "AnimLiveKeyScale",
    )
    val bg by animateColorAsState(
        targetValue = if (isPressed) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
        animationSpec = if (animEnabled) tween(90) else tween(0),
        label = "AnimLiveKeyBg",
    )
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = hint,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Box(
            modifier = Modifier
                .size(width = 58.dp, height = 40.dp)
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                }
                .clip(RoundedCornerShape(10.dp))
                .background(bg)
                .border(
                    0.8.dp,
                    MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                    RoundedCornerShape(10.dp),
                )
                .clickable(
                    interactionSource = interactionSource,
                    indication = LocalIndication.current,
                    onClick = {},
                ),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = "a",
                fontSize = 18.sp,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}
