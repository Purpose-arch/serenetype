package com.serenetype.keyboard.ui

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.serenetype.keyboard.data.AppStrings
import com.serenetype.keyboard.data.BottomBackdropType
import com.serenetype.keyboard.data.CardBorderMode
import com.serenetype.keyboard.data.KeyboardConfig
import com.serenetype.keyboard.data.LocalAppStrings
import com.serenetype.keyboard.data.SettingsRepository
import com.serenetype.keyboard.data.bottomStripSectionTitle
import com.serenetype.keyboard.data.cardBackdropDimLabel
import com.serenetype.keyboard.data.cardBackdropMediaTitle
import com.serenetype.keyboard.data.cardBackdropStretchHint
import com.serenetype.keyboard.data.cardBackdropBlurLabel
import com.serenetype.keyboard.data.cardBackdropTitle
import com.serenetype.keyboard.data.keyOpacityLabel
import com.serenetype.keyboard.data.realLiquidGlassSub
import com.serenetype.keyboard.data.liquidGlassTransparencyLabel
import com.serenetype.keyboard.data.realLiquidGlassTitle
import com.serenetype.keyboard.data.cornerRadiusHintLabel
import com.serenetype.keyboard.data.statusOffLabel
import com.serenetype.keyboard.data.topStripHeightLabel
import com.serenetype.keyboard.data.topStripSectionTitle
import com.serenetype.keyboard.theme.SereneMotion
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.roundToInt

private val PRESET_STRIP_COLORS = listOf(
    0xFF000000L,
    0xFF10131AL,
    0xFF1B2230L,
    0xFF281D33L,
    0xFF162720L,
    0xFF341B23L,
    0xFFEDEDEDL
)

@Composable
internal fun CardBorderSettingsSection(
    config: KeyboardConfig,
    repository: SettingsRepository
) {
    val scope = rememberCoroutineScope()
    val s = LocalAppStrings.current
    var borderWidthDraft by remember(config.cardBorderWidthDp) { mutableFloatStateOf(config.cardBorderWidthDp) }
    var expanded by remember { mutableStateOf(false) }

    val borderLabel: (CardBorderMode) -> String = { mode ->
        when (mode) {
            CardBorderMode.GLASS_RIM -> s.borderModeGlassRim
            CardBorderMode.BORDERLESS -> s.borderModeBorderless
        }
    }

    val summaryText = if (config.cardBorderMode == CardBorderMode.GLASS_RIM) {
        "${borderLabel(config.cardBorderMode)} · ${formatCleanFloat(borderWidthDraft)} dp"
    } else {
        borderLabel(config.cardBorderMode)
    }

    ExpandableGlassSection(
        title = s.cardBorder,
        summary = summaryText,
        expanded = expanded,
        onToggle = { expanded = !expanded }
    ) {
        LiquidGlassSegmentedRow(
            items = CardBorderMode.entries,
            selectedItem = config.cardBorderMode,
            labelProvider = borderLabel,
            onSelect = { mode -> scope.launch { repository.setCardBorderMode(mode) } }
        )

        if (config.cardBorderMode == CardBorderMode.GLASS_RIM) {
            SliderItem(
                title = s.borderThickness,
                valueText = "${formatCleanFloat(borderWidthDraft)} dp",
                value = borderWidthDraft,
                range = 0.5f..3.0f,
                onChange = { borderWidthDraft = it },
                onChangeFinished = { scope.launch { repository.setFloat("cardBorderWidth", borderWidthDraft) } }
            )
        }
    }
}


