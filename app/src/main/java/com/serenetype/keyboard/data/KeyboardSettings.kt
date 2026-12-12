package com.serenetype.keyboard.data

import android.content.Context
import androidx.datastore.preferences.core.edit
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

class SettingsRepository(private val context: Context) {
    internal val appContext: Context get() = context

    internal val serializers = SettingsSerializers()

    private companion object {
        val DEFAULT_CONFIG = SettingsDefaults.DEFAULT_CONFIG
        val VALID_TOP_BAR_IDS = SettingsDefaults.VALID_TOP_BAR_IDS
        val VALID_BOTTOM_IDS = SettingsDefaults.VALID_BOTTOM_IDS
        val REQUIRED_BOTTOM_IDS = SettingsDefaults.REQUIRED_BOTTOM_IDS
        val DEFAULT_RECENT_EMOJIS_STR = SettingsDefaults.DEFAULT_RECENT_EMOJIS_STR
        val DEFAULT_BOTTOM_ORDER_STR = SettingsDefaults.DEFAULT_BOTTOM_ORDER_STR
        val DEFAULT_TOP_BAR_STR = SettingsDefaults.DEFAULT_TOP_BAR_STR
    }

    val recentEmojisFlow: Flow<List<String>> = context.keyboardDataStore.data
        .map { prefs ->
            prefs[SettingsKeys.RECENT_EMOJIS]
                ?.split("|")
                ?.filter { it.isNotEmpty() }
                ?.takeIf { it.isNotEmpty() }
                ?: DEFAULT_CONFIG.recentEmojis
        }
        .distinctUntilChanged()

    val configFlow: Flow<KeyboardConfig> = context.keyboardDataStore.data
        .map { prefs -> prefs.toKeyboardConfig(serializers, DEFAULT_CONFIG) }
        .distinctUntilChanged()

