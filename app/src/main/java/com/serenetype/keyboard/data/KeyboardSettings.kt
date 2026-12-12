package com.serenetype.keyboard.data

import android.content.Context
import android.os.UserManager
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.*
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import java.io.File

private object DirectBootDataStoreHolder {
    @Volatile
    private var instance: DataStore<Preferences>? = null

    fun get(context: Context): DataStore<Preferences> {
        return instance ?: synchronized(this) {
            instance ?: createStore(context.applicationContext).also { instance = it }
        }
    }

    private fun createStore(appCtx: Context): DataStore<Preferences> {
        val deCtx = appCtx.createDeviceProtectedStorageContext()
        val deDir = File(deCtx.filesDir, "datastore").apply { mkdirs() }
        val deFile = File(deDir, "serenetype_settings.preferences_pb")
        val um = appCtx.getSystemService(UserManager::class.java)
        if (!deFile.exists() && (um?.isUserUnlocked != false)) {
            runCatching {
                val ceFile = File(appCtx.filesDir, "datastore/serenetype_settings.preferences_pb")
                if (ceFile.exists() && ceFile.length() > 0L) {
                    ceFile.copyTo(deFile, overwrite = false)
                }
            }
        }
        return PreferenceDataStoreFactory.create(produceFile = { deFile })
    }
}

val Context.keyboardDataStore: DataStore<Preferences>
    get() = DirectBootDataStoreHolder.get(this)

class SettingsRepository(private val context: Context) {

    private val serializers = SettingsSerializers()

    private companion object {
        val DEFAULT_CONFIG = KeyboardConfig()
        val VALID_TOP_BAR_IDS = TopBarButton.entries.map { it.id }.toSet()
        val VALID_BOTTOM_IDS = setOf("123", "COMMA", "SPACE", "PERIOD", "ENTER", "GLOBE", "EMOJI")
        val REQUIRED_BOTTOM_IDS = setOf("123", "SPACE", "ENTER")
        val DEFAULT_RECENT_EMOJIS_STR = DEFAULT_CONFIG.recentEmojis.joinToString("|")
        val DEFAULT_BOTTOM_ORDER_STR = DEFAULT_CONFIG.bottomRowOrder.joinToString(",")
        val DEFAULT_TOP_BAR_STR = DEFAULT_CONFIG.topBarButtons.joinToString(",")
    }

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val THEME_BRIGHTNESS_MODE = stringPreferencesKey("theme_brightness_mode")
        val ACTIVE_CUSTOM_ID = stringPreferencesKey("active_custom_id")
        val CUSTOM_THEMES_JSON = stringPreferencesKey("custom_themes_json")

        val CORNER_RADIUS = floatPreferencesKey("corner_radius")
        val FUNC_CORNER_RADIUS = floatPreferencesKey("func_corner_radius")
        val TOP_BAR_CORNER_RADIUS = floatPreferencesKey("top_bar_corner_radius")
        val H_GAP = floatPreferencesKey("h_gap")
        val V_GAP = floatPreferencesKey("v_gap")
        val KEY_HEIGHT = floatPreferencesKey("key_height")
        val SIDE_PAD = floatPreferencesKey("side_pad")
        val BOTTOM_PAD = floatPreferencesKey("bottom_pad")
        val TOP_PAD = floatPreferencesKey("top_pad")
        val SHOW_SHADOW = booleanPreferencesKey("show_shadow")
        val SHOW_BORDER = booleanPreferencesKey("show_border")
        val TOP_CORNER_RADIUS = floatPreferencesKey("top_corner_radius")
        val GLASS_SPECULAR_RIM = booleanPreferencesKey("glass_specular_rim")

        val SHOW_TOP_BAR = booleanPreferencesKey("show_top_bar")
        val TOP_BAR_BUTTONS = stringPreferencesKey("top_bar_buttons")

        val BOTTOM_ORDER = stringPreferencesKey("bottom_order")
        val SYM_WEIGHT = floatPreferencesKey("sym_weight")
        val SPACE_WEIGHT = floatPreferencesKey("space_weight")
        val ENTER_WEIGHT = floatPreferencesKey("enter_weight")
        val PUNCT_WEIGHT = floatPreferencesKey("punct_weight")

        val TEXT_SIZE = floatPreferencesKey("text_size")
        val SHOW_POPUP = booleanPreferencesKey("show_popup")

        val ENABLED_LANGS = stringPreferencesKey("enabled_langs")
        val ACTIVE_LANG = stringPreferencesKey("active_lang")
        val SPACE_SWIPE = booleanPreferencesKey("space_swipe")
        val SHOW_SPACE_LABEL = booleanPreferencesKey("show_space_label")
        val SHOW_GLOBE = booleanPreferencesKey("show_globe")
        val SHOW_EMOJI = booleanPreferencesKey("show_emoji")
        val SHOW_NUM_ROW = booleanPreferencesKey("show_num_row")
        val AUTO_CAP = booleanPreferencesKey("auto_cap")
        val DOUBLE_SPACE_DOT = booleanPreferencesKey("double_space_dot")
        val AUTOCORRECT = booleanPreferencesKey("autocorrect")
        val GLIDE_TYPING = booleanPreferencesKey("glide_typing")
        val GLIDE_TRAIL_ENABLED = booleanPreferencesKey("glide_trail_enabled")
        val GLIDE_TRAIL_STYLE = stringPreferencesKey("glide_trail_style")
        val GLIDE_TRAIL_WIDTH = floatPreferencesKey("glide_trail_width")
        val GLIDE_TRAIL_SYMBOLS = stringPreferencesKey("glide_trail_symbols")
        val GLIDE_PARTICLE_COUNT = intPreferencesKey("glide_particle_count")
        val GLIDE_PARTICLE_BEHAVIOR = stringPreferencesKey("glide_particle_behavior")
        val AUTOCORRECT_MODE = stringPreferencesKey("autocorrect_mode")
        val SMART_TAP_MODE = stringPreferencesKey("smart_tap_mode")
        val CANDIDATE_BAR_MODE = stringPreferencesKey("candidate_bar_mode")
        val PINNED_CLIPS_JSON = stringPreferencesKey("pinned_clips_json")

        val RECENT_EMOJIS = stringPreferencesKey("recent_emojis")

        val INSTANT_KEY_COMMIT = booleanPreferencesKey("instant_key_commit")
        val HAPTIC_ENABLED = booleanPreferencesKey("haptic_enabled")
        val HAPTIC_STRENGTH = intPreferencesKey("haptic_strength")

        val SYM1_ROW1 = stringPreferencesKey("sym1_row1")
        val SYM1_ROW2 = stringPreferencesKey("sym1_row2")
        val SYM1_ROW3 = stringPreferencesKey("sym1_row3")
        val SYM2_ROW1 = stringPreferencesKey("sym2_row1")
        val SYM2_ROW2 = stringPreferencesKey("sym2_row2")
        val SYM2_ROW3 = stringPreferencesKey("sym2_row3")

        val QUICK_SYM_ENABLED = booleanPreferencesKey("quick_sym_enabled")
        val QUICK_SYM_CHARS = stringPreferencesKey("quick_sym_chars")
        val QUICK_SYM_DELAY = intPreferencesKey("quick_sym_delay")
        val ALT_CHAR_DELAY = intPreferencesKey("alt_char_delay")

        val TEXT_EXPANDER_ENABLED = booleanPreferencesKey("text_expander_enabled")
        val TEXT_SNIPPETS_JSON = stringPreferencesKey("text_snippets_json")

        val APPLE_EMOJI_ENABLED = booleanPreferencesKey("apple_emoji_font_enabled")
        val NEURAL_T9_ENABLED = booleanPreferencesKey("neural_t9_enabled")
        val DISABLED_EXT_DICTS = stringPreferencesKey("disabled_ext_dicts")

