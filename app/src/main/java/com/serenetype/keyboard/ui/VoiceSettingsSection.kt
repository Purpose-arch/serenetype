package com.serenetype.keyboard.ui
import com.serenetype.keyboard.data.*

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.serenetype.keyboard.BuildConfig
import com.serenetype.keyboard.theme.SereneMotion
import com.serenetype.keyboard.voice.ExternalVoiceBridge
import com.serenetype.keyboard.voice.ExternalVoiceStatus
import com.serenetype.keyboard.voice.InstalledVoiceModel
import com.serenetype.keyboard.voice.VoiceModelManager
import com.serenetype.keyboard.voice.VoiceModelSpec
import kotlinx.coroutines.launch

@Composable
internal fun VoiceSettingsSection(
    context: Context,
    config: KeyboardConfig,
    repository: SettingsRepository,
) {
    val s = LocalAppStrings.current
    val scope = rememberCoroutineScope()
    var expanded by remember { mutableStateOf(false) }
    var refreshTick by remember { mutableIntStateOf(0) }
    var importProgress by remember { mutableStateOf<Float?>(null) }
    var downloadProgress by remember { mutableStateOf<Pair<String, Float>?>(null) }
    var vadDraft by remember(config.voiceVadSilenceMs) {
        mutableFloatStateOf(config.voiceVadSilenceMs.toFloat())
    }

    val installedModels = remember(refreshTick) {
        VoiceModelManager.listInstalledModels(context)
    }

    val importLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        scope.launch {
            importProgress = 0f
            val res = VoiceModelManager.importFromUri(context, uri) { p ->
                importProgress = p
            }
            importProgress = null
            res.onSuccess { model ->
                repository.setActiveVoiceModelId(model.id)
                refreshTick++
            }.onFailure { err ->
                Toast.makeText(context, err.message ?: "import failed", Toast.LENGTH_SHORT).show()
            }
        }
    }

    ExpandableGlassSection(
        title = s.voiceSectionTitle(),
        summary = s.labelFor(config.voiceInputSource),
        expanded = expanded,
        onToggle = { expanded = !expanded },
    ) {
        // 1. Voice input source group
        Surface(
            shape = SereneTokens.InnerShape,
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = s.voiceSourceLabel(),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    val sources = VoiceInputSource.entries
                    sources.forEachIndexed { idx, source ->
                        val selected = config.voiceInputSource == source
                        Surface(
                            shape = expressiveShape(idx, sources.size, SereneTokens.RadiusInner),
                            color = if (selected) MaterialTheme.colorScheme.surfaceContainerHigh
                            else MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { scope.launch { repository.setVoiceInputSource(source) } },
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                LiquidGlassRadioButton(
                                    selected = selected,
                                    onClick = { scope.launch { repository.setVoiceInputSource(source) } },
                                )
                                Text(
                                    text = s.labelFor(source),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }

                AnimatedVisibility(
                    visible = config.voiceInputSource == VoiceInputSource.FUTO_VOICE ||
                        config.voiceInputSource == VoiceInputSource.WHISPER_IME,
                    enter = expandVertically(SereneMotion.AppleResize) + fadeIn(tween(140)),
                    exit = shrinkVertically(SereneMotion.AppleResize) + fadeOut(tween(100)),
                ) {
                    val status = remember(config.voiceInputSource, refreshTick) {
                        ExternalVoiceBridge.checkProviderStatus(context, config.voiceInputSource)
                    }
                    val dotColor = when (status) {
                        ExternalVoiceStatus.INSTALLED_ENABLED -> Color(0xFF30D158)
                        ExternalVoiceStatus.INSTALLED_NEEDS_ENABLE -> Color(0xFFFF9F0A)
                        ExternalVoiceStatus.NOT_INSTALLED -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                    }
                    val statusText = when (status) {
                        ExternalVoiceStatus.INSTALLED_ENABLED -> s.voiceStatusInstalledEnabled()
                        ExternalVoiceStatus.INSTALLED_NEEDS_ENABLE -> s.voiceStatusNeedsEnable()
                        ExternalVoiceStatus.NOT_INSTALLED -> s.voiceStatusNotInstalled()
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(SereneTokens.InnerShape)
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(dotColor),
                        )
                        Text(
                            text = statusText,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.weight(1f),
                        )
                        if (status == ExternalVoiceStatus.INSTALLED_NEEDS_ENABLE) {
                            LiquidGlassPillButton(
                                text = s.voiceEnableInSystemBtn(),
                                compact = true,
                                onClick = { ExternalVoiceBridge.openInputMethodSettings(context) },
                            )
                        }
                    }
                }
            }
        }

        // 2. Dictation style
        Surface(
            shape = SereneTokens.InnerShape,
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Text(
                    text = s.voiceDictationStyleLabel(),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                LiquidGlassSegmentedRow(
                    items = VoiceDictationStyle.entries,
                    selectedItem = config.voiceDictationStyle,
                    labelProvider = { s.labelFor(it) },
                    onSelect = { style -> scope.launch { repository.setVoiceDictationStyle(style) } },
                )
            }
        }

        // 3. Whisper local models manager
        AnimatedVisibility(
            visible = config.voiceInputSource == VoiceInputSource.WHISPER_LOCAL,
            enter = expandVertically(SereneMotion.AppleResize) + fadeIn(tween(150)),
            exit = shrinkVertically(SereneMotion.AppleResize) + fadeOut(tween(110)),
        ) {
            VoiceModelsManagerBlock(
                activeModelId = config.activeVoiceModelId,
                installedModels = installedModels,
                importProgress = importProgress,
                downloadProgress = downloadProgress,
                onImportClick = { importLauncher.launch(arrayOf("application/octet-stream", "*/*")) },
                onSelectModel = { model ->
                    scope.launch { repository.setActiveVoiceModelId(model.id) }
                },
                onDeleteModel = { model ->
                    VoiceModelManager.deleteModel(context, model.id)
                    refreshTick++
                },
                onDownloadModel = { spec ->
                    scope.launch {
                        downloadProgress = spec.id to 0f
                        val res = VoiceModelManager.downloadModel(
                            context = context,
                            spec = spec,
                            onProgress = { p -> downloadProgress = spec.id to p },
                        )
                        downloadProgress = null
                        res.onSuccess { installed ->
                            repository.setActiveVoiceModelId(installed.id)
                            refreshTick++
                        }.onFailure { err ->
                            Toast.makeText(context, err.message ?: "download failed", Toast.LENGTH_SHORT).show()
                        }
                    }
                },
                onCopyDirectUrl = { url ->
                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                    cm?.setPrimaryClip(ClipData.newPlainText("whisper model url", url))
                    Toast.makeText(context, s.voiceLinkCopied(), Toast.LENGTH_SHORT).show()
                },
            )
        }

        // 4. Timing & behavior
        Surface(
            shape = SereneTokens.InnerShape,
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Column(
                modifier = Modifier.padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                SliderItem(
                    title = s.voiceVadSilenceLabel(),
                    valueText = "${String.format(java.util.Locale.US, "%.1f", vadDraft / 1000f)} s",
                    value = vadDraft,
                    range = 500f..1200f,
                    onChange = { vadDraft = it },
                    onChangeFinished = { scope.launch { repository.setVoiceVadSilenceMs(vadDraft.toInt()) } },
                )

                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    ExpressiveSwitchRow(
                        title = s.voiceAutoPunctuationLabel(),
                        checked = config.voiceAutoPunctuation,
                        shape = expressiveShape(0, 3, SereneTokens.RadiusInner),
                        onCheckedChange = { scope.launch { repository.setVoiceAutoPunctuation(it) } },
                    )
                    ExpressiveSwitchRow(
                        title = s.voiceStreamingPreviewLabel(),
                        checked = config.voiceStreamingPreview,
                        shape = expressiveShape(1, 3, SereneTokens.RadiusInner),
                        onCheckedChange = { scope.launch { repository.setVoiceStreamingPreview(it) } },
                    )
                    ExpressiveSwitchRow(
                        title = s.voiceAutoStopLabel(),
                        checked = config.voiceAutoStopOnSilence,
                        shape = expressiveShape(2, 3, SereneTokens.RadiusInner),
                        onCheckedChange = { scope.launch { repository.setVoiceAutoStopOnSilence(it) } },
                    )
                }
            }
        }
    }
}