@Composable
internal fun CardBackdropSettingsSection(
    context: Context,
    config: KeyboardConfig,
    repository: SettingsRepository
) {
    val scope = rememberCoroutineScope()
    val s = LocalAppStrings.current
    var expanded by remember { mutableStateOf(false) }
    var dimDraft by remember(config.cardBackdropDimAlpha) { mutableFloatStateOf(config.cardBackdropDimAlpha) }
    var blurDraft by remember(config.cardBackdropBlurDp) { mutableFloatStateOf(config.cardBackdropBlurDp) }
    var opacityDraft by remember(config.keyOpacity) { mutableFloatStateOf(config.keyOpacity) }
    var glassTransDraft by remember(config.liquidGlassTransparency) { mutableFloatStateOf(config.liquidGlassTransparency) }

    val backdropLabel: (BottomBackdropType) -> String = { type ->
        when (type) {
            BottomBackdropType.NONE -> s.backdropModeDefault
            BottomBackdropType.COLOR -> s.backdropModeColor
            BottomBackdropType.IMAGE -> s.backdropModePhoto
            BottomBackdropType.VIDEO -> s.backdropModeVideo
        }
    }

    val summaryText = if (config.cardBackdropType == BottomBackdropType.NONE) {
        backdropLabel(BottomBackdropType.NONE)
    } else {
        "${backdropLabel(config.cardBackdropType)} · ${(dimDraft * 100f).roundToInt()}%"
    }

    ExpandableGlassSection(
        title = s.cardBackdropTitle(),
        summary = summaryText,
        expanded = expanded,
        onToggle = { expanded = !expanded }
    ) {
        StripBackdropEditor(
            context = context,
            title = s.cardBackdropMediaTitle(),
            filePrefix = "card_backdrop_media_",
            backdropType = config.cardBackdropType,
            colorArgb = config.cardBackdropColorArgb,
            mediaPath = config.cardBackdropPath,
            strings = s,
            backdropLabel = backdropLabel,
            onTypeChange = { type -> scope.launch { repository.setCardBackdrop(type) } },
            onColorChange = { argb -> scope.launch { repository.setCardBackdrop(BottomBackdropType.COLOR, colorArgb = argb) } },
            onMediaPicked = { type, path -> scope.launch { repository.setCardBackdrop(type, path = path) } },
            onClearMedia = {
                deletePrefixedMedia(context, "card_backdrop_media_")
                scope.launch { repository.setCardBackdrop(BottomBackdropType.NONE, path = "") }
            }
        )

        ExpressiveSwitchRow(
            title = s.realLiquidGlassTitle(),
            checked = config.realLiquidGlassEnabled,
            shape = SereneTokens.InnerShape,
            onCheckedChange = { enabled ->
                scope.launch { repository.setRealLiquidGlass(enabled) }
            }
        )

        if (config.realLiquidGlassEnabled) {
            SliderItem(
                title = s.liquidGlassTransparencyLabel(),
                valueText = "${(glassTransDraft * 100f).roundToInt()}%",
                value = glassTransDraft,
                range = 0f..1f,
                onChange = { glassTransDraft = it },
                onChangeFinished = { scope.launch { repository.setLiquidGlassTransparency(glassTransDraft) } }
            )
        } else {
            SliderItem(
                title = s.keyOpacityLabel(),
                valueText = "${(opacityDraft * 100f).roundToInt()}%",
                value = opacityDraft,
                range = 0.12f..1.0f,
                onChange = { opacityDraft = it },
                onChangeFinished = { scope.launch { repository.setKeyOpacity(opacityDraft) } }
            )
        }

        if (config.cardBackdropType != BottomBackdropType.NONE) {
            SliderItem(
                title = s.cardBackdropDimLabel(),
                valueText = "${(dimDraft * 100f).roundToInt()}%",
                value = dimDraft,
                range = 0f..0.80f,
                onChange = { dimDraft = it },
                onChangeFinished = { scope.launch { repository.setCardBackdropDimAlpha(dimDraft) } }
            )

            SliderItem(
                title = s.cardBackdropBlurLabel(),
                valueText = "${blurDraft.roundToInt()} dp",
                value = blurDraft,
                range = 0f..20f,
                onChange = { blurDraft = it },
                onChangeFinished = { scope.launch { repository.setCardBackdropBlurDp(blurDraft) } }
            )
        }

        if (config.cardBackdropType == BottomBackdropType.VIDEO) {
            ExpressiveSwitchRow(
                title = s.smoothVideoLoop,
                checked = config.smoothVideoLoop,
                shape = SereneTokens.InnerShape,
                onCheckedChange = { enabled ->
                    scope.launch { repository.setSmoothVideoLoop(enabled) }
                }
            )
        }

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp),
            shape = SereneTokens.InnerShape,
            color = MaterialTheme.colorScheme.surfaceContainerHigh
        ) {
            Text(
                text = s.cardBackdropStretchHint(),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(12.dp)
            )
        }
    }
}

