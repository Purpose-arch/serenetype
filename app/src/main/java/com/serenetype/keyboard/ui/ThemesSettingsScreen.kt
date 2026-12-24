package com.serenetype.keyboard.ui

import java.util.Locale
import com.serenetype.keyboard.data.*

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
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import com.serenetype.keyboard.theme.SereneMotion
import androidx.compose.ui.text.font.FontWeight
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
                    LiquidGlassSegmentedRow(
                        items = ThemeBrightnessMode.entries,
                        selectedItem = config.themeBrightnessMode,
                        labelProvider = { s.labelFor(it) },
                        onSelect = { bMode -> scope.launch { repository.setThemeBrightnessMode(bMode) } },
                    )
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
            val reducedMotion = rememberReducedMotion()
            val isDark = isSystemInDarkTheme()
            val glassRim = if (isDark) Color.White.copy(alpha = 0.16f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .animateContentSize(if (reducedMotion) tween(0) else spring()),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        text = s.customThemes,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Medium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.weight(1f).padding(end = 8.dp),
                    )
                    LiquidGlassPillButton(
                        text = "+",
                        onClick = { onEditTheme(null) },
                        compact = true,
                        containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        contentColor = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.sizeIn(minWidth = 40.dp, minHeight = 36.dp),
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    val customList = config.customThemes
                    customList.forEachIndexed { idx, custom ->
                        val active = config.themeMode == ThemeMode.CUSTOM &&
                            config.activeCustomThemeId == custom.id
                        val rowShape = expressiveShape(idx, customList.size)
                        val rowInteraction = remember(custom.id) { MutableInteractionSource() }
                        val rowPressed by rowInteraction.collectIsPressedAsState()
                        val rowScale by animateFloatAsState(
                            targetValue = if (rowPressed) 0.98f else 1f,
                            animationSpec = if (reducedMotion) tween(0) else SereneMotion.PressSpring,
                            label = "CustomThemeRowScale",
                        )
                        Surface(
                            shape = rowShape,
                            color = if (active) {
                                MaterialTheme.colorScheme.secondaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerLow
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .graphicsLayer {
                                    scaleX = rowScale
                                    scaleY = rowScale
                                }
                                .border(0.75.dp, glassRim, rowShape)
                                .clickable(
                                    interactionSource = rowInteraction,
                                    indication = null,
                                ) { scope.launch { repository.selectCustomTheme(custom.id) } },
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 16.dp, end = 6.dp, top = 8.dp, bottom = 8.dp),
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
                                        Text(custom.name.lowercase(Locale.ROOT), fontWeight = FontWeight.Medium)
                                        Text(
                                            text = custom.trayColorHex.lowercase(Locale.ROOT),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(40.dp)
                                            .clip(CircleShape)
                                            .clickable { onEditTheme(custom) },
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Edit,
                                            contentDescription = s.actionEdit,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                    if (customList.size > 1) {
                                        Box(
                                            modifier = Modifier
                                                .size(40.dp)
                                                .clip(CircleShape)
                                                .clickable {
                                                    scope.launch { repository.deleteCustomTheme(custom.id) }
                                                },
                                            contentAlignment = Alignment.Center,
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
                }
            }
        }
    }
}
