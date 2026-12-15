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
import com.serenetype.keyboard.theme.KeyboardPalette
import com.serenetype.keyboard.theme.SereneMotion
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
internal fun WinterSnowSettingsSection(
    config: KeyboardConfig,
    palette: KeyboardPalette,
    repository: SettingsRepository,
) {
    val scope = rememberCoroutineScope()
    val s = LocalAppStrings.current
    var expanded by remember { mutableStateOf(false) }
    var moreOptionsExpanded by remember { mutableStateOf(false) }

    var directionDraft by remember(config.snowfallDirectionDeg) {
        mutableFloatStateOf(config.snowfallDirectionDeg)
    }
    var speedDraft by remember(config.snowfallSpeed) {
        mutableFloatStateOf(config.snowfallSpeed)
    }

    val themeLabel = when (config.snowfallParticleTheme) {
        AmbientParticleTheme.SNOW -> s.particleThemeSnow()
        AmbientParticleTheme.SAKURA -> s.particleThemeSakura()
        AmbientParticleTheme.SPARKS -> s.particleThemeSparks()
        AmbientParticleTheme.STARS -> s.particleThemeStars()
    }
    val summaryText = if (config.snowfallEnabled) themeLabel else s.statusOffLabel()

    ExpandableGlassSection(
        title = s.winterSnowTitle(),
        summary = summaryText,
        expanded = expanded,
        onToggle = { expanded = !expanded },
    ) {
        val rowCount = if (config.snowfallEnabled) 2 else 1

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
                    AmbientParticleLivePreview(
                        config = config.copy(
                            snowfallDirectionDeg = directionDraft,
                            snowfallSpeed = speedDraft,
                        ),
                        palette = palette,
                    )

                    Text(
                        text = s.ambientParticleThemeLabel(),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    LiquidGlassSegmentedRow(
                        items = AmbientParticleTheme.entries,
                        selectedItem = config.snowfallParticleTheme,
                        labelProvider = { t ->
                            when (t) {
                                AmbientParticleTheme.SNOW -> s.particleThemeSnow()
                                AmbientParticleTheme.SAKURA -> s.particleThemeSakura()
                                AmbientParticleTheme.SPARKS -> s.particleThemeSparks()
                                AmbientParticleTheme.STARS -> s.particleThemeStars()
                            }
                        },
                        onSelect = { t ->
                            scope.launch { repository.setSnowfallParticleTheme(t) }
                        },
                    )

                    ExpandableGlassSection(
                        title = s.moreOptionsLabel(),
                        summary = "",
                        expanded = moreOptionsExpanded,
                        onToggle = { moreOptionsExpanded = !moreOptionsExpanded },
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
        }
    }
}