    suspend fun applyStylePreset(preset: StylePreset) = context.keyboardDataStore.edit { prefs ->
        when (preset) {
            StylePreset.MINIMAL -> {
                prefs[SettingsKeys.TOP_CORNER_RADIUS] = 24.0f
                prefs[SettingsKeys.CORNER_RADIUS] = 8.0f
                prefs[SettingsKeys.FUNC_CORNER_RADIUS] = 10.0f
                prefs[SettingsKeys.TOP_BAR_CORNER_RADIUS] = 12.0f
                prefs[SettingsKeys.H_GAP] = 5.5f
                prefs[SettingsKeys.V_GAP] = 6.0f
                prefs[SettingsKeys.KEY_HEIGHT] = 36.0f
                prefs[SettingsKeys.SIDE_PAD] = 3.0f
                prefs[SettingsKeys.TEXT_SIZE] = 24.0f
                prefs[SettingsKeys.SHOW_SHADOW] = false
                prefs[SettingsKeys.SHOW_BORDER] = false
                prefs[SettingsKeys.GLASS_SPECULAR_RIM] = true
                prefs[SettingsKeys.CARD_BORDER_MODE] = CardBorderMode.GLASS_RIM.id
                prefs[SettingsKeys.CARD_BORDER_WIDTH] = 1.0f
                prefs[SettingsKeys.SHOW_POPUP] = false
            }
            StylePreset.IOS_26_GLASS -> {
                prefs[SettingsKeys.TOP_CORNER_RADIUS] = 24.8f
                prefs[SettingsKeys.CORNER_RADIUS] = 7.5f
                prefs[SettingsKeys.FUNC_CORNER_RADIUS] = 11.0f
                prefs[SettingsKeys.TOP_BAR_CORNER_RADIUS] = 12.0f
                prefs[SettingsKeys.H_GAP] = 5.5f
                prefs[SettingsKeys.V_GAP] = 6.0f
                prefs[SettingsKeys.KEY_HEIGHT] = 36.0f
                prefs[SettingsKeys.SIDE_PAD] = 2.5f
                prefs[SettingsKeys.TEXT_SIZE] = 24.5f
                prefs[SettingsKeys.SHOW_SHADOW] = true
                prefs[SettingsKeys.SHOW_BORDER] = false
                prefs[SettingsKeys.GLASS_SPECULAR_RIM] = true
                prefs[SettingsKeys.CARD_BORDER_MODE] = CardBorderMode.GLASS_RIM.id
                prefs[SettingsKeys.CARD_BORDER_WIDTH] = 1.0f
                prefs[SettingsKeys.SHOW_POPUP] = false
            }
            StylePreset.CLASSIC -> {
                prefs[SettingsKeys.TOP_CORNER_RADIUS] = 0.0f
                prefs[SettingsKeys.CORNER_RADIUS] = 6.0f
                prefs[SettingsKeys.FUNC_CORNER_RADIUS] = 6.0f
                prefs[SettingsKeys.TOP_BAR_CORNER_RADIUS] = 6.0f
                prefs[SettingsKeys.H_GAP] = 3.5f
                prefs[SettingsKeys.V_GAP] = 6.0f
                prefs[SettingsKeys.KEY_HEIGHT] = 47.0f
                prefs[SettingsKeys.SIDE_PAD] = 2.5f
                prefs[SettingsKeys.TEXT_SIZE] = 24.5f
                prefs[SettingsKeys.SHOW_SHADOW] = true
                prefs[SettingsKeys.SHOW_BORDER] = false
                prefs[SettingsKeys.GLASS_SPECULAR_RIM] = false
                prefs[SettingsKeys.CARD_BORDER_MODE] = CardBorderMode.BORDERLESS.id
                prefs[SettingsKeys.SHOW_POPUP] = true
            }
            StylePreset.COMPACT -> {
                prefs[SettingsKeys.TOP_CORNER_RADIUS] = 20.0f
                prefs[SettingsKeys.CORNER_RADIUS] = 9.0f
                prefs[SettingsKeys.FUNC_CORNER_RADIUS] = 11.0f
                prefs[SettingsKeys.TOP_BAR_CORNER_RADIUS] = 11.0f
                prefs[SettingsKeys.H_GAP] = 4.0f
                prefs[SettingsKeys.V_GAP] = 4.5f
                prefs[SettingsKeys.KEY_HEIGHT] = 36.0f
                prefs[SettingsKeys.SIDE_PAD] = 2.0f
                prefs[SettingsKeys.TEXT_SIZE] = 22.0f
                prefs[SettingsKeys.SHOW_SHADOW] = false
                prefs[SettingsKeys.SHOW_BORDER] = false
                prefs[SettingsKeys.GLASS_SPECULAR_RIM] = true
                prefs[SettingsKeys.CARD_BORDER_MODE] = CardBorderMode.GLASS_RIM.id
                prefs[SettingsKeys.CARD_BORDER_WIDTH] = 0.8f
                prefs[SettingsKeys.SHOW_POPUP] = false
            }
        }
    }

    suspend fun recordRecentEmoji(emoji: String) = context.keyboardDataStore.edit { prefs ->
        val current = (prefs[SettingsKeys.RECENT_EMOJIS] ?: DEFAULT_RECENT_EMOJIS_STR)
            .split("|").filter { it.isNotEmpty() }.toMutableList()
        current.remove(emoji)
        current.add(0, emoji)
        if (current.size > 32) current.removeAt(current.lastIndex)
        prefs[SettingsKeys.RECENT_EMOJIS] = current.joinToString("|")
    }

    suspend fun setThemeMode(mode: ThemeMode) = context.keyboardDataStore.edit { prefs ->
        prefs[SettingsKeys.THEME_MODE] = mode.name
    }

    suspend fun setThemeBrightnessMode(mode: ThemeBrightnessMode) = context.keyboardDataStore.edit { prefs ->
        prefs[SettingsKeys.THEME_BRIGHTNESS_MODE] = mode.id
    }

