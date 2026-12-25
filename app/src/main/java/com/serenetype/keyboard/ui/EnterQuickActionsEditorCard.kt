package com.serenetype.keyboard.ui

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.serenetype.keyboard.data.AppLocaleManager
import com.serenetype.keyboard.data.KeyboardConfig
import com.serenetype.keyboard.data.LocalAppStrings
import com.serenetype.keyboard.data.SettingsRepository
import com.serenetype.keyboard.data.TopBarButton
import com.serenetype.keyboard.data.labelFor
import com.serenetype.keyboard.data.setEnterQuickActions
import com.serenetype.keyboard.data.setEnterQuickActionsDelayMs
import com.serenetype.keyboard.data.setEnterQuickActionsEnabled
import com.serenetype.keyboard.ime.KeyboardIcons
import kotlinx.coroutines.launch

@Composable
internal fun EnterQuickActionsEditorCard(
    config: KeyboardConfig,
    repository: SettingsRepository,
) {
    val scope = rememberCoroutineScope()
    val s = LocalAppStrings.current
    val lang = remember(config.appLanguage) { AppLocaleManager.resolveCode(config.appLanguage) }
    val title = when (lang) {
        "ru" -> "удержание enter (быстрые действия)"
        "uk" -> "утримання enter (швидкі дії)"
        else -> "hold enter (quick actions)"
    }
    val subtitle = when (lang) {
        "ru" -> "удерживайте enter и скользите к нужной иконке без шума в топ-баре"
        "uk" -> "утримуйте enter і ковзайте до потрібної іконки без шуму в топ-барі"
        else -> "hold enter and slide to pick an action without crowding the top bar"
    }
    val delayLabel = when (lang) {
        "ru" -> "задержка удержания"
        "uk" -> "затримка утримання"
        else -> "hold delay"
    }

    var delayMs by remember(config.enterQuickActionsDelayMs) {
        mutableFloatStateOf(config.enterQuickActionsDelayMs.toFloat())
    }
    val active = config.enterQuickActions

    Surface(
        shape = SereneTokens.OuterShape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.animateContentSize(spring()),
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
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(title, fontWeight = FontWeight.Medium)
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                LiquidGlassSwitch(
                    checked = config.enterQuickActionsEnabled,
                    onCheckedChange = { scope.launch { repository.setEnterQuickActionsEnabled(it) } },
                )
            }

            if (config.enterQuickActionsEnabled) {
                LabeledSlider(
                    title = delayLabel,
                    valueText = "${delayMs.toInt()} ms",
                    value = delayMs,
                    range = 160f..450f,
                    onChange = { delayMs = it },
                    onChangeFinished = { scope.launch { repository.setEnterQuickActionsDelayMs(delayMs.toInt()) } },
                )

                Column(
                    modifier = Modifier.fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    TopBarButton.entries.forEachIndexed { idx, btn ->
                        val enabled = btn.id in active
                        Surface(
                            onClick = {
                                val next = if (enabled) {
                                    if (active.size > 1) active - btn.id else active
                                } else {
                                    (active + btn.id).distinct()
                                }
                                scope.launch { repository.setEnterQuickActions(next) }
                            },
                            shape = expressiveShape(idx, TopBarButton.entries.size, SereneTokens.RadiusInner),
                            color = MaterialTheme.colorScheme.surfaceContainer,
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 9.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f).padding(end = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(30.dp)
                                            .clip(CircleShape)
                                            .background(
                                                if (enabled) MaterialTheme.colorScheme.secondaryContainer
                                                else MaterialTheme.colorScheme.surfaceContainerHigh
                                            ),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = KeyboardIcons.topBarIcon(btn.id),
                                            contentDescription = null,
                                            tint = if (enabled) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(16.dp),
                                        )
                                    }
                                    Text(
                                        text = s.labelFor(btn),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        fontWeight = if (enabled) FontWeight.Medium else FontWeight.Normal,
                                        color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                LiquidGlassCheckbox(
                                    checked = enabled,
                                    onCheckedChange = {
                                        val next = if (enabled) {
                                            if (active.size > 1) active - btn.id else active
                                        } else {
                                            (active + btn.id).distinct()
                                        }
                                        scope.launch { repository.setEnterQuickActions(next) }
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
