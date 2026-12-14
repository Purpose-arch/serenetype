package com.serenetype.keyboard.ui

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
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Colorize
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.serenetype.keyboard.data.GlideTrailColorMode
import com.serenetype.keyboard.data.KeyboardConfig
import com.serenetype.keyboard.data.LocalAppStrings
import com.serenetype.keyboard.data.SettingsRepository
import com.serenetype.keyboard.data.glideTrailColorAccent
import com.serenetype.keyboard.data.glideTrailColorModeLabel
import com.serenetype.keyboard.data.keyTapColorCustom
import com.serenetype.keyboard.data.keyTapColorGradient
import com.serenetype.keyboard.data.keyTapColorIridescent
import com.serenetype.keyboard.data.keyTapCustomColorPickerTitle
import com.serenetype.keyboard.data.keyTapGradientEndLabel
import com.serenetype.keyboard.data.keyTapGradientStartLabel
import com.serenetype.keyboard.data.keyTapGradientSwapDesc
import com.serenetype.keyboard.data.setGlideTrailColorMode
import com.serenetype.keyboard.data.setGlideTrailCustomColor
import com.serenetype.keyboard.data.setGlideTrailGradient
import com.serenetype.keyboard.theme.SereneMotion
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

private val GLIDE_COLOR_PRESETS = listOf(
    0xFF0A84FFL,
    0xFF5E5CE6L,
    0xFFBF5AF2L,
    0xFFFF375FL,
    0xFFFF9F0AL,
    0xFF30D158L,
    0xFF64D2FFL,
    0xFFFFFFFFL,
)

private val GLIDE_GRADIENT_PRESETS = listOf(
    0xFF0A84FFL to 0xFF5E5CE6L,
    0xFFFF9F0AL to 0xFFFF375FL,
    0xFF30D158L to 0xFF64D2FFL,
    0xFFBF5AF2L to 0xFFFF375FL,
    0xFF64D2FFL to 0xFFBF5AF2L,
    0xFFFF6B6BL to 0xFFFFD93DL,
    0xFF9AD8FFL to 0xFFFFB6E6L,
)

internal enum class GlideColorPickerTarget {
    SINGLE,
    GRADIENT_START,
    GRADIENT_END,
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun GlideTrailColorControls(
    config: KeyboardConfig,
    repository: SettingsRepository,
    scope: CoroutineScope,
    onPickTarget: (GlideColorPickerTarget) -> Unit,
) {
    val s = LocalAppStrings.current

    Text(
        text = s.glideTrailColorModeLabel(),
        style = MaterialTheme.typography.labelLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    LiquidGlassSegmentedRow(
        items = GlideTrailColorMode.entries,
        selectedItem = config.glideTrailColorMode,
        labelProvider = { mode ->
            when (mode) {
                GlideTrailColorMode.ACCENT -> s.glideTrailColorAccent()
                GlideTrailColorMode.CUSTOM_COLOR -> s.keyTapColorCustom()
                GlideTrailColorMode.CUSTOM_GRADIENT -> s.keyTapColorGradient()
                GlideTrailColorMode.IRIDESCENT -> s.keyTapColorIridescent()
            }
        },
        onSelect = { mode ->
            scope.launch { repository.setGlideTrailColorMode(mode) }
        },
    )

    AnimatedVisibility(
        visible = config.glideTrailColorMode == GlideTrailColorMode.CUSTOM_COLOR,
        enter = expandVertically(SereneMotion.AppleResize) + fadeIn(tween(140)),
        exit = shrinkVertically(SereneMotion.AppleResize) + fadeOut(tween(100)),
    ) {
        val currentColor = Color(config.glideTrailCustomColorArgb)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
        ) {
            GLIDE_COLOR_PRESETS.forEach { presetArgb ->
                val isSelected = (presetArgb and 0xFFFFFFL) == (config.glideTrailCustomColorArgb and 0xFFFFFFL)
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(Color(presetArgb))
                        .border(
                            width = if (isSelected) 2.5.dp else 1.dp,
                            color = if (isSelected) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f),
                            shape = CircleShape,
                        )
                        .clickable {
                            scope.launch { repository.setGlideTrailCustomColor(presetArgb) }
                        },
                )
            }
            val wheelIconTint = if (currentColor.luminance() > 0.55f) {
                Color.Black.copy(alpha = 0.78f)
            } else {
                Color.White.copy(alpha = 0.92f)
            }
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(CircleShape)
                    .background(currentColor)
                    .border(1.5.dp, MaterialTheme.colorScheme.outline, CircleShape)
                    .clickable { onPickTarget(GlideColorPickerTarget.SINGLE) },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Colorize,
                    contentDescription = s.keyTapCustomColorPickerTitle(),
                    tint = wheelIconTint,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }

