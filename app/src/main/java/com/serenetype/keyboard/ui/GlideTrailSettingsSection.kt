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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.serenetype.keyboard.theme.KeyboardPalette
import com.serenetype.keyboard.theme.KeyboardThemeEngine
import com.serenetype.keyboard.theme.SereneMotion
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun GlideTrailSettingsSection(
    config: KeyboardConfig,
    palette: KeyboardPalette,
    repository: SettingsRepository,
) {
    val s = LocalAppStrings.current
    val scope = rememberCoroutineScope()
    val emojiFontFamily by EmojiFontManager.fontFamilyFlow.collectAsState()

    val symbols = remember(config.glideTrailSymbols) {
        config.glideTrailSymbols.ifEmpty { KeyboardConfig.DEFAULT_GLIDE_TRAIL_SYMBOLS }
    }
    var symbolsInput by remember(symbols) {
        mutableStateOf(symbols.joinToString(separator = "") { it.symbol })
    }
    var selectedIdx by remember(symbols.size) {
        mutableIntStateOf(0.coerceIn(0, (symbols.size - 1).coerceAtLeast(0)))
    }
    val safeSelectedIdx = selectedIdx.coerceIn(0, (symbols.size - 1).coerceAtLeast(0))
    val selectedSymbol = symbols.getOrNull(safeSelectedIdx) ?: GlideTrailSymbol("✨", 16f)

    var lineWidthDraft by remember(config.glideTrailWidthDp) {
        mutableFloatStateOf(config.glideTrailWidthDp)
    }
    var symbolSizeDraft by remember(safeSelectedIdx, selectedSymbol.sizeSp) {
        mutableFloatStateOf(selectedSymbol.sizeSp)
    }
    var particleCountDraft by remember(config.glideParticleCount) {
        mutableFloatStateOf(config.glideParticleCount.toFloat())
    }
    var expanded by remember { mutableStateOf(false) }
    var pickerTarget by remember { mutableStateOf<GlideColorPickerTarget?>(null) }

    val summaryText = if (!config.glideTrailEnabled) {
        s.statusOffLabel()
    } else if (config.glideTrailStyle == GlideTrailStyle.LINE) {
        val shapeSummary = when (config.glideTrailLineShape) {
            GlideTrailLineShape.NEON -> s.glideTrailShapeNeon()
            GlideTrailLineShape.COMET -> s.glideTrailShapeComet()
            GlideTrailLineShape.DASHED -> s.glideTrailShapeDashed()
        }
        val colorSummary = when (config.glideTrailColorMode) {
            GlideTrailColorMode.ACCENT -> s.glideTrailColorAccent()
            GlideTrailColorMode.CUSTOM_COLOR -> s.keyTapColorCustom()
            GlideTrailColorMode.CUSTOM_GRADIENT -> s.keyTapColorGradient()
            GlideTrailColorMode.IRIDESCENT -> s.keyTapColorIridescent()
        }
        "$shapeSummary · $colorSummary · ${(lineWidthDraft * 10f).roundToInt() / 10f} dp"
    } else {
        "${s.glideTrailStyleParticles()} · ${symbols.joinToString("") { it.symbol }.take(6)}"
    }

    ExpandableGlassSection(
        title = s.glideTrailAppearanceTitle(),
        summary = summaryText,
        expanded = expanded,
        onToggle = { expanded = !expanded },
    ) {
        ExpressiveSwitchRow(
            title = s.glideTrailEnabledTitle(),
            checked = config.glideTrailEnabled,
            shape = if (config.glideTrailEnabled) expressiveShape(0, 2) else expressiveShape(0, 1),
            onCheckedChange = { enabled ->
                scope.launch { repository.setGlideTrailEnabled(enabled) }
            },
        )

        AnimatedVisibility(
            visible = config.glideTrailEnabled,
            enter = expandVertically(SereneMotion.AppleResize) + fadeIn(tween(160, easing = SereneMotion.AppleEase)),
            exit = shrinkVertically(SereneMotion.AppleResize) + fadeOut(tween(120, easing = SereneMotion.AppleEase)),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                // 1. Interactive preview + Style & Shape
                Surface(
                    shape = expressiveShape(0, 3, SereneTokens.RadiusInner),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        GlideTrailLivePreview(
                            config = config.copy(glideTrailWidthDp = lineWidthDraft),
                            palette = palette,
                        )

                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = s.glideTrailStyleLabel(),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Medium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            LiquidGlassSegmentedRow(
                                items = GlideTrailStyle.entries,
                                selectedItem = config.glideTrailStyle,
                                labelProvider = { style ->
                                    when (style) {
                                        GlideTrailStyle.LINE -> s.glideTrailStyleLine()
                                        GlideTrailStyle.PARTICLES -> s.glideTrailStyleParticles()
                                    }
                                },
                                onSelect = { style ->
                                    scope.launch { repository.setGlideTrailStyle(style) }
                                },
                            )
                        }

                        AnimatedVisibility(
                            visible = config.glideTrailStyle == GlideTrailStyle.LINE,
                            enter = expandVertically(SereneMotion.AppleResize) + fadeIn(tween(140)),
                            exit = shrinkVertically(SereneMotion.AppleResize) + fadeOut(tween(100)),
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = s.glideTrailLineShapeLabel(),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                LiquidGlassSegmentedRow(
                                    items = GlideTrailLineShape.entries,
                                    selectedItem = config.glideTrailLineShape,
                                    labelProvider = { shape ->
                                        when (shape) {
                                            GlideTrailLineShape.NEON -> s.glideTrailShapeNeon()
                                            GlideTrailLineShape.COMET -> s.glideTrailShapeComet()
                                            GlideTrailLineShape.DASHED -> s.glideTrailShapeDashed()
                                        }
                                    },
                                    onSelect = { shape ->
                                        scope.launch { repository.setGlideTrailLineShape(shape) }
                                    },
                                )
                            }
                        }
                    }
                }

                // 2. Color Palette & Gradients
                Surface(
                    shape = expressiveShape(1, 3, SereneTokens.RadiusInner),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        GlideTrailColorControls(
                            config = config,
                            repository = repository,
                            scope = scope,
                            onPickTarget = { pickerTarget = it },
                        )
                    }
                }

                // 3. Fine-tuning (Line thickness & toggles OR Particle symbols & physics)
                Surface(
                    shape = expressiveShape(2, 3, SereneTokens.RadiusInner),
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        if (config.glideTrailStyle == GlideTrailStyle.LINE) {
                            SliderItem(
                                title = s.glideTrailWidthLabel(),
                                valueText = "${(lineWidthDraft * 10f).roundToInt() / 10f} dp",
                                value = lineWidthDraft,
                                range = 2.5f..14.0f,
                                onChange = { lineWidthDraft = it },
                                onChangeFinished = {
                                    scope.launch { repository.setGlideTrailWidth(lineWidthDraft) }
                                },
                            )

                            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                ExpressiveSwitchRow(
                                    title = s.glideTrailFadeOutLabel(),
                                    checked = config.glideTrailFadeOut,
                                    shape = expressiveShape(0, 2, SereneTokens.RadiusInner),
                                    onCheckedChange = { enabled ->
                                        scope.launch { repository.setGlideTrailFadeOut(enabled) }
                                    },
                                )
                                ExpressiveSwitchRow(
                                    title = s.glideTrailTipSparkLabel(),
                                    checked = config.glideTrailTipSpark,
                                    shape = expressiveShape(1, 2, SereneTokens.RadiusInner),
                                    onCheckedChange = { enabled ->
                                        scope.launch { repository.setGlideTrailTipSpark(enabled) }
                                    },
                                )
                            }
                        } else {
                            OutlinedTextField(
                                value = symbolsInput,
                                onValueChange = { newText ->
                                    symbolsInput = newText
                                    val clusters = splitGraphemeClusters(newText).take(16)
                                    if (clusters.isNotEmpty()) {
                                        val sizeMap = symbols.associate { it.symbol to it.sizeSp }
                                        val updated = clusters.map { ch ->
                                            GlideTrailSymbol(ch, sizeMap[ch] ?: 16f)
                                        }
                                        scope.launch { repository.setGlideTrailSymbols(updated) }
                                    }
                                },
                                label = { Text(s.glideTrailSymbolsLabel()) },
                                placeholder = { Text(s.glideTrailSymbolsHint()) },
                                singleLine = true,
                                textStyle = TextStyle(
                                    fontFamily = emojiFontFamily,
                                    fontSize = 18.sp,
                                    color = MaterialTheme.colorScheme.onSurface,
                                ),
                                shape = SereneTokens.InnerShape,
                                modifier = Modifier.fillMaxWidth(),
                            )

                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                symbols.forEachIndexed { idx, item ->
                                    val isSelected = idx == safeSelectedIdx
                                    Row(
                                        modifier = Modifier
                                            .clip(CircleShape)
                                            .background(
                                                if (isSelected) MaterialTheme.colorScheme.primaryContainer
                                                else MaterialTheme.colorScheme.surfaceContainerHigh
                                            )
                                            .border(
                                                width = if (isSelected) 1.5.dp else 0.85.dp,
                                                color = if (isSelected) MaterialTheme.colorScheme.primary
                                                else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                                                shape = CircleShape,
                                            )
                                            .clickable { selectedIdx = idx }
                                            .padding(horizontal = 11.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Text(
                                            text = item.symbol,
                                            fontFamily = emojiFontFamily,
                                            fontSize = 17.sp,
                                        )
                                        Text(
                                            text = "${item.sizeSp.roundToInt()}",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (isSelected) MaterialTheme.colorScheme.onPrimaryContainer
                                            else MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Box(modifier = Modifier.weight(1f)) {
                                    SliderItem(
                                        title = "${s.glideTrailPerSymbolSizeLabel()} (${selectedSymbol.symbol})",
                                        valueText = "${symbolSizeDraft.roundToInt()} sp",
                                        value = symbolSizeDraft,
                                        range = 10f..36f,
                                        onChange = { symbolSizeDraft = it },
                                        onChangeFinished = {
                                            val updated = symbols.mapIndexed { idx, item ->
                                                if (idx == safeSelectedIdx) item.copy(sizeSp = symbolSizeDraft) else item
                                            }
                                            scope.launch { repository.setGlideTrailSymbols(updated) }
                                        },
                                    )
                                }
                                if (symbols.size > 1) {
                                    LiquidGlassPillButton(
                                        text = s.glideTrailApplyAllSize(),
                                        compact = true,
                                        onClick = {
                                            val updated = symbols.map { it.copy(sizeSp = symbolSizeDraft) }
                                            scope.launch { repository.setGlideTrailSymbols(updated) }
                                        },
                                    )
                                }
                            }

                            SliderItem(
                                title = s.glideParticleCountLabel(),
                                valueText = "${particleCountDraft.roundToInt()}",
                                value = particleCountDraft,
                                range = 6f..48f,
                                onChange = { particleCountDraft = it },
                                onChangeFinished = {
                                    scope.launch { repository.setGlideParticleCount(particleCountDraft.roundToInt()) }
                                },
                            )

                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text(
                                    text = s.glideParticleBehaviorLabel(),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Medium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                LiquidGlassSegmentedRow(
                                    items = GlideParticleBehavior.entries,
                                    selectedItem = config.glideParticleBehavior,
                                    labelProvider = { b ->
                                        when (b) {
                                            GlideParticleBehavior.FALL -> s.glideBehaviorFall()
                                            GlideParticleBehavior.SCATTER -> s.glideBehaviorScatter()
                                            GlideParticleBehavior.FLOAT -> s.glideBehaviorFloat()
                                            GlideParticleBehavior.BURST -> s.glideBehaviorBurst()
                                        }
                                    },
                                    onSelect = { b ->
                                        scope.launch { repository.setGlideParticleBehavior(b) }
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    pickerTarget?.let { target ->
        val (title, initialColor) = when (target) {
            GlideColorPickerTarget.SINGLE -> s.keyTapCustomColorPickerTitle() to Color(config.glideTrailCustomColorArgb)
            GlideColorPickerTarget.GRADIENT_START -> s.keyTapGradientStartLabel() to Color(config.glideTrailGradientStartArgb)
            GlideColorPickerTarget.GRADIENT_END -> s.keyTapGradientEndLabel() to Color(config.glideTrailGradientEndArgb)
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
                        GlideColorPickerTarget.SINGLE -> repository.setGlideTrailCustomColor(argb)
                        GlideColorPickerTarget.GRADIENT_START -> repository.setGlideTrailGradient(
                            argb,
                            config.glideTrailGradientEndArgb,
                        )
                        GlideColorPickerTarget.GRADIENT_END -> repository.setGlideTrailGradient(
                            config.glideTrailGradientStartArgb,
                            argb,
                        )
                    }
                }
                pickerTarget = null
            },
        )
    }
}
