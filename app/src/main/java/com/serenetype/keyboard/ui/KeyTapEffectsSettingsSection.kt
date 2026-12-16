package com.serenetype.keyboard.ui
import com.serenetype.keyboard.data.*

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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.serenetype.keyboard.theme.KeyboardPalette
import com.serenetype.keyboard.theme.KeyboardThemeEngine
import com.serenetype.keyboard.theme.SereneMotion
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

private val TAP_EFFECT_COLOR_PRESETS = listOf(
    0xFF0A84FFL,
    0xFF5E5CE6L,
    0xFFBF5AF2L,
    0xFFFF375FL,
    0xFFFF9F0AL,
    0xFF30D158L,
    0xFF64D2FFL,
    0xFFFFFFFFL,
)

private val TAP_EFFECT_GRADIENT_PRESETS = listOf(
    0xFF0A84FFL to 0xFF5E5CE6L,
    0xFFFF9F0AL to 0xFFFF375FL,
    0xFF30D158L to 0xFF64D2FFL,
    0xFFBF5AF2L to 0xFFFF375FL,
    0xFF64D2FFL to 0xFFBF5AF2L,
    0xFFFF6B6BL to 0xFFFFD93DL,
    0xFF9AD8FFL to 0xFFFFB6E6L,
)

private enum class TapColorPickerTarget {
    SINGLE,
    GRADIENT_START,
    GRADIENT_END,
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun KeyTapEffectsSettingsSection(
    config: KeyboardConfig,
    palette: KeyboardPalette,
    repository: SettingsRepository,
) {
    val scope = rememberCoroutineScope()
    val s = LocalAppStrings.current
    var expanded by remember { mutableStateOf(false) }
    var moreOptionsExpanded by remember { mutableStateOf(false) }
    var pickerTarget by remember { mutableStateOf<TapColorPickerTarget?>(null) }

    var intensityDraft by remember(config.keyTapEffectIntensity) {
        mutableFloatStateOf(config.keyTapEffectIntensity)
    }
    var durationDraft by remember(config.keyTapEffectDurationMs) {
        mutableFloatStateOf(config.keyTapEffectDurationMs.toFloat())
    }

    val styleLabel = when (config.keyTapEffectStyle) {
        KeyTapEffectStyle.RIPPLE -> s.keyTapStyleRipple()
        KeyTapEffectStyle.GLOW -> s.keyTapStyleGlow()
        KeyTapEffectStyle.LIQUID -> s.keyTapStyleLiquid()
        KeyTapEffectStyle.PARTICLES -> s.keyTapStyleParticles()
    }
    val summaryText = if (config.keyTapEffectEnabled) {
        if (config.keyTapEffectOnBackdrop) "$styleLabel · ${s.keyTapEffectBackdropTitle()}" else styleLabel
    } else {
        s.statusOffLabel()
    }

    ExpandableGlassSection(
        title = s.keyTapEffectsTitle(),
        summary = summaryText,
        expanded = expanded,
        onToggle = { expanded = !expanded },
    ) {
        val rowCount = if (config.keyTapEffectEnabled) 2 else 1

        ExpressiveSwitchRow(
            title = s.keyTapEffectEnabledTitle(),
            checked = config.keyTapEffectEnabled,
            shape = expressiveShape(0, rowCount),
            onCheckedChange = { enabled ->
                scope.launch { repository.setKeyTapEffectEnabled(enabled) }
            },
        )

        AnimatedVisibility(
            visible = config.keyTapEffectEnabled,
            enter = expandVertically(SereneMotion.AppleResize) + fadeIn(tween(160, easing = SereneMotion.AppleEase)),
            exit = shrinkVertically(SereneMotion.AppleResize) + fadeOut(tween(120, easing = SereneMotion.AppleEase)),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Surface(
                    shape = expressiveShape(1, rowCount),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        KeyTapEffectLivePreview(
                            config = config.copy(
                                keyTapEffectIntensity = intensityDraft,
                                keyTapEffectDurationMs = durationDraft.roundToInt(),
                            ),
                            palette = palette,
                        )
                        Text(
                            text = s.keyTapEffectStyleLabel(),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        LiquidGlassSegmentedRow(
                            items = KeyTapEffectStyle.entries,
                            selectedItem = config.keyTapEffectStyle,
                            labelProvider = { style ->
                                when (style) {
                                    KeyTapEffectStyle.RIPPLE -> s.keyTapStyleRipple()
                                    KeyTapEffectStyle.GLOW -> s.keyTapStyleGlow()
                                    KeyTapEffectStyle.LIQUID -> s.keyTapStyleLiquid()
                                    KeyTapEffectStyle.PARTICLES -> s.keyTapStyleParticles()
                                }
                            },
                            onSelect = { style ->
                                scope.launch { repository.setKeyTapEffectStyle(style) }
                            },
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = s.keyTapEffectColorLabel(),
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            LiquidGlassPillButton(
                                text = s.keyTapSyncWithSwipe(),
                                compact = true,
                                onClick = {
                                    scope.launch {
                                        val mappedMode = when (config.glideTrailColorMode) {
                                            GlideTrailColorMode.ACCENT -> KeyTapEffectColorMode.ACCENT
                                            GlideTrailColorMode.CUSTOM_COLOR -> KeyTapEffectColorMode.CUSTOM_COLOR
                                            GlideTrailColorMode.CUSTOM_GRADIENT -> KeyTapEffectColorMode.CUSTOM_GRADIENT
                                            GlideTrailColorMode.IRIDESCENT -> KeyTapEffectColorMode.IRIDESCENT
                                        }
                                        repository.setKeyTapEffectColorMode(mappedMode)
                                        repository.setKeyTapEffectCustomColor(config.glideTrailCustomColorArgb)
                                        repository.setKeyTapEffectGradient(
                                            config.glideTrailGradientStartArgb,
                                            config.glideTrailGradientEndArgb,
                                        )
                                    }
                                },
                            )
                        }
                        LiquidGlassSegmentedRow(
                            items = KeyTapEffectColorMode.entries,
                            selectedItem = config.keyTapEffectColorMode,
                            labelProvider = { mode ->
                                when (mode) {
                                    KeyTapEffectColorMode.ACCENT -> s.keyTapColorAccent()
                                    KeyTapEffectColorMode.ICE -> s.keyTapColorIce()
                                    KeyTapEffectColorMode.PRISM -> s.keyTapColorPrism()
                                    KeyTapEffectColorMode.IRIDESCENT -> s.keyTapColorIridescent()
                                    KeyTapEffectColorMode.CUSTOM_COLOR -> s.keyTapColorCustom()
                                    KeyTapEffectColorMode.CUSTOM_GRADIENT -> s.keyTapColorGradient()
                                }
                            },
                            onSelect = { mode ->
                                scope.launch { repository.setKeyTapEffectColorMode(mode) }
                            },
                        )

                        AnimatedVisibility(
                            visible = config.keyTapEffectColorMode == KeyTapEffectColorMode.CUSTOM_COLOR,
                            enter = expandVertically(SereneMotion.AppleResize) + fadeIn(tween(140)),
                            exit = shrinkVertically(SereneMotion.AppleResize) + fadeOut(tween(100)),
                        ) {
                            val currentColor = Color(config.keyTapEffectCustomColorArgb)
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
                            ) {
                                TAP_EFFECT_COLOR_PRESETS.forEach { presetArgb ->
                                    val isSelected = (presetArgb and 0xFFFFFFL) == (config.keyTapEffectCustomColorArgb and 0xFFFFFFL)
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
                                                scope.launch { repository.setKeyTapEffectCustomColor(presetArgb) }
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
                                        .clickable { pickerTarget = TapColorPickerTarget.SINGLE },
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
                            visible = config.keyTapEffectColorMode == KeyTapEffectColorMode.CUSTOM_GRADIENT,
                            enter = expandVertically(SereneMotion.AppleResize) + fadeIn(tween(140)),
                            exit = shrinkVertically(SereneMotion.AppleResize) + fadeOut(tween(100)),
                        ) {
                            val startColor = Color(config.keyTapEffectGradientStartArgb)
                            val endColor = Color(config.keyTapEffectGradientEndArgb)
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
                                    TAP_EFFECT_GRADIENT_PRESETS.forEach { (presetStart, presetEnd) ->
                                        val isSelected =
                                            (presetStart and 0xFFFFFFL) == (config.keyTapEffectGradientStartArgb and 0xFFFFFFL) &&
                                                (presetEnd and 0xFFFFFFL) == (config.keyTapEffectGradientEndArgb and 0xFFFFFFL)
                                        Box(
                                            modifier = Modifier
                                                .size(32.dp)
                                                .clip(CircleShape)
                                                .background(
                                                    Brush.linearGradient(
                                                        listOf(Color(presetStart), Color(presetEnd)),
                                                    ),
                                                )
                                                .border(
                                                    width = if (isSelected) 2.5.dp else 1.dp,
                                                    color = if (isSelected) MaterialTheme.colorScheme.primary
                                                    else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f),
                                                    shape = CircleShape,
                                                )
                                                .clickable {
                                                    scope.launch {
                                                        repository.setKeyTapEffectGradient(presetStart, presetEnd)
                                                    }
                                                },
                                        )
                                    }
                                }

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    GradientEndpointChip(
                                        label = s.keyTapGradientStartLabel(),
                                        color = startColor,
                                        onClick = { pickerTarget = TapColorPickerTarget.GRADIENT_START },
                                        modifier = Modifier.weight(1f),
                                    )
                                    IconButton(
                                        onClick = {
                                            scope.launch {
                                                repository.setKeyTapEffectGradient(
                                                    config.keyTapEffectGradientEndArgb,
                                                    config.keyTapEffectGradientStartArgb,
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
                                    GradientEndpointChip(
                                        label = s.keyTapGradientEndLabel(),
                                        color = endColor,
                                        onClick = { pickerTarget = TapColorPickerTarget.GRADIENT_END },
                                        modifier = Modifier.weight(1f),
                                    )
                                }
                            }
                        }

                        SliderItem(
                            title = s.keyTapEffectDurationLabel(),
                            valueText = "${durationDraft.roundToInt()} ms",
                            value = durationDraft,
                            range = 200f..2500f,
                            onChange = { durationDraft = ((it / 50f).roundToInt() * 50).toFloat() },
                            onChangeFinished = {
                                scope.launch { repository.setKeyTapEffectDurationMs(durationDraft.roundToInt()) }
                            },
                        )

                        ExpandableGlassSection(
                            title = s.moreOptionsLabel(),
                            summary = "",
                            expanded = moreOptionsExpanded,
                            onToggle = { moreOptionsExpanded = !moreOptionsExpanded },
                        ) {
                            SliderItem(
                                title = s.keyTapEffectIntensityLabel(),
                                valueText = "${(intensityDraft * 100f).roundToInt()}%",
                                value = intensityDraft,
                                range = 0.25f..1.0f,
                                onChange = { intensityDraft = it },
                                onChangeFinished = {
                                    scope.launch { repository.setKeyTapEffectIntensity(intensityDraft) }
                                },
                            )
                            ExpressiveSwitchRow(
                                title = s.keyTapEffectBackdropTitle(),
                                subtitle = s.keyTapEffectBackdropSub(),
                                checked = config.keyTapEffectOnBackdrop,
                                shape = SereneTokens.InnerShape,
                                onCheckedChange = { enabled ->
                                    scope.launch { repository.setKeyTapEffectOnBackdrop(enabled) }
                                },
                            )
                        }
                    }
                }
            }
        }
    }

    pickerTarget?.let { target ->
        val (title, initialColor) = when (target) {
            TapColorPickerTarget.SINGLE -> s.keyTapCustomColorPickerTitle() to Color(config.keyTapEffectCustomColorArgb)
            TapColorPickerTarget.GRADIENT_START -> s.keyTapGradientStartLabel() to Color(config.keyTapEffectGradientStartArgb)
            TapColorPickerTarget.GRADIENT_END -> s.keyTapGradientEndLabel() to Color(config.keyTapEffectGradientEndArgb)
        }
        ColorWheelPickerDialog(
            title = title,
            initialColor = initialColor,
            onDismiss = { pickerTarget = null },
            onConfirm = { newHex ->
                val parsed = KeyboardThemeEngine.parseHexColor(newHex, initialColor)
                val argb = parsed.toArgb().toLong() and 0xFFFFFFFFL
                scope.launch {
                    when (target) {
                        TapColorPickerTarget.SINGLE -> repository.setKeyTapEffectCustomColor(argb)
                        TapColorPickerTarget.GRADIENT_START -> repository.setKeyTapEffectGradient(
                            argb,
                            config.keyTapEffectGradientEndArgb,
                        )
                        TapColorPickerTarget.GRADIENT_END -> repository.setKeyTapEffectGradient(
                            config.keyTapEffectGradientStartArgb,
                            argb,
                        )
                    }
                }
                pickerTarget = null
            },
        )
    }
}

@Composable
private fun GradientEndpointChip(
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
