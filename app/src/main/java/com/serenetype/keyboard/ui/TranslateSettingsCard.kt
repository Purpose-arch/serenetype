package com.serenetype.keyboard.ui

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.serenetype.keyboard.data.CopyPasteAnimStyle
import com.serenetype.keyboard.data.KeyboardConfig
import com.serenetype.keyboard.data.LocalAppStrings
import com.serenetype.keyboard.data.SettingsRepository
import com.serenetype.keyboard.data.TranslateDoneAnim
import com.serenetype.keyboard.data.TranslateWaitAnim
import com.serenetype.keyboard.data.labelFor
import com.serenetype.keyboard.data.setCopyPasteAnimStyle
import com.serenetype.keyboard.data.setTranslateDoneAnim
import com.serenetype.keyboard.data.setTranslateDoneHoldMs
import com.serenetype.keyboard.data.setTranslateProvider
import com.serenetype.keyboard.data.setTranslateSourceLang
import com.serenetype.keyboard.data.setTranslateTargetLang
import com.serenetype.keyboard.data.setTranslateWaitAnim
import com.serenetype.keyboard.data.translateAnimPreviewHint
import com.serenetype.keyboard.data.translateCopyPasteAnimLabel
import com.serenetype.keyboard.data.translateDoneAnimLabel
import com.serenetype.keyboard.data.translateDoneHoldLabel
import com.serenetype.keyboard.data.translateFromLabel
import com.serenetype.keyboard.data.translateProviderLabel
import com.serenetype.keyboard.data.translateSectionHint
import com.serenetype.keyboard.data.translateSectionTitle
import com.serenetype.keyboard.data.translateSwapDesc
import com.serenetype.keyboard.data.translateToLabel
import com.serenetype.keyboard.data.translateWaitAnimLabel
import com.serenetype.keyboard.ime.TopBarPrismWaveOverlay
import com.serenetype.keyboard.ime.TranslateDoneOverlay
import com.serenetype.keyboard.ime.TranslateUiState
import com.serenetype.keyboard.ime.sereneTactileCapsule
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.ui.platform.LocalContext
import com.serenetype.keyboard.theme.KeyboardThemeEngine
import com.serenetype.keyboard.translate.TranslationLanguage
import com.serenetype.keyboard.translate.TranslationProviderId
import kotlinx.coroutines.delay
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
    var showDoneAnimDialog by remember { mutableStateOf(false) }
    var showWaitAnimDialog by remember { mutableStateOf(false) }
    var showCopyPasteDialog by remember { mutableStateOf(false) }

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

                TranslateSettingRow(
                    label = s.translateProviderLabel(),
                    value = currentProvider.label,
                    onClick = { showProviderDialog = true },
                )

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

                // Master toggle for translate & copy/paste animations
                val allFeedbackAnimsOn = config.translateDoneAnim != TranslateDoneAnim.NONE ||
                    config.translateWaitAnim != TranslateWaitAnim.NONE ||
                    config.copyPasteAnimStyle != CopyPasteAnimStyle.NONE
                Surface(
                    shape = SereneTokens.InnerShape,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                scope.launch {
                                    if (allFeedbackAnimsOn) {
                                        repository.setTranslateDoneAnim(TranslateDoneAnim.NONE)
                                        repository.setTranslateWaitAnim(TranslateWaitAnim.NONE)
                                        repository.setCopyPasteAnimStyle(CopyPasteAnimStyle.NONE)
                                    } else {
                                        repository.setTranslateDoneAnim(TranslateDoneAnim.GLASS_SWEEP)
                                        repository.setTranslateWaitAnim(TranslateWaitAnim.SHIMMER)
                                        repository.setCopyPasteAnimStyle(CopyPasteAnimStyle.LIQUID_GLASS)
                                    }
                                }
                            }
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val uiLang = remember(config.appLanguage) { com.serenetype.keyboard.data.AppLocaleManager.resolveCode(config.appLanguage) }
                        val toggleText = if (allFeedbackAnimsOn) {
                            when (uiLang) {
                                "ru" -> "анимации перевода и буфера"
                                "uk" -> "анімації перекладу та буфера"
                                else -> "translate & clipboard animations"
                            }
                        } else {
                            when (uiLang) {
                                "ru" -> "анимации выключены"
                                "uk" -> "анімації вимкнені"
                                else -> "animations off"
                            }
                        }
                        Text(
                            text = toggleText,
                            fontWeight = FontWeight.Medium,
                        )
                        androidx.compose.material3.Switch(
                            checked = allFeedbackAnimsOn,
                            onCheckedChange = { enabled ->
                                scope.launch {
                                    if (enabled) {
                                        repository.setTranslateDoneAnim(TranslateDoneAnim.GLASS_SWEEP)
                                        repository.setTranslateWaitAnim(TranslateWaitAnim.SHIMMER)
                                        repository.setCopyPasteAnimStyle(CopyPasteAnimStyle.LIQUID_GLASS)
                                    } else {
                                        repository.setTranslateDoneAnim(TranslateDoneAnim.NONE)
                                        repository.setTranslateWaitAnim(TranslateWaitAnim.NONE)
                                        repository.setCopyPasteAnimStyle(CopyPasteAnimStyle.NONE)
                                    }
                                }
                            },
                        )
                    }
                }

                // Live interactive done-animation preview
                TranslateAnimPreviewBar(
                    config = config,
                    hint = s.translateAnimPreviewHint(),
                )

                TranslateSettingRow(
                    label = s.translateDoneAnimLabel(),
                    value = s.labelFor(config.translateDoneAnim),
                    onClick = { showDoneAnimDialog = true },
                )

                TranslateSettingRow(
                    label = s.translateWaitAnimLabel(),
                    value = s.labelFor(config.translateWaitAnim),
                    onClick = { showWaitAnimDialog = true },
                )

                // Hold duration selector (CircleShape capsules)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = s.translateDoneHoldLabel(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        listOf(600 to "0.6s", 1200 to "1.2s", 2000 to "2.0s").forEach { (ms, label) ->
                            val selected = config.translateDoneHoldMs == ms
                            Surface(
                                onClick = { scope.launch { repository.setTranslateDoneHoldMs(ms) } },
                                shape = CircleShape,
                                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainer,
                                modifier = Modifier
                                    .weight(1f)
                                    .sereneTactileCapsule(enabled = true, shape = CircleShape, pressScale = 1.04f, maxDragDp = 2f),
                            ) {
                                Box(
                                    modifier = Modifier.padding(vertical = 8.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = label,
                                        fontSize = 12.5.sp,
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                        color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                                        letterSpacing = (-0.2).sp,
                                    )
                                }
                            }
                        }
                    }
                }

                TranslateSettingRow(
                    label = s.translateCopyPasteAnimLabel(),
                    value = s.labelFor(config.copyPasteAnimStyle),
                    onClick = { showCopyPasteDialog = true },
                )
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
    if (showDoneAnimDialog) {
        TranslateOptionPickerDialog(
            title = s.translateDoneAnimLabel(),
            options = TranslateDoneAnim.entries.map { it.id to s.labelFor(it) },
            selectedId = config.translateDoneAnim.id,
            onDismiss = { showDoneAnimDialog = false },
            onSelect = { id ->
                showDoneAnimDialog = false
                scope.launch { repository.setTranslateDoneAnim(TranslateDoneAnim.fromId(id)) }
            },
        )
    }
    if (showWaitAnimDialog) {
        TranslateOptionPickerDialog(
            title = s.translateWaitAnimLabel(),
            options = TranslateWaitAnim.entries.map { it.id to s.labelFor(it) },
            selectedId = config.translateWaitAnim.id,
            onDismiss = { showWaitAnimDialog = false },
            onSelect = { id ->
                showWaitAnimDialog = false
                scope.launch { repository.setTranslateWaitAnim(TranslateWaitAnim.fromId(id)) }
            },
        )
    }
    if (showCopyPasteDialog) {
        TranslateOptionPickerDialog(
            title = s.translateCopyPasteAnimLabel(),
            options = CopyPasteAnimStyle.entries.map { it.id to s.labelFor(it) },
            selectedId = config.copyPasteAnimStyle.id,
            onDismiss = { showCopyPasteDialog = false },
            onSelect = { id ->
                showCopyPasteDialog = false
                scope.launch { repository.setCopyPasteAnimStyle(CopyPasteAnimStyle.fromId(id)) }
            },
        )
    }
}

