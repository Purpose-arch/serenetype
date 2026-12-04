package com.serenetype.keyboard.data

import android.content.Context
import android.os.UserManager
import androidx.compose.runtime.Immutable
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.*
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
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

enum class ThemeMode(val label: String, val subtitle: String) {
    IOS_CLASSIC("ios classic", "iphone light/dark"),
    IOS_26_GLASS("ios 26", "rounded top · dark #18191d · glass rim"),
    GRAPHITE_SCREENSHOT("graphite", "dark #1c1c1e · #0a84ff"),
    MATERIAL_YOU("material you", "dynamic wallpaper colors"),
    OLED_PURE("oled black", "pure #000000"),
    CUSTOM("custom", "custom palette")
}

enum class ThemeBrightnessMode(val id: String) {
    AUTO("auto"),
    LIGHT("light"),
    DARK("dark");

    companion object {
        fun fromId(id: String?): ThemeBrightnessMode = entries.find { it.id == id } ?: AUTO
    }
}

enum class SmartTapMode(val label: String, val alphaWeight: Float) {
    OFF("off", 0f),
    BALANCED("balanced", 1.35f),
    STRONG("strong", 2.35f)
}

enum class AutocorrectMode(
    val id: String,
    val label: String,
    val marginDelta: Int,
    val minUnknownScore: Int
) {
    LIGHT("light", "light", 1100, 3400),
    BALANCED("balanced", "balanced", 550, 2600),
    AGGRESSIVE("aggressive", "aggressive", 150, 2100);

    companion object {
        fun fromId(id: String?): AutocorrectMode = entries.find { it.id == id } ?: BALANCED
    }
}

enum class CandidateBarMode(val label: String) {
    OFF("off"),
    SEPARATE("separate"),
    INLINE("inline"),
    DYNAMIC("dynamic")
}

enum class OneHandedMode(val id: String, val label: String) {
    OFF("off", "off"),
    LEFT("left", "left"),
    RIGHT("right", "right");

    companion object {
        fun fromId(id: String?): OneHandedMode = entries.find { it.id == id } ?: OFF
    }
}

enum class SplitKeyboardMode(val id: String, val label: String) {
    OFF("off", "off"),
    AUTO("auto", "auto (wide)"),
    ON("on", "always");

    companion object {
        fun fromId(id: String?): SplitKeyboardMode = entries.find { it.id == id } ?: AUTO
    }
}

enum class SpacebarLongPressAction(val id: String, val label: String) {
    CURSOR("cursor", "cursor"),
    SPLIT_KEYBOARD("split", "split"),
    FLOATING_MODE("floating", "floating"),
    SWITCH_LANGUAGE("language", "language"),
    NONE("none", "off");

    companion object {
        fun fromId(id: String?): SpacebarLongPressAction = entries.find { it.id == id } ?: CURSOR
    }
}

enum class IncognitoMode(val label: String) {
    AUTO("auto"),
    ALWAYS_ON("always on"),
    ALWAYS_OFF("always off")
}

enum class AnimationPreset(val label: String) {
    OFF("off"),
    BALANCED("balanced"),
    FLUID("fluid"),
    CUSTOM("custom")
}

enum class SymEnterAnim(val label: String) {
    NONE("off"),
    WAVE("wave"),
    SLIDE_UP("slide"),
    SCALE("scale"),
    FADE("fade")
}

enum class SymReturnAnim(val label: String) {
    NONE("off"),
    WAVE("wave"),
    SLIDE_DOWN("slide"),
    SCALE("scale"),
    FADE("fade")
}

enum class SymSwitchAnim(val label: String) {
    NONE("off"),
    WAVE("wave"),
    SLIDE("slide"),
    SCALE("scale"),
    FADE("fade")
}

enum class PanelAnim(val label: String) {
    NONE("off"),
    WAVE("wave"),
    SLIDE_UP("slide"),
    SCALE("scale"),
    FADE("fade")
}

enum class ClipDeleteAnim(val label: String) {
    NONE("off"),
    FLY_RIGHT("fly right"),
    SHRINK_FADE("shrink"),
    SLIDE_LEFT("slide left")
}