    suspend fun saveCustomTheme(spec: CustomThemeSpec) = context.keyboardDataStore.edit { prefs ->
        val existing = prefs[SettingsKeys.CUSTOM_THEMES_JSON]?.let(serializers::parseCustomThemes)?.toMutableList()
            ?: KeyboardConfig().customThemes.toMutableList()
        val idx = existing.indexOfFirst { it.id == spec.id }
        if (idx >= 0) existing[idx] = spec else existing.add(spec)
        prefs[SettingsKeys.CUSTOM_THEMES_JSON] = serializers.serializeCustomThemes(existing)
        prefs[SettingsKeys.ACTIVE_CUSTOM_ID] = spec.id
        prefs[SettingsKeys.THEME_MODE] = ThemeMode.CUSTOM.name
    }

    suspend fun selectCustomTheme(id: String) = context.keyboardDataStore.edit {
        it[SettingsKeys.ACTIVE_CUSTOM_ID] = id
        it[SettingsKeys.THEME_MODE] = ThemeMode.CUSTOM.name
    }

    suspend fun deleteCustomTheme(id: String) = context.keyboardDataStore.edit { prefs ->
        val existing = prefs[SettingsKeys.CUSTOM_THEMES_JSON]?.let(serializers::parseCustomThemes)?.toMutableList() ?: return@edit
        if (existing.size <= 1) return@edit
        existing.removeAll { it.id == id }
        prefs[SettingsKeys.CUSTOM_THEMES_JSON] = serializers.serializeCustomThemes(existing)
        if (prefs[SettingsKeys.ACTIVE_CUSTOM_ID] == id) {
            prefs[SettingsKeys.ACTIVE_CUSTOM_ID] = existing.first().id
        }
    }

    suspend fun setBottomRowOrder(order: List<String>) = context.keyboardDataStore.edit {
        it[SettingsKeys.BOTTOM_ORDER] = order.joinToString(",")
        it[SettingsKeys.SHOW_GLOBE] = "GLOBE" in order
        it[SettingsKeys.SHOW_EMOJI] = "EMOJI" in order
    }

    suspend fun toggleBottomKey(id: String) = context.keyboardDataStore.edit { prefs ->
        if (id !in VALID_BOTTOM_IDS || id in REQUIRED_BOTTOM_IDS) return@edit
        val current = (prefs[SettingsKeys.BOTTOM_ORDER] ?: DEFAULT_BOTTOM_ORDER_STR)
            .split(",").map { it.trim() }.filter { it in VALID_BOTTOM_IDS }.distinct().toMutableList()
        if (id in current) {
            current.remove(id)
        } else {
            val spaceIdx = current.indexOf("SPACE").coerceAtLeast(0)
            val enterIdx = current.indexOf("ENTER").let { if (it >= 0) it else current.size }
            when (id) {
                "PERIOD" -> current.add(enterIdx, id)
                else -> current.add((spaceIdx + 1).coerceAtMost(current.size), id)
            }
        }
        prefs[SettingsKeys.BOTTOM_ORDER] = current.joinToString(",")
        prefs[SettingsKeys.SHOW_GLOBE] = "GLOBE" in current
        prefs[SettingsKeys.SHOW_EMOJI] = "EMOJI" in current
    }

    suspend fun setTopBarButtons(buttons: List<String>) = context.keyboardDataStore.edit {
        it[SettingsKeys.TOP_BAR_BUTTONS] = buttons.joinToString(",")
    }

    suspend fun toggleTopBarButton(id: String) = context.keyboardDataStore.edit { prefs ->
        val current = (prefs[SettingsKeys.TOP_BAR_BUTTONS] ?: DEFAULT_TOP_BAR_STR)
            .split(",").map { it.trim() }.filter { it in VALID_TOP_BAR_IDS }.distinct().toMutableList()
        if (id in current) current.remove(id) else current.add(id)
        prefs[SettingsKeys.TOP_BAR_BUTTONS] = current.joinToString(",")
    }

    suspend fun disableAllHelpers() = context.keyboardDataStore.edit { prefs ->
        prefs[SettingsKeys.AUTO_CAP] = false
        prefs[SettingsKeys.DOUBLE_SPACE_DOT] = false
        prefs[SettingsKeys.AUTOCORRECT] = false
    }

