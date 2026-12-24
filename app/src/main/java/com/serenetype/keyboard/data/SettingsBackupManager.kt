package com.serenetype.keyboard.data

import android.content.Context
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class BackupImportResult(
    val appliedPreferences: Int,
    val skippedPreferences: Int,
    val restoredUserFiles: Int,
    val dictsToDownload: List<String> = emptyList(),
    val shouldDownloadEmojiFont: Boolean = false
)

/**
 * Forward- and backward-compatible JSON backup/restore engine:
 * - Dynamically exports ALL DataStore preferences (with explicit type tags) + user dictionaries & touch bias.
 * - Imports per-key with strict type/enum/range validation so newer/older app versions
 *   restore every compatible setting even if some keys were added, removed, or changed.
 */
object SettingsBackupManager {
    private const val SCHEMA_VERSION = 2
    private const val MAX_BACKUP_JSON_BYTES = 10 * 1024 * 1024
    private const val MAX_PREF_KEYS = 500
    private const val MAX_STRING_VALUE_LEN = 256 * 1024
    private val USER_DATA_FILES = listOf(
        "user_dict.json",
        "user_bigrams.json",
        "user_trigrams.json",
        "touch_bias.json"
    )

    suspend fun exportBackupJson(context: Context): String = withContext(Dispatchers.IO) {
        val appCtx = context.applicationContext
        val prefsMap = appCtx.keyboardDataStore.data.first().asMap()

        val prefsJson = JSONObject()
        prefsMap.entries
            .sortedBy { it.key.name }
            .forEach { (key, value) ->
                val entry = JSONObject()
                when (value) {
                    is String -> {
                        entry.put("type", "string")
                        entry.put("value", value)
                    }
                    is Boolean -> {
                        entry.put("type", "boolean")
                        entry.put("value", value)
                    }
                    is Int -> {
                        entry.put("type", "int")
                        entry.put("value", value)
                    }
                    is Float -> {
                        entry.put("type", "float")
                        entry.put("value", value.toDouble())
                    }
                    is Long -> {
                        entry.put("type", "long")
                        entry.put("value", value)
                    }
                    is Set<*> -> {
                        entry.put("type", "string_set")
                        val arr = JSONArray()
                        value.filterIsInstance<String>().forEach { arr.put(it) }
                        entry.put("value", arr)
                    }
                    else -> return@forEach
                }
                prefsJson.put(key.name, entry)
            }

        val deCtx = appCtx.createDeviceProtectedStorageContext()
        val userDataJson = JSONObject()
        for (fileName in USER_DATA_FILES) {
            val primaryDir = if (fileName == "touch_bias.json") deCtx.filesDir else appCtx.filesDir
            val f = File(primaryDir, fileName).takeIf { it.exists() && it.length() > 0L }
                ?: if (fileName == "touch_bias.json") File(appCtx.filesDir, fileName) else null
            if (f != null && f.exists() && f.length() > 0L) {
                runCatching {
                    userDataJson.put(fileName, JSONObject(f.readText()))
                }
            }
        }

        val downloadedDictsArr = JSONArray().apply {
            DictionaryEngine.getInstance(appCtx).getDownloadedExtendedLangs().forEach { put(it) }
        }
        val hasEmojiFont = EmojiFontManager.isDownloaded(appCtx)

        JSONObject().apply {
            put("app", "serenetype")
            put("schema_version", SCHEMA_VERSION)
            put("exported_at", System.currentTimeMillis())
            put("preferences", prefsJson)
            put("user_data", userDataJson)
            put("downloaded_dicts", downloadedDictsArr)
            put("apple_emoji_font_downloaded", hasEmojiFont)
        }.toString(2)
    }

    suspend fun importBackupJson(context: Context, rawJson: String): BackupImportResult = withContext(Dispatchers.IO) {
        val appCtx = context.applicationContext
        require(rawJson.length <= MAX_BACKUP_JSON_BYTES) { "Backup JSON exceeds maximum allowed size" }
        val root = JSONObject(rawJson)
        val appTag = root.optString("app", "")
        require(appTag == "serenetype" || root.has("preferences")) { "Invalid SereneType backup file" }

        val prefsJson = root.optJSONObject("preferences") ?: JSONObject()
        var applied = 0
        var skipped = 0

        appCtx.keyboardDataStore.edit { mutablePrefs ->
            val keys = prefsJson.keys()
            while (keys.hasNext() && applied + skipped < MAX_PREF_KEYS) {
                val keyName = keys.next()
                val entry = prefsJson.optJSONObject(keyName)
                if (entry == null) {
                    skipped++
                    continue
                }
                if (keyName == "font_style" || keyName == "icon_style") continue
                val migratedKey = when (keyName) {
                    "real_liquid_glass" -> "border_glass_stretch"
                    "liquid_glass_transparency" -> "border_glass_intensity"
                    else -> keyName
                }
                val ok = applySinglePreference(mutablePrefs, migratedKey, entry)
                if (ok) applied++ else skipped++
            }
        }

        val deCtx = appCtx.createDeviceProtectedStorageContext()
        var restoredFiles = 0
        val userDataJson = root.optJSONObject("user_data")
        if (userDataJson != null) {
            for (fileName in USER_DATA_FILES) {
                val obj = userDataJson.optJSONObject(fileName) ?: continue
                runCatching {
                    val targetDir = if (fileName == "touch_bias.json") deCtx.filesDir else appCtx.filesDir
                    val target = File(targetDir, fileName)
                    val tmp = File(targetDir, "$fileName.tmp")
                    tmp.writeText(obj.toString())
                    if (HttpDownloadClient.replaceAtomically(tmp, target)) {
                        restoredFiles++
                    }
                }
            }
        }

        val dictsToDownload = buildList {
            val arr = root.optJSONArray("downloaded_dicts")
            if (arr != null) {
                val dictEngine = DictionaryEngine.getInstance(appCtx)
                for (i in 0 until arr.length()) {
                    val lang = arr.optString(i, "")
                    if (lang in KeyboardLayouts.languages && !dictEngine.hasExtendedDict(lang)) {
                        add(lang)
                    }
                }
            }
        }
        val shouldDownloadEmoji = root.optBoolean("apple_emoji_font_downloaded", false) &&
            !EmojiFontManager.isDownloaded(appCtx)

        BackupImportResult(
            appliedPreferences = applied,
            skippedPreferences = skipped,
            restoredUserFiles = restoredFiles,
            dictsToDownload = dictsToDownload,
            shouldDownloadEmojiFont = shouldDownloadEmoji
        )
    }