enum class KeyPreviewAnim(val label: String) {
    NONE("off"),
    POP("pop"),
    FADE("fade")
}

enum class QuickPopupAnim(val label: String) {
    NONE("off"),
    POP("pop"),
    FADE("fade"),
    SLIDE_UP("slide")
}

enum class ScrollAnim(val label: String) {
    NONE("off"),
    FADE("fade"),
    SCALE("scale"),
    SLIDE("slide"),
    WAVE("wave")
}

enum class TopBarButton(val id: String, val label: String) {
    EMOJI("EMOJI", "emoji"),
    CLIPBOARD("CLIPBOARD", "clipboard"),
    SELECT_ALL("SELECT_ALL", "select all"),
    COPY("COPY", "copy"),
    PASTE("PASTE", "paste"),
    CUT("CUT", "cut"),
    UNDO("UNDO", "undo"),
    FLOATING("FLOATING", "floating"),
    SPLIT("SPLIT", "split")
}

enum class TopBarSecondaryAction(val id: String, val label: String) {
    NONE("NONE", "off"),
    CUT("CUT", "cut"),
    COPY("COPY", "copy"),
    PASTE("PASTE", "paste"),
    UNDO("UNDO", "undo"),
    REDO("REDO", "redo"),
    SELECT_ALL("SELECT_ALL", "select all"),
    SELECT_WORD("SELECT_WORD", "select word"),
    EMOJI("EMOJI", "emoji"),
    CLIPBOARD("CLIPBOARD", "clipboard"),
    HIDE_KEYBOARD("HIDE_KEYBOARD", "hide")
}

@Immutable
data class TextSnippet(
    val id: String,
    val trigger: String,
    val expansion: String,
    val requireSpace: Boolean = false
)

@Immutable
data class CustomThemeSpec(
    val id: String,
    val name: String,
    val trayColorHex: String,
    val keyColorHex: String,
    val funcKeyColorHex: String,
    val textColorHex: String,
    val accentColorHex: String
)

enum class CardBorderMode(val id: String, val label: String) {
    GLASS_RIM("glass_rim", "Glass Rim"),
    BORDERLESS("borderless", "Borderless");

    companion object {
        fun fromId(id: String?): CardBorderMode = entries.firstOrNull { it.id == id } ?: GLASS_RIM
    }
}

enum class BottomBackdropType(val id: String, val label: String) {
    NONE("none", "Default"),
    COLOR("color", "Color"),
    IMAGE("image", "Photo"),
    VIDEO("video", "Video / GIF");

    companion object {
        fun fromId(id: String?): BottomBackdropType = entries.firstOrNull { it.id == id } ?: NONE
    }
}