@Composable
private fun TranslateSettingRow(
    label: String,
    value: String,
    onClick: () -> Unit,
) {
    Surface(
        onClick = onClick,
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
            Text(label, fontWeight = FontWeight.Medium)
            Spacer(modifier = Modifier.width(12.dp))
            Text(
                text = value,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun TranslateAnimPreviewBar(
    config: KeyboardConfig,
    hint: String,
) {
    val context = LocalContext.current
    val isDark = isSystemInDarkTheme()
    val palette = remember(config.themeMode, config.themeBrightnessMode, isDark) {
        KeyboardThemeEngine.resolve(context, config, isSystemDark = isDark)
    }
    var previewTick by remember { mutableIntStateOf(0) }
    var previewDone by remember { mutableStateOf<TranslateUiState.Done?>(null) }
    val prismProgress = remember { androidx.compose.animation.core.Animatable(0f) }

    LaunchedEffect(previewTick) {
        if (previewTick > 0) {
            previewDone = TranslateUiState.Done(
                targetLang = config.translateTargetLang,
                original = "привет",
                translated = "hello",
                tick = previewTick,
            )
            if (config.translateDoneAnim == TranslateDoneAnim.PRISM_WAVE) {
                prismProgress.snapTo(0f)
                prismProgress.animateTo(1f, androidx.compose.animation.core.tween(480, easing = com.serenetype.keyboard.theme.SereneMotion.ButterEase))
            }
            delay(config.translateDoneHoldMs.toLong().coerceIn(400L, 2500L))
            previewDone = null
        }
    }

    val iconAlpha by animateFloatAsState(
        targetValue = if (previewDone != null && config.translateDoneAnim != TranslateDoneAnim.NONE) 0f else 1f,
        animationSpec = spring(dampingRatio = 0.85f, stiffness = 420f),
        label = "PreviewIconAlpha",
    )

    val pillShape = RoundedCornerShape(12.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(SereneTokens.InnerShape)
            .background(MaterialTheme.colorScheme.surfaceContainer)
            .clickable { previewTick++ }
            .padding(horizontal = 12.dp),
        contentAlignment = Alignment.CenterStart,
    ) {
        TopBarPrismWaveOverlay(
            progress = prismProgress.value,
            originFractionX = 0.14f,
            accent = palette.accent,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Box(
                modifier = Modifier
                    .width(56.dp)
                    .height(32.dp)
                    .sereneTactileCapsule(enabled = true, shape = pillShape, pressScale = 1.05f, maxDragDp = 3f)
                    .clip(pillShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Translate,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier
                        .size(18.dp)
                        .graphicsLayer { alpha = iconAlpha },
                )
                TranslateDoneOverlay(
                    doneState = previewDone,
                    errorTick = 0,
                    style = config.translateDoneAnim,
                    palette = palette.copy(accent = MaterialTheme.colorScheme.primary),
                    shape = pillShape,
                )
            }
            Text(
                text = hint,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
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
