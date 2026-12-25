package com.serenetype.keyboard.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import com.serenetype.keyboard.data.AnimationPreset
import com.serenetype.keyboard.data.ClipDeleteAnim
import com.serenetype.keyboard.data.KeyboardConfig
import com.serenetype.keyboard.data.LocalAppStrings
import com.serenetype.keyboard.data.PanelAnim
import com.serenetype.keyboard.data.QuickPopupAnim
import com.serenetype.keyboard.data.ScrollAnim
import com.serenetype.keyboard.data.SettingsRepository
import com.serenetype.keyboard.data.SymEnterAnim
import com.serenetype.keyboard.data.SymReturnAnim
import com.serenetype.keyboard.data.SymSwitchAnim
import com.serenetype.keyboard.data.applyAnimationPreset
import com.serenetype.keyboard.data.labelFor
import com.serenetype.keyboard.data.setCustomAnimation
import com.serenetype.keyboard.theme.SereneGlassTokens
import com.serenetype.keyboard.theme.SereneMotion
import com.serenetype.keyboard.theme.sereneGlass
import com.serenetype.keyboard.theme.sereneRowSurface
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun AnimationsSettingsScreen(
    config: KeyboardConfig,
    repository: SettingsRepository
) {
    val scope = rememberCoroutineScope()
    val s = LocalAppStrings.current
    val isDark = MaterialTheme.colorScheme.surface.luminance() < 0.5f
    val cardFill = MaterialTheme.colorScheme.surfaceContainerLow
    val borderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = if (isDark) 0.28f else 0.45f)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(vertical = 8.dp)
    ) {
        item(contentType = "preset") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .sereneRowSurface(
                        shape = SereneTokens.OuterShape,
                        fillColor = cardFill,
                        borderColor = borderColor
                    )
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = s.animPresetTitle,
                        fontWeight = FontWeight.Medium,
                        style = MaterialTheme.typography.titleSmall
                    )
                    Box(
                        modifier = Modifier
                            .sereneGlass(
                                shape = CircleShape,
                                fillColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (isDark) 0.55f else 0.72f),
                                rimTop = SereneGlassTokens.rimTop(isDark),
                                rimBottom = SereneGlassTokens.rimBottom(isDark),
                                specularTopAlpha = SereneGlassTokens.SPECULAR_TOP_BUTTON,
                                enabled = config.animPreset != AnimationPreset.OFF
                            )
                            .padding(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Text(
                            text = s.labelFor(config.animPreset),
                            style = MaterialTheme.typography.labelSmall,
                            letterSpacing = (-0.2).sp,
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                }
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
                MotionPreviewStrip(
                    preset = config.animPreset,
                    isDark = isDark
                )
                LiquidGlassSegmentedRow(
                    items = AnimationPreset.entries,
                    selectedItem = config.animPreset,
                    labelProvider = { s.labelFor(it) },
                    onSelect = { preset ->
                        scope.launch { repository.applyAnimationPreset(preset) }
                    }
                )
            }
        }

        item(contentType = "sym_header") {
            Text(
                text = s.animSymbolsHeader,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(start = 4.dp, top = 4.dp)
            )
        }

        item(contentType = "sym_group") {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                AnimOptionCard(
                    title = s.animSymEnter,
                    subtitle = s.animSymEnterSub,
                    items = SymEnterAnim.entries,
                    selected = config.symEnterAnim,
                    labelProvider = { s.labelFor(it) },
                    shape = expressiveShape(0, 3),
                    fillColor = cardFill,
                    borderColor = borderColor,
                    onSelect = { scope.launch { repository.setCustomAnimation(symEnter = it) } }
                )
                AnimOptionCard(
                    title = s.animSymReturn,
                    subtitle = s.animSymReturnSub,
                    items = SymReturnAnim.entries,
                    selected = config.symReturnAnim,
                    labelProvider = { s.labelFor(it) },
                    shape = expressiveShape(1, 3),
                    fillColor = cardFill,
                    borderColor = borderColor,
                    onSelect = { scope.launch { repository.setCustomAnimation(symReturn = it) } }
                )
                AnimOptionCard(
                    title = s.animSymSwitch,
                    subtitle = s.animSymSwitchSub,
                    items = SymSwitchAnim.entries,
                    selected = config.symSwitchAnim,
                    labelProvider = { s.labelFor(it) },
                    shape = expressiveShape(2, 3),
                    fillColor = cardFill,
                    borderColor = borderColor,
                    onSelect = { scope.launch { repository.setCustomAnimation(symSwitch = it) } }
                )
            }
        }

        item(contentType = "panels_header") {
            Text(
                text = s.animPanelsHeader,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(start = 4.dp, top = 4.dp)
            )
        }

        item(contentType = "panels_group") {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                AnimOptionCard(
                    title = s.animEmojiPanel,
                    subtitle = s.animEmojiPanelSub,
                    items = PanelAnim.entries,
                    selected = config.emojiPanelAnim,
                    labelProvider = { s.labelFor(it) },
                    shape = expressiveShape(0, 6),
                    fillColor = cardFill,
                    borderColor = borderColor,
                    onSelect = { scope.launch { repository.setCustomAnimation(emojiPanel = it) } }
                )
                AnimOptionCard(
                    title = s.animClipPanel,
                    subtitle = s.animClipPanelSub,
                    items = PanelAnim.entries,
                    selected = config.clipboardPanelAnim,
                    labelProvider = { s.labelFor(it) },
                    shape = expressiveShape(1, 6),
                    fillColor = cardFill,
                    borderColor = borderColor,
                    onSelect = { scope.launch { repository.setCustomAnimation(clipboardPanel = it) } }
                )
                AnimOptionCard(
                    title = s.animClipDelete,
                    subtitle = s.animClipDeleteSub,
                    items = ClipDeleteAnim.entries,
                    selected = config.clipboardDeleteAnim,
                    labelProvider = { s.labelFor(it) },
                    shape = expressiveShape(2, 6),
                    fillColor = cardFill,
                    borderColor = borderColor,
                    onSelect = { scope.launch { repository.setCustomAnimation(clipboardDelete = it) } }
                )
                AnimOptionCard(
                    title = s.animQuickPopup,
                    subtitle = s.animQuickPopupSub,
                    items = QuickPopupAnim.entries,
                    selected = config.quickSymbolPopupAnim,
                    labelProvider = { s.labelFor(it) },
                    shape = expressiveShape(3, 6),
                    fillColor = cardFill,
                    borderColor = borderColor,
                    onSelect = { scope.launch { repository.setCustomAnimation(quickPopup = it) } }
                )
                AnimOptionCard(
                    title = s.animEmojiScroll,
                    subtitle = s.animEmojiScrollSub,
                    items = ScrollAnim.entries,
                    selected = config.emojiScrollAnim,
                    labelProvider = { s.labelFor(it) },
                    shape = expressiveShape(4, 6),
                    fillColor = cardFill,
                    borderColor = borderColor,
                    onSelect = { scope.launch { repository.setCustomAnimation(emojiScroll = it) } }
                )
                AnimOptionCard(
                    title = s.animClipScroll,
                    subtitle = s.animClipScrollSub,
                    items = ScrollAnim.entries,
                    selected = config.clipboardScrollAnim,
                    labelProvider = { s.labelFor(it) },
                    shape = expressiveShape(5, 6),
                    fillColor = cardFill,
                    borderColor = borderColor,
                    onSelect = { scope.launch { repository.setCustomAnimation(clipboardScroll = it) } }
                )
            }
        }
    }
}

