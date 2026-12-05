package com.serenetype.keyboard.ui

import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.view.inputmethod.InputMethodManager
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.OpenWith
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import com.serenetype.keyboard.data.LocalAppStrings
import com.serenetype.keyboard.data.appStringRes
import com.serenetype.keyboard.data.labelFor
import com.serenetype.keyboard.data.languageDisplayName
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.serenetype.keyboard.R
import com.serenetype.keyboard.data.KeyboardConfig
import com.serenetype.keyboard.data.KeyboardLayouts
import com.serenetype.keyboard.theme.SereneMotion

@Composable
internal fun HomeSettingsScreen(
    context: Context,
    config: KeyboardConfig,
    imm: InputMethodManager?,
    isEnabled: Boolean,
    isSelected: Boolean,
    showTestBox: Boolean,
    testText: String,
    onTestTextChange: (String) -> Unit,
    onRefreshImeStatus: () -> Unit,
    onNavigate: (SettingsRoute) -> Unit,
) {
    val s = LocalAppStrings.current
    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        contentPadding = PaddingValues(vertical = 8.dp),
    ) {
        item {
            AnimatedVisibility(
                visible = !isEnabled || !isSelected,
                enter = expandVertically(SereneMotion.AppleResize) + fadeIn(tween(170, easing = SereneMotion.AppleEase)),
                exit = shrinkVertically(SereneMotion.AppleResize) + fadeOut(tween(120, easing = SereneMotion.AppleEase)),
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = SereneTokens.OuterShape,
                    modifier = Modifier.animateContentSize(SereneMotion.AppleResize),
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Text(
                            text = appStringRes(R.string.setup_title),
                            fontWeight = FontWeight.SemiBold,
                            style = MaterialTheme.typography.titleMedium,
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            Button(
                                onClick = {
                                    context.startActivity(Intent(Settings.ACTION_INPUT_METHOD_SETTINGS))
                                },
                                modifier = Modifier.weight(1f),
                                shape = SereneTokens.InnerShape,
                            ) {
                                AutoShrinkSingleLineText(appStringRes(if (isEnabled) R.string.setup_enabled else R.string.setup_enable))
                            }
                            LiquidGlassPillButton(
                                text = appStringRes(if (isSelected) R.string.setup_selected else R.string.setup_select),
                                onClick = {
                                    imm?.showInputMethodPicker()
                                    onRefreshImeStatus()
                                },
                                containerColor = MaterialTheme.colorScheme.secondaryContainer,
                                contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
                                shape = SereneTokens.InnerShape,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }
                }
            }
        }

        item {
            val testFocusRequester = remember { FocusRequester() }
            LaunchedEffect(showTestBox) {
                if (showTestBox) {
                    runCatching { testFocusRequester.requestFocus() }
                }
            }
            AnimatedVisibility(
                visible = showTestBox,
                enter = expandVertically(SereneMotion.AppleResize) + fadeIn(tween(170, easing = SereneMotion.AppleEase)),
                exit = shrinkVertically(SereneMotion.AppleResize) + fadeOut(tween(120, easing = SereneMotion.AppleEase)),
            ) {
                GlassTextField(
                    value = testText,
                    onValueChange = onTestTextChange,
                    placeholder = appStringRes(R.string.test_placeholder),
                    singleLine = false,
                    maxLines = 3,
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(testFocusRequester)
                        .padding(bottom = 4.dp),
                )
            }
        }

        item {
            Surface(
                shape = SereneTokens.OuterShape,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
            ) {
                Column {
                    val dividerColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                    CleanNavRow(
                        icon = Icons.Rounded.Palette,
                        title = appStringRes(R.string.route_themes),
                        subtitle = s.labelFor(config.themeMode),
                        onClick = { onNavigate(SettingsRoute.THEMES) },
                    )
                    HorizontalDivider(thickness = 0.5.dp, color = dividerColor)
                    CleanNavRow(
                        icon = Icons.Rounded.Tune,
                        title = appStringRes(R.string.route_appearance),
                        subtitle = "${formatCleanFloat(config.keyTextSizeSp)} sp · ${formatCleanFloat(config.horizontalGapDp)} dp ${s.homeGapLabel}",
                        onClick = { onNavigate(SettingsRoute.APPEARANCE) },
                    )
                    HorizontalDivider(thickness = 0.5.dp, color = dividerColor)
                    CleanNavRow(
                        icon = Icons.Rounded.OpenWith,
                        title = appStringRes(R.string.route_layout),
                        subtitle = appStringRes(R.string.home_layout_sub, config.bottomPaddingDp.toInt()),
                        onClick = { onNavigate(SettingsRoute.LAYOUT) },
                    )
                    HorizontalDivider(thickness = 0.5.dp, color = dividerColor)
                    CleanNavRow(
                        icon = Icons.Rounded.AutoAwesome,
                        title = appStringRes(R.string.route_animations),
                        subtitle = appStringRes(R.string.home_animations_sub, s.labelFor(config.animPreset)),
                        onClick = { onNavigate(SettingsRoute.ANIMATIONS) },
                    )
                    HorizontalDivider(thickness = 0.5.dp, color = dividerColor)
                    CleanNavRow(
                        icon = Icons.Rounded.Language,
                        title = appStringRes(R.string.route_typing),
                        subtitle = config.enabledLanguages.joinToString(", ") {
                            s.languageDisplayName(it)
                        },
                        onClick = { onNavigate(SettingsRoute.TYPING) },
                    )
                    HorizontalDivider(thickness = 0.5.dp, color = dividerColor)
                    CleanNavRow(
                        icon = Icons.Rounded.Info,
                        title = appStringRes(R.string.route_about),
                        subtitle = appStringRes(R.string.home_about_sub),
                        onClick = { onNavigate(SettingsRoute.ABOUT) },
                    )
                }
            }
        }

    }
}
