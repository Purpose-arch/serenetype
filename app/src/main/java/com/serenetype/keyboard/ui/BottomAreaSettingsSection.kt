package com.serenetype.keyboard.ui

import java.util.Locale
import com.serenetype.keyboard.data.*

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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.serenetype.keyboard.data.AppStrings
import com.serenetype.keyboard.data.BottomBackdropType
import com.serenetype.keyboard.data.KeyboardConfig
import com.serenetype.keyboard.data.LocalAppStrings
import com.serenetype.keyboard.data.SettingsRepository
import com.serenetype.keyboard.data.bottomStripSectionTitle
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

private fun backdropModeLabel(type: BottomBackdropType, s: AppStrings): String = when (type) {
    BottomBackdropType.NONE -> s.backdropModeDefault
    BottomBackdropType.COLOR -> s.backdropModeColor
    BottomBackdropType.IMAGE -> s.backdropModePhoto
    BottomBackdropType.VIDEO -> s.backdropModeVideo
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

    val backdropLabel: (BottomBackdropType) -> String = { backdropModeLabel(it, s) }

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
                    range = 2f..102f,
                    onChange = { bottomHeightDraft = it },
                    onChangeFinished = { scope.launch { repository.setFloat("bottomPad", bottomHeightDraft) } }
                )

                if (config.bottomSideButtonsEnabled) {
                    Text(
                        text = s.bottomStripSideButtonsHint(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                }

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
                        scope.launch {
                            withContext(Dispatchers.IO) { deletePrefixedMedia(context, "bottom_backdrop_media_") }
                            repository.setBottomBackdrop(BottomBackdropType.NONE, path = "")
                        }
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

    val backdropLabel: (BottomBackdropType) -> String = { backdropModeLabel(it, s) }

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
                    range = 2f..102f,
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
                        scope.launch {
                            withContext(Dispatchers.IO) { deletePrefixedMedia(context, "top_backdrop_media_") }
                            repository.setTopBackdrop(BottomBackdropType.NONE, path = "")
                        }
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
                text = String.format(Locale.ROOT, strings.recommendedSizeHint, recWidthPx, recHeightPx),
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
internal fun StripBackdropEditor(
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
        mutableStateOf(String.format(Locale.ROOT, "#%06X", (colorArgb and 0xFFFFFFL)))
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
                val mime = context.contentResolver.getType(uri).orEmpty().lowercase(Locale.ROOT)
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
                LiquidGlassPillButton(
                    text = strings.choosePhoto,
                    onClick = {
                        photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.weight(1f)
                )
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
                LiquidGlassPillButton(
                    text = strings.chooseVideoOrGif,
                    onClick = {
                        videoOrGifPicker.launch(arrayOf("video/*", "image/gif"))
                    },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.weight(1f)
                )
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

internal fun deletePrefixedMedia(context: Context, prefix: String) {
    runCatching {
        val deDir = context.createDeviceProtectedStorageContext().filesDir
        deDir.listFiles { f -> f.name.startsWith(prefix) }?.forEach { it.delete() }
        val ceDir = context.filesDir
        if (ceDir != deDir) {
            ceDir.listFiles { f -> f.name.startsWith(prefix) }?.forEach { it.delete() }
        }
    }
}

private suspend fun copyUriToBackdropFile(
    context: Context,
    uri: Uri,
    ext: String,
    prefix: String
): String? = withContext(Dispatchers.IO) {
    val deCtx = context.createDeviceProtectedStorageContext()
    val maxBytes = 64L * 1024L * 1024L
    val outFile = File(deCtx.filesDir, "${prefix}${System.currentTimeMillis()}.$ext")
    val tmpFile = File(deCtx.filesDir, "${outFile.name}.tmp")
    runCatching {
        context.contentResolver.openInputStream(uri)?.use { input ->
            tmpFile.outputStream().use { output ->
                val buf = ByteArray(64 * 1024)
                var total = 0L
                while (true) {
                    val n = input.read(buf)
                    if (n <= 0) break
                    total += n
                    if (total > maxBytes) {
                        tmpFile.delete()
                        return@withContext null
                    }
                    output.write(buf, 0, n)
                }
                output.flush()
            }
        } ?: return@withContext null
        if (!tmpFile.exists() || tmpFile.length() <= 0L) {
            tmpFile.delete()
            return@withContext null
        }
        if (!com.serenetype.keyboard.data.HttpDownloadClient.replaceAtomically(tmpFile, outFile)) {
            tmpFile.delete()
            return@withContext null
        }
        deCtx.filesDir.listFiles { f ->
            f.name.startsWith(prefix) && f.name != outFile.name
        }?.forEach { it.delete() }
        outFile.absolutePath
    }.onFailure { t ->
        tmpFile.delete()
        if (t is kotlinx.coroutines.CancellationException) throw t
    }.getOrNull()
}