@Composable
private fun MotionPreviewStrip(
    preset: AnimationPreset,
    isDark: Boolean
) {
    var activeIndex by remember { mutableIntStateOf(0) }
    val reducedMotion = rememberReducedMotion()
    val animEnabled = preset != AnimationPreset.OFF && !reducedMotion

    LaunchedEffect(preset, animEnabled) {
        if (!animEnabled) return@LaunchedEffect
        activeIndex = (activeIndex + 1) % 3
        delay(260)
        activeIndex = (activeIndex + 1) % 3
    }

    val spec = when {
        !animEnabled -> snap()
        preset == AnimationPreset.BALANCED -> SereneMotion.Snap
        preset == AnimationPreset.FLUID -> SereneMotion.DockJelly
        else -> SereneMotion.Morph
    }

    val fill = MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = if (isDark) 0.52f else 0.78f)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(34.dp)
            .sereneGlass(
                shape = CircleShape,
                fillColor = fill,
                rimTop = SereneGlassTokens.rimTop(isDark),
                rimBottom = SereneGlassTokens.rimBottom(isDark),
                specularTopAlpha = SereneGlassTokens.SPECULAR_TOP_DEFAULT,
                enabled = animEnabled
            )
            .padding(3.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        repeat(3) { idx ->
            val selected = activeIndex == idx
            val barInteraction = remember { MutableInteractionSource() }
            val barPressed by barInteraction.collectIsPressedAsState()
            val scale by animateFloatAsState(
                targetValue = when {
                    barPressed -> 0.84f
                    selected -> 1.0f
                    else -> 0.90f
                },
                animationSpec = if (barPressed && animEnabled) SereneMotion.PressSpring else spec,
                label = "motionPreviewScale"
            )
            val alpha by animateFloatAsState(
                targetValue = if (selected) 1.0f else 0.28f,
                animationSpec = spec,
                label = "motionPreviewAlpha"
            )
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxSize()
                    .graphicsLayer {
                        scaleX = scale
                        scaleY = scale
                        this.alpha = alpha
                    }
                    .background(
                        color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        shape = CircleShape
                    )
                    .clickable(
                        interactionSource = barInteraction,
                        indication = null
                    ) { activeIndex = idx }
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
    shape: Shape,
    fillColor: Color,
    borderColor: Color,
    onSelect: (T) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .sereneRowSurface(
                shape = shape,
                fillColor = fillColor,
                borderColor = borderColor
            )
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Column {
            Text(title, fontWeight = FontWeight.Medium)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        LiquidGlassSegmentedRow(
            items = items,
            selectedItem = selected,
            labelProvider = labelProvider,
            onSelect = onSelect
        )
    }
}
