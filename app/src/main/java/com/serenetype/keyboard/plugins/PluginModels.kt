package com.serenetype.keyboard.plugins

import androidx.compose.runtime.Immutable

enum class PluginType {
    LANG_PACK,
    GLIDE_ENGINE,
    EMOJI_FONT
}

enum class LanguageGroup(val id: String) {
    CORE("core"),
    SLAVIC("slavic"),
    WEST_EU("west_eu"),
    CJK("cjk"),
    INDIC("indic"),
    MENA_RTL("mena_rtl"),
    GLOBAL_EXT("global_ext")
}

@Immutable
data class PluginDescriptor(
    val id: String,
    val type: PluginType,
    val titleEn: String,
    val titleRu: String,
    val titleUk: String,
    val descriptionEn: String,
    val descriptionRu: String,
    val descriptionUk: String,
    val version: Int,
    val estimatedSizeBytes: Long,
    val downloadUrl: String,
    val sha256: String = "",
    val languageGroup: LanguageGroup? = null,
    val languageCodes: List<String> = emptyList(),
    val bundledInOfflineLite: Boolean = false,
    val bundledInOfflineFull: Boolean = false
)

enum class PluginStatus {
    NOT_INSTALLED,
    DOWNLOADING,
    VERIFYING,
    INSTALLED,
    BUNDLED,
    ERROR
}

@Immutable
data class PluginState(
    val descriptor: PluginDescriptor,
    val status: PluginStatus,
    val progress: Float = 0f,
    val installedSizeBytes: Long = 0L,
    val errorMessage: String? = null
)
