package com.serenetype.keyboard.ui

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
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
internal fun BottomAreaSettingsSection(
    context: Context,
    config: KeyboardConfig,
    topCornerDraft: Float,
    repository: SettingsRepository
) {
    val scope = rememberCoroutineScope()
    val s = LocalAppStrings.current
    var borderWidthDraft by remember(config.cardBorderWidthDp) { mutableFloatStateOf(config.cardBorderWidthDp) }
    var stripHeightDraft by remember(config.bottomPaddingDp) { mutableFloatStateOf(config.bottomPaddingDp) }
    var expanded by remember { mutableStateOf(false) }

    val dm = context.resources.displayMetrics
    val navBottomDp = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding().value
    val effectiveStripDp = maxOf(stripHeightDraft, navBottomDp + 6f)
    val totalHeightDp = effectiveStripDp + topCornerDraft.coerceAtLeast(0f)
    val recWidthPx = dm.widthPixels
    val recHeightPx = (totalHeightDp * dm.density).roundToInt().coerceAtLeast(1)

    val borderLabel: (CardBorderMode) -> String = { mode ->
        when (mode) {
            CardBorderMode.GLASS_RIM -> s.borderModeGlassRim
            CardBorderMode.BORDERLESS -> s.borderModeBorderless
        }
    }
    val backdropLabel: (BottomBackdropType) -> String = { type ->
        when (type) {
            BottomBackdropType.NONE -> s.backdropModeDefault
            BottomBackdropType.COLOR -> s.backdropModeColor
            BottomBackdropType.IMAGE -> s.backdropModePhoto
            BottomBackdropType.VIDEO -> s.backdropModeVideo
        }
    }

    ExpandableGlassSection(
        title = s.stripsAndBorderTitle,
        summary = "${borderLabel(config.cardBorderMode)} · ${backdropLabel(config.bottomBackdropType)} · ${recWidthPx}×${recHeightPx} px",
        expanded = expanded,
        onToggle = { expanded = !expanded }
    ) {
        Text(s.cardBorder, fontWeight = FontWeight.Medium)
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

        ExpressiveSwitchRow(
            title = s.topStripToggle,
            checked = config.topStripEnabled,
            shape = RoundedCornerShape(14.dp),
            onCheckedChange = { enabled ->
                scope.launch { repository.setTopStripEnabled(enabled) }
            }
        )

        SliderItem(
            title = if (config.topStripEnabled) s.sharedStripHeight else s.bottomStripHeight,
            valueText = "${stripHeightDraft.roundToInt()} dp",
            value = stripHeightDraft,
            range = 2f..96f,
            onChange = { stripHeightDraft = it },
            onChangeFinished = { scope.launch { repository.setFloat("bottomPad", stripHeightDraft) } }
        )

        val hasVideoBackdrop = config.bottomBackdropType == BottomBackdropType.VIDEO ||
            (config.topStripEnabled && config.topBackdropType == BottomBackdropType.VIDEO)
        if (hasVideoBackdrop) {
            ExpressiveSwitchRow(
                title = s.smoothVideoLoop,
                checked = config.smoothVideoLoop,
                shape = RoundedCornerShape(14.dp),
                onCheckedChange = { enabled ->
                    scope.launch { repository.setSmoothVideoLoop(enabled) }
                }
            )
        }

        Spacer(modifier = Modifier.height(4.dp))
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

        AnimatedVisibility(
            visible = config.topStripEnabled,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                HorizontalDivider(
                    modifier = Modifier.padding(vertical = 6.dp),
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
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
            }
        }

        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 6.dp),
            shape = RoundedCornerShape(14.dp),
            color = MaterialTheme.colorScheme.surfaceContainerHigh
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = String.format(s.recommendedSizeHint, recWidthPx, recHeightPx),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                Text(
                    text = "${effectiveStripDp.roundToInt()} dp + ${topCornerDraft.roundToInt()} dp corner radius",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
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
                OutlinedTextField(
                    value = hexInput,
                    onValueChange = { hexInput = it.take(7) },
                    singleLine = true,
                    label = { Text(strings.hexColorLabel) },
                    modifier = Modifier.weight(1f)
                )
                TextButton(
                    onClick = {
                        val clean = hexInput.trim().removePrefix("#")
                        val parsed = clean.toLongOrNull(16)
                        if (clean.length == 6 && parsed != null) {
                            onColorChange(0xFF000000L or parsed)
                        }
                    }
                ) {
                    Text(strings.applyHex)
                }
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
                    Text(strings.choosePhoto)
                }
                if (mediaPath.isNotBlank()) {
                    TextButton(onClick = onClearMedia) {
                        Text(strings.clearMedia)
                    }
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
                    Text(strings.chooseVideoOrGif)
                }
                if (mediaPath.isNotBlank()) {
                    TextButton(onClick = onClearMedia) {
                        Text(strings.clearMedia)
                    }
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