@Immutable
data class KeyboardConfig(
    val themeMode: ThemeMode = ThemeMode.IOS_26_GLASS,
    val themeBrightnessMode: ThemeBrightnessMode = ThemeBrightnessMode.AUTO,
    val activeCustomThemeId: String = "custom_default",
    val customThemes: List<CustomThemeSpec> = listOf(
        CustomThemeSpec(
            id = "custom_default",
            name = "graphite",
            trayColorHex = "#1C1C1E",
            keyColorHex = "#3A3A3A",
            funcKeyColorHex = "#2C2C2E",
            textColorHex = "#FFFFFF",
            accentColorHex = "#0A84FF"
        )
    ),

    val cornerRadiusDp: Float = 7.5f,
    val funcCornerRadiusDp: Float = 11.0f,
    val topBarCornerRadiusDp: Float = 12.0f,
    val horizontalGapDp: Float = 5.5f,
    val verticalGapDp: Float = 6.0f,
    val keyHeightDp: Float = 36.0f,
    val sidePaddingDp: Float = 2.5f,
    val bottomPaddingDp: Float = 46.2f,
    val topPaddingDp: Float = 46.2f,
    val showKeyShadow: Boolean = true,
    val showKeyBorder: Boolean = false,

    val topCornerRadiusDp: Float = 24.8f,
    val glassSpecularRim: Boolean = true,

    val showTopBar: Boolean = true,
    val topBarButtons: List<String> = listOf("EMOJI", "CLIPBOARD", "SELECT_ALL", "COPY", "PASTE"),

    val bottomRowOrder: List<String> = listOf("123", "COMMA", "SPACE", "PERIOD", "ENTER"),
    val symKeyWeight: Float = 1.4f,
    val spaceWeight: Float = 4.3f,
    val enterWeight: Float = 1.65f,
    val punctWeight: Float = 0.9f,

    val keyTextSizeSp: Float = 24.5f,
    val showKeyPopup: Boolean = false,

    val enabledLanguages: List<String> = listOf("en", "ru"),
    val activeLanguage: String = "en",
    val spacebarSwipeLang: Boolean = true,
    val showSpacebarLabel: Boolean = true,
    val showGlobeKey: Boolean = false,
    val showEmojiKey: Boolean = false,
    val showNumberRow: Boolean = false,
    val autoCap: Boolean = false,
    val doubleSpacePeriod: Boolean = false,
    val autocorrectEnabled: Boolean = true,
    val autocorrectMode: AutocorrectMode = AutocorrectMode.BALANCED,
    val smartTapMode: SmartTapMode = SmartTapMode.BALANCED,
    val candidateBarMode: CandidateBarMode = CandidateBarMode.OFF,

    val recentEmojis: List<String> = listOf("😂", "❤️", "🔥", "👍", "😭", "🙏", "✨", "🥰"),

    val instantKeyCommit: Boolean = false,
    val hapticEnabled: Boolean = true,
    val hapticStrength: Int = 3,

    val sym1Row1: String = "1 2 3 4 5 6 7 8 9 0",
    val sym1Row2: String = "- / : ; ( ) @ & $",
    val sym1Row3: String = "* \" ' . , ! ?",
    val sym2Row1: String = "[ ] { } # % ^ * + =",
    val sym2Row2: String = "_ \\ | ~ < > € £ ₽ •",
    val sym2Row3: String = "` √ π ÷ × ¶ ∆ °",

    val quickSymbolPopupEnabled: Boolean = true,
    val quickSymbolPopupChars: String = "* \" ` **",
    val quickSymbolPopupDelayMs: Int = 80,
    val altCharPopupDelayMs: Int = 250,

    val textExpanderEnabled: Boolean = true,
    val textSnippets: List<TextSnippet> = emptyList(),

    val appleEmojiFontEnabled: Boolean = true,
    val disabledExtendedDicts: Set<String> = emptySet(),

    val animPreset: AnimationPreset = AnimationPreset.CUSTOM,
    val symEnterAnim: SymEnterAnim = SymEnterAnim.NONE,
    val symReturnAnim: SymReturnAnim = SymReturnAnim.NONE,
    val symSwitchAnim: SymSwitchAnim = SymSwitchAnim.NONE,
    val emojiPanelAnim: PanelAnim = PanelAnim.WAVE,
    val clipboardPanelAnim: PanelAnim = PanelAnim.WAVE,
    val clipboardDeleteAnim: ClipDeleteAnim = ClipDeleteAnim.FLY_RIGHT,
    val keyPreviewAnim: KeyPreviewAnim = KeyPreviewAnim.NONE,
    val quickSymbolPopupAnim: QuickPopupAnim = QuickPopupAnim.POP,
    val emojiScrollAnim: ScrollAnim = ScrollAnim.NONE,
    val clipboardScrollAnim: ScrollAnim = ScrollAnim.NONE,
    val incognitoMode: IncognitoMode = IncognitoMode.AUTO,
    val wordBlacklist: Set<String> = emptySet(),
    val spacebarCursorControl: Boolean = true,
    val sensitiveOneTimePaste: Boolean = true,
    val swipeDownToHide: Boolean = true,
    val backspaceSwipeDelete: Boolean = true,
    val smartPunctuation: Boolean = false,
    val topBarLongPressActions: Map<String, String> = DEFAULT_TOP_BAR_LONG_PRESS,
    val keyFlicksEnabled: Boolean = false,
    val showKeyHints: Boolean = false,
    val oneHandedMode: OneHandedMode = OneHandedMode.OFF,
    val splitKeyboardMode: SplitKeyboardMode = SplitKeyboardMode.AUTO,
    val showSoftOnHardwareKeyboard: Boolean = false,
    val bilingualSuggestionsEnabled: Boolean = true,
    val inlineAutofillEnabled: Boolean = true,
    val cardBorderMode: CardBorderMode = CardBorderMode.GLASS_RIM,
    val cardBorderWidthDp: Float = 1.0f,
    val bottomStripEnabled: Boolean = true,
    val bottomBackdropType: BottomBackdropType = BottomBackdropType.NONE,
    val bottomBackdropColorArgb: Long = 0xFF10131AL,
    val bottomBackdropPath: String = "",
    val topStripEnabled: Boolean = false,
    val topBackdropType: BottomBackdropType = BottomBackdropType.NONE,
    val topBackdropColorArgb: Long = 0xFF10131AL,
    val topBackdropPath: String = "",
    val appLanguage: String = AppLocaleManager.SYSTEM_CODE,
    val smoothVideoLoop: Boolean = true,
    val frostedBlurEnabled: Boolean = false,
    val frostedBlurRadiusDp: Float = 28f,
    val frostedBlurOpacity: Float = 0.58f,
    val frostedBlurAutoFallback: Boolean = true,
    val floatingModeEnabled: Boolean = false,
    val floatingOffsetX: Float = 0f,
    val floatingOffsetY: Float = 24f,
    val floatingWidthFraction: Float = 0.86f,
    val spacebarLongPressAction: SpacebarLongPressAction = SpacebarLongPressAction.CURSOR
) {
    companion object {
        val DEFAULT_TOP_BAR_LONG_PRESS: Map<String, String> = mapOf(
            "EMOJI" to TopBarSecondaryAction.NONE.id,
            "CLIPBOARD" to TopBarSecondaryAction.PASTE.id,
            "SELECT_ALL" to TopBarSecondaryAction.SELECT_WORD.id,
            "COPY" to TopBarSecondaryAction.CUT.id,
            "PASTE" to TopBarSecondaryAction.CLIPBOARD.id,
            "CUT" to TopBarSecondaryAction.COPY.id,
            "UNDO" to TopBarSecondaryAction.REDO.id
        )
    }
}