        val ANIM_PRESET = stringPreferencesKey("anim_preset")
        val SYM_ENTER_ANIM = stringPreferencesKey("sym_enter_anim")
        val SYM_RETURN_ANIM = stringPreferencesKey("sym_return_anim")
        val SYM_SWITCH_ANIM = stringPreferencesKey("sym_switch_anim")
        val EMOJI_PANEL_ANIM = stringPreferencesKey("emoji_panel_anim")
        val CLIPBOARD_PANEL_ANIM = stringPreferencesKey("clipboard_panel_anim")
        val CLIPBOARD_DELETE_ANIM = stringPreferencesKey("clipboard_delete_anim")
        val KEY_PREVIEW_ANIM = stringPreferencesKey("key_preview_anim")
        val QUICK_POPUP_ANIM = stringPreferencesKey("quick_popup_anim")
        val EMOJI_SCROLL_ANIM = stringPreferencesKey("emoji_scroll_anim")
        val CLIPBOARD_SCROLL_ANIM = stringPreferencesKey("clipboard_scroll_anim")
        val INCOGNITO_MODE = stringPreferencesKey("incognito_mode")
        val WORD_BLACKLIST_JSON = stringPreferencesKey("word_blacklist_json")
        val SPACEBAR_CURSOR = booleanPreferencesKey("spacebar_cursor")
        val SENSITIVE_ONE_TIME_PASTE = booleanPreferencesKey("sensitive_one_time_paste")
        val SWIPE_DOWN_HIDE = booleanPreferencesKey("swipe_down_hide")
        val BACKSPACE_SWIPE_DEL = booleanPreferencesKey("backspace_swipe_del")
        val SMART_PUNCTUATION = booleanPreferencesKey("smart_punctuation")
        val TOP_BAR_LONG_PRESS_JSON = stringPreferencesKey("top_bar_long_press_json")
        val KEY_FLICKS = booleanPreferencesKey("key_flicks")
        val SHOW_KEY_HINTS = booleanPreferencesKey("show_key_hints")
        val ONE_HANDED_MODE = stringPreferencesKey("one_handed_mode")
        val SPLIT_KEYBOARD_MODE = stringPreferencesKey("split_keyboard_mode")
        val SHOW_SOFT_ON_HW_KEYBOARD = booleanPreferencesKey("show_soft_on_hw_keyboard")
        val BILINGUAL_SUGGESTIONS = booleanPreferencesKey("bilingual_suggestions")
        val INLINE_AUTOFILL = booleanPreferencesKey("inline_autofill")
        val CARD_BORDER_MODE = stringPreferencesKey("card_border_mode")
        val CARD_BORDER_WIDTH = floatPreferencesKey("card_border_width")
        val BOTTOM_STRIP_ENABLED = booleanPreferencesKey("bottom_strip_enabled")
        val BOTTOM_BACKDROP_TYPE = stringPreferencesKey("bottom_backdrop_type")
        val BOTTOM_BACKDROP_COLOR = longPreferencesKey("bottom_backdrop_color")
        val BOTTOM_BACKDROP_PATH = stringPreferencesKey("bottom_backdrop_path")
        val TOP_STRIP_ENABLED = booleanPreferencesKey("top_strip_enabled")
        val TOP_BACKDROP_TYPE = stringPreferencesKey("top_backdrop_type")
        val TOP_BACKDROP_COLOR = longPreferencesKey("top_backdrop_color")
        val TOP_BACKDROP_PATH = stringPreferencesKey("top_backdrop_path")
        val CARD_BACKDROP_TYPE = stringPreferencesKey("card_backdrop_type")
        val CARD_BACKDROP_COLOR = longPreferencesKey("card_backdrop_color")
        val CARD_BACKDROP_PATH = stringPreferencesKey("card_backdrop_path")
        val CARD_BACKDROP_DIM = floatPreferencesKey("card_backdrop_dim")
        val CARD_BACKDROP_BLUR = floatPreferencesKey("card_backdrop_blur")
        val KEY_OPACITY = floatPreferencesKey("key_opacity")
        val LIQUID_GLASS_TRANSPARENCY = floatPreferencesKey("liquid_glass_transparency")
        val REAL_LIQUID_GLASS = booleanPreferencesKey("real_liquid_glass")
        val APP_LANGUAGE = stringPreferencesKey("app_language")
        val SMOOTH_VIDEO_LOOP = booleanPreferencesKey("smooth_video_loop")
        val FLOATING_MODE_ENABLED = booleanPreferencesKey("floating_mode_enabled")
        val FLOATING_OFFSET_X = floatPreferencesKey("floating_offset_x")
        val FLOATING_OFFSET_Y = floatPreferencesKey("floating_offset_y")
        val FLOATING_WIDTH_FRACTION = floatPreferencesKey("floating_width_fraction")
        val SPACEBAR_LONG_PRESS = stringPreferencesKey("spacebar_long_press")
        val SNOWFALL_ENABLED = booleanPreferencesKey("snowfall_enabled")
        val SNOWFALL_LAYER = stringPreferencesKey("snowfall_layer")
        val SNOWFALL_DIRECTION = floatPreferencesKey("snowfall_direction")
        val SNOWFALL_SPEED = floatPreferencesKey("snowfall_speed")
        val KEY_SNOW_CAPS_ENABLED = booleanPreferencesKey("key_snow_caps_enabled")
        val HAS_SEEN_INTRO = booleanPreferencesKey("has_seen_intro")
    }

    val recentEmojisFlow: Flow<List<String>> = context.keyboardDataStore.data
        .map { prefs ->
            prefs[Keys.RECENT_EMOJIS]
                ?.split("|")
                ?.filter { it.isNotEmpty() }
                ?.takeIf { it.isNotEmpty() }
                ?: DEFAULT_CONFIG.recentEmojis
        }
        .distinctUntilChanged()

    val configFlow: Flow<KeyboardConfig> = context.keyboardDataStore.data
        .map { prefs ->
            val default = DEFAULT_CONFIG
            val themeMode = runCatching {
                ThemeMode.valueOf(prefs[Keys.THEME_MODE] ?: default.themeMode.name)
            }.getOrDefault(default.themeMode)
            val themeBrightnessMode = ThemeBrightnessMode.fromId(prefs[Keys.THEME_BRIGHTNESS_MODE])

            val langs = prefs[Keys.ENABLED_LANGS]
                ?.split(",")
                ?.map { it.trim() }
                ?.filter { it in KeyboardLayouts.languages }
                ?.takeIf { it.isNotEmpty() }
                ?: default.enabledLanguages

            val activeLang = prefs[Keys.ACTIVE_LANG]?.takeIf { it in langs } ?: langs.first()

            val topButtons = prefs[Keys.TOP_BAR_BUTTONS]
                ?.split(",")
                ?.map { it.trim() }
                ?.filter { it in VALID_TOP_BAR_IDS }
                ?.distinct()
                ?: default.topBarButtons

            val bottomOrder = prefs[Keys.BOTTOM_ORDER]
                ?.split(",")
                ?.map { it.trim() }
                ?.filter { it in VALID_BOTTOM_IDS }
                ?.distinct()
                ?.takeIf { it.containsAll(REQUIRED_BOTTOM_IDS) }
                ?: default.bottomRowOrder

            val customThemes = prefs[Keys.CUSTOM_THEMES_JSON]
                ?.let(serializers::parseCustomThemes)
                ?.takeIf { it.isNotEmpty() }
                ?: default.customThemes

            KeyboardConfig(
                themeMode = themeMode,
                themeBrightnessMode = themeBrightnessMode,
                activeCustomThemeId = prefs[Keys.ACTIVE_CUSTOM_ID] ?: default.activeCustomThemeId,
                customThemes = customThemes,
                cornerRadiusDp = (prefs[Keys.CORNER_RADIUS] ?: default.cornerRadiusDp).coerceIn(0f, 20f),
                funcCornerRadiusDp = (prefs[Keys.FUNC_CORNER_RADIUS] ?: default.funcCornerRadiusDp).coerceIn(0f, 20f),
                topBarCornerRadiusDp = (prefs[Keys.TOP_BAR_CORNER_RADIUS] ?: default.topBarCornerRadiusDp).coerceIn(0f, 20f),
                horizontalGapDp = (prefs[Keys.H_GAP] ?: default.horizontalGapDp).coerceIn(1f, 8f),
                verticalGapDp = (prefs[Keys.V_GAP] ?: default.verticalGapDp).coerceIn(2f, 14f),
                keyHeightDp = (prefs[Keys.KEY_HEIGHT] ?: default.keyHeightDp).coerceIn(36f, 62f),
                sidePaddingDp = (prefs[Keys.SIDE_PAD] ?: default.sidePaddingDp).coerceIn(0f, 24f),
                bottomPaddingDp = (prefs[Keys.BOTTOM_PAD] ?: default.bottomPaddingDp).coerceIn(2f, 102f),
                topPaddingDp = (prefs[Keys.TOP_PAD] ?: prefs[Keys.BOTTOM_PAD] ?: default.topPaddingDp).coerceIn(2f, 102f),
                showKeyShadow = prefs[Keys.SHOW_SHADOW] ?: default.showKeyShadow,
                showKeyBorder = prefs[Keys.SHOW_BORDER] ?: default.showKeyBorder,
                topCornerRadiusDp = (prefs[Keys.TOP_CORNER_RADIUS] ?: default.topCornerRadiusDp).coerceIn(0f, 32f),
                glassSpecularRim = prefs[Keys.GLASS_SPECULAR_RIM] ?: default.glassSpecularRim,
                showTopBar = prefs[Keys.SHOW_TOP_BAR] ?: default.showTopBar,
                topBarButtons = topButtons,
                bottomRowOrder = bottomOrder,
                symKeyWeight = (prefs[Keys.SYM_WEIGHT] ?: default.symKeyWeight).coerceIn(0.9f, 2.2f),
                spaceWeight = (prefs[Keys.SPACE_WEIGHT] ?: default.spaceWeight).coerceIn(2.4f, 6.5f),
                enterWeight = (prefs[Keys.ENTER_WEIGHT] ?: default.enterWeight).coerceIn(1.1f, 2.6f),
                punctWeight = (prefs[Keys.PUNCT_WEIGHT] ?: default.punctWeight).coerceIn(0.6f, 1.5f),
                keyTextSizeSp = (prefs[Keys.TEXT_SIZE] ?: default.keyTextSizeSp).coerceIn(16f, 30f),
                showKeyPopup = prefs[Keys.SHOW_POPUP] ?: default.showKeyPopup,
                enabledLanguages = langs,
                activeLanguage = activeLang,
                spacebarSwipeLang = prefs[Keys.SPACE_SWIPE] ?: default.spacebarSwipeLang,
                showSpacebarLabel = prefs[Keys.SHOW_SPACE_LABEL] ?: default.showSpacebarLabel,
                showGlobeKey = prefs[Keys.SHOW_GLOBE] ?: default.showGlobeKey,
                showEmojiKey = prefs[Keys.SHOW_EMOJI] ?: default.showEmojiKey,
                showNumberRow = prefs[Keys.SHOW_NUM_ROW] ?: default.showNumberRow,
                autoCap = prefs[Keys.AUTO_CAP] ?: default.autoCap,
                doubleSpacePeriod = prefs[Keys.DOUBLE_SPACE_DOT] ?: default.doubleSpacePeriod,
                autocorrectEnabled = prefs[Keys.AUTOCORRECT] ?: default.autocorrectEnabled,
                glideTypingEnabled = prefs[Keys.GLIDE_TYPING] ?: default.glideTypingEnabled,
                glideTrailEnabled = prefs[Keys.GLIDE_TRAIL_ENABLED] ?: default.glideTrailEnabled,
                glideTrailStyle = runCatching {
                    GlideTrailStyle.valueOf(prefs[Keys.GLIDE_TRAIL_STYLE] ?: default.glideTrailStyle.name)
                }.getOrDefault(default.glideTrailStyle),
                glideTrailWidthDp = (prefs[Keys.GLIDE_TRAIL_WIDTH] ?: default.glideTrailWidthDp).coerceIn(2.5f, 14f),
                glideTrailSymbols = decodeGlideTrailSymbols(prefs[Keys.GLIDE_TRAIL_SYMBOLS]) ?: default.glideTrailSymbols,
                glideParticleCount = (prefs[Keys.GLIDE_PARTICLE_COUNT] ?: default.glideParticleCount).coerceIn(6, 48),
                glideParticleBehavior = runCatching {
                    GlideParticleBehavior.valueOf(prefs[Keys.GLIDE_PARTICLE_BEHAVIOR] ?: default.glideParticleBehavior.name)
                }.getOrDefault(default.glideParticleBehavior),
                autocorrectMode = AutocorrectMode.fromId(prefs[Keys.AUTOCORRECT_MODE] ?: default.autocorrectMode.id),
                smartTapMode = runCatching {
                    SmartTapMode.valueOf(prefs[Keys.SMART_TAP_MODE] ?: default.smartTapMode.name)
                }.getOrDefault(default.smartTapMode),
                candidateBarMode = runCatching {
                    CandidateBarMode.valueOf(prefs[Keys.CANDIDATE_BAR_MODE] ?: default.candidateBarMode.name)
                }.getOrDefault(default.candidateBarMode),
                recentEmojis = default.recentEmojis,
                instantKeyCommit = prefs[Keys.INSTANT_KEY_COMMIT] ?: default.instantKeyCommit,
                hapticEnabled = prefs[Keys.HAPTIC_ENABLED] ?: default.hapticEnabled,
                hapticStrength = (prefs[Keys.HAPTIC_STRENGTH] ?: default.hapticStrength).coerceIn(1, 3),
                sym1Row1 = prefs[Keys.SYM1_ROW1]?.takeIf { it.isNotBlank() } ?: default.sym1Row1,
                sym1Row2 = prefs[Keys.SYM1_ROW2]?.takeIf { it.isNotBlank() } ?: default.sym1Row2,
                sym1Row3 = prefs[Keys.SYM1_ROW3]?.takeIf { it.isNotBlank() } ?: default.sym1Row3,
                sym2Row1 = prefs[Keys.SYM2_ROW1]?.takeIf { it.isNotBlank() } ?: default.sym2Row1,
                sym2Row2 = prefs[Keys.SYM2_ROW2]?.takeIf { it.isNotBlank() } ?: default.sym2Row2,
                sym2Row3 = prefs[Keys.SYM2_ROW3]?.takeIf { it.isNotBlank() } ?: default.sym2Row3,
                quickSymbolPopupEnabled = prefs[Keys.QUICK_SYM_ENABLED] ?: default.quickSymbolPopupEnabled,
                quickSymbolPopupChars = prefs[Keys.QUICK_SYM_CHARS]?.takeIf { it.isNotBlank() } ?: default.quickSymbolPopupChars,
                quickSymbolPopupDelayMs = (prefs[Keys.QUICK_SYM_DELAY] ?: default.quickSymbolPopupDelayMs).coerceIn(80, 500),
                altCharPopupDelayMs = (prefs[Keys.ALT_CHAR_DELAY] ?: default.altCharPopupDelayMs).coerceIn(80, 600),
                textExpanderEnabled = prefs[Keys.TEXT_EXPANDER_ENABLED] ?: default.textExpanderEnabled,
                textSnippets = prefs[Keys.TEXT_SNIPPETS_JSON]?.let(serializers::parseSnippets) ?: default.textSnippets,
                appleEmojiFontEnabled = prefs[Keys.APPLE_EMOJI_ENABLED] ?: default.appleEmojiFontEnabled,
                neuralT9Enabled = prefs[Keys.NEURAL_T9_ENABLED] ?: default.neuralT9Enabled,
                disabledExtendedDicts = prefs[Keys.DISABLED_EXT_DICTS]
                    ?.split(",")?.map { it.trim() }?.filter { it.isNotEmpty() }?.toSet()
                    ?: default.disabledExtendedDicts,
                animPreset = runCatching { AnimationPreset.valueOf(prefs[Keys.ANIM_PRESET] ?: default.animPreset.name) }.getOrDefault(default.animPreset),
                symEnterAnim = runCatching { SymEnterAnim.valueOf(prefs[Keys.SYM_ENTER_ANIM] ?: default.symEnterAnim.name) }.getOrDefault(default.symEnterAnim),
                symReturnAnim = runCatching { SymReturnAnim.valueOf(prefs[Keys.SYM_RETURN_ANIM] ?: default.symReturnAnim.name) }.getOrDefault(default.symReturnAnim),
                symSwitchAnim = runCatching { SymSwitchAnim.valueOf(prefs[Keys.SYM_SWITCH_ANIM] ?: default.symSwitchAnim.name) }.getOrDefault(default.symSwitchAnim),
                emojiPanelAnim = runCatching { PanelAnim.valueOf(prefs[Keys.EMOJI_PANEL_ANIM] ?: default.emojiPanelAnim.name) }.getOrDefault(default.emojiPanelAnim),
                clipboardPanelAnim = runCatching { PanelAnim.valueOf(prefs[Keys.CLIPBOARD_PANEL_ANIM] ?: default.clipboardPanelAnim.name) }.getOrDefault(default.clipboardPanelAnim),
                clipboardDeleteAnim = runCatching { ClipDeleteAnim.valueOf(prefs[Keys.CLIPBOARD_DELETE_ANIM] ?: default.clipboardDeleteAnim.name) }.getOrDefault(default.clipboardDeleteAnim),
                keyPreviewAnim = runCatching { KeyPreviewAnim.valueOf(prefs[Keys.KEY_PREVIEW_ANIM] ?: default.keyPreviewAnim.name) }.getOrDefault(default.keyPreviewAnim),
                quickSymbolPopupAnim = runCatching { QuickPopupAnim.valueOf(prefs[Keys.QUICK_POPUP_ANIM] ?: default.quickSymbolPopupAnim.name) }.getOrDefault(default.quickSymbolPopupAnim),
                emojiScrollAnim = runCatching { ScrollAnim.valueOf(prefs[Keys.EMOJI_SCROLL_ANIM] ?: default.emojiScrollAnim.name) }.getOrDefault(default.emojiScrollAnim),
                clipboardScrollAnim = runCatching { ScrollAnim.valueOf(prefs[Keys.CLIPBOARD_SCROLL_ANIM] ?: default.clipboardScrollAnim.name) }.getOrDefault(default.clipboardScrollAnim),
                incognitoMode = runCatching { IncognitoMode.valueOf(prefs[Keys.INCOGNITO_MODE] ?: default.incognitoMode.name) }.getOrDefault(default.incognitoMode),
                wordBlacklist = prefs[Keys.WORD_BLACKLIST_JSON]?.let(serializers::parseBlacklist) ?: default.wordBlacklist,
                spacebarCursorControl = prefs[Keys.SPACEBAR_CURSOR] ?: default.spacebarCursorControl,
                sensitiveOneTimePaste = prefs[Keys.SENSITIVE_ONE_TIME_PASTE] ?: default.sensitiveOneTimePaste,
                swipeDownToHide = prefs[Keys.SWIPE_DOWN_HIDE] ?: default.swipeDownToHide,
                backspaceSwipeDelete = prefs[Keys.BACKSPACE_SWIPE_DEL] ?: default.backspaceSwipeDelete,
                smartPunctuation = prefs[Keys.SMART_PUNCTUATION] ?: default.smartPunctuation,
                topBarLongPressActions = prefs[Keys.TOP_BAR_LONG_PRESS_JSON]?.let(serializers::parseLongPressActions) ?: default.topBarLongPressActions,
                keyFlicksEnabled = prefs[Keys.KEY_FLICKS] ?: default.keyFlicksEnabled,
                showKeyHints = prefs[Keys.SHOW_KEY_HINTS] ?: default.showKeyHints,
                oneHandedMode = OneHandedMode.fromId(prefs[Keys.ONE_HANDED_MODE] ?: default.oneHandedMode.id),
                splitKeyboardMode = SplitKeyboardMode.fromId(prefs[Keys.SPLIT_KEYBOARD_MODE] ?: default.splitKeyboardMode.id),
                showSoftOnHardwareKeyboard = prefs[Keys.SHOW_SOFT_ON_HW_KEYBOARD] ?: default.showSoftOnHardwareKeyboard,
                bilingualSuggestionsEnabled = prefs[Keys.BILINGUAL_SUGGESTIONS] ?: default.bilingualSuggestionsEnabled,
                inlineAutofillEnabled = prefs[Keys.INLINE_AUTOFILL] ?: default.inlineAutofillEnabled,
                cardBorderMode = CardBorderMode.fromId(prefs[Keys.CARD_BORDER_MODE] ?: default.cardBorderMode.id),
                cardBorderWidthDp = (prefs[Keys.CARD_BORDER_WIDTH] ?: default.cardBorderWidthDp).coerceIn(0.5f, 3.0f),
                bottomStripEnabled = prefs[Keys.BOTTOM_STRIP_ENABLED] ?: default.bottomStripEnabled,
                bottomBackdropType = BottomBackdropType.fromId(prefs[Keys.BOTTOM_BACKDROP_TYPE] ?: default.bottomBackdropType.id),
                bottomBackdropColorArgb = prefs[Keys.BOTTOM_BACKDROP_COLOR] ?: default.bottomBackdropColorArgb,
                bottomBackdropPath = prefs[Keys.BOTTOM_BACKDROP_PATH] ?: default.bottomBackdropPath,
                topStripEnabled = prefs[Keys.TOP_STRIP_ENABLED] ?: default.topStripEnabled,
                topBackdropType = BottomBackdropType.fromId(prefs[Keys.TOP_BACKDROP_TYPE] ?: default.topBackdropType.id),
                topBackdropColorArgb = prefs[Keys.TOP_BACKDROP_COLOR] ?: default.topBackdropColorArgb,
                topBackdropPath = prefs[Keys.TOP_BACKDROP_PATH] ?: default.topBackdropPath,
                cardBackdropType = BottomBackdropType.fromId(prefs[Keys.CARD_BACKDROP_TYPE] ?: default.cardBackdropType.id),
                cardBackdropColorArgb = prefs[Keys.CARD_BACKDROP_COLOR] ?: default.cardBackdropColorArgb,
                cardBackdropPath = prefs[Keys.CARD_BACKDROP_PATH] ?: default.cardBackdropPath,
                cardBackdropDimAlpha = (prefs[Keys.CARD_BACKDROP_DIM] ?: default.cardBackdropDimAlpha).coerceIn(0f, 0.85f),
                cardBackdropBlurDp = (prefs[Keys.CARD_BACKDROP_BLUR] ?: default.cardBackdropBlurDp).coerceIn(0f, 24f),
                keyOpacity = (prefs[Keys.KEY_OPACITY] ?: default.keyOpacity).coerceIn(0.12f, 1.0f),
                realLiquidGlassEnabled = prefs[Keys.REAL_LIQUID_GLASS] ?: default.realLiquidGlassEnabled,
                liquidGlassTransparency = (prefs[Keys.LIQUID_GLASS_TRANSPARENCY] ?: default.liquidGlassTransparency).coerceIn(0f, 1f),
                appLanguage = prefs[Keys.APP_LANGUAGE] ?: default.appLanguage,
                smoothVideoLoop = prefs[Keys.SMOOTH_VIDEO_LOOP] ?: default.smoothVideoLoop,
                floatingModeEnabled = prefs[Keys.FLOATING_MODE_ENABLED] ?: default.floatingModeEnabled,
                floatingOffsetX = (prefs[Keys.FLOATING_OFFSET_X] ?: default.floatingOffsetX).coerceIn(-500f, 500f),
                floatingOffsetY = (prefs[Keys.FLOATING_OFFSET_Y] ?: default.floatingOffsetY).coerceIn(0f, 700f),
                floatingWidthFraction = (prefs[Keys.FLOATING_WIDTH_FRACTION] ?: default.floatingWidthFraction).coerceIn(0.68f, 0.94f),
                spacebarLongPressAction = prefs[Keys.SPACEBAR_LONG_PRESS]?.let { SpacebarLongPressAction.fromId(it) }
                    ?: if (prefs[Keys.SPACEBAR_CURSOR] == false) SpacebarLongPressAction.NONE else default.spacebarLongPressAction,
                snowfallEnabled = prefs[Keys.SNOWFALL_ENABLED] ?: default.snowfallEnabled,
                snowfallLayer = SnowLayerMode.fromId(prefs[Keys.SNOWFALL_LAYER]),
                snowfallDirectionDeg = (prefs[Keys.SNOWFALL_DIRECTION] ?: default.snowfallDirectionDeg).coerceIn(-45f, 45f),
                snowfallSpeed = (prefs[Keys.SNOWFALL_SPEED] ?: default.snowfallSpeed).coerceIn(0.3f, 2.5f),
                keySnowCapsEnabled = prefs[Keys.KEY_SNOW_CAPS_ENABLED] ?: default.keySnowCapsEnabled,
                hasSeenIntro = prefs[Keys.HAS_SEEN_INTRO] ?: default.hasSeenIntro
            )
        }
        .distinctUntilChanged()

    suspend fun applyStylePreset(preset: StylePreset) = context.keyboardDataStore.edit { prefs ->
        when (preset) {
            StylePreset.MINIMAL -> {
                prefs[Keys.TOP_CORNER_RADIUS] = 24.0f
                prefs[Keys.CORNER_RADIUS] = 8.0f
                prefs[Keys.FUNC_CORNER_RADIUS] = 10.0f
                prefs[Keys.TOP_BAR_CORNER_RADIUS] = 12.0f
                prefs[Keys.H_GAP] = 5.5f
                prefs[Keys.V_GAP] = 6.0f
                prefs[Keys.KEY_HEIGHT] = 36.0f
                prefs[Keys.SIDE_PAD] = 3.0f
                prefs[Keys.TEXT_SIZE] = 24.0f
                prefs[Keys.SHOW_SHADOW] = false
                prefs[Keys.SHOW_BORDER] = false
                prefs[Keys.GLASS_SPECULAR_RIM] = true
                prefs[Keys.CARD_BORDER_MODE] = CardBorderMode.GLASS_RIM.id
                prefs[Keys.CARD_BORDER_WIDTH] = 1.0f
                prefs[Keys.SHOW_POPUP] = false
            }
            StylePreset.IOS_26_GLASS -> {
                prefs[Keys.TOP_CORNER_RADIUS] = 24.8f
                prefs[Keys.CORNER_RADIUS] = 7.5f
                prefs[Keys.FUNC_CORNER_RADIUS] = 11.0f
                prefs[Keys.TOP_BAR_CORNER_RADIUS] = 12.0f
                prefs[Keys.H_GAP] = 5.5f
                prefs[Keys.V_GAP] = 6.0f
                prefs[Keys.KEY_HEIGHT] = 36.0f
                prefs[Keys.SIDE_PAD] = 2.5f
                prefs[Keys.TEXT_SIZE] = 24.5f
                prefs[Keys.SHOW_SHADOW] = true
                prefs[Keys.SHOW_BORDER] = false
                prefs[Keys.GLASS_SPECULAR_RIM] = true
                prefs[Keys.CARD_BORDER_MODE] = CardBorderMode.GLASS_RIM.id
                prefs[Keys.CARD_BORDER_WIDTH] = 1.0f
                prefs[Keys.SHOW_POPUP] = false
            }
            StylePreset.CLASSIC -> {
                prefs[Keys.TOP_CORNER_RADIUS] = 0.0f
                prefs[Keys.CORNER_RADIUS] = 6.0f
                prefs[Keys.FUNC_CORNER_RADIUS] = 6.0f
                prefs[Keys.TOP_BAR_CORNER_RADIUS] = 6.0f
                prefs[Keys.H_GAP] = 3.5f
                prefs[Keys.V_GAP] = 6.0f
                prefs[Keys.KEY_HEIGHT] = 47.0f
                prefs[Keys.SIDE_PAD] = 2.5f
                prefs[Keys.TEXT_SIZE] = 24.5f
                prefs[Keys.SHOW_SHADOW] = true
                prefs[Keys.SHOW_BORDER] = false
                prefs[Keys.GLASS_SPECULAR_RIM] = false
                prefs[Keys.CARD_BORDER_MODE] = CardBorderMode.BORDERLESS.id
                prefs[Keys.SHOW_POPUP] = true
            }
            StylePreset.COMPACT -> {
                prefs[Keys.TOP_CORNER_RADIUS] = 20.0f
                prefs[Keys.CORNER_RADIUS] = 9.0f
                prefs[Keys.FUNC_CORNER_RADIUS] = 11.0f
                prefs[Keys.TOP_BAR_CORNER_RADIUS] = 11.0f
                prefs[Keys.H_GAP] = 4.0f
                prefs[Keys.V_GAP] = 4.5f
                prefs[Keys.KEY_HEIGHT] = 36.0f
                prefs[Keys.SIDE_PAD] = 2.0f
                prefs[Keys.TEXT_SIZE] = 22.0f
                prefs[Keys.SHOW_SHADOW] = false
                prefs[Keys.SHOW_BORDER] = false
                prefs[Keys.GLASS_SPECULAR_RIM] = true
                prefs[Keys.CARD_BORDER_MODE] = CardBorderMode.GLASS_RIM.id
                prefs[Keys.CARD_BORDER_WIDTH] = 0.8f
                prefs[Keys.SHOW_POPUP] = false
            }
        }
    }

    suspend fun recordRecentEmoji(emoji: String) = context.keyboardDataStore.edit { prefs ->
        val current = (prefs[Keys.RECENT_EMOJIS] ?: DEFAULT_RECENT_EMOJIS_STR)
            .split("|").filter { it.isNotEmpty() }.toMutableList()
        current.remove(emoji)
        current.add(0, emoji)
        if (current.size > 32) current.removeAt(current.lastIndex)
        prefs[Keys.RECENT_EMOJIS] = current.joinToString("|")
    }

    suspend fun setThemeMode(mode: ThemeMode) = context.keyboardDataStore.edit { prefs ->
        prefs[Keys.THEME_MODE] = mode.name
    }

    suspend fun setThemeBrightnessMode(mode: ThemeBrightnessMode) = context.keyboardDataStore.edit { prefs ->
        prefs[Keys.THEME_BRIGHTNESS_MODE] = mode.id
    }

    suspend fun saveCustomTheme(spec: CustomThemeSpec) = context.keyboardDataStore.edit { prefs ->
        val existing = prefs[Keys.CUSTOM_THEMES_JSON]?.let(serializers::parseCustomThemes)?.toMutableList()
            ?: KeyboardConfig().customThemes.toMutableList()
        val idx = existing.indexOfFirst { it.id == spec.id }
        if (idx >= 0) existing[idx] = spec else existing.add(spec)
        prefs[Keys.CUSTOM_THEMES_JSON] = serializers.serializeCustomThemes(existing)
        prefs[Keys.ACTIVE_CUSTOM_ID] = spec.id
        prefs[Keys.THEME_MODE] = ThemeMode.CUSTOM.name
    }

    suspend fun selectCustomTheme(id: String) = context.keyboardDataStore.edit {
        it[Keys.ACTIVE_CUSTOM_ID] = id
        it[Keys.THEME_MODE] = ThemeMode.CUSTOM.name
    }

    suspend fun deleteCustomTheme(id: String) = context.keyboardDataStore.edit { prefs ->
        val existing = prefs[Keys.CUSTOM_THEMES_JSON]?.let(serializers::parseCustomThemes)?.toMutableList() ?: return@edit
        if (existing.size <= 1) return@edit
        existing.removeAll { it.id == id }
        prefs[Keys.CUSTOM_THEMES_JSON] = serializers.serializeCustomThemes(existing)
        if (prefs[Keys.ACTIVE_CUSTOM_ID] == id) {
            prefs[Keys.ACTIVE_CUSTOM_ID] = existing.first().id
        }
    }

    suspend fun setBottomRowOrder(order: List<String>) = context.keyboardDataStore.edit {
        it[Keys.BOTTOM_ORDER] = order.joinToString(",")
        it[Keys.SHOW_GLOBE] = "GLOBE" in order
        it[Keys.SHOW_EMOJI] = "EMOJI" in order
    }

    suspend fun toggleBottomKey(id: String) = context.keyboardDataStore.edit { prefs ->
        if (id !in VALID_BOTTOM_IDS || id in REQUIRED_BOTTOM_IDS) return@edit
        val current = (prefs[Keys.BOTTOM_ORDER] ?: DEFAULT_BOTTOM_ORDER_STR)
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
        prefs[Keys.BOTTOM_ORDER] = current.joinToString(",")
        prefs[Keys.SHOW_GLOBE] = "GLOBE" in current
        prefs[Keys.SHOW_EMOJI] = "EMOJI" in current
    }

    suspend fun setTopBarButtons(buttons: List<String>) = context.keyboardDataStore.edit {
        it[Keys.TOP_BAR_BUTTONS] = buttons.joinToString(",")
    }

    suspend fun toggleTopBarButton(id: String) = context.keyboardDataStore.edit { prefs ->
        val current = (prefs[Keys.TOP_BAR_BUTTONS] ?: DEFAULT_TOP_BAR_STR)
            .split(",").map { it.trim() }.filter { it in VALID_TOP_BAR_IDS }.distinct().toMutableList()
        if (id in current) current.remove(id) else current.add(id)
        prefs[Keys.TOP_BAR_BUTTONS] = current.joinToString(",")
    }

    suspend fun disableAllHelpers() = context.keyboardDataStore.edit { prefs ->
        prefs[Keys.AUTO_CAP] = false
        prefs[Keys.DOUBLE_SPACE_DOT] = false
        prefs[Keys.AUTOCORRECT] = false
    }

    suspend fun setFloat(keyName: String, value: Float) = context.keyboardDataStore.edit { prefs ->
        when (keyName) {
            "cornerRadius" -> prefs[Keys.CORNER_RADIUS] = value.coerceIn(0f, 20f)
            "funcCornerRadius" -> prefs[Keys.FUNC_CORNER_RADIUS] = value.coerceIn(0f, 20f)
            "topBarCornerRadius" -> prefs[Keys.TOP_BAR_CORNER_RADIUS] = value.coerceIn(0f, 20f)
            "hGap" -> prefs[Keys.H_GAP] = value.coerceIn(1f, 8f)
            "vGap" -> prefs[Keys.V_GAP] = value.coerceIn(2f, 14f)
            "keyHeight" -> prefs[Keys.KEY_HEIGHT] = value.coerceIn(36f, 62f)
            "sidePad" -> prefs[Keys.SIDE_PAD] = value.coerceIn(0f, 24f)
            "bottomPad" -> prefs[Keys.BOTTOM_PAD] = value.coerceIn(2f, 102f)
            "topPad" -> prefs[Keys.TOP_PAD] = value.coerceIn(2f, 102f)
            "symWeight" -> prefs[Keys.SYM_WEIGHT] = value.coerceIn(0.9f, 2.2f)
            "spaceWeight" -> prefs[Keys.SPACE_WEIGHT] = value.coerceIn(2.4f, 6.5f)
            "enterWeight" -> prefs[Keys.ENTER_WEIGHT] = value.coerceIn(1.1f, 2.6f)
            "punctWeight" -> prefs[Keys.PUNCT_WEIGHT] = value.coerceIn(0.6f, 1.5f)
            "textSize" -> prefs[Keys.TEXT_SIZE] = value.coerceIn(16f, 30f)
            "topCornerRadius" -> prefs[Keys.TOP_CORNER_RADIUS] = value.coerceIn(0f, 32f)
            "cardBorderWidth" -> prefs[Keys.CARD_BORDER_WIDTH] = value.coerceIn(0.5f, 3.0f)
            "floatingWidthFraction" -> prefs[Keys.FLOATING_WIDTH_FRACTION] = value.coerceIn(0.68f, 0.94f)
            "snowfallDirectionDeg" -> prefs[Keys.SNOWFALL_DIRECTION] = value.coerceIn(-45f, 45f)
            "snowfallSpeed" -> prefs[Keys.SNOWFALL_SPEED] = value.coerceIn(0.3f, 2.5f)
        }
    }

    suspend fun setBool(keyName: String, value: Boolean) = context.keyboardDataStore.edit { prefs ->
        when (keyName) {
            "showShadow" -> prefs[Keys.SHOW_SHADOW] = value
            "showBorder" -> prefs[Keys.SHOW_BORDER] = value
            "showPopup" -> prefs[Keys.SHOW_POPUP] = value
            "showTopBar" -> prefs[Keys.SHOW_TOP_BAR] = value
            "spaceSwipe" -> prefs[Keys.SPACE_SWIPE] = value
            "showSpaceLabel" -> prefs[Keys.SHOW_SPACE_LABEL] = value
            "showGlobe" -> prefs[Keys.SHOW_GLOBE] = value
            "showEmoji" -> prefs[Keys.SHOW_EMOJI] = value
            "showNumRow" -> prefs[Keys.SHOW_NUM_ROW] = value
            "autoCap" -> prefs[Keys.AUTO_CAP] = value
            "doubleSpaceDot" -> prefs[Keys.DOUBLE_SPACE_DOT] = value
            "autocorrect" -> prefs[Keys.AUTOCORRECT] = value
            "glideTyping" -> prefs[Keys.GLIDE_TYPING] = value
            "instantKeyCommit" -> prefs[Keys.INSTANT_KEY_COMMIT] = value
            "hapticEnabled" -> prefs[Keys.HAPTIC_ENABLED] = value
            "quickSymEnabled" -> prefs[Keys.QUICK_SYM_ENABLED] = value
            "textExpander" -> prefs[Keys.TEXT_EXPANDER_ENABLED] = value
            "glassSpecularRim" -> prefs[Keys.GLASS_SPECULAR_RIM] = value
            "spacebarCursor" -> prefs[Keys.SPACEBAR_CURSOR] = value
            "sensitiveOneTimePaste" -> prefs[Keys.SENSITIVE_ONE_TIME_PASTE] = value
            "swipeDownHide" -> prefs[Keys.SWIPE_DOWN_HIDE] = value
            "backspaceSwipeDel" -> prefs[Keys.BACKSPACE_SWIPE_DEL] = value
            "smartPunctuation" -> prefs[Keys.SMART_PUNCTUATION] = value
            "keyFlicks" -> prefs[Keys.KEY_FLICKS] = value
            "showKeyHints" -> prefs[Keys.SHOW_KEY_HINTS] = value
            "bilingualSuggestions" -> prefs[Keys.BILINGUAL_SUGGESTIONS] = value
            "inlineAutofill" -> prefs[Keys.INLINE_AUTOFILL] = value
            "showSoftOnHwKeyboard" -> prefs[Keys.SHOW_SOFT_ON_HW_KEYBOARD] = value
            "floatingMode" -> prefs[Keys.FLOATING_MODE_ENABLED] = value
            "bottomStripEnabled" -> prefs[Keys.BOTTOM_STRIP_ENABLED] = value
            "snowfallEnabled" -> prefs[Keys.SNOWFALL_ENABLED] = value
            "keySnowCapsEnabled" -> prefs[Keys.KEY_SNOW_CAPS_ENABLED] = value
        }
    }

    suspend fun setSnowfallLayer(mode: SnowLayerMode) {
        context.keyboardDataStore.edit { it[Keys.SNOWFALL_LAYER] = mode.id }
    }

    suspend fun setOneHandedMode(mode: OneHandedMode) {
        context.keyboardDataStore.edit { it[Keys.ONE_HANDED_MODE] = mode.id }
    }

    suspend fun setSplitKeyboardMode(mode: SplitKeyboardMode) {
        context.keyboardDataStore.edit { it[Keys.SPLIT_KEYBOARD_MODE] = mode.id }
    }

    suspend fun setFloatingModeEnabled(enabled: Boolean) {
        context.keyboardDataStore.edit { it[Keys.FLOATING_MODE_ENABLED] = enabled }
    }

    suspend fun setFloatingPosition(offsetX: Float, offsetY: Float) {
        context.keyboardDataStore.edit { prefs ->
            prefs[Keys.FLOATING_OFFSET_X] = offsetX.coerceIn(-500f, 500f)
            prefs[Keys.FLOATING_OFFSET_Y] = offsetY.coerceIn(0f, 700f)
        }
    }

    suspend fun setSpacebarLongPressAction(action: SpacebarLongPressAction) {
        context.keyboardDataStore.edit { prefs ->
            prefs[Keys.SPACEBAR_LONG_PRESS] = action.id
            prefs[Keys.SPACEBAR_CURSOR] = action == SpacebarLongPressAction.CURSOR
        }
    }

    suspend fun setCardBorderMode(mode: CardBorderMode) {
        context.keyboardDataStore.edit { it[Keys.CARD_BORDER_MODE] = mode.id }
    }

    suspend fun setBottomBackdrop(type: BottomBackdropType, colorArgb: Long? = null, path: String? = null) {
        context.keyboardDataStore.edit { prefs ->
            prefs[Keys.BOTTOM_BACKDROP_TYPE] = type.id
            if (colorArgb != null) prefs[Keys.BOTTOM_BACKDROP_COLOR] = colorArgb
            if (path != null) prefs[Keys.BOTTOM_BACKDROP_PATH] = path
        }
    }

    suspend fun setBottomStripEnabled(enabled: Boolean) {
        context.keyboardDataStore.edit { it[Keys.BOTTOM_STRIP_ENABLED] = enabled }
    }

    suspend fun setTopStripEnabled(enabled: Boolean) {
        context.keyboardDataStore.edit { it[Keys.TOP_STRIP_ENABLED] = enabled }
    }

    suspend fun setTopBackdrop(type: BottomBackdropType, colorArgb: Long? = null, path: String? = null) {
        context.keyboardDataStore.edit { prefs ->
            prefs[Keys.TOP_BACKDROP_TYPE] = type.id
            if (colorArgb != null) prefs[Keys.TOP_BACKDROP_COLOR] = colorArgb
            if (path != null) prefs[Keys.TOP_BACKDROP_PATH] = path
        }
    }

    suspend fun setCardBackdrop(type: BottomBackdropType, colorArgb: Long? = null, path: String? = null) {
        context.keyboardDataStore.edit { prefs ->
            prefs[Keys.CARD_BACKDROP_TYPE] = type.id
            if (colorArgb != null) prefs[Keys.CARD_BACKDROP_COLOR] = colorArgb
            if (path != null) prefs[Keys.CARD_BACKDROP_PATH] = path
        }
    }

    suspend fun setCardBackdropDimAlpha(alpha: Float) {
        context.keyboardDataStore.edit { prefs ->
            prefs[Keys.CARD_BACKDROP_DIM] = alpha.coerceIn(0f, 0.85f)
        }
    }

    suspend fun setCardBackdropBlurDp(blurDp: Float) {
        context.keyboardDataStore.edit { prefs ->
            prefs[Keys.CARD_BACKDROP_BLUR] = blurDp.coerceIn(0f, 24f)
        }
    }

    suspend fun setKeyOpacity(opacity: Float) {
        context.keyboardDataStore.edit { prefs ->
            prefs[Keys.KEY_OPACITY] = opacity.coerceIn(0.12f, 1.0f)
        }
    }

    suspend fun setRealLiquidGlass(enabled: Boolean) {
        context.keyboardDataStore.edit { prefs ->
            prefs[Keys.REAL_LIQUID_GLASS] = enabled
        }
    }

    suspend fun setLiquidGlassTransparency(transparency: Float) {
        context.keyboardDataStore.edit { prefs ->
            prefs[Keys.LIQUID_GLASS_TRANSPARENCY] = transparency.coerceIn(0f, 1f)
        }
    }

    suspend fun setGlideTrailEnabled(enabled: Boolean) {
        context.keyboardDataStore.edit { prefs ->
            prefs[Keys.GLIDE_TRAIL_ENABLED] = enabled
        }
    }

    suspend fun setGlideTrailStyle(style: GlideTrailStyle) {
        context.keyboardDataStore.edit { prefs ->
            prefs[Keys.GLIDE_TRAIL_STYLE] = style.name
        }
    }

    suspend fun setGlideTrailWidth(widthDp: Float) {
        context.keyboardDataStore.edit { prefs ->
            prefs[Keys.GLIDE_TRAIL_WIDTH] = widthDp.coerceIn(2.5f, 14f)
        }
    }

    suspend fun setGlideTrailSymbols(symbols: List<GlideTrailSymbol>) {
        context.keyboardDataStore.edit { prefs ->
            prefs[Keys.GLIDE_TRAIL_SYMBOLS] = encodeGlideTrailSymbols(symbols)
        }
    }

    suspend fun setGlideParticleCount(count: Int) {
        context.keyboardDataStore.edit { prefs ->
            prefs[Keys.GLIDE_PARTICLE_COUNT] = count.coerceIn(6, 48)
        }
    }

    suspend fun setGlideParticleBehavior(behavior: GlideParticleBehavior) {
        context.keyboardDataStore.edit { prefs ->
            prefs[Keys.GLIDE_PARTICLE_BEHAVIOR] = behavior.name
        }
    }

    suspend fun setSmoothVideoLoop(enabled: Boolean) {
        context.keyboardDataStore.edit { it[Keys.SMOOTH_VIDEO_LOOP] = enabled }
    }

    suspend fun setHasSeenIntro(seen: Boolean) {
        context.keyboardDataStore.edit { it[Keys.HAS_SEEN_INTRO] = seen }
    }

    suspend fun setAppLanguage(code: String) {
        context.keyboardDataStore.edit { it[Keys.APP_LANGUAGE] = code }
    }

    suspend fun setSmartTapMode(mode: SmartTapMode) = context.keyboardDataStore.edit {
        it[Keys.SMART_TAP_MODE] = mode.name
    }

    suspend fun setAutocorrectMode(mode: AutocorrectMode) = context.keyboardDataStore.edit {
        it[Keys.AUTOCORRECT_MODE] = mode.id
    }

    suspend fun setCandidateBarMode(mode: CandidateBarMode) = context.keyboardDataStore.edit {
        it[Keys.CANDIDATE_BAR_MODE] = mode.name
    }

    suspend fun setIncognitoMode(mode: IncognitoMode) = context.keyboardDataStore.edit {
        it[Keys.INCOGNITO_MODE] = mode.name
    }

    suspend fun addBlacklistedWord(word: String) = context.keyboardDataStore.edit { prefs ->
        val cleaned = word.trim().lowercase()
        if (cleaned.isEmpty()) return@edit
        val cur = prefs[Keys.WORD_BLACKLIST_JSON]?.let(serializers::parseBlacklist)?.toMutableSet() ?: mutableSetOf()
        if (cur.add(cleaned)) {
            prefs[Keys.WORD_BLACKLIST_JSON] = serializers.serializeBlacklist(cur)
        }
    }

    suspend fun removeBlacklistedWord(word: String) = context.keyboardDataStore.edit { prefs ->
        val cleaned = word.trim().lowercase()
        val cur = prefs[Keys.WORD_BLACKLIST_JSON]?.let(serializers::parseBlacklist)?.toMutableSet() ?: return@edit
        if (cur.remove(cleaned)) {
            prefs[Keys.WORD_BLACKLIST_JSON] = serializers.serializeBlacklist(cur)
        }
    }

    suspend fun clearBlacklist() = context.keyboardDataStore.edit { prefs ->
        prefs.remove(Keys.WORD_BLACKLIST_JSON)
    }

    suspend fun setTopBarLongPressAction(buttonId: String, actionId: String) = context.keyboardDataStore.edit { prefs ->
        val cur = (prefs[Keys.TOP_BAR_LONG_PRESS_JSON]?.let(serializers::parseLongPressActions)
            ?: KeyboardConfig.DEFAULT_TOP_BAR_LONG_PRESS).toMutableMap()
        cur[buttonId] = actionId
        prefs[Keys.TOP_BAR_LONG_PRESS_JSON] = serializers.serializeLongPressActions(cur)
    }

    suspend fun resetTopBarLongPressActions() = context.keyboardDataStore.edit { prefs ->
        prefs.remove(Keys.TOP_BAR_LONG_PRESS_JSON)
    }

    val pinnedClipsFlow: Flow<List<String>> = context.keyboardDataStore.data
        .map { prefs ->
            val raw = prefs[Keys.PINNED_CLIPS_JSON] ?: return@map emptyList()
            runCatching {
                val arr = JSONArray(raw)
                List(arr.length()) { i -> arr.getString(i) }.filter { it.isNotEmpty() }
            }.getOrDefault(emptyList())
        }
        .distinctUntilChanged()

    suspend fun togglePinnedClip(text: String) = context.keyboardDataStore.edit { prefs ->
        val list = prefs[Keys.PINNED_CLIPS_JSON]?.let { raw ->
            runCatching {
                val arr = JSONArray(raw)
                MutableList(arr.length()) { i -> arr.getString(i) }
            }.getOrNull()
        } ?: mutableListOf()
        if (text in list) list.remove(text) else list.add(0, text)
        if (list.size > 30) list.removeAt(list.lastIndex)
        val out = JSONArray()
        list.forEach { out.put(it) }
        prefs[Keys.PINNED_CLIPS_JSON] = out.toString()
    }

    suspend fun clearPinnedClips() = context.keyboardDataStore.edit { prefs ->
        prefs.remove(Keys.PINNED_CLIPS_JSON)
    }

    suspend fun setHapticStrength(strength: Int) = context.keyboardDataStore.edit {
        it[Keys.HAPTIC_STRENGTH] = strength.coerceIn(1, 3)
    }

    suspend fun setSymbolRows(
        sym1Row1: String,
        sym1Row2: String,
        sym1Row3: String,
        sym2Row1: String,
        sym2Row2: String,
        sym2Row3: String
    ) = context.keyboardDataStore.edit { prefs ->
        val d = KeyboardConfig()
        prefs[Keys.SYM1_ROW1] = sym1Row1.trim().ifEmpty { d.sym1Row1 }
        prefs[Keys.SYM1_ROW2] = sym1Row2.trim().ifEmpty { d.sym1Row2 }
        prefs[Keys.SYM1_ROW3] = sym1Row3.trim().ifEmpty { d.sym1Row3 }
        prefs[Keys.SYM2_ROW1] = sym2Row1.trim().ifEmpty { d.sym2Row1 }
        prefs[Keys.SYM2_ROW2] = sym2Row2.trim().ifEmpty { d.sym2Row2 }
        prefs[Keys.SYM2_ROW3] = sym2Row3.trim().ifEmpty { d.sym2Row3 }
    }

    suspend fun resetSymbolRows() = context.keyboardDataStore.edit { prefs ->
        prefs.remove(Keys.SYM1_ROW1)
        prefs.remove(Keys.SYM1_ROW2)
        prefs.remove(Keys.SYM1_ROW3)
        prefs.remove(Keys.SYM2_ROW1)
        prefs.remove(Keys.SYM2_ROW2)
        prefs.remove(Keys.SYM2_ROW3)
    }

    suspend fun setQuickSymbolPopup(chars: String, delayMs: Int) = context.keyboardDataStore.edit { prefs ->
        val d = KeyboardConfig()
        prefs[Keys.QUICK_SYM_CHARS] = chars.trim().ifEmpty { d.quickSymbolPopupChars }
        prefs[Keys.QUICK_SYM_DELAY] = delayMs.coerceIn(80, 500)
    }

    suspend fun setQuickSymbolDelay(delayMs: Int) = context.keyboardDataStore.edit { prefs ->
        prefs[Keys.QUICK_SYM_DELAY] = delayMs.coerceIn(80, 500)
    }

    suspend fun setAltCharPopupDelay(delayMs: Int) = context.keyboardDataStore.edit { prefs ->
        prefs[Keys.ALT_CHAR_DELAY] = delayMs.coerceIn(80, 600)
    }

    suspend fun setActiveLanguage(lang: String) = context.keyboardDataStore.edit {
        it[Keys.ACTIVE_LANG] = lang
    }

    suspend fun toggleLanguage(lang: String) = context.keyboardDataStore.edit { prefs ->
        val current = (prefs[Keys.ENABLED_LANGS] ?: "en,ru")
            .split(",").map { it.trim() }.filter { it in KeyboardLayouts.languages }.distinct().toMutableList()
        if (current.isEmpty()) current.addAll(KeyboardConfig().enabledLanguages)
        if (lang in current) {
            if (current.size > 1) {
                current.remove(lang)
                if (prefs[Keys.ACTIVE_LANG] == lang) {
                    prefs[Keys.ACTIVE_LANG] = current.first()
                }
            }
        } else {
            current.add(lang)
        }
        prefs[Keys.ENABLED_LANGS] = current.joinToString(",")
    }

    suspend fun resetIosDefaults() = applyStylePreset(StylePreset.CLASSIC).also {
        context.keyboardDataStore.edit { prefs ->
            prefs[Keys.THEME_MODE] = ThemeMode.IOS_CLASSIC.name
            prefs[Keys.BOTTOM_PAD] = 36.0f
            prefs[Keys.TOP_PAD] = 36.0f
            prefs[Keys.BOTTOM_ORDER] = "123,COMMA,SPACE,PERIOD,ENTER"
            prefs[Keys.SYM_WEIGHT] = 1.4f
            prefs[Keys.SPACE_WEIGHT] = 4.3f
            prefs[Keys.ENTER_WEIGHT] = 1.65f
            prefs[Keys.PUNCT_WEIGHT] = 0.9f
            prefs[Keys.SHOW_NUM_ROW] = false
            prefs[Keys.SHOW_SPACE_LABEL] = true
            prefs[Keys.SHOW_GLOBE] = false
            prefs[Keys.SHOW_EMOJI] = false
            prefs[Keys.SHOW_TOP_BAR] = true
            prefs[Keys.TOP_BAR_BUTTONS] = "EMOJI,CLIPBOARD,SELECT_ALL,COPY,PASTE"
        }
    }

    suspend fun saveTextSnippet(snippet: TextSnippet) = context.keyboardDataStore.edit { prefs ->
        val list = prefs[Keys.TEXT_SNIPPETS_JSON]?.let(serializers::parseSnippets)?.toMutableList() ?: mutableListOf()
        val idx = list.indexOfFirst { it.id == snippet.id }
        if (idx >= 0) list[idx] = snippet else list.add(snippet)
        prefs[Keys.TEXT_SNIPPETS_JSON] = serializers.serializeSnippets(list)
    }

    suspend fun deleteTextSnippet(id: String) = context.keyboardDataStore.edit { prefs ->
        val list = prefs[Keys.TEXT_SNIPPETS_JSON]?.let(serializers::parseSnippets)?.toMutableList() ?: return@edit
        list.removeAll { it.id == id }
        prefs[Keys.TEXT_SNIPPETS_JSON] = serializers.serializeSnippets(list)
    }

    suspend fun setAppleEmojiFontEnabled(enabled: Boolean) = context.keyboardDataStore.edit {
        it[Keys.APPLE_EMOJI_ENABLED] = enabled
    }

    suspend fun setNeuralT9Enabled(enabled: Boolean) = context.keyboardDataStore.edit {
        it[Keys.NEURAL_T9_ENABLED] = enabled
    }

    suspend fun setExtendedDictDisabled(lang: String, disabled: Boolean) = context.keyboardDataStore.edit { prefs ->
        val cur = (prefs[Keys.DISABLED_EXT_DICTS] ?: "")
            .split(",").map { it.trim() }.filter { it.isNotEmpty() }.toMutableSet()
        if (disabled) cur.add(lang) else cur.remove(lang)
        prefs[Keys.DISABLED_EXT_DICTS] = cur.joinToString(",")
    }

    suspend fun applyAnimationPreset(preset: AnimationPreset) = context.keyboardDataStore.edit { prefs ->
        prefs[Keys.ANIM_PRESET] = preset.name
        when (preset) {
            AnimationPreset.OFF -> {
                prefs[Keys.SYM_ENTER_ANIM] = SymEnterAnim.NONE.name
                prefs[Keys.SYM_RETURN_ANIM] = SymReturnAnim.NONE.name
                prefs[Keys.SYM_SWITCH_ANIM] = SymSwitchAnim.NONE.name
                prefs[Keys.EMOJI_PANEL_ANIM] = PanelAnim.NONE.name
                prefs[Keys.CLIPBOARD_PANEL_ANIM] = PanelAnim.NONE.name
                prefs[Keys.CLIPBOARD_DELETE_ANIM] = ClipDeleteAnim.NONE.name
                prefs[Keys.KEY_PREVIEW_ANIM] = KeyPreviewAnim.NONE.name
                prefs[Keys.QUICK_POPUP_ANIM] = QuickPopupAnim.NONE.name
                prefs[Keys.EMOJI_SCROLL_ANIM] = ScrollAnim.NONE.name
                prefs[Keys.CLIPBOARD_SCROLL_ANIM] = ScrollAnim.NONE.name
            }
            AnimationPreset.BALANCED -> {
                prefs[Keys.SYM_ENTER_ANIM] = SymEnterAnim.FADE.name
                prefs[Keys.SYM_RETURN_ANIM] = SymReturnAnim.FADE.name
                prefs[Keys.SYM_SWITCH_ANIM] = SymSwitchAnim.FADE.name
                prefs[Keys.EMOJI_PANEL_ANIM] = PanelAnim.FADE.name
                prefs[Keys.CLIPBOARD_PANEL_ANIM] = PanelAnim.FADE.name
                prefs[Keys.CLIPBOARD_DELETE_ANIM] = ClipDeleteAnim.SHRINK_FADE.name
                prefs[Keys.KEY_PREVIEW_ANIM] = KeyPreviewAnim.FADE.name
                prefs[Keys.QUICK_POPUP_ANIM] = QuickPopupAnim.FADE.name
                prefs[Keys.EMOJI_SCROLL_ANIM] = ScrollAnim.NONE.name
                prefs[Keys.CLIPBOARD_SCROLL_ANIM] = ScrollAnim.NONE.name
            }
            AnimationPreset.FLUID -> {
                prefs[Keys.SYM_ENTER_ANIM] = SymEnterAnim.WAVE.name
                prefs[Keys.SYM_RETURN_ANIM] = SymReturnAnim.FADE.name
                prefs[Keys.SYM_SWITCH_ANIM] = SymSwitchAnim.WAVE.name
                prefs[Keys.EMOJI_PANEL_ANIM] = PanelAnim.WAVE.name
                prefs[Keys.CLIPBOARD_PANEL_ANIM] = PanelAnim.SLIDE_UP.name
                prefs[Keys.CLIPBOARD_DELETE_ANIM] = ClipDeleteAnim.FLY_RIGHT.name
                prefs[Keys.KEY_PREVIEW_ANIM] = KeyPreviewAnim.POP.name
                prefs[Keys.QUICK_POPUP_ANIM] = QuickPopupAnim.POP.name
                prefs[Keys.EMOJI_SCROLL_ANIM] = ScrollAnim.NONE.name
                prefs[Keys.CLIPBOARD_SCROLL_ANIM] = ScrollAnim.NONE.name
            }
            AnimationPreset.CUSTOM -> Unit
        }
    }

    suspend fun setCustomAnimation(
        symEnter: SymEnterAnim? = null,
        symReturn: SymReturnAnim? = null,
        symSwitch: SymSwitchAnim? = null,
        emojiPanel: PanelAnim? = null,
        clipboardPanel: PanelAnim? = null,
        clipboardDelete: ClipDeleteAnim? = null,
        keyPreview: KeyPreviewAnim? = null,
        quickPopup: QuickPopupAnim? = null,
        emojiScroll: ScrollAnim? = null,
        clipboardScroll: ScrollAnim? = null
    ) = context.keyboardDataStore.edit { prefs ->
        prefs[Keys.ANIM_PRESET] = AnimationPreset.CUSTOM.name
        symEnter?.let { prefs[Keys.SYM_ENTER_ANIM] = it.name }
        symReturn?.let { prefs[Keys.SYM_RETURN_ANIM] = it.name }
        symSwitch?.let { prefs[Keys.SYM_SWITCH_ANIM] = it.name }
        emojiPanel?.let { prefs[Keys.EMOJI_PANEL_ANIM] = it.name }
        clipboardPanel?.let { prefs[Keys.CLIPBOARD_PANEL_ANIM] = it.name }
        clipboardDelete?.let { prefs[Keys.CLIPBOARD_DELETE_ANIM] = it.name }
        keyPreview?.let { prefs[Keys.KEY_PREVIEW_ANIM] = it.name }
        quickPopup?.let { prefs[Keys.QUICK_POPUP_ANIM] = it.name }
        emojiScroll?.let { prefs[Keys.EMOJI_SCROLL_ANIM] = it.name }
        clipboardScroll?.let { prefs[Keys.CLIPBOARD_SCROLL_ANIM] = it.name }
    }
}


private fun encodeGlideTrailSymbols(symbols: List<GlideTrailSymbol>): String {
    val arr = org.json.JSONArray()
    symbols.take(16).forEach { item ->
        if (item.symbol.isNotBlank()) {
            arr.put(
                org.json.JSONObject().apply {
                    put("s", item.symbol)
                    put("sz", item.sizeSp.coerceIn(10f, 36f).toDouble())
                }
            )
        }
    }
    return arr.toString()
}

private fun decodeGlideTrailSymbols(raw: String?): List<GlideTrailSymbol>? {
    if (raw.isNullOrBlank()) return null
    return runCatching {
        val arr = org.json.JSONArray(raw)
        buildList {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val sym = obj.optString("s", "")
                val sz = obj.optDouble("sz", 16.0).toFloat().coerceIn(10f, 36f)
                if (sym.isNotBlank()) add(GlideTrailSymbol(sym, sz))
            }
        }
    }.getOrNull()
}
