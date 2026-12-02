package com.serenetype.keyboard.ui

import android.content.Context
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme

import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import com.serenetype.keyboard.BuildConfig
import com.serenetype.keyboard.data.EmojiFontManager
import com.serenetype.keyboard.data.KeyboardConfig
import com.serenetype.keyboard.data.SettingsRepository
import com.serenetype.keyboard.data.SplitKeyboardMode
import com.serenetype.keyboard.theme.KeyboardPalette
import kotlinx.coroutines.launch

@Composable
internal fun AppearanceSettingsScreen(
    context: Context,
    config: KeyboardConfig,
    previewPalette: KeyboardPalette,
    repository: SettingsRepository,
    hasEmojiFont: Boolean,
    downloadingEmojiFont: Boolean,
    emojiFontProgress: Float?,
    onStartEmojiDownload: () -> Unit,
    onEmojiDeleted: () -> Unit,
) {
    val scope = rememberCoroutineScope()

    var cornerRadiusDraft by remember(config.cornerRadiusDp) { mutableFloatStateOf(config.cornerRadiusDp) }
    var funcCornerRadiusDraft by remember(config.funcCornerRadiusDp) { mutableFloatStateOf(config.funcCornerRadiusDp) }
    var topBarCornerRadiusDraft by remember(config.topBarCornerRadiusDp) { mutableFloatStateOf(config.topBarCornerRadiusDp) }
    var hGapDraft by remember(config.horizontalGapDp) { mutableFloatStateOf(config.horizontalGapDp) }
    var vGapDraft by remember(config.verticalGapDp) { mutableFloatStateOf(config.verticalGapDp) }
    var textSizeDraft by remember(config.keyTextSizeSp) { mutableFloatStateOf(config.keyTextSizeSp) }
    var topCornerDraft by remember(config.topCornerRadiusDp) { mutableFloatStateOf(config.topCornerRadiusDp) }
    var slidersExpanded by remember { mutableStateOf(false) }

    val previewConfig = remember(
        config,
        cornerRadiusDraft,
        funcCornerRadiusDraft,
        topBarCornerRadiusDraft,
        hGapDraft,
        vGapDraft,
        textSizeDraft,
        topCornerDraft,
    ) {
        config.copy(
            cornerRadiusDp = cornerRadiusDraft,
            funcCornerRadiusDp = funcCornerRadiusDraft,
            topBarCornerRadiusDp = topBarCornerRadiusDraft,
            horizontalGapDp = hGapDraft,
            verticalGapDp = vGapDraft,
            keyTextSizeSp = textSizeDraft,
            topCornerRadiusDp = topCornerDraft,
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        contentPadding = PaddingValues(vertical = 8.dp),
    ) {
        item {
            KeyboardMiniPreview(
                config = previewConfig,
                palette = previewPalette,
            )
        }

        item {
            ExpandableGlassSection(
                title = "size & spacing",
                summary = "${cornerRadiusDraft.toInt()} dp key · ${topBarCornerRadiusDraft.toInt()} dp bar · ${formatCleanFloat(textSizeDraft)} sp",
                expanded = slidersExpanded,
                onToggle = { slidersExpanded = !slidersExpanded },
            ) {
                SliderItem(
                    title = "key radius",
                    valueText = "${formatCleanFloat(cornerRadiusDraft)} dp",
                    value = cornerRadiusDraft,
                    range = 0f..20f,
                    onChange = { cornerRadiusDraft = it },
                    onChangeFinished = { scope.launch { repository.setFloat("cornerRadius", cornerRadiusDraft) } },
                )
                SliderItem(
                    title = "func radius",
                    valueText = "${formatCleanFloat(funcCornerRadiusDraft)} dp",
                    value = funcCornerRadiusDraft,
                    range = 0f..20f,
                    onChange = { funcCornerRadiusDraft = it },
                    onChangeFinished = { scope.launch { repository.setFloat("funcCornerRadius", funcCornerRadiusDraft) } },
                )
                SliderItem(
                    title = "top bar radius",
                    valueText = "${formatCleanFloat(topBarCornerRadiusDraft)} dp",
                    value = topBarCornerRadiusDraft,
                    range = 0f..20f,
                    onChange = { topBarCornerRadiusDraft = it },
                    onChangeFinished = { scope.launch { repository.setFloat("topBarCornerRadius", topBarCornerRadiusDraft) } },
                )
                SliderItem(
                    title = "top sheet radius",
                    valueText = "${topCornerDraft.toInt()} dp",
                    value = topCornerDraft,
                    range = 0f..32f,
                    onChange = { topCornerDraft = it },
                    onChangeFinished = { scope.launch { repository.setFloat("topCornerRadius", topCornerDraft) } },
                )
                SliderItem(
                    title = "horizontal gap",
                    valueText = "${formatCleanFloat(hGapDraft)} dp",
                    value = hGapDraft,
                    range = 1f..8f,
                    onChange = { hGapDraft = it },
                    onChangeFinished = { scope.launch { repository.setFloat("hGap", hGapDraft) } },
                )
                SliderItem(
                    title = "vertical gap",
                    valueText = "${formatCleanFloat(vGapDraft)} dp",
                    value = vGapDraft,
                    range = 2f..14f,
                    onChange = { vGapDraft = it },
                    onChangeFinished = { scope.launch { repository.setFloat("vGap", vGapDraft) } },
                )
                SliderItem(
                    title = "font size",
                    valueText = "${formatCleanFloat(textSizeDraft)} sp",
                    value = textSizeDraft,
                    range = 16f..30f,
                    onChange = { textSizeDraft = it },
                    onChangeFinished = { scope.launch { repository.setFloat("textSize", textSizeDraft) } },
                )
            }
        }

        item {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                ExpressiveSwitchRow("glass specular rim", config.glassSpecularRim, expressiveShape(0, 5)) {
                    scope.launch { repository.setBool("glassSpecularRim", it) }
                }
                ExpressiveSwitchRow("key shadow", config.showKeyShadow, expressiveShape(1, 5)) {
                    scope.launch { repository.setBool("showShadow", it) }
                }
                ExpressiveSwitchRow("key border", config.showKeyBorder, expressiveShape(2, 5)) {
                    scope.launch { repository.setBool("showBorder", it) }
                }
                ExpressiveSwitchRow("key popup", config.showKeyPopup, expressiveShape(3, 5)) {
                    scope.launch { repository.setBool("showPopup", it) }
                }
                ExpressiveSwitchRow("show on hardware keyboard", config.showSoftOnHardwareKeyboard, expressiveShape(4, 5)) {
                    scope.launch { repository.setBool("showSoftOnHwKeyboard", it) }
                }
            }
        }

        item {
            Surface(
                shape = SereneTokens.OuterShape,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text("split keyboard", fontWeight = FontWeight.Medium)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        SplitKeyboardMode.entries.forEach { mode ->
                            val selected = config.splitKeyboardMode == mode
                            Surface(
                                onClick = { scope.launch { repository.setSplitKeyboardMode(mode) } },
                                modifier = Modifier.weight(1f),
                                shape = SereneTokens.InnerShape,
                                color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                            ) {
                                Text(
                                    text = mode.label,
                                    modifier = Modifier.padding(vertical = 10.dp),
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                                )
                            }
                        }
                    }
                }
            }
        }

        item {
            Surface(
                onClick = {
                    if (!BuildConfig.IS_OFFLINE_BUILD && !downloadingEmojiFont && !hasEmojiFont) {
                        onStartEmojiDownload()
                    }
                },
                shape = SereneTokens.OuterShape,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("apple color emoji", fontWeight = FontWeight.Medium)
                        Text(
                            text = when {
                                downloadingEmojiFont && emojiFontProgress != null ->
                                    "downloading ${(emojiFontProgress * 100).toInt()}%"
                                downloadingEmojiFont -> "downloading…"
                                BuildConfig.IS_OFFLINE_BUILD && config.appleEmojiFontEnabled -> "bundled offline · active"
                                BuildConfig.IS_OFFLINE_BUILD -> "bundled offline · disabled"
                                hasEmojiFont && config.appleEmojiFontEnabled -> "ios emoji font active"
                                hasEmojiFont -> "downloaded · disabled"
                                else -> "optional download · uses system font otherwise"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    when {
                        downloadingEmojiFont -> {
                            val p = emojiFontProgress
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
                        hasEmojiFont -> Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            LiquidGlassSwitch(
                                checked = config.appleEmojiFontEnabled,
                                onCheckedChange = { enabled ->
                                    scope.launch {
                                        repository.setAppleEmojiFontEnabled(enabled)
                                        EmojiFontManager.setEnabled(context, enabled)
                                    }
                                },
                            )
                            if (!BuildConfig.IS_OFFLINE_BUILD) {
                                IconButton(
                                    onClick = {
                                        scope.launch {
                                            EmojiFontManager.deleteAppleEmojiFont(context)
                                            onEmojiDeleted()
                                        }
                                    },
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = "remove emoji font",
                                        modifier = Modifier.size(19.dp),
                                    )
                                }
                            }
                        }
                        else -> Icon(
                            imageVector = Icons.Rounded.Download,
                            contentDescription = "download",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }
    }
}