@Composable
internal fun BottomStripSettingsSection(
    context: Context,
    config: KeyboardConfig,
    topCornerDraft: Float,
    repository: SettingsRepository
) {
    val scope = rememberCoroutineScope()
    val s = LocalAppStrings.current
    var bottomHeightDraft by remember(config.bottomPaddingDp) { mutableFloatStateOf(config.bottomPaddingDp) }
    var expanded by remember { mutableStateOf(false) }

    val dm = context.resources.displayMetrics
    val navBottomDp = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding().value
    val effectiveBottomDp = maxOf(bottomHeightDraft, navBottomDp + 6f)
    val totalHeightDp = effectiveBottomDp + topCornerDraft.coerceAtLeast(0f)
    val recWidthPx = dm.widthPixels
    val recHeightPx = (totalHeightDp * dm.density).roundToInt().coerceAtLeast(1)

    val backdropLabel: (BottomBackdropType) -> String = { type ->
        when (type) {
            BottomBackdropType.NONE -> s.backdropModeDefault
            BottomBackdropType.COLOR -> s.backdropModeColor
            BottomBackdropType.IMAGE -> s.backdropModePhoto
            BottomBackdropType.VIDEO -> s.backdropModeVideo
        }
    }

    val summaryText = if (config.bottomStripEnabled) {
        "${backdropLabel(config.bottomBackdropType)} · ${bottomHeightDraft.roundToInt()} dp · ${recWidthPx}×${recHeightPx} px"
    } else {
        s.statusOffLabel()
    }

    ExpandableGlassSection(
        title = s.bottomStripSectionTitle(),
        summary = summaryText,
        expanded = expanded,
        onToggle = { expanded = !expanded }
    ) {
        ExpressiveSwitchRow(
            title = s.bottomStripToggle,
            checked = config.bottomStripEnabled,
            shape = SereneTokens.InnerShape,
            onCheckedChange = { enabled ->
                scope.launch { repository.setBottomStripEnabled(enabled) }
            }
        )

        AnimatedVisibility(
            visible = config.bottomStripEnabled,
            enter = expandVertically(SereneMotion.AppleResize) + fadeIn(tween(160, easing = SereneMotion.AppleEase)),
            exit = shrinkVertically(SereneMotion.AppleResize) + fadeOut(tween(120, easing = SereneMotion.AppleEase))
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Spacer(modifier = Modifier.height(2.dp))
        SliderItem(
            title = s.bottomStripHeight,
            valueText = "${bottomHeightDraft.roundToInt()} dp",
            value = bottomHeightDraft,
            range = 2f..96f,
            onChange = { bottomHeightDraft = it },
            onChangeFinished = { scope.launch { repository.setFloat("bottomPad", bottomHeightDraft) } }
        )

        StripBackdropEditor(
            context = context,
            title = s.bottomBackground,
            filePrefix = "bottom_backdrop_media_",
            backdropType = config.bottomBackdropType,
            colorArgb = config.bottomBackdropColorArgb,
            mediaPath = config.bottomBackdropPath,
            strings = s,
            backdropLabel = backdropLabel,
            onTypeChange = { type -> scope.launch { repository.setBottomBackdrop(type) } },
            onColorChange = { argb -> scope.launch { repository.setBottomBackdrop(BottomBackdropType.COLOR, colorArgb = argb) } },
            onMediaPicked = { type, path -> scope.launch { repository.setBottomBackdrop(type, path = path) } },
            onClearMedia = {
                deletePrefixedMedia(context, "bottom_backdrop_media_")
                scope.launch { repository.setBottomBackdrop(BottomBackdropType.NONE, path = "") }
            }
        )

        if (config.bottomBackdropType == BottomBackdropType.VIDEO) {
            ExpressiveSwitchRow(
                title = s.smoothVideoLoop,
                checked = config.smoothVideoLoop,
                shape = SereneTokens.InnerShape,
                onCheckedChange = { enabled ->
                    scope.launch { repository.setSmoothVideoLoop(enabled) }
                }
            )
        }

        RecommendedStripSizeCard(
            strings = s,
            recWidthPx = recWidthPx,
            recHeightPx = recHeightPx,
            effectiveStripDp = effectiveBottomDp,
            topCornerDraft = topCornerDraft
        )
            }
        }
    }
}

