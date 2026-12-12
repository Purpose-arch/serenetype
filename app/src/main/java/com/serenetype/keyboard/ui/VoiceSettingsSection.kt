package com.serenetype.keyboard.ui
import com.serenetype.keyboard.data.*

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.serenetype.keyboard.BuildConfig
import com.serenetype.keyboard.data.KeyboardConfig
import com.serenetype.keyboard.data.LocalAppStrings
import com.serenetype.keyboard.data.SettingsRepository
import com.serenetype.keyboard.data.BottomSideButtonAction
import com.serenetype.keyboard.data.SpacebarLongPressAction
import com.serenetype.keyboard.data.VoiceDictationStyle
import com.serenetype.keyboard.data.VoiceInputSource
import com.serenetype.keyboard.data.setBottomSideButtonAction
import com.serenetype.keyboard.data.setBottomStripEnabled
import com.serenetype.keyboard.data.voiceBottomLeftMicLabel
import com.serenetype.keyboard.data.voiceBottomMicLabel
import com.serenetype.keyboard.data.voiceBottomOffLabel
import com.serenetype.keyboard.data.voiceBottomRightMicLabel
import com.serenetype.keyboard.data.voiceSpacebarHoldLabel
import com.serenetype.keyboard.data.voiceTopBarMicLabel
import com.serenetype.keyboard.data.voiceTriggersTitle
import com.serenetype.keyboard.data.labelFor
import com.serenetype.keyboard.data.setActiveVoiceModelId
import com.serenetype.keyboard.data.setVoiceAutoPunctuation
import com.serenetype.keyboard.data.setVoiceAutoStopOnSilence
import com.serenetype.keyboard.data.setVoiceDictationStyle
import com.serenetype.keyboard.data.setVoiceInputSource
import com.serenetype.keyboard.data.setVoiceStreamingPreview
import com.serenetype.keyboard.data.setVoiceVadSilenceMs
import com.serenetype.keyboard.data.voiceAutoPunctuationLabel
import com.serenetype.keyboard.data.voiceAutoStopLabel
import com.serenetype.keyboard.data.voiceCopyLinkBtn
import com.serenetype.keyboard.data.voiceDictationStyleLabel
import com.serenetype.keyboard.data.voiceDownloadBtn
import com.serenetype.keyboard.data.voiceEnableInSystemBtn
import com.serenetype.keyboard.data.voiceImportModelBtn
import com.serenetype.keyboard.data.voiceLinkCopied
import com.serenetype.keyboard.data.voiceModelsTitle
import com.serenetype.keyboard.data.voiceSectionTitle
import com.serenetype.keyboard.data.voiceSourceLabel
import com.serenetype.keyboard.data.voiceStatusInstalledEnabled
import com.serenetype.keyboard.data.voiceStatusNeedsEnable
import com.serenetype.keyboard.data.voiceStatusNotInstalled
import com.serenetype.keyboard.data.voiceStreamingPreviewLabel
import com.serenetype.keyboard.data.voiceVadSilenceLabel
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
        onToggle = { expanded = !expanded }
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(s.voiceTriggersTitle(), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            val topBarHasVoice = "VOICE" in config.topBarButtons
            ExpressiveSwitchRow(
                title = s.voiceTopBarMicLabel(),
                checked = topBarHasVoice,
                shape = expressiveShape(0, 2, SereneTokens.RadiusInner),
                onCheckedChange = { enabled ->
                    scope.launch {
                        val updated = if (enabled) {
                            (listOf("VOICE") + config.topBarButtons).distinct()
                        } else {
                            config.topBarButtons.filterNot { it == "VOICE" }
                        }
                        repository.setTopBarButtons(updated)
                    }
                }
            )
            ExpressiveSwitchRow(
                title = s.voiceSpacebarHoldLabel(),
                checked = config.spacebarLongPressAction == SpacebarLongPressAction.VOICE_INPUT,
                shape = expressiveShape(1, 2, SereneTokens.RadiusInner),
                onCheckedChange = { enabled ->
                    scope.launch {
                        repository.setSpacebarLongPressAction(
                            if (enabled) SpacebarLongPressAction.VOICE_INPUT else SpacebarLongPressAction.CURSOR
                        )
                    }
                }
            )
            Text(s.voiceBottomMicLabel(), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            val bottomMicPos = when {
                config.bottomStripEnabled && config.bottomRightButtonAction == BottomSideButtonAction.VOICE -> 0
                config.bottomStripEnabled && config.bottomLeftButtonAction == BottomSideButtonAction.VOICE -> 1
                else -> 2
            }
            LiquidGlassSegmentedRow(
                items = listOf(0, 1, 2),
                selectedItem = bottomMicPos,
                labelProvider = { idx ->
                    when (idx) {
                        0 -> s.voiceBottomRightMicLabel()
                        1 -> s.voiceBottomLeftMicLabel()
                        else -> s.voiceBottomOffLabel()
                    }
                },
                onSelect = { idx ->
                    scope.launch {
                        when (idx) {
                            0 -> {
                                repository.setBottomStripEnabled(true)
                                repository.setBottomSideButtonAction(isLeft = false, action = BottomSideButtonAction.VOICE)
                            }
                            1 -> {
                                repository.setBottomStripEnabled(true)
                                repository.setBottomSideButtonAction(isLeft = true, action = BottomSideButtonAction.VOICE)
                            }
                            else -> {
                                if (config.bottomRightButtonAction == BottomSideButtonAction.VOICE) {
                                    repository.setBottomSideButtonAction(isLeft = false, action = BottomSideButtonAction.OFF)
                                }
                                if (config.bottomLeftButtonAction == BottomSideButtonAction.VOICE) {
                                    repository.setBottomSideButtonAction(isLeft = true, action = BottomSideButtonAction.OFF)
                                }
                            }
                        }
                    }
                }
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(s.voiceSourceLabel(), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            LiquidGlassSegmentedRow(
                items = VoiceInputSource.entries,
                selectedItem = config.voiceInputSource,
                labelProvider = { s.labelFor(it) },
                onSelect = { source -> scope.launch { repository.setVoiceInputSource(source) } }
            )
        }

        if (config.voiceInputSource == VoiceInputSource.FUTO_VOICE || config.voiceInputSource == VoiceInputSource.WHISPER_IME) {
            val status = remember(config.voiceInputSource, refreshTick) {
                ExternalVoiceBridge.checkProviderStatus(context, config.voiceInputSource)
            }
            Surface(
                shape = SereneTokens.InnerShape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    val statusText = when (status) {
                        ExternalVoiceStatus.INSTALLED_ENABLED -> s.voiceStatusInstalledEnabled()
                        ExternalVoiceStatus.INSTALLED_NEEDS_ENABLE -> s.voiceStatusNeedsEnable()
                        ExternalVoiceStatus.NOT_INSTALLED -> s.voiceStatusNotInstalled()
                    }
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f)
                    )
                    if (status == ExternalVoiceStatus.INSTALLED_NEEDS_ENABLE) {
                        OutlinedButton(onClick = { ExternalVoiceBridge.openInputMethodSettings(context) }) {
                            Text(s.voiceEnableInSystemBtn())
                        }
                    }
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(s.voiceDictationStyleLabel(), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            LiquidGlassSegmentedRow(
                items = VoiceDictationStyle.entries,
                selectedItem = config.voiceDictationStyle,
                labelProvider = { s.labelFor(it) },
                onSelect = { style -> scope.launch { repository.setVoiceDictationStyle(style) } }
            )
        }

        if (config.voiceInputSource == VoiceInputSource.WHISPER_LOCAL) {
            VoiceModelsManagerBlock(
                context = context,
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
                            onProgress = { p -> downloadProgress = spec.id to p }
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
                }
            )
        }

        SliderItem(
            title = s.voiceVadSilenceLabel(),
            valueText = "${String.format("%.1f", vadDraft / 1000f)} s",
            value = vadDraft,
            range = 500f..1200f,
            onChange = { vadDraft = it },
            onChangeFinished = { scope.launch { repository.setVoiceVadSilenceMs(vadDraft.toInt()) } }
        )

        ExpressiveSwitchRow(
            title = s.voiceAutoPunctuationLabel(),
            checked = config.voiceAutoPunctuation,
            shape = SereneTokens.InnerShape,
            onCheckedChange = { scope.launch { repository.setVoiceAutoPunctuation(it) } }
        )

        ExpressiveSwitchRow(
            title = s.voiceStreamingPreviewLabel(),
            checked = config.voiceStreamingPreview,
            shape = SereneTokens.InnerShape,
            onCheckedChange = { scope.launch { repository.setVoiceStreamingPreview(it) } }
        )

        ExpressiveSwitchRow(
            title = s.voiceAutoStopLabel(),
            checked = config.voiceAutoStopOnSilence,
            shape = SereneTokens.InnerShape,
            onCheckedChange = { scope.launch { repository.setVoiceAutoStopOnSilence(it) } }
        )
    }
}

