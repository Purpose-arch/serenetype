package com.serenetype.keyboard.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.serenetype.keyboard.data.KeyboardConfig
import com.serenetype.keyboard.data.LocalAppStrings
import com.serenetype.keyboard.data.SettingsRepository
import com.serenetype.keyboard.data.collapseLabel
import com.serenetype.keyboard.data.expandLabel
import com.serenetype.keyboard.data.statusOffLabel
import com.serenetype.keyboard.theme.SereneMotion
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

@Composable
internal fun FrostedBlurSettingsSection(
    config: KeyboardConfig,
    repository: SettingsRepository,
) {
    val scope = rememberCoroutineScope()
    val s = LocalAppStrings.current
    var expanded by remember { mutableStateOf(false) }
    var showInfoDialog by remember { mutableStateOf(false) }
    var blurRadiusDraft by remember(config.frostedBlurRadiusDp) { mutableFloatStateOf(config.frostedBlurRadiusDp) }
    var blurOpacityDraft by remember(config.frostedBlurOpacity) { mutableFloatStateOf(config.frostedBlurOpacity) }

    val chevronRotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessMedium),
        label = "FrostedBlurChevron",
    )

    val summaryText = if (config.frostedBlurEnabled) {
        "${blurRadiusDraft.roundToInt()} dp · ${(blurOpacityDraft * 100).roundToInt()}%"
    } else {
        s.statusOffLabel()
    }

    if (showInfoDialog) {
        AlertDialog(
            onDismissRequest = { showInfoDialog = false },
            title = { Text(s.frostedBlurInfoTitle, fontWeight = FontWeight.SemiBold) },
            text = {
                Text(
                    text = s.frostedBlurInfoBody,
                    style = MaterialTheme.typography.bodyMedium,
                )
            },
            confirmButton = {
                TextButton(onClick = { showInfoDialog = false }) {
                    Text(s.frostedBlurInfoOk)
                }
            },
        )
    }

    Surface(
        shape = SereneTokens.OuterShape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { expanded = !expanded }
                    .padding(start = 16.dp, end = 8.dp, top = 12.dp, bottom = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(s.frostedBlurTitle, fontWeight = FontWeight.Medium)
                    Text(
                        text = summaryText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = { showInfoDialog = true },
                        modifier = Modifier.size(36.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Info,
                            contentDescription = s.frostedBlurInfoDesc,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    Icon(
                        imageVector = Icons.Rounded.KeyboardArrowDown,
                        contentDescription = if (expanded) s.collapseLabel() else s.expandLabel(),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier
                            .padding(end = 8.dp)
                            .graphicsLayer { rotationZ = chevronRotation },
                    )
                }
            }

            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically(SereneMotion.AppleResize) + fadeIn(tween(170, easing = SereneMotion.AppleEase)),
                exit = shrinkVertically(SereneMotion.AppleResize) + fadeOut(tween(120, easing = SereneMotion.AppleEase)),
            ) {
                Column {
                    HorizontalDivider(
                        thickness = 0.5.dp,
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f),
                    )
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        ExpressiveSwitchRow(
                            title = s.frostedBlurEnable,
                            checked = config.frostedBlurEnabled,
                            shape = RoundedCornerShape(14.dp),
                            onCheckedChange = { enabled ->
                                scope.launch { repository.setBool("frostedBlur", enabled) }
                            },
                        )

                        AnimatedVisibility(
                            visible = config.frostedBlurEnabled,
                            enter = expandVertically(SereneMotion.AppleResize) + fadeIn(),
                            exit = shrinkVertically(SereneMotion.AppleResize) + fadeOut(),
                        ) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                SliderItem(
                                    title = s.frostedBlurRadius,
                                    valueText = "${blurRadiusDraft.roundToInt()} dp",
                                    value = blurRadiusDraft,
                                    range = 8f..48f,
                                    onChange = { blurRadiusDraft = it },
                                    onChangeFinished = {
                                        scope.launch { repository.setFloat("frostedBlurRadius", blurRadiusDraft) }
                                    },
                                )
                                SliderItem(
                                    title = s.frostedBlurOpacity,
                                    valueText = "${(blurOpacityDraft * 100).roundToInt()}%",
                                    value = blurOpacityDraft,
                                    range = 0.25f..0.85f,
                                    onChange = { blurOpacityDraft = it },
                                    onChangeFinished = {
                                        scope.launch { repository.setFloat("frostedBlurOpacity", blurOpacityDraft) }
                                    },
                                )
                                Surface(
                                    onClick = {
                                        scope.launch {
                                            repository.setBool("frostedBlurFallback", !config.frostedBlurAutoFallback)
                                        }
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainer,
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 14.dp, vertical = 10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                                            Text(s.frostedBlurAutoFallback, fontWeight = FontWeight.Medium)
                                            Text(
                                                text = s.frostedBlurAutoFallbackSub,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        LiquidGlassSwitch(
                                            checked = config.frostedBlurAutoFallback,
                                            onCheckedChange = { enabled ->
                                                scope.launch { repository.setBool("frostedBlurFallback", enabled) }
                                            },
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
