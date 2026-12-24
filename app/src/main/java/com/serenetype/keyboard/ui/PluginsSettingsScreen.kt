package com.serenetype.keyboard.ui

import java.util.Locale
import com.serenetype.keyboard.data.*

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.serenetype.keyboard.BuildConfig
import com.serenetype.keyboard.data.KeyboardConfig
import com.serenetype.keyboard.data.LocalAppStrings
import com.serenetype.keyboard.plugins.PluginManager
import com.serenetype.keyboard.plugins.PluginState
import com.serenetype.keyboard.plugins.PluginStatus
import com.serenetype.keyboard.plugins.PluginType

@Composable
internal fun PluginsSettingsScreen(
    config: KeyboardConfig,
    pluginManager: PluginManager
) {
    val statesMap by pluginManager.states.collectAsState()
    val s = LocalAppStrings.current
    val lang = config.appLanguage.lowercase(Locale.ROOT)

    val corePlugins = statesMap.values.filter {
        it.descriptor.type == PluginType.GLIDE_ENGINE
    }
    val langPlugins = statesMap.values.filter { it.descriptor.type == PluginType.LANG_PACK }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(vertical = 10.dp)
    ) {
        item {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = SereneTokens.OuterShape,
                color = MaterialTheme.colorScheme.surfaceContainerLow
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    val tierLabel = when (BuildConfig.BUILD_TIER) {
                        "offline_full" -> s.pluginsTierOfflineFull()
                        "standard" -> s.pluginsTierStandard()
                        "offline_lite" -> s.pluginsTierOfflineLite()
                        "foss" -> s.pluginsTierFoss()
                        else -> s.pluginsTierOnline()
                    }
                    Text(
                        text = "${s.pluginsBuildPrefix()} $tierLabel",
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 15.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = if (BuildConfig.IS_OFFLINE_BUILD) {
                            s.pluginsOfflineHint()
                        } else {
                            s.pluginsOnlineHint()
                        },
                        fontSize = 13.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        item {
            Text(
                text = s.pluginsSectionEngines(),
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
            )
        }

        items(corePlugins, key = { it.descriptor.id }) { state ->
            PluginItemCard(
                state = state,
                lang = lang,
                onInstall = { pluginManager.installPlugin(state.descriptor.id) },
                onUninstall = { pluginManager.uninstallPlugin(state.descriptor.id) }
            )
        }

        item {
            Text(
                text = s.pluginsSectionLangPacks(),
                fontWeight = FontWeight.SemiBold,
                fontSize = 14.sp,
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
            )
        }

        items(langPlugins, key = { it.descriptor.id }) { state ->
            PluginItemCard(
                state = state,
                lang = lang,
                onInstall = { pluginManager.installPlugin(state.descriptor.id) },
                onUninstall = { pluginManager.uninstallPlugin(state.descriptor.id) }
            )
        }
    }
}

@Composable
private fun PluginItemCard(
    state: PluginState,
    lang: String,
    onInstall: () -> Unit,
    onUninstall: () -> Unit
) {
    val s = LocalAppStrings.current
    val desc = state.descriptor
    val title = when {
        lang.startsWith("ru") -> desc.titleRu
        lang.startsWith("uk") -> desc.titleUk
        else -> desc.titleEn
    }
    val subtitle = when {
        lang.startsWith("ru") -> desc.descriptionRu
        lang.startsWith("uk") -> desc.descriptionUk
        else -> desc.descriptionEn
    }
    val sizeMb = String.format(Locale.US, "%.1f MB", desc.estimatedSizeBytes / (1024f * 1024f))

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = SereneTokens.OuterShape,
        color = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 12.dp)) {
                    Text(
                        text = title,
                        fontWeight = FontWeight.SemiBold,
                        fontSize = 15.sp,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "$subtitle · ~$sizeMb",
                        fontSize = 12.5.sp,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                when (state.status) {
                    PluginStatus.BUNDLED -> {
                        Text(
                            text = s.pluginsStatusBundled(),
                            fontSize = 12.5.sp,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    PluginStatus.INSTALLED -> {
                        LiquidGlassPillButton(
                            text = s.actionRemove,
                            onClick = onUninstall,
                            compact = true,
                            containerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            contentColor = MaterialTheme.colorScheme.onSurface,
                        )
                    }
                    PluginStatus.NOT_INSTALLED, PluginStatus.ERROR -> {
                        if (!BuildConfig.IS_OFFLINE_BUILD) {
                            LiquidGlassPillButton(
                                text = s.actionAdd,
                                onClick = onInstall,
                                compact = true,
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                            )
                        } else {
                            Text(
                                text = s.pluginsStatusNotIncluded(),
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    PluginStatus.DOWNLOADING, PluginStatus.VERIFYING -> {
                        Text(
                            text = if (state.status == PluginStatus.VERIFYING) {
                                s.pluginsStatusVerifying()
                            } else {
                                "${(state.progress * 100).toInt()}%"
                            },
                            fontSize = 12.5.sp,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            if (state.status == PluginStatus.DOWNLOADING || state.status == PluginStatus.VERIFYING) {
                Spacer(modifier = Modifier.height(8.dp))
                LinearProgressIndicator(
                    progress = { state.progress.coerceIn(0f, 1f) },
                    modifier = Modifier.fillMaxWidth()
                )
            }

            state.errorMessage?.let { err ->
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = err,
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.error
                )
            }
        }
    }
}