    suspend fun setFloat(keyName: String, value: Float) = context.keyboardDataStore.edit { prefs ->
        when (keyName) {
            "cornerRadius" -> prefs[SettingsKeys.CORNER_RADIUS] = value.coerceIn(0f, 20f)
            "funcCornerRadius" -> prefs[SettingsKeys.FUNC_CORNER_RADIUS] = value.coerceIn(0f, 20f)
            "topBarCornerRadius" -> prefs[SettingsKeys.TOP_BAR_CORNER_RADIUS] = value.coerceIn(0f, 20f)
            "hGap" -> prefs[SettingsKeys.H_GAP] = value.coerceIn(1f, 8f)
            "vGap" -> prefs[SettingsKeys.V_GAP] = value.coerceIn(2f, 14f)
            "keyHeight" -> prefs[SettingsKeys.KEY_HEIGHT] = value.coerceIn(36f, 62f)
            "sidePad" -> prefs[SettingsKeys.SIDE_PAD] = value.coerceIn(0f, 24f)
            "bottomPad" -> prefs[SettingsKeys.BOTTOM_PAD] = value.coerceIn(2f, 102f)
            "topPad" -> prefs[SettingsKeys.TOP_PAD] = value.coerceIn(2f, 102f)
            "symWeight" -> prefs[SettingsKeys.SYM_WEIGHT] = value.coerceIn(0.9f, 2.2f)
            "spaceWeight" -> prefs[SettingsKeys.SPACE_WEIGHT] = value.coerceIn(2.4f, 6.5f)
            "enterWeight" -> prefs[SettingsKeys.ENTER_WEIGHT] = value.coerceIn(1.1f, 2.6f)
            "punctWeight" -> prefs[SettingsKeys.PUNCT_WEIGHT] = value.coerceIn(0.6f, 1.5f)
            "textSize" -> prefs[SettingsKeys.TEXT_SIZE] = value.coerceIn(16f, 30f)
            "topCornerRadius" -> prefs[SettingsKeys.TOP_CORNER_RADIUS] = value.coerceIn(0f, 32f)
            "cardBorderWidth" -> prefs[SettingsKeys.CARD_BORDER_WIDTH] = value.coerceIn(0.5f, 3.0f)
            "floatingWidthFraction" -> prefs[SettingsKeys.FLOATING_WIDTH_FRACTION] = value.coerceIn(0.68f, 0.94f)
            "snowfallDirectionDeg" -> prefs[SettingsKeys.SNOWFALL_DIRECTION] = value.coerceIn(-45f, 45f)
            "snowfallSpeed" -> prefs[SettingsKeys.SNOWFALL_SPEED] = value.coerceIn(0.3f, 2.5f)
        }
    }

