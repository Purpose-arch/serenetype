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
import com.serenetype.keyboard.data.KeyboardConfig
import com.serenetype.keyboard.data.LocalAppStrings
import com.serenetype.keyboard.data.SettingsRepository
import com.serenetype.keyboard.data.SnowLayerMode
import com.serenetype.keyboard.data.keySnowCapsTitle
import com.serenetype.keyboard.data.snowDirectionLabel
import com.serenetype.keyboard.data.snowDirectionLeft
import com.serenetype.keyboard.data.snowDirectionRight
import com.serenetype.keyboard.data.snowDirectionStraight
import com.serenetype.keyboard.data.snowLayerBackground
import com.serenetype.keyboard.data.snowLayerBoth
import com.serenetype.keyboard.data.snowLayerForeground
import com.serenetype.keyboard.data.snowLayerLabel
import com.serenetype.keyboard.data.snowSpeedLabel
import com.serenetype.keyboard.data.snowfallTitle
import com.serenetype.keyboard.data.statusOffLabel
import com.serenetype.keyboard.data.winterSnowTitle
import com.serenetype.keyboard.theme.SereneMotion
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
internal fun WinterSnowSettingsSection(
    config: KeyboardConfig,
    repository: SettingsRepository,
) {
    val scope = rememberCoroutineScope()
    val s = LocalAppStrings.current
    var expanded by remember { mutableStateOf(false) }

    var directionDraft by remember(config.snowfallDirectionDeg) {
        mutableFloatStateOf(config.snowfallDirectionDeg)
    }
    var speedDraft by remember(config.snowfallSpeed) {
        mutableFloatStateOf(config.snowfallSpeed)
    }

    val summaryText = buildList {
        if (config.snowfallEnabled) add(s.snowfallTitle())
        if (config.keySnowCapsEnabled) add(s.keySnowCapsTitle())
    }.ifEmpty { listOf(s.statusOffLabel()) }.joinToString(" · ")

    ExpandableGlassSection(
        title = s.winterSnowTitle(),
        summary = summaryText,
        expanded = expanded,
        onToggle = { expanded = !expanded },
    ) {
        val rowCount = if (config.snowfallEnabled) 3 else 2

        ExpressiveSwitchRow(
            title = s.snowfallTitle(),
            checked = config.snowfallEnabled,
            shape = expressiveShape(0, rowCount),
            onCheckedChange = { enabled ->
                scope.launch { repository.setBool("snowfallEnabled", enabled) }
            },
        )

        AnimatedVisibility(
            visible = config.snowfallEnabled,
            enter = expandVertically(SereneMotion.AppleResize) + fadeIn(tween(160, easing = SereneMotion.AppleEase)),
            exit = shrinkVertically(SereneMotion.AppleResize) + fadeOut(tween(120, easing = SereneMotion.AppleEase)),
        ) {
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
                        text = s.snowLayerLabel(),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    LiquidGlassSegmentedRow(
                        items = SnowLayerMode.entries,
                        selectedItem = config.snowfallLayer,
                        labelProvider = { mode ->
                            when (mode) {
                                SnowLayerMode.BACKGROUND -> s.snowLayerBackground()
                                SnowLayerMode.FOREGROUND -> s.snowLayerForeground()
                                SnowLayerMode.BOTH -> s.snowLayerBoth()
                            }
                        },
                        onSelect = { mode ->
                            scope.launch { repository.setSnowfallLayer(mode) }
                        },
                    )

                    val dirInt = directionDraft.roundToInt()
                    val dirText = when {
                        abs(dirInt) <= 1 -> s.snowDirectionStraight()
                        dirInt < 0 -> s.snowDirectionLeft(-dirInt)
                        else -> s.snowDirectionRight(dirInt)
                    }
                    SliderItem(
                        title = s.snowDirectionLabel(),
                        valueText = dirText,
                        value = directionDraft,
                        range = -45f..45f,
                        onChange = { directionDraft = it },
                        onChangeFinished = {
                            scope.launch { repository.setFloat("snowfallDirectionDeg", directionDraft) }
                        },
                    )

                    val speedRounded = (speedDraft * 10f).roundToInt() / 10f
                    SliderItem(
                        title = s.snowSpeedLabel(),
                        valueText = "${speedRounded}x",
                        value = speedDraft,
                        range = 0.3f..2.5f,
                        onChange = { speedDraft = it },
                        onChangeFinished = {
                            scope.launch { repository.setFloat("snowfallSpeed", speedDraft) }
                        },
                    )
                }
            }
        }

        ExpressiveSwitchRow(
            title = s.keySnowCapsTitle(),
            checked = config.keySnowCapsEnabled,
            shape = expressiveShape(if (config.snowfallEnabled) 2 else 1, rowCount),
            onCheckedChange = { enabled ->
                scope.launch { repository.setBool("keySnowCapsEnabled", enabled) }
            },
        )
    }
}