@Composable
private fun VoiceModelsManagerBlock(
    activeModelId: String,
    installedModels: List<InstalledVoiceModel>,
    importProgress: Float?,
    downloadProgress: Pair<String, Float>?,
    onImportClick: () -> Unit,
    onSelectModel: (InstalledVoiceModel) -> Unit,
    onDeleteModel: (InstalledVoiceModel) -> Unit,
    onDownloadModel: (VoiceModelSpec) -> Unit,
    onCopyDirectUrl: (String) -> Unit,
) {
    val s = LocalAppStrings.current
    Surface(
        shape = SereneTokens.InnerShape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = s.voiceModelsTitle(),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Medium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                        .border(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f), CircleShape)
                        .clickable(onClick = onImportClick)
                        .padding(horizontal = 10.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.UploadFile,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = s.voiceImportModelBtn(),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                    )
                }
            }

            if (importProgress != null) {
                LinearProgressIndicator(
                    progress = { importProgress },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(5.dp)
                        .clip(CircleShape),
                )
            }

            if (installedModels.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    installedModels.forEachIndexed { idx, model ->
                        val selected = activeModelId == model.id || (activeModelId.isBlank() && idx == 0)
                        Surface(
                            shape = expressiveShape(idx, installedModels.size, SereneTokens.RadiusInner),
                            color = if (selected) MaterialTheme.colorScheme.surfaceContainerHigh
                            else MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelectModel(model) },
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                    LiquidGlassRadioButton(selected = selected, onClick = { onSelectModel(model) })
                                    Spacer(Modifier.width(10.dp))
                                    Column {
                                        Text(
                                            text = model.displayName,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = "${model.sizeBytes / (1024 * 1024)} mb",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = { onDeleteModel(model) },
                                    modifier = Modifier.size(32.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = s.actionDelete,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            val catalog = VoiceModelManager.catalog
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                catalog.forEachIndexed { idx, spec ->
                    val isDownloading = downloadProgress?.first == spec.id
                    Surface(
                        shape = expressiveShape(idx, catalog.size, SereneTokens.RadiusInner),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                    Text(
                                        text = "${spec.displayName} · ${spec.sizeMb} mb",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        text = spec.ramHint,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(32.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                            .border(0.75.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f), CircleShape)
                                            .clickable { onCopyDirectUrl(spec.directUrl) },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.ContentCopy,
                                            contentDescription = s.voiceCopyLinkBtn(),
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(15.dp),
                                        )
                                    }
                                    if (!BuildConfig.IS_OFFLINE_BUILD) {
                                        if (isDownloading) {
                                            Box(modifier = Modifier.size(32.dp), contentAlignment = Alignment.Center) {
                                                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                                            }
                                        } else {
                                            Row(
                                                modifier = Modifier
                                                    .clip(CircleShape)
                                                    .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f))
                                                    .border(0.75.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f), CircleShape)
                                                    .clickable { onDownloadModel(spec) }
                                                    .padding(horizontal = 10.dp, vertical = 6.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Download,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(14.dp),
                                                )
                                                Text(
                                                    text = s.voiceDownloadBtn(),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.SemiBold,
                                                    color = MaterialTheme.colorScheme.primary,
                                                    maxLines = 1,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                            if (isDownloading && downloadProgress != null) {
                                LinearProgressIndicator(
                                    progress = { downloadProgress.second },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(5.dp)
                                        .clip(CircleShape),
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
