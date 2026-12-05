package com.serenetype.keyboard.ui

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.serenetype.keyboard.data.CustomThemeSpec
import com.serenetype.keyboard.data.KeyboardConfig
import com.serenetype.keyboard.data.LocalAppStrings
import com.serenetype.keyboard.data.SettingsRepository
import com.serenetype.keyboard.data.ThemeBrightnessMode
import com.serenetype.keyboard.data.ThemeMode
import com.serenetype.keyboard.data.labelFor
import com.serenetype.keyboard.data.themeBrightnessTitle
import com.serenetype.keyboard.theme.KeyboardPalette
import com.serenetype.keyboard.theme.KeyboardThemeEngine
import kotlinx.coroutines.launch

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun ThemesSettingsScreen(
    config: KeyboardConfig,
    previewPalette: KeyboardPalette,
    repository: SettingsRepository,
    onEditTheme: (CustomThemeSpec?) -> Unit,
) {
    val context = LocalContext.current
    val isSystemDark = isSystemInDarkTheme()
    val scope = rememberCoroutineScope()
    val s = LocalAppStrings.current

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        contentPadding = PaddingValues(vertical = 8.dp),
    ) {
        item {
            KeyboardMiniPreview(
                config = config,
                palette = previewPalette,
            )
        }

        item {
            Surface(
                shape = SereneTokens.OuterShape,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text(s.themeBrightnessTitle(), fontWeight = FontWeight.Medium)
                    val brightnessModes = ThemeBrightnessMode.entries
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        brightnessModes.forEachIndexed { idx, bMode ->
                            SegmentedButton(
                                selected = config.themeBrightnessMode == bMode,
                                onClick = { scope.launch { repository.setThemeBrightnessMode(bMode) } },
                                shape = SegmentedButtonDefaults.itemShape(
                                    index = idx,
                                    count = brightnessModes.size,
                                ),
                                label = { Text(s.labelFor(bMode), maxLines = 1, softWrap = false, overflow = TextOverflow.Ellipsis) },
                            )
                        }
                    }
                }
            }
        }

        item {
            val modes = ThemeMode.entries.filter { it != ThemeMode.CUSTOM }
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                modes.forEachIndexed { idx, mode ->
                    val active = config.themeMode == mode
                    val modePalette = remember(mode, config.themeBrightnessMode, isSystemDark) {
                        KeyboardThemeEngine.resolve(context, config.copy(themeMode = mode), isSystemDark)
                    }
                    Surface(
                        onClick = { scope.launch { repository.setThemeMode(mode) } },
                        shape = expressiveShape(idx, modes.size),
                        color = if (active) {
                            MaterialTheme.colorScheme.secondaryContainer
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerLow
                        },
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy((-6).dp)) {
                                listOf(
                                    modePalette.trayBackground,
                                    modePalette.keyBackground,
                                    modePalette.accent,
                                ).forEach { swatch ->
                                    Box(
                                        modifier = Modifier
                                            .size(18.dp)
                                            .clip(CircleShape)
                                            .background(swatch)
                                            .border(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f), CircleShape),
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(mode.label, fontWeight = FontWeight.Medium)
                                Text(
                                    text = mode.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            LiquidGlassRadioButton(
                                selected = active,
                                onClick = { scope.launch { repository.setThemeMode(mode) } },
                            )
                        }
                    }
                }
            }
        }

        item {
            Surface(
                shape = SereneTokens.OuterShape,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                modifier = Modifier
                    .fillMaxWidth()
                    .animateContentSize(spring()),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(s.customThemes, fontWeight = FontWeight.Medium)
                        FilledTonalIconButton(
                            onClick = { onEditTheme(null) },
                            modifier = Modifier.size(34.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = s.addTheme,
                                modifier = Modifier.size(19.dp),
                            )
                        }
                    }
                    HorizontalDivider(
                        thickness = 0.5.dp,
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        config.customThemes.forEach { custom ->
                            val active = config.themeMode == ThemeMode.CUSTOM &&
                                config.activeCustomThemeId == custom.id
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(SereneTokens.InnerShape)
                                    .background(
                                        if (active) {
                                            MaterialTheme.colorScheme.secondaryContainer
                                        } else {
                                            MaterialTheme.colorScheme.surfaceContainer
                                        },
                                    )
                                    .clickable { scope.launch { repository.selectCustomTheme(custom.id) } }
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(26.dp)
                                            .clip(CircleShape)
                                            .background(
                                                KeyboardThemeEngine.parseHexColor(
                                                    custom.accentColorHex,
                                                    Color.Blue,
                                                ),
                                            ),
                                    )
                                    Column {
                                        Text(custom.name.lowercase(), fontWeight = FontWeight.Medium)
                                        Text(
                                            text = custom.trayColorHex.lowercase(),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    IconButton(
                                        onClick = { onEditTheme(custom) },
                                        modifier = Modifier.size(34.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Edit,
                                            contentDescription = s.actionEdit,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                    if (config.customThemes.size > 1) {
                                        IconButton(
                                            onClick = {
                                                scope.launch { repository.deleteCustomTheme(custom.id) }
                                            },
                                            modifier = Modifier.size(34.dp),
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.DeleteOutline,
                                                contentDescription = s.actionDelete,
                                                modifier = Modifier.size(18.dp),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