@Composable
private fun VoiceModelsManagerBlock(
    context: Context,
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
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(s.voiceModelsTitle(), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)

        FilledTonalButton(
            onClick = onImportClick,
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Rounded.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(s.voiceImportModelBtn())
        }

        if (importProgress != null) {
            LinearProgressIndicator(
                progress = { importProgress },
                modifier = Modifier.fillMaxWidth()
            )
        }

        installedModels.forEach { model ->
            val selected = activeModelId == model.id || (activeModelId.isBlank() && model == installedModels.firstOrNull())
            Surface(
                shape = SereneTokens.InnerShape,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onSelectModel(model) }
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                        LiquidGlassRadioButton(selected = selected, onClick = { onSelectModel(model) })
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(model.displayName, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                            Text("${model.sizeBytes / (1024 * 1024)} mb", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    IconButton(onClick = { onDeleteModel(model) }) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = s.actionDelete)
                    }
                }
            }
        }

        VoiceModelManager.catalog.forEach { spec ->
            val isDownloading = downloadProgress?.first == spec.id
            Surface(
                shape = SereneTokens.InnerShape,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${spec.displayName} · ${spec.sizeMb} mb", style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
                            Text(spec.ramHint, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                            OutlinedButton(onClick = { onCopyDirectUrl(spec.directUrl) }) {
                                Icon(Icons.Rounded.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text(s.voiceCopyLinkBtn())
                            }
                            if (!BuildConfig.IS_OFFLINE_BUILD) {
                                if (isDownloading) {
                                    CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                                } else {
                                    FilledTonalButton(onClick = { onDownloadModel(spec) }) {
                                        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text(s.voiceDownloadBtn())
                                    }
                                }
                            }
                        }
                    }
                    if (isDownloading && downloadProgress != null) {
                        LinearProgressIndicator(progress = { downloadProgress.second }, modifier = Modifier.fillMaxWidth())
                    }
                }
            }
        }
    }
}