    AnimatedVisibility(
        visible = config.glideTrailColorMode == GlideTrailColorMode.CUSTOM_GRADIENT,
        enter = expandVertically(SereneMotion.AppleResize) + fadeIn(tween(140)),
        exit = shrinkVertically(SereneMotion.AppleResize) + fadeOut(tween(100)),
    ) {
        val startColor = Color(config.glideTrailGradientStartArgb)
        val endColor = Color(config.glideTrailGradientEndArgb)
        Column(
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(22.dp)
                    .clip(CircleShape)
                    .background(Brush.horizontalGradient(listOf(startColor, endColor)))
                    .border(
                        width = 0.85.dp,
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                        shape = CircleShape,
                    ),
            )

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                GLIDE_GRADIENT_PRESETS.forEach { (presetStart, presetEnd) ->
                    val isSelected =
                        (presetStart and 0xFFFFFFL) == (config.glideTrailGradientStartArgb and 0xFFFFFFL) &&
                            (presetEnd and 0xFFFFFFL) == (config.glideTrailGradientEndArgb and 0xFFFFFFL)
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(Brush.linearGradient(listOf(Color(presetStart), Color(presetEnd))))
                            .border(
                                width = if (isSelected) 2.5.dp else 1.dp,
                                color = if (isSelected) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f),
                                shape = CircleShape,
                            )
                            .clickable {
                                scope.launch { repository.setGlideTrailGradient(presetStart, presetEnd) }
                            },
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                GlideGradientChip(
                    label = s.keyTapGradientStartLabel(),
                    color = startColor,
                    onClick = { onPickTarget(GlideColorPickerTarget.GRADIENT_START) },
                    modifier = Modifier.weight(1f),
                )
                IconButton(
                    onClick = {
                        scope.launch {
                            repository.setGlideTrailGradient(
                                config.glideTrailGradientEndArgb,
                                config.glideTrailGradientStartArgb,
                            )
                        }
                    },
                    modifier = Modifier.size(36.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SwapHoriz,
                        contentDescription = s.keyTapGradientSwapDesc(),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp),
                    )
                }
                GlideGradientChip(
                    label = s.keyTapGradientEndLabel(),
                    color = endColor,
                    onClick = { onPickTarget(GlideColorPickerTarget.GRADIENT_END) },
                    modifier = Modifier.weight(1f),
                )
            }
        }
    }
}

@Composable
private fun GlideGradientChip(
    label: String,
    color: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val iconTint = if (color.luminance() > 0.55f) {
        Color.Black.copy(alpha = 0.72f)
    } else {
        Color.White.copy(alpha = 0.90f)
    }
    Row(
        modifier = modifier
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .border(
                width = 0.85.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                shape = CircleShape,
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            modifier = Modifier
                .size(22.dp)
                .clip(CircleShape)
                .background(color)
                .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f), CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                imageVector = Icons.Rounded.Colorize,
                contentDescription = label,
                tint = iconTint,
                modifier = Modifier.size(12.dp),
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Medium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
        )
    }
}