@Composable
internal fun TopStripSettingsSection(
    context: Context,
    config: KeyboardConfig,
    topCornerDraft: Float,
    repository: SettingsRepository
) {
    val scope = rememberCoroutineScope()
    val s = LocalAppStrings.current
    var topHeightDraft by remember(config.topPaddingDp) { mutableFloatStateOf(config.topPaddingDp) }
    var expanded by remember { mutableStateOf(false) }

    val dm = context.resources.displayMetrics
    val effectiveTopDp = topHeightDraft.coerceAtLeast(2f)
    val totalHeightDp = effectiveTopDp + topCornerDraft.coerceAtLeast(0f)
    val recWidthPx = dm.widthPixels
    val recHeightPx = (totalHeightDp * dm.density).roundToInt().coerceAtLeast(1)

    val backdropLabel: (BottomBackdropType) -> String = { type ->
        when (type) {
            BottomBackdropType.NONE -> s.backdropModeDefault
            BottomBackdropType.COLOR -> s.backdropModeColor
            BottomBackdropType.IMAGE -> s.backdropModePhoto
            BottomBackdropType.VIDEO -> s.backdropModeVideo
        }
    }

    val summaryText = if (config.topStripEnabled) {
        "${backdropLabel(config.topBackdropType)} · ${topHeightDraft.roundToInt()} dp · ${recWidthPx}×${recHeightPx} px"
    } else {
        s.statusOffLabel()
    }

    ExpandableGlassSection(
        title = s.topStripSectionTitle(),
        summary = summaryText,
        expanded = expanded,
        onToggle = { expanded = !expanded }
    ) {
        ExpressiveSwitchRow(
            title = s.topStripToggle,
            checked = config.topStripEnabled,
            shape = SereneTokens.InnerShape,
            onCheckedChange = { enabled ->
                scope.launch { repository.setTopStripEnabled(enabled) }
            }
        )

        AnimatedVisibility(
            visible = config.topStripEnabled,
            enter = expandVertically(SereneMotion.AppleResize) + fadeIn(tween(160, easing = SereneMotion.AppleEase)),
            exit = shrinkVertically(SereneMotion.AppleResize) + fadeOut(tween(120, easing = SereneMotion.AppleEase))
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Spacer(modifier = Modifier.height(2.dp))
                SliderItem(
                    title = s.topStripHeightLabel(),
                    valueText = "${topHeightDraft.roundToInt()} dp",
                    value = topHeightDraft,
                    range = 2f..96f,
                    onChange = { topHeightDraft = it },
                    onChangeFinished = { scope.launch { repository.setFloat("topPad", topHeightDraft) } }
                )

                StripBackdropEditor(
                    context = context,
                    title = s.topBackground,
                    filePrefix = "top_backdrop_media_",
                    backdropType = config.topBackdropType,
                    colorArgb = config.topBackdropColorArgb,
                    mediaPath = config.topBackdropPath,
                    strings = s,
                    backdropLabel = backdropLabel,
                    onTypeChange = { type -> scope.launch { repository.setTopBackdrop(type) } },
                    onColorChange = { argb -> scope.launch { repository.setTopBackdrop(BottomBackdropType.COLOR, colorArgb = argb) } },
                    onMediaPicked = { type, path -> scope.launch { repository.setTopBackdrop(type, path = path) } },
                    onClearMedia = {
                        deletePrefixedMedia(context, "top_backdrop_media_")
                        scope.launch { repository.setTopBackdrop(BottomBackdropType.NONE, path = "") }
                    }
                )

                if (config.topBackdropType == BottomBackdropType.VIDEO) {
                    ExpressiveSwitchRow(
                        title = s.smoothVideoLoop,
                        checked = config.smoothVideoLoop,
                        shape = SereneTokens.InnerShape,
                        onCheckedChange = { enabled ->
                            scope.launch { repository.setSmoothVideoLoop(enabled) }
                        }
                    )
                }

                RecommendedStripSizeCard(
                    strings = s,
                    recWidthPx = recWidthPx,
                    recHeightPx = recHeightPx,
                    effectiveStripDp = effectiveTopDp,
                    topCornerDraft = topCornerDraft
                )
            }
        }
    }
}

