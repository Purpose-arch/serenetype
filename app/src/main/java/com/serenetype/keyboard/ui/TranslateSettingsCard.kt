package com.serenetype.keyboard.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.serenetype.keyboard.data.KeyboardConfig
import com.serenetype.keyboard.data.LocalAppStrings
import com.serenetype.keyboard.data.SettingsRepository
import com.serenetype.keyboard.data.setTranslateProvider
import com.serenetype.keyboard.data.setTranslateSourceLang
import com.serenetype.keyboard.data.setTranslateTargetLang
import com.serenetype.keyboard.data.translateFromLabel
import com.serenetype.keyboard.data.translateProviderLabel
import com.serenetype.keyboard.data.translateSectionHint
import com.serenetype.keyboard.data.translateSectionTitle
import com.serenetype.keyboard.data.translateSwapDesc
import com.serenetype.keyboard.data.translateToLabel
import com.serenetype.keyboard.translate.TranslationLanguage
import com.serenetype.keyboard.translate.TranslationProviderId
import kotlinx.coroutines.launch

@Composable
internal fun TranslateSettingsSection(
    config: KeyboardConfig,
    repository: SettingsRepository,
) {
    val scope = rememberCoroutineScope()
    val s = LocalAppStrings.current
    val currentProvider = TranslationProviderId.fromId(config.translateProviderId)

    var showProviderDialog by remember { mutableStateOf(false) }
    var showSourceDialog by remember { mutableStateOf(false) }
    var showTargetDialog by remember { mutableStateOf(false) }

    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = s.translateSectionTitle(),
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.primary,
        )
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = SereneTokens.OuterShape,
            color = MaterialTheme.colorScheme.surfaceContainerLow,
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = s.translateSectionHint(),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )

                Surface(
                    onClick = { showProviderDialog = true },
                    shape = SereneTokens.InnerShape,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(s.translateProviderLabel(), fontWeight = FontWeight.Medium)
                        Text(
                            text = currentProvider.label,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    TranslateLangTile(
                        label = s.translateFromLabel(),
                        value = TranslationLanguage.labelFor(config.translateSourceLang),
                        onClick = { showSourceDialog = true },
                        modifier = Modifier.weight(1f),
                    )
                    IconButton(
                        onClick = {
                            if (config.translateSourceLang != "auto") {
                                val oldSrc = config.translateSourceLang
                                val oldDst = config.translateTargetLang
                                scope.launch {
                                    repository.setTranslateSourceLang(oldDst)
                                    repository.setTranslateTargetLang(oldSrc)
                                }
                            }
                        },
                        enabled = config.translateSourceLang != "auto",
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceContainer),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SwapHoriz,
                            contentDescription = s.translateSwapDesc(),
                            tint = if (config.translateSourceLang != "auto") {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                            },
                        )
                    }
                    TranslateLangTile(
                        label = s.translateToLabel(),
                        value = TranslationLanguage.labelFor(config.translateTargetLang),
                        onClick = { showTargetDialog = true },
                        modifier = Modifier.weight(1f),
                    )
                }
            }
        }
    }

    if (showProviderDialog) {
        TranslateOptionPickerDialog(
            title = s.translateProviderLabel(),
            options = TranslationProviderId.entries.map { it.id to it.label },
            selectedId = currentProvider.id,
            onDismiss = { showProviderDialog = false },
            onSelect = { id ->
                showProviderDialog = false
                scope.launch { repository.setTranslateProvider(id) }
            },
        )
    }
    if (showSourceDialog) {
        TranslateOptionPickerDialog(
            title = s.translateFromLabel(),
            options = TranslationLanguage.ALL.map { it.code to it.name },
            selectedId = config.translateSourceLang,
            onDismiss = { showSourceDialog = false },
            onSelect = { code ->
                showSourceDialog = false
                scope.launch { repository.setTranslateSourceLang(code) }
            },
        )
    }
    if (showTargetDialog) {
        TranslateOptionPickerDialog(
            title = s.translateToLabel(),
            options = TranslationLanguage.TARGETS.map { it.code to it.name },
            selectedId = config.translateTargetLang,
            onDismiss = { showTargetDialog = false },
            onSelect = { code ->
                showTargetDialog = false
                scope.launch { repository.setTranslateTargetLang(code) }
            },
        )
    }
}

@Composable
private fun TranslateLangTile(
    label: String,
    value: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        onClick = onClick,
        shape = SereneTokens.InnerShape,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = modifier,
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun TranslateOptionPickerDialog(
    title: String,
    options: List<Pair<String, String>>,
    selectedId: String,
    onDismiss: () -> Unit,
    onSelect: (String) -> Unit,
) {
    val s = LocalAppStrings.current
    GlassDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold) },
        content = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 360.dp)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                options.forEachIndexed { idx, (id, label) ->
                    val isSel = id == selectedId
                    val shape = expressiveShape(idx, options.size)
                    Surface(
                        onClick = { onSelect(id) },
                        shape = shape,
                        color = if (isSel) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(
                                if (isSel) Modifier.border(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.55f), shape)
                                else Modifier
                            ),
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = if (isSel) FontWeight.SemiBold else FontWeight.Medium,
                                color = if (isSel) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            if (isSel) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            LiquidGlassPillButton(
                text = s.actionCancel,
                onClick = onDismiss,
                compact = true,
            )
        },
    )
}
