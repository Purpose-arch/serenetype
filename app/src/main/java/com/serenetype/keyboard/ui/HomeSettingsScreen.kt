package com.serenetype.keyboard.ui
import com.serenetype.keyboard.data.*

import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.view.inputmethod.InputMethodManager
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.OpenWith
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.serenetype.keyboard.R
import com.serenetype.keyboard.data.KeyboardConfig
import com.serenetype.keyboard.data.LocalAppStrings
import com.serenetype.keyboard.data.appStringRes
import com.serenetype.keyboard.data.labelFor
import com.serenetype.keyboard.data.languageDisplayName
import com.serenetype.keyboard.data.searchClearDesc
import com.serenetype.keyboard.data.searchNoResults
import com.serenetype.keyboard.data.searchSettingsPlaceholder
import com.serenetype.keyboard.theme.SereneMotion

@Composable
internal fun HomeSettingsScreen(
    context: Context,
    config: KeyboardConfig,
    imm: InputMethodManager?,
    isEnabled: Boolean,
    isSelected: Boolean,
    testText: String,
    onTestTextChange: (String) -> Unit,
    onRefreshImeStatus: () -> Unit,
    onNavigate: (SettingsRoute) -> Unit,
) {
    val s = LocalAppStrings.current

    val tThemes = appStringRes(R.string.route_themes)
    val tAppearance = appStringRes(R.string.route_appearance)
    val tLayout = appStringRes(R.string.route_layout)
    val tAnimations = appStringRes(R.string.route_animations)
    val tTyping = appStringRes(R.string.route_typing)
    val tPlugins = appStringRes(R.string.route_plugins)
    val tAbout = appStringRes(R.string.route_about)
    val routeTitles = remember(tThemes, tAppearance, tLayout, tAnimations, tTyping, tPlugins, tAbout) {
        mapOf(
            SettingsRoute.THEMES to tThemes,
            SettingsRoute.APPEARANCE to tAppearance,
            SettingsRoute.LAYOUT to tLayout,
            SettingsRoute.ANIMATIONS to tAnimations,
            SettingsRoute.TYPING to tTyping,
            SettingsRoute.PLUGINS to tPlugins,
            SettingsRoute.ABOUT to tAbout,
        )
    }
    val backupTitle = appStringRes(R.string.backup_title)
    val searchIndex = remember(s, backupTitle) {
        buildSettingsSearchIndex(s = s, backupTitle = backupTitle)
    }
    val trimmedQuery = testText.trim()
    val isSearching = trimmedQuery.isNotEmpty()
    val searchMatches = remember(trimmedQuery, searchIndex, routeTitles) {
        if (!isSearching) emptyList() else searchSettings(trimmedQuery, searchIndex, routeTitles)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        contentPadding = PaddingValues(vertical = 8.dp),
    ) {
        item {
            SettingsSearchBar(
                value = testText,
                onValueChange = onTestTextChange,
                placeholder = s.searchSettingsPlaceholder(),
                clearDesc = s.searchClearDesc(),
            )
        }

        if (!isSearching) {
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
                            icon = Icons.Rounded.Extension,
                            title = appStringRes(R.string.route_plugins),
                            subtitle = appStringRes(R.string.home_plugins_sub),
                            onClick = { onNavigate(SettingsRoute.PLUGINS) },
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
        } else {
            item {
                AnimatedContent(
                    targetState = searchMatches,
                    transitionSpec = {
                        fadeIn(tween(150, easing = SereneMotion.AppleEase)) togetherWith
                            fadeOut(tween(100, easing = SereneMotion.AppleEase))
                    },
                    label = "SearchResultsAnim",
                ) { matches ->
                    if (matches.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 24.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = s.searchNoResults(trimmedQuery),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    } else {
                        Surface(
                            shape = SereneTokens.OuterShape,
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column {
                                val dividerColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                                val highlightColor = MaterialTheme.colorScheme.primary
                                matches.forEachIndexed { idx, match ->
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { onNavigate(match.item.route) }
                                            .padding(horizontal = 16.dp, vertical = 13.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                                    ) {
                                        Icon(
                                            imageVector = match.item.icon,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(20.dp),
                                        )
                                        Text(
                                            text = highlightQueryMatch(match.item.title, trimmedQuery, highlightColor),
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f),
                                        )
                                        Box(
                                            modifier = Modifier
                                                .clip(CircleShape)
                                                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                                                .padding(horizontal = 9.dp, vertical = 3.dp),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            AutoShrinkSingleLineText(
                                                text = match.routeTitle,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxFontSize = 11.sp,
                                                minFontSize = 8.5.sp,
                                                fontWeight = FontWeight.Medium,
                                            )
                                        }
                                        Icon(
                                            imageVector = Icons.Rounded.ChevronRight,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                    if (idx < matches.lastIndex) {
                                        HorizontalDivider(thickness = 0.5.dp, color = dividerColor)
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

@Composable
private fun SettingsSearchBar(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    clearDesc: String,
) {
    val isDark = isSystemInDarkTheme()
    var focused by remember { mutableStateOf(false) }
    val borderColor by animateColorAsState(
        targetValue = when {
            focused -> MaterialTheme.colorScheme.primary.copy(alpha = 0.78f)
            isDark -> Color.White.copy(alpha = 0.14f)
            else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
        },
        animationSpec = tween(140),
        label = "SearchBorderColor",
    )
    val bgColor = if (isDark) {
        MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.85f)
    } else {
        MaterialTheme.colorScheme.surfaceContainerLow
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(CircleShape)
            .background(bgColor)
            .border(if (focused) 1.2.dp else 0.85.dp, borderColor, CircleShape)
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Icon(
            imageVector = Icons.Rounded.Search,
            contentDescription = null,
            tint = if (focused || value.isNotEmpty()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(19.dp),
        )
        Box(
            modifier = Modifier.weight(1f),
            contentAlignment = Alignment.CenterStart,
        ) {
            if (value.isEmpty()) {
                AutoShrinkSingleLineText(
                    text = placeholder,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                    maxFontSize = 14.sp,
                    minFontSize = 10.sp,
                )
            }
            BasicTextField(
                value = value,
                onValueChange = onValueChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium.copy(color = MaterialTheme.colorScheme.onSurface),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                modifier = Modifier
                    .fillMaxWidth()
                    .onFocusChanged { focused = it.isFocused },
            )
        }
        AnimatedVisibility(
            visible = value.isNotEmpty(),
            enter = fadeIn(tween(120)),
            exit = fadeOut(tween(90)),
        ) {
            Box(
                modifier = Modifier
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceContainerHighest)
                    .clickable { onValueChange("") },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = clearDesc,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(14.dp),
                )
            }
        }
    }
}
