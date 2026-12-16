package com.serenetype.keyboard.ui
import com.serenetype.keyboard.data.*

import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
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
import com.serenetype.keyboard.data.AppLocaleManager
import com.serenetype.keyboard.data.EmojiFontManager
import com.serenetype.keyboard.data.KeyboardConfig
import com.serenetype.keyboard.data.LocalAppStrings
import com.serenetype.keyboard.data.OneHandedMode
import com.serenetype.keyboard.data.SettingsRepository
import com.serenetype.keyboard.data.SplitKeyboardMode
import com.serenetype.keyboard.data.StylePreset
import com.serenetype.keyboard.data.formFactorTitle
import com.serenetype.keyboard.data.labelFor
import com.serenetype.keyboard.data.oneHandedModeTitle
import com.serenetype.keyboard.data.statusOffLabel
import com.serenetype.keyboard.data.stylePresetsTitle
import com.serenetype.keyboard.data.syncConcentricLabel
import com.serenetype.keyboard.data.visualDetailsTitle
import com.serenetype.keyboard.theme.KeyboardPalette
import com.serenetype.keyboard.theme.SereneMotion
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

private fun detectActiveStylePreset(config: KeyboardConfig): StylePreset? {
    fun approx(a: Float, b: Float) = abs(a - b) < 0.35f
    return when {
        approx(config.topCornerRadiusDp, 24.0f) && approx(config.cornerRadiusDp, 8.0f) && !config.showKeyShadow && config.glassSpecularRim -> StylePreset.MINIMAL
        approx(config.topCornerRadiusDp, 24.8f) && approx(config.cornerRadiusDp, 7.5f) && config.showKeyShadow && config.glassSpecularRim -> StylePreset.IOS_26_GLASS
        approx(config.topCornerRadiusDp, 0.0f) && approx(config.keyHeightDp, 47.0f) && !config.glassSpecularRim -> StylePreset.CLASSIC
        approx(config.topCornerRadiusDp, 20.0f) && approx(config.horizontalGapDp, 4.0f) && approx(config.keyTextSizeSp, 22.0f) -> StylePreset.COMPACT
        else -> null
    }
}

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
    val s = LocalAppStrings.current
    var langExpanded by remember { mutableStateOf(false) }
    var formFactorExpanded by remember { mutableStateOf(false) }
    var slidersExpanded by remember { mutableStateOf(false) }
    var detailsExpanded by remember { mutableStateOf(false) }

    var cornerRadiusDraft by remember(config.cornerRadiusDp) { mutableFloatStateOf(config.cornerRadiusDp) }
    var funcCornerRadiusDraft by remember(config.funcCornerRadiusDp) { mutableFloatStateOf(config.funcCornerRadiusDp) }
    var topBarCornerRadiusDraft by remember(config.topBarCornerRadiusDp) { mutableFloatStateOf(config.topBarCornerRadiusDp) }
    var hGapDraft by remember(config.horizontalGapDp) { mutableFloatStateOf(config.horizontalGapDp) }
    var vGapDraft by remember(config.verticalGapDp) { mutableFloatStateOf(config.verticalGapDp) }
    var textSizeDraft by remember(config.keyTextSizeSp) { mutableFloatStateOf(config.keyTextSizeSp) }
    var topCornerDraft by remember(config.topCornerRadiusDp) { mutableFloatStateOf(config.topCornerRadiusDp) }
    var floatingWidthDraft by remember(config.floatingWidthFraction) { mutableFloatStateOf(config.floatingWidthFraction) }

    val previewConfig = remember(
        config,
        cornerRadiusDraft,
        funcCornerRadiusDraft,
        topBarCornerRadiusDraft,
        hGapDraft,
        vGapDraft,
        textSizeDraft,
        topCornerDraft,
        floatingWidthDraft,
    ) {
        config.copy(
            cornerRadiusDp = cornerRadiusDraft,
            funcCornerRadiusDp = funcCornerRadiusDraft,
            topBarCornerRadiusDp = topBarCornerRadiusDraft,
            horizontalGapDp = hGapDraft,
            verticalGapDp = vGapDraft,
            keyTextSizeSp = textSizeDraft,
            topCornerRadiusDp = topCornerDraft,
            floatingWidthFraction = floatingWidthDraft,
        )
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 6.dp)
        ) {
            KeyboardMiniPreview(
                config = previewConfig,
                palette = previewPalette,
            )
        }

        LazyColumn(
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
            contentPadding = PaddingValues(top = 4.dp, bottom = 12.dp),
        ) {

        item {
            val activePreset = remember(config) { detectActiveStylePreset(config) }
            Surface(
                shape = SereneTokens.OuterShape,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(s.stylePresetsTitle(), fontWeight = FontWeight.Medium)
                    LiquidGlassSegmentedRow(
                        items = StylePreset.entries,
                        selectedItem = activePreset,
                        labelProvider = { s.labelFor(it) },
                        onSelect = { preset -> scope.launch { repository.applyStylePreset(preset) } },
                    )
                }
            }
        }

        item {
            val formSummary = buildList {
                if (config.floatingModeEnabled) add("${s.floatingModeTitle} ${(floatingWidthDraft * 100).roundToInt()}%")
                if (config.oneHandedMode != OneHandedMode.OFF) add(s.labelFor(config.oneHandedMode))
                val splitTxt = when (config.splitKeyboardMode) {
                    SplitKeyboardMode.AUTO -> s.splitAuto
                    SplitKeyboardMode.ON -> s.splitOn
                    SplitKeyboardMode.OFF -> s.splitOff
                }
                add("${s.splitKeyboardTitle}: $splitTxt")
            }.joinToString(" · ")

            ExpandableGlassSection(
                title = s.formFactorTitle(),
                summary = formSummary,
                expanded = formFactorExpanded,
                onToggle = { formFactorExpanded = !formFactorExpanded },
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(s.oneHandedModeTitle(), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                    LiquidGlassSegmentedRow(
                        items = OneHandedMode.entries,
                        selectedItem = config.oneHandedMode,
                        labelProvider = { s.labelFor(it) },
                        onSelect = { mode -> scope.launch { repository.setOneHandedMode(mode) } },
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(s.splitKeyboardTitle, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                    LiquidGlassSegmentedRow(
                        items = SplitKeyboardMode.entries,
                        selectedItem = config.splitKeyboardMode,
                        labelProvider = {
                            when (it) {
                                SplitKeyboardMode.AUTO -> s.splitAuto
                                SplitKeyboardMode.ON -> s.splitOn
                                SplitKeyboardMode.OFF -> s.splitOff
                            }
                        },
                        onSelect = { mode -> scope.launch { repository.setSplitKeyboardMode(mode) } },
                    )
                }

                ExpressiveSwitchRow(
                    title = s.floatingModeTitle,
                    checked = config.floatingModeEnabled,
                    shape = SereneTokens.InnerShape,
                    onCheckedChange = { enabled ->
                        scope.launch { repository.setFloatingModeEnabled(enabled) }
                    },
                )

                AnimatedVisibility(
                    visible = config.floatingModeEnabled,
                    enter = expandVertically(SereneMotion.AppleResize) + fadeIn(tween(160, easing = SereneMotion.AppleEase)),
                    exit = shrinkVertically(SereneMotion.AppleResize) + fadeOut(tween(120, easing = SereneMotion.AppleEase)),
                ) {
                    SliderItem(
                        title = s.floatingWidthLabel,
                        valueText = "${(floatingWidthDraft * 100).roundToInt()}%",
                        value = floatingWidthDraft,
                        range = 0.68f..0.94f,
                        onChange = { floatingWidthDraft = it },
                        onChangeFinished = {
                            scope.launch { repository.setFloat("floatingWidthFraction", floatingWidthDraft) }
                        },
                    )
                }
            }
        }

        item {
            var fineTuneExpanded by remember { mutableStateOf(false) }
            val activeGeometryIdx = remember(hGapDraft, vGapDraft, textSizeDraft, cornerRadiusDraft) {
                when {
                    abs(hGapDraft - 3.5f) < 0.6f && abs(vGapDraft - 5.0f) < 0.8f && abs(textSizeDraft - 21f) < 1f -> 0
                    abs(hGapDraft - 5.0f) < 0.6f && abs(vGapDraft - 7.0f) < 0.8f && abs(textSizeDraft - 22.5f) < 1f -> 1
                    abs(hGapDraft - 6.5f) < 0.6f && abs(vGapDraft - 9.0f) < 0.8f && abs(textSizeDraft - 23.5f) < 1f -> 2
                    else -> -1
                }
            }
            ExpandableGlassSection(
                title = s.sizeAndSpacing,
                summary = "${cornerRadiusDraft.toInt()} dp · ${topCornerDraft.toInt()} dp · ${formatCleanFloat(textSizeDraft)} sp",
                expanded = slidersExpanded,
                onToggle = { slidersExpanded = !slidersExpanded },
            ) {
                LiquidGlassSegmentedRow(
                    items = listOf(0, 1, 2),
                    selectedItem = if (activeGeometryIdx >= 0) activeGeometryIdx else null,
                    labelProvider = { idx ->
                        when (idx) {
                            0 -> s.geometryCompactPreset()
                            1 -> s.geometryBalancedPreset()
                            else -> s.geometryAiryPreset()
                        }
                    },
                    onSelect = { idx ->
                        val vals = when (idx) {
                            0 -> floatArrayOf(7f, 9f, 9f, 20f, 3.5f, 5f, 21f)
                            1 -> floatArrayOf(8.5f, 11f, 11f, 24f, 5f, 7f, 22.5f)
                            else -> floatArrayOf(11f, 14f, 14f, 28f, 6.5f, 9f, 23.5f)
                        }
                        cornerRadiusDraft = vals[0]
                        funcCornerRadiusDraft = vals[1]
                        topBarCornerRadiusDraft = vals[2]
                        topCornerDraft = vals[3]
                        hGapDraft = vals[4]
                        vGapDraft = vals[5]
                        textSizeDraft = vals[6]
                        scope.launch {
                            repository.setFloat("cornerRadius", vals[0])
                            repository.setFloat("funcCornerRadius", vals[1])
                            repository.setFloat("topBarCornerRadius", vals[2])
                            repository.setFloat("topCornerRadius", vals[3])
                            repository.setFloat("hGap", vals[4])
                            repository.setFloat("vGap", vals[5])
                            repository.setFloat("textSize", vals[6])
                        }
                    },
                )

                ExpandableGlassSection(
                    title = s.fineTuneLabel(),
                    summary = "",
                    expanded = fineTuneExpanded,
                    onToggle = { fineTuneExpanded = !fineTuneExpanded },
                ) {
                    FilledTonalButton(
                        onClick = {
                            val baseCard = topCornerDraft.coerceAtLeast(16f)
                            val pad = maxOf(config.sidePaddingDp, 10f)
                            val syncedOuter = (baseCard - pad).coerceIn(6f, 20f)
                            val syncedKey = (syncedOuter * 0.68f).coerceIn(4f, 16f)
                            topCornerDraft = baseCard
                            funcCornerRadiusDraft = syncedOuter
                            topBarCornerRadiusDraft = syncedOuter
                            cornerRadiusDraft = syncedKey
                            scope.launch {
                                repository.setFloat("topCornerRadius", baseCard)
                                repository.setFloat("funcCornerRadius", syncedOuter)
                                repository.setFloat("topBarCornerRadius", syncedOuter)
                                repository.setFloat("cornerRadius", syncedKey)
                            }
                        },
                        shape = androidx.compose.foundation.shape.CircleShape,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoFixHigh,
                            contentDescription = null,
                            modifier = Modifier.padding(end = 8.dp).size(18.dp),
                        )
                        AutoShrinkSingleLineText(s.syncConcentricLabel())
                    }
                    SliderItem(
                        title = s.keyRadius,
                        valueText = "${formatCleanFloat(cornerRadiusDraft)} dp",
                        value = cornerRadiusDraft,
                        range = 0f..20f,
                        onChange = { cornerRadiusDraft = it },
                        onChangeFinished = { scope.launch { repository.setFloat("cornerRadius", cornerRadiusDraft) } },
                    )
                    SliderItem(
                        title = s.funcRadius,
                        valueText = "${formatCleanFloat(funcCornerRadiusDraft)} dp",
                        value = funcCornerRadiusDraft,
                        range = 0f..20f,
                        onChange = { funcCornerRadiusDraft = it },
                        onChangeFinished = { scope.launch { repository.setFloat("funcCornerRadius", funcCornerRadiusDraft) } },
                    )
                    SliderItem(
                        title = s.topBarRadius,
                        valueText = "${formatCleanFloat(topBarCornerRadiusDraft)} dp",
                        value = topBarCornerRadiusDraft,
                        range = 0f..20f,
                        onChange = { topBarCornerRadiusDraft = it },
                        onChangeFinished = { scope.launch { repository.setFloat("topBarCornerRadius", topBarCornerRadiusDraft) } },
                    )
                    SliderItem(
                        title = s.cardCorners,
                        valueText = "${topCornerDraft.toInt()} dp",
                        value = topCornerDraft,
                        range = 0f..32f,
                        onChange = { topCornerDraft = it },
                        onChangeFinished = { scope.launch { repository.setFloat("topCornerRadius", topCornerDraft) } },
                    )
                    SliderItem(
                        title = s.horizontalGap,
                        valueText = "${formatCleanFloat(hGapDraft)} dp",
                        value = hGapDraft,
                        range = 1f..8f,
                        onChange = { hGapDraft = it },
                        onChangeFinished = { scope.launch { repository.setFloat("hGap", hGapDraft) } },
                    )
                    SliderItem(
                        title = s.verticalGap,
                        valueText = "${formatCleanFloat(vGapDraft)} dp",
                        value = vGapDraft,
                        range = 2f..14f,
                        onChange = { vGapDraft = it },
                        onChangeFinished = { scope.launch { repository.setFloat("vGap", vGapDraft) } },
                    )
                    SliderItem(
                        title = s.keyTextSize,
                        valueText = "${formatCleanFloat(textSizeDraft)} sp",
                        value = textSizeDraft,
                        range = 16f..30f,
                        onChange = { textSizeDraft = it },
                        onChangeFinished = { scope.launch { repository.setFloat("textSize", textSizeDraft) } },
                    )
                }
            }
        }

        item {
            CardBorderSettingsSection(
                config = config,
                repository = repository,
            )
        }

        item {
            CardBackdropSettingsSection(
                context = context,
                config = config,
                repository = repository,
            )
        }

        item {
            BottomStripSettingsSection(
                context = context,
                config = config,
                topCornerDraft = topCornerDraft,
                repository = repository,
            )
        }

        item {
            TopStripSettingsSection(
                context = context,
                config = config,
                topCornerDraft = topCornerDraft,
                repository = repository,
            )
        }

        item {
            val detailsSummary = buildList {
                if (config.glassSpecularRim) add(s.glassSpecularRim)
                if (config.showKeyShadow) add(s.keyShadows)
                if (config.showKeyBorder) add(s.keyBorders)
                if (config.showKeyPopup) add(s.keyPopup)
            }.ifEmpty { listOf(s.statusOffLabel()) }.joinToString(" · ")

            ExpandableGlassSection(
                title = s.visualDetailsTitle(),
                summary = detailsSummary,
                expanded = detailsExpanded,
                onToggle = { detailsExpanded = !detailsExpanded },
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    ExpressiveSwitchRow(s.glassSpecularRim, config.glassSpecularRim, expressiveShape(0, 5)) {
                        scope.launch { repository.setBool("glassSpecularRim", it) }
                    }
                    ExpressiveSwitchRow(s.keyShadows, config.showKeyShadow, expressiveShape(1, 5)) {
                        scope.launch { repository.setBool("showShadow", it) }
                    }
                    ExpressiveSwitchRow(s.keyBorders, config.showKeyBorder, expressiveShape(2, 5)) {
                        scope.launch { repository.setBool("showBorder", it) }
                    }
                    ExpressiveSwitchRow(s.keyPopup, config.showKeyPopup, expressiveShape(3, 5)) {
                        scope.launch { repository.setBool("showPopup", it) }
                    }
                    ExpressiveSwitchRow(s.showOnHardwareKeyboard, config.showSoftOnHardwareKeyboard, expressiveShape(4, 5)) {
                        scope.launch { repository.setBool("showSoftOnHwKeyboard", it) }
                    }
                }
            }
        }

        item {
            GlideTrailSettingsSection(config = config, palette = previewPalette, repository = repository)
        }

        item {
            KeyTapEffectsSettingsSection(config = config, palette = previewPalette, repository = repository)
        }

        item {
            WinterSnowSettingsSection(config = config, palette = previewPalette, repository = repository)
        }

        item {
            RenderQualitySettingsCard(
                selectedMode = config.renderQualityMode,
                onSelect = { mode -> scope.launch { repository.setRenderQualityMode(mode) } },
            )
        }

        item {
            val resolvedLang = AppLocaleManager.resolveCode(config.appLanguage)
            val currentLabel = if (config.appLanguage == AppLocaleManager.SYSTEM_CODE) {
                "${s.langSystem} (${AppLocaleManager.displayNameFor(resolvedLang, s)})"
            } else {
                AppLocaleManager.displayNameFor(config.appLanguage, s)
            }
            ExpandableGlassSection(
                title = s.appLanguageTitle,
                summary = "${s.appLanguageSummaryPrefix}: $currentLabel",
                expanded = langExpanded,
                onToggle = { langExpanded = !langExpanded },
            ) {
                val options = remember { listOf(AppLocaleManager.SYSTEM_CODE) + AppLocaleManager.supportedCodes() }
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    options.forEachIndexed { idx, code ->
                        val itemSubtitle = if (code == AppLocaleManager.SYSTEM_CODE) {
                            AppLocaleManager.displayNameFor(resolvedLang, s)
                        } else null
                        ExpressiveRadioRow(
                            title = AppLocaleManager.displayNameFor(code, s),
                            selected = config.appLanguage == code,
                            shape = expressiveShape(idx, options.size),
                            subtitle = itemSubtitle,
                            onSelect = { scope.launch { repository.setAppLanguage(code) } }
                        )
                    }
                }
            }
        }

        if (!BuildConfig.IS_FOSS_BUILD) {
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
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                        Text(s.appleColorEmoji, fontWeight = FontWeight.Medium)
                        Text(
                            text = when {
                                downloadingEmojiFont && emojiFontProgress != null ->
                                    String.format(s.emojiDownloadingPct, (emojiFontProgress * 100).toInt())
                                downloadingEmojiFont -> s.emojiDownloading
                                BuildConfig.HAS_BUNDLED_APPLE_EMOJI && config.appleEmojiFontEnabled -> s.emojiOfflineActive
                                BuildConfig.HAS_BUNDLED_APPLE_EMOJI -> s.emojiOfflineDisabled
                                BuildConfig.IS_OFFLINE_BUILD -> s.emojiOfflineDisabled
                                hasEmojiFont && config.appleEmojiFontEnabled -> s.emojiIosActive
                                hasEmojiFont -> s.emojiDownloadedDisabled
                                else -> s.emojiOptionalDownload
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
                                        contentDescription = s.emojiRemoveDesc,
                                        modifier = Modifier.size(19.dp),
                                    )
                                }
                            }
                        }
                        BuildConfig.IS_OFFLINE_BUILD -> Unit
                        else -> Icon(
                            imageVector = Icons.Rounded.Download,
                            contentDescription = s.emojiDownloadDesc,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                }
            }
        }
        }
        }
    }
}
