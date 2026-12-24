package com.serenetype.keyboard.data

import java.util.Locale

import org.json.JSONArray
import org.json.JSONObject

internal class SettingsSerializers {

    @Volatile
    private var cachedSnippets: Pair<String, List<TextSnippet>>? = null

    @Volatile
    private var cachedCustomThemes: Pair<String, List<CustomThemeSpec>>? = null

    @Volatile
    private var cachedBlacklist: Pair<String, Set<String>>? = null

    @Volatile
    private var cachedLongPressActions: Pair<String, Map<String, String>>? = null

    fun parseSnippets(raw: String): List<TextSnippet> {
        cachedSnippets?.let { (cachedRaw, cachedList) ->
            if (cachedRaw == raw) return cachedList
        }
        val parsed = runCatching {
            val arr = JSONArray(raw)
            buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val id = o.optString("id", "")
                    val trigger = o.optString("trigger", "")
                    val expansion = o.optString("expansion", "")
                    if (id.isNotEmpty() && trigger.isNotEmpty()) {
                        add(
                            TextSnippet(
                                id = id,
                                trigger = trigger,
                                expansion = expansion,
                                requireSpace = o.optBoolean("requireSpace", false)
                            )
                        )
                    }
                }
            }
        }.getOrDefault(emptyList())
        cachedSnippets = raw to parsed
        return parsed
    }

    fun serializeSnippets(list: List<TextSnippet>): String {
        val arr = JSONArray()
        list.forEach { s ->
            arr.put(JSONObject().apply {
                put("id", s.id)
                put("trigger", s.trigger)
                put("expansion", s.expansion)
                put("requireSpace", s.requireSpace)
            })
        }
        return arr.toString()
    }

    fun parseCustomThemes(raw: String): List<CustomThemeSpec> {
        cachedCustomThemes?.let { (cachedRaw, cachedList) ->
            if (cachedRaw == raw) return cachedList
        }
        val parsed = runCatching {
            val arr = JSONArray(raw)
            buildList(arr.length()) {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val id = o.optString("id", "")
                    val name = o.optString("name", "")
                    val tray = o.optString("tray", "")
                    val key = o.optString("key", "")
                    val func = o.optString("func", "")
                    val text = o.optString("text", "")
                    val accent = o.optString("accent", "")
                    val topAction = o.optString("topAction", "")
                    if (id.isNotEmpty() && tray.isNotEmpty() && key.isNotEmpty()) {
                        add(
                            CustomThemeSpec(
                                id = id,
                                name = name,
                                trayColorHex = tray,
                                keyColorHex = key,
                                funcKeyColorHex = func,
                                textColorHex = text,
                                accentColorHex = accent,
                                topActionColorHex = topAction
                            )
                        )
                    }
                }
            }
        }.getOrDefault(emptyList())
        cachedCustomThemes = raw to parsed
        return parsed
    }

    fun serializeCustomThemes(list: List<CustomThemeSpec>): String {
        val arr = JSONArray()
        list.forEach { t ->
            arr.put(JSONObject().apply {
                put("id", t.id)
                put("name", t.name)
                put("tray", t.trayColorHex)
                put("key", t.keyColorHex)
                put("func", t.funcKeyColorHex)
                put("text", t.textColorHex)
                put("accent", t.accentColorHex)
                if (t.topActionColorHex.isNotBlank()) put("topAction", t.topActionColorHex)
            })
        }
        return arr.toString()
    }

    fun parseBlacklist(raw: String): Set<String> {
        cachedBlacklist?.let { (cachedRaw, cachedSet) ->
            if (cachedRaw == raw) return cachedSet
        }
        val parsed = runCatching {
            val arr = JSONArray(raw)
            buildSet(arr.length()) {
                for (i in 0 until arr.length()) {
                    val w = arr.optString(i, "").trim().lowercase(Locale.ROOT)
                    if (w.isNotEmpty()) add(w)
                }
            }
        }.getOrDefault(emptySet())
        cachedBlacklist = raw to parsed
        return parsed
    }

    fun serializeBlacklist(words: Set<String>): String {
        val arr = JSONArray()
        words.forEach { arr.put(it) }
        return arr.toString()
    }

    fun parseLongPressActions(raw: String): Map<String, String> {
        cachedLongPressActions?.let { (cachedRaw, cachedMap) ->
            if (cachedRaw == raw) return cachedMap
        }
        val validActions = TopBarSecondaryAction.entries.map { it.id }.toSet()
        val parsed = runCatching {
            val obj = JSONObject(raw)
            buildMap {
                putAll(KeyboardConfig.DEFAULT_TOP_BAR_LONG_PRESS)
                obj.keys().forEach { btnId ->
                    val actId = obj.optString(btnId, "")
                    if (actId in validActions) {
                        put(btnId, actId)
                    }
                }
            }
        }.getOrDefault(KeyboardConfig.DEFAULT_TOP_BAR_LONG_PRESS)
        cachedLongPressActions = raw to parsed
        return parsed
    }

    fun serializeLongPressActions(map: Map<String, String>): String {
        val obj = JSONObject()
        map.forEach { (k, v) -> obj.put(k, v) }
        return obj.toString()
    }
}