    suspend fun setBool(keyName: String, value: Boolean) = context.keyboardDataStore.edit { prefs ->
        when (keyName) {
            "showShadow" -> prefs[SettingsKeys.SHOW_SHADOW] = value
            "showBorder" -> prefs[SettingsKeys.SHOW_BORDER] = value
            "showPopup" -> prefs[SettingsKeys.SHOW_POPUP] = value
            "showTopBar" -> prefs[SettingsKeys.SHOW_TOP_BAR] = value
            "spaceSwipe" -> prefs[SettingsKeys.SPACE_SWIPE] = value
            "showSpaceLabel" -> prefs[SettingsKeys.SHOW_SPACE_LABEL] = value
            "showGlobe" -> prefs[SettingsKeys.SHOW_GLOBE] = value
            "showEmoji" -> prefs[SettingsKeys.SHOW_EMOJI] = value
            "showNumRow" -> prefs[SettingsKeys.SHOW_NUM_ROW] = value
            "autoCap" -> prefs[SettingsKeys.AUTO_CAP] = value
            "doubleSpaceDot" -> prefs[SettingsKeys.DOUBLE_SPACE_DOT] = value
            "autocorrect" -> prefs[SettingsKeys.AUTOCORRECT] = value
            "glideTyping" -> prefs[SettingsKeys.GLIDE_TYPING] = value
            "instantKeyCommit" -> prefs[SettingsKeys.INSTANT_KEY_COMMIT] = value
            "hapticEnabled" -> prefs[SettingsKeys.HAPTIC_ENABLED] = value
            "quickSymEnabled" -> prefs[SettingsKeys.QUICK_SYM_ENABLED] = value
            "textExpander" -> prefs[SettingsKeys.TEXT_EXPANDER_ENABLED] = value
            "glassSpecularRim" -> prefs[SettingsKeys.GLASS_SPECULAR_RIM] = value
            "spacebarCursor" -> prefs[SettingsKeys.SPACEBAR_CURSOR] = value
            "sensitiveOneTimePaste" -> prefs[SettingsKeys.SENSITIVE_ONE_TIME_PASTE] = value
            "swipeDownHide" -> prefs[SettingsKeys.SWIPE_DOWN_HIDE] = value
            "backspaceSwipeDel" -> prefs[SettingsKeys.BACKSPACE_SWIPE_DEL] = value
            "smartPunctuation" -> prefs[SettingsKeys.SMART_PUNCTUATION] = value
            "keyFlicks" -> prefs[SettingsKeys.KEY_FLICKS] = value
            "showKeyHints" -> prefs[SettingsKeys.SHOW_KEY_HINTS] = value
            "bilingualSuggestions" -> prefs[SettingsKeys.BILINGUAL_SUGGESTIONS] = value
            "inlineAutofill" -> prefs[SettingsKeys.INLINE_AUTOFILL] = value
            "showSoftOnHwKeyboard" -> prefs[SettingsKeys.SHOW_SOFT_ON_HW_KEYBOARD] = value
            "floatingMode" -> prefs[SettingsKeys.FLOATING_MODE_ENABLED] = value
            "bottomStripEnabled" -> prefs[SettingsKeys.BOTTOM_STRIP_ENABLED] = value
            "bottomSideButtonsEnabled" -> prefs[SettingsKeys.BOTTOM_SIDE_BUTTONS_ENABLED] = value
            "snowfallEnabled" -> prefs[SettingsKeys.SNOWFALL_ENABLED] = value
            "keySnowCapsEnabled" -> prefs[SettingsKeys.KEY_SNOW_CAPS_ENABLED] = value
        }
    }

    suspend fun setSnowfallLayer(mode: SnowLayerMode) {
        context.keyboardDataStore.edit { it[SettingsKeys.SNOWFALL_LAYER] = mode.id }
    }

    suspend fun setOneHandedMode(mode: OneHandedMode) {
        context.keyboardDataStore.edit { it[SettingsKeys.ONE_HANDED_MODE] = mode.id }
    }

    suspend fun setSplitKeyboardMode(mode: SplitKeyboardMode) {
        context.keyboardDataStore.edit { it[SettingsKeys.SPLIT_KEYBOARD_MODE] = mode.id }
    }

    suspend fun setFloatingModeEnabled(enabled: Boolean) {
        context.keyboardDataStore.edit { it[SettingsKeys.FLOATING_MODE_ENABLED] = enabled }
    }

    suspend fun setFloatingPosition(offsetX: Float, offsetY: Float) {
        context.keyboardDataStore.edit { prefs ->
            prefs[SettingsKeys.FLOATING_OFFSET_X] = offsetX.coerceIn(-500f, 500f)
            prefs[SettingsKeys.FLOATING_OFFSET_Y] = offsetY.coerceIn(0f, 700f)
        }
    }

    suspend fun setSpacebarLongPressAction(action: SpacebarLongPressAction) {
        context.keyboardDataStore.edit { prefs ->
            prefs[SettingsKeys.SPACEBAR_LONG_PRESS] = action.id
            prefs[SettingsKeys.SPACEBAR_CURSOR] = action == SpacebarLongPressAction.CURSOR
        }
    }
}