class SettingsRepository(private val context: Context) {

    @Volatile
    private var cachedSnippets: Pair<String, List<TextSnippet>>? = null

    @Volatile
    private var cachedCustomThemes: Pair<String, List<CustomThemeSpec>>? = null

    @Volatile
    private var cachedBlacklist: Pair<String, Set<String>>? = null

    @Volatile
    private var cachedLongPressActions: Pair<String, Map<String, String>>? = null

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
        val APP_LANGUAGE = stringPreferencesKey("app_language")
        val SMOOTH_VIDEO_LOOP = booleanPreferencesKey("smooth_video_loop")
        val FROSTED_BLUR_ENABLED = booleanPreferencesKey("frosted_blur_enabled")
        val FROSTED_BLUR_RADIUS = floatPreferencesKey("frosted_blur_radius")
        val FROSTED_BLUR_OPACITY = floatPreferencesKey("frosted_blur_opacity")
        val FROSTED_BLUR_AUTO_FALLBACK = booleanPreferencesKey("frosted_blur_auto_fallback")
        val FLOATING_MODE_ENABLED = booleanPreferencesKey("floating_mode_enabled")
        val FLOATING_OFFSET_X = floatPreferencesKey("floating_offset_x")
        val FLOATING_OFFSET_Y = floatPreferencesKey("floating_offset_y")
        val FLOATING_WIDTH_FRACTION = floatPreferencesKey("floating_width_fraction")
        val SPACEBAR_LONG_PRESS = stringPreferencesKey("spacebar_long_press")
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
                ?.let(::parseCustomThemes)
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
                textSnippets = prefs[Keys.TEXT_SNIPPETS_JSON]?.let(::parseSnippets) ?: default.textSnippets,
                appleEmojiFontEnabled = prefs[Keys.APPLE_EMOJI_ENABLED] ?: default.appleEmojiFontEnabled,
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
                wordBlacklist = prefs[Keys.WORD_BLACKLIST_JSON]?.let(::parseBlacklist) ?: default.wordBlacklist,
                spacebarCursorControl = prefs[Keys.SPACEBAR_CURSOR] ?: default.spacebarCursorControl,
                sensitiveOneTimePaste = prefs[Keys.SENSITIVE_ONE_TIME_PASTE] ?: default.sensitiveOneTimePaste,
                swipeDownToHide = prefs[Keys.SWIPE_DOWN_HIDE] ?: default.swipeDownToHide,
                backspaceSwipeDelete = prefs[Keys.BACKSPACE_SWIPE_DEL] ?: default.backspaceSwipeDelete,
                smartPunctuation = prefs[Keys.SMART_PUNCTUATION] ?: default.smartPunctuation,
                topBarLongPressActions = prefs[Keys.TOP_BAR_LONG_PRESS_JSON]?.let(::parseLongPressActions) ?: default.topBarLongPressActions,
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
                appLanguage = prefs[Keys.APP_LANGUAGE] ?: default.appLanguage,
                smoothVideoLoop = prefs[Keys.SMOOTH_VIDEO_LOOP] ?: default.smoothVideoLoop,
                frostedBlurEnabled = prefs[Keys.FROSTED_BLUR_ENABLED] ?: default.frostedBlurEnabled,
                frostedBlurRadiusDp = (prefs[Keys.FROSTED_BLUR_RADIUS] ?: default.frostedBlurRadiusDp).coerceIn(8f, 48f),
                frostedBlurOpacity = (prefs[Keys.FROSTED_BLUR_OPACITY] ?: default.frostedBlurOpacity).coerceIn(0.25f, 0.85f),
                frostedBlurAutoFallback = prefs[Keys.FROSTED_BLUR_AUTO_FALLBACK] ?: default.frostedBlurAutoFallback,
                floatingModeEnabled = prefs[Keys.FLOATING_MODE_ENABLED] ?: default.floatingModeEnabled,
                floatingOffsetX = (prefs[Keys.FLOATING_OFFSET_X] ?: default.floatingOffsetX).coerceIn(-300f, 300f),
                floatingOffsetY = (prefs[Keys.FLOATING_OFFSET_Y] ?: default.floatingOffsetY).coerceIn(0f, 360f),
                floatingWidthFraction = (prefs[Keys.FLOATING_WIDTH_FRACTION] ?: default.floatingWidthFraction).coerceIn(0.72f, 0.96f),
                spacebarLongPressAction = prefs[Keys.SPACEBAR_LONG_PRESS]?.let { SpacebarLongPressAction.fromId(it) }
                    ?: if (prefs[Keys.SPACEBAR_CURSOR] == false) SpacebarLongPressAction.NONE else default.spacebarLongPressAction
            )
        }
        .distinctUntilChanged()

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
        val existing = prefs[Keys.CUSTOM_THEMES_JSON]?.let(::parseCustomThemes)?.toMutableList()
            ?: KeyboardConfig().customThemes.toMutableList()
        val idx = existing.indexOfFirst { it.id == spec.id }
        if (idx >= 0) existing[idx] = spec else existing.add(spec)
        prefs[Keys.CUSTOM_THEMES_JSON] = serializeCustomThemes(existing)
        prefs[Keys.ACTIVE_CUSTOM_ID] = spec.id
        prefs[Keys.THEME_MODE] = ThemeMode.CUSTOM.name
    }

    suspend fun selectCustomTheme(id: String) = context.keyboardDataStore.edit {
        it[Keys.ACTIVE_CUSTOM_ID] = id
        it[Keys.THEME_MODE] = ThemeMode.CUSTOM.name
    }

    suspend fun deleteCustomTheme(id: String) = context.keyboardDataStore.edit { prefs ->
        val existing = prefs[Keys.CUSTOM_THEMES_JSON]?.let(::parseCustomThemes)?.toMutableList() ?: return@edit
        if (existing.size <= 1) return@edit
        existing.removeAll { it.id == id }
        prefs[Keys.CUSTOM_THEMES_JSON] = serializeCustomThemes(existing)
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
            "frostedBlurRadius" -> prefs[Keys.FROSTED_BLUR_RADIUS] = value.coerceIn(8f, 48f)
            "frostedBlurOpacity" -> prefs[Keys.FROSTED_BLUR_OPACITY] = value.coerceIn(0.25f, 0.85f)
            "floatingWidthFraction" -> prefs[Keys.FLOATING_WIDTH_FRACTION] = value.coerceIn(0.72f, 0.96f)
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
            "frostedBlur" -> prefs[Keys.FROSTED_BLUR_ENABLED] = value
            "frostedBlurFallback" -> prefs[Keys.FROSTED_BLUR_AUTO_FALLBACK] = value
            "floatingMode" -> prefs[Keys.FLOATING_MODE_ENABLED] = value
            "bottomStripEnabled" -> prefs[Keys.BOTTOM_STRIP_ENABLED] = value
        }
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
            prefs[Keys.FLOATING_OFFSET_X] = offsetX.coerceIn(-300f, 300f)
            prefs[Keys.FLOATING_OFFSET_Y] = offsetY.coerceIn(0f, 360f)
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

    suspend fun setSmoothVideoLoop(enabled: Boolean) {
        context.keyboardDataStore.edit { it[Keys.SMOOTH_VIDEO_LOOP] = enabled }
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
        val cur = prefs[Keys.WORD_BLACKLIST_JSON]?.let(::parseBlacklist)?.toMutableSet() ?: mutableSetOf()
        if (cur.add(cleaned)) {
            prefs[Keys.WORD_BLACKLIST_JSON] = serializeBlacklist(cur)
        }
    }

    suspend fun removeBlacklistedWord(word: String) = context.keyboardDataStore.edit { prefs ->
        val cleaned = word.trim().lowercase()
        val cur = prefs[Keys.WORD_BLACKLIST_JSON]?.let(::parseBlacklist)?.toMutableSet() ?: return@edit
        if (cur.remove(cleaned)) {
            prefs[Keys.WORD_BLACKLIST_JSON] = serializeBlacklist(cur)
        }
    }

    suspend fun clearBlacklist() = context.keyboardDataStore.edit { prefs ->
        prefs.remove(Keys.WORD_BLACKLIST_JSON)
    }

    suspend fun setTopBarLongPressAction(buttonId: String, actionId: String) = context.keyboardDataStore.edit { prefs ->
        val cur = (prefs[Keys.TOP_BAR_LONG_PRESS_JSON]?.let(::parseLongPressActions)
            ?: KeyboardConfig.DEFAULT_TOP_BAR_LONG_PRESS).toMutableMap()
        cur[buttonId] = actionId
        prefs[Keys.TOP_BAR_LONG_PRESS_JSON] = serializeLongPressActions(cur)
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

    suspend fun resetIosDefaults() = context.keyboardDataStore.edit { prefs ->
        prefs[Keys.THEME_MODE] = ThemeMode.IOS_CLASSIC.name
        prefs[Keys.CORNER_RADIUS] = 6.0f
        prefs[Keys.FUNC_CORNER_RADIUS] = 6.0f
        prefs[Keys.TOP_BAR_CORNER_RADIUS] = 6.0f
        prefs[Keys.H_GAP] = 3.5f
        prefs[Keys.V_GAP] = 6.0f
        prefs[Keys.KEY_HEIGHT] = 47.0f
        prefs[Keys.SIDE_PAD] = 2.5f
        prefs[Keys.BOTTOM_PAD] = 36.0f
        prefs[Keys.TOP_PAD] = 36.0f
        prefs[Keys.BOTTOM_ORDER] = "123,COMMA,SPACE,PERIOD,ENTER"
        prefs[Keys.SYM_WEIGHT] = 1.4f
        prefs[Keys.SPACE_WEIGHT] = 4.3f
        prefs[Keys.ENTER_WEIGHT] = 1.65f
        prefs[Keys.PUNCT_WEIGHT] = 0.9f
        prefs[Keys.SHOW_SHADOW] = true
        prefs[Keys.SHOW_BORDER] = false
        prefs[Keys.TOP_CORNER_RADIUS] = 0.0f
        prefs[Keys.GLASS_SPECULAR_RIM] = false
        prefs[Keys.TEXT_SIZE] = 24.5f
        prefs[Keys.SHOW_POPUP] = true
        prefs[Keys.SHOW_NUM_ROW] = false
        prefs[Keys.SHOW_SPACE_LABEL] = true
        prefs[Keys.SHOW_GLOBE] = false
        prefs[Keys.SHOW_EMOJI] = false
        prefs[Keys.SHOW_TOP_BAR] = true
        prefs[Keys.TOP_BAR_BUTTONS] = "EMOJI,CLIPBOARD,SELECT_ALL,COPY,PASTE"
    }

    suspend fun saveTextSnippet(snippet: TextSnippet) = context.keyboardDataStore.edit { prefs ->
        val list = prefs[Keys.TEXT_SNIPPETS_JSON]?.let(::parseSnippets)?.toMutableList() ?: mutableListOf()
        val idx = list.indexOfFirst { it.id == snippet.id }
        if (idx >= 0) list[idx] = snippet else list.add(snippet)
        prefs[Keys.TEXT_SNIPPETS_JSON] = serializeSnippets(list)
    }

    suspend fun deleteTextSnippet(id: String) = context.keyboardDataStore.edit { prefs ->
        val list = prefs[Keys.TEXT_SNIPPETS_JSON]?.let(::parseSnippets)?.toMutableList() ?: return@edit
        list.removeAll { it.id == id }
        prefs[Keys.TEXT_SNIPPETS_JSON] = serializeSnippets(list)
    }

    suspend fun setAppleEmojiFontEnabled(enabled: Boolean) = context.keyboardDataStore.edit {
        it[Keys.APPLE_EMOJI_ENABLED] = enabled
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

    private fun parseSnippets(raw: String): List<TextSnippet> {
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
                    add(TextSnippet(id = id, trigger = trigger, expansion = expansion, requireSpace = o.optBoolean("requireSpace", false)))
                }
            }
        }
        }.getOrDefault(emptyList())
        cachedSnippets = raw to parsed
        return parsed
    }

    private fun serializeSnippets(list: List<TextSnippet>): String {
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

    private fun parseCustomThemes(raw: String): List<CustomThemeSpec> {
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
                if (id.isNotEmpty() && tray.isNotEmpty() && key.isNotEmpty()) {
                    add(CustomThemeSpec(id = id, name = name, trayColorHex = tray, keyColorHex = key, funcKeyColorHex = func, textColorHex = text, accentColorHex = accent))
                }
            }
        }
        }.getOrDefault(emptyList())
        cachedCustomThemes = raw to parsed
        return parsed
    }

    private fun parseBlacklist(raw: String): Set<String> {
        cachedBlacklist?.let { (cachedRaw, cachedSet) ->
            if (cachedRaw == raw) return cachedSet
        }
        val parsed = runCatching {
            val arr = JSONArray(raw)
            buildSet(arr.length()) {
                for (i in 0 until arr.length()) {
                    val w = arr.optString(i, "").trim().lowercase()
                    if (w.isNotEmpty()) add(w)
                }
            }
        }.getOrDefault(emptySet())
        cachedBlacklist = raw to parsed
        return parsed
    }

    private fun serializeBlacklist(words: Set<String>): String {
        val arr = JSONArray()
        words.forEach { arr.put(it) }
        return arr.toString()
    }

    private fun parseLongPressActions(raw: String): Map<String, String> {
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

    private fun serializeLongPressActions(map: Map<String, String>): String {
        val obj = JSONObject()
        map.forEach { (k, v) -> obj.put(k, v) }
        return obj.toString()
    }

    private fun serializeCustomThemes(list: List<CustomThemeSpec>): String {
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
            })
        }
        return arr.toString()
    }
}