    private fun applySinglePreference(
        prefs: MutablePreferences,
        keyName: String,
        entry: JSONObject
    ): Boolean {
        return runCatching {
            val type = entry.optString("type", "")
            when (type) {
                "string" -> {
                    val v = entry.getString("value")
                    if (v.length > MAX_STRING_VALUE_LEN || !validateKnownString(keyName, v)) return@runCatching false
                    prefs[stringPreferencesKey(keyName)] = v
                    true
                }
                "boolean" -> {
                    prefs[booleanPreferencesKey(keyName)] = entry.getBoolean("value")
                    true
                }
                "int" -> {
                    val v = entry.getInt("value")
                    val clamped = when (keyName) {
                        "haptic_strength" -> v.coerceIn(1, 3)
                        "quick_sym_delay" -> v.coerceIn(80, 500)
                        "alt_char_delay" -> v.coerceIn(80, 600)
                        "voice_vad_silence_ms" -> v.coerceIn(500, 1200)
                        else -> v
                    }
                    prefs[intPreferencesKey(keyName)] = clamped
                    true
                }
                "float" -> {
                    val v = entry.getDouble("value").toFloat()
                    if (v.isNaN() || v.isInfinite()) return@runCatching false
                    prefs[floatPreferencesKey(keyName)] = v
                    true
                }
                "long" -> {
                    prefs[longPreferencesKey(keyName)] = entry.getLong("value")
                    true
                }
                "string_set" -> {
                    val arr = entry.getJSONArray("value")
                    val set = HashSet<String>(arr.length())
                    for (i in 0 until arr.length()) {
                        set.add(arr.getString(i))
                    }
                    prefs[stringSetPreferencesKey(keyName)] = set
                    true
                }
                else -> false
            }
        }.getOrDefault(false)
    }

    private fun validateKnownString(keyName: String, value: String): Boolean {
        return when (keyName) {
            "theme_mode" -> runCatching { ThemeMode.valueOf(value) }.isSuccess
            "anim_preset" -> runCatching { AnimationPreset.valueOf(value) }.isSuccess
            "sym_enter_anim" -> runCatching { SymEnterAnim.valueOf(value) }.isSuccess
            "sym_return_anim" -> runCatching { SymReturnAnim.valueOf(value) }.isSuccess
            "sym_switch_anim" -> runCatching { SymSwitchAnim.valueOf(value) }.isSuccess
            "emoji_panel_anim" -> runCatching { PanelAnim.valueOf(value) }.isSuccess
            "clipboard_panel_anim" -> runCatching { PanelAnim.valueOf(value) }.isSuccess
            "clipboard_delete_anim" -> runCatching { ClipDeleteAnim.valueOf(value) }.isSuccess
            "key_preview_anim" -> runCatching { KeyPreviewAnim.valueOf(value) }.isSuccess
            "quick_popup_anim" -> runCatching { QuickPopupAnim.valueOf(value) }.isSuccess
            "emoji_scroll_anim" -> runCatching { ScrollAnim.valueOf(value) }.isSuccess
            "clipboard_scroll_anim" -> runCatching { ScrollAnim.valueOf(value) }.isSuccess
            "incognito_mode" -> runCatching { IncognitoMode.valueOf(value) }.isSuccess
            "smart_tap_mode" -> runCatching { SmartTapMode.valueOf(value) }.isSuccess
            "candidate_bar_mode" -> runCatching { CandidateBarMode.valueOf(value) }.isSuccess
            "snowfall_layer" -> SnowLayerMode.entries.any { it.id == value }
            "key_tap_effect_style" -> KeyTapEffectStyle.entries.any { it.id == value }
            "key_tap_effect_color_mode" -> KeyTapEffectColorMode.entries.any { it.id == value }
            "bottom_left_button_action", "bottom_right_button_action" -> BottomSideButtonAction.entries.any { it.id == value }
            "voice_input_source" -> VoiceInputSource.entries.any { it.id == value }
            "voice_dictation_style" -> VoiceDictationStyle.entries.any { it.id == value }
            else -> true
        }
    }
}
