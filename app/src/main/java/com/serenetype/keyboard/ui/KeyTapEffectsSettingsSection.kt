package com.serenetype.keyboard.ui
import com.serenetype.keyboard.data.*

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.serenetype.keyboard.theme.SereneMotion
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
internal fun KeyTapEffectsSettingsSection(
    config: KeyboardConfig,
    repository: SettingsRepository,
) {
    val scope = rememberCoroutineScope()
    val s = LocalAppStrings.current
    var expanded by remember { mutableStateOf(false) }

    var intensityDraft by remember(config.keyTapEffectIntensity) {
        mutableFloatStateOf(config.keyTapEffectIntensity)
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
        val rowCount = if (config.keyTapEffectEnabled) 3 else 1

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

                        Text(
                            text = s.keyTapEffectColorLabel(),
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        LiquidGlassSegmentedRow(
                            items = KeyTapEffectColorMode.entries,
                            selectedItem = config.keyTapEffectColorMode,
                            labelProvider = { mode ->
                                when (mode) {
                                    KeyTapEffectColorMode.ACCENT -> s.keyTapColorAccent()
                                    KeyTapEffectColorMode.ICE -> s.keyTapColorIce()
                                    KeyTapEffectColorMode.PRISM -> s.keyTapColorPrism()
                                }
                            },
                            onSelect = { mode ->
                                scope.launch { repository.setKeyTapEffectColorMode(mode) }
                            },
                        )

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
                    }
                }

                ExpressiveSwitchRow(
                    title = s.keyTapEffectBackdropTitle(),
                    subtitle = s.keyTapEffectBackdropSub(),
                    checked = config.keyTapEffectOnBackdrop,
                    shape = expressiveShape(2, rowCount),
                    onCheckedChange = { enabled ->
                        scope.launch { repository.setKeyTapEffectOnBackdrop(enabled) }
                    },
                )
            }
        }
    }
}