@Composable
private fun RecommendedStripSizeCard(
    strings: AppStrings,
    recWidthPx: Int,
    recHeightPx: Int,
    effectiveStripDp: Float,
    topCornerDraft: Float
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 6.dp),
        shape = SereneTokens.InnerShape,
        color = MaterialTheme.colorScheme.surfaceContainerHigh
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = String.format(strings.recommendedSizeHint, recWidthPx, recHeightPx),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary
            )
            Text(
                text = strings.cornerRadiusHintLabel(effectiveStripDp.roundToInt(), topCornerDraft.roundToInt()),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun StripBackdropEditor(
    context: Context,
    title: String,
    filePrefix: String,
    backdropType: BottomBackdropType,
    colorArgb: Long,
    mediaPath: String,
    strings: AppStrings,
    backdropLabel: (BottomBackdropType) -> String,
    onTypeChange: (BottomBackdropType) -> Unit,
    onColorChange: (Long) -> Unit,
    onMediaPicked: (BottomBackdropType, String) -> Unit,
    onClearMedia: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var hexInput by remember(colorArgb) {
        mutableStateOf(String.format("#%06X", (colorArgb and 0xFFFFFFL)))
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val path = copyUriToBackdropFile(context, uri, "jpg", filePrefix)
                if (path != null) {
                    onMediaPicked(BottomBackdropType.IMAGE, path)
                }
            }
        }
    }

    val videoOrGifPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val mime = context.contentResolver.getType(uri).orEmpty().lowercase()
                val ext = if (mime.contains("gif")) "gif" else "mp4"
                val path = copyUriToBackdropFile(context, uri, ext, filePrefix)
                if (path != null) {
                    onMediaPicked(BottomBackdropType.VIDEO, path)
                }
            }
        }
    }

    Text(title, fontWeight = FontWeight.Medium)
    LiquidGlassSegmentedRow(
        items = BottomBackdropType.entries,
        selectedItem = backdropType,
        labelProvider = backdropLabel,
        onSelect = onTypeChange
    )

    when (backdropType) {
        BottomBackdropType.COLOR -> {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                PRESET_STRIP_COLORS.forEach { argb ->
                    val selected = colorArgb == argb
                    Box(
                        modifier = Modifier
                            .size(30.dp)
                            .clip(CircleShape)
                            .background(Color(argb))
                            .border(
                                width = if (selected) 2.2.dp else 1.dp,
                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                shape = CircleShape
                            )
                            .clickable { onColorChange(argb) }
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                GlassTextField(
                    value = hexInput,
                    onValueChange = { hexInput = it.take(7) },
                    placeholder = strings.hexColorLabel,
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                LiquidGlassPillButton(
                    text = strings.applyHex,
                    onClick = {
                        val clean = hexInput.trim().removePrefix("#")
                        val parsed = clean.toLongOrNull(16)
                        if (clean.length == 6 && parsed != null) {
                            onColorChange(0xFF000000L or parsed)
                        }
                    },
                    containerColor = MaterialTheme.colorScheme.secondaryContainer,
                    contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                )
            }
        }
        BottomBackdropType.IMAGE -> {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = {
                        photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    AutoShrinkSingleLineText(strings.choosePhoto)
                }
                if (mediaPath.isNotBlank()) {
                    LiquidGlassPillButton(
                        text = strings.clearMedia,
                        onClick = onClearMedia,
                    )
                }
            }
        }
        BottomBackdropType.VIDEO -> {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = {
                        videoOrGifPicker.launch(arrayOf("video/*", "image/gif"))
                    },
                    modifier = Modifier.weight(1f)
                ) {
                    AutoShrinkSingleLineText(strings.chooseVideoOrGif)
                }
                if (mediaPath.isNotBlank()) {
                    LiquidGlassPillButton(
                        text = strings.clearMedia,
                        onClick = onClearMedia,
                    )
                }
            }
        }
        BottomBackdropType.NONE -> Unit
    }
}

private fun deletePrefixedMedia(context: Context, prefix: String) {
    runCatching {
        context.filesDir.listFiles { f -> f.name.startsWith(prefix) }?.forEach { it.delete() }
    }
}

private suspend fun copyUriToBackdropFile(
    context: Context,
    uri: Uri,
    ext: String,
    prefix: String
): String? = withContext(Dispatchers.IO) {
    runCatching {
        context.filesDir.listFiles { f -> f.name.startsWith(prefix) }?.forEach { it.delete() }
        val outFile = File(context.filesDir, "${prefix}${System.currentTimeMillis()}.$ext")
        context.contentResolver.openInputStream(uri)?.use { input ->
            outFile.outputStream().use { output ->
                input.copyTo(output, 64 * 1024)
            }
        } ?: return@withContext null
        if (outFile.exists() && outFile.length() > 0L) outFile.absolutePath else null
    }.getOrNull()
}
