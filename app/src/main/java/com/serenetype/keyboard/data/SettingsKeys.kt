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
        if (!deFile.exists() && appCtx.isUserStorageUnlocked()) {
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


internal object SettingsKeys {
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
    val GLIDE_TRAIL_COLOR_MODE = stringPreferencesKey("glide_trail_color_mode")
    val GLIDE_TRAIL_CUSTOM_COLOR = longPreferencesKey("glide_trail_custom_color")
    val GLIDE_TRAIL_GRADIENT_START = longPreferencesKey("glide_trail_gradient_start")
    val GLIDE_TRAIL_GRADIENT_END = longPreferencesKey("glide_trail_gradient_end")
    val GLIDE_TRAIL_LINE_SHAPE = stringPreferencesKey("glide_trail_line_shape")
    val GLIDE_TRAIL_FADE_OUT = booleanPreferencesKey("glide_trail_fade_out")
    val GLIDE_TRAIL_TIP_SPARK = booleanPreferencesKey("glide_trail_tip_spark")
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
    val CARD_BORDER_ANIMATED = booleanPreferencesKey("card_border_animated")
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
    val BORDER_GLASS_INTENSITY = floatPreferencesKey("border_glass_intensity")
    val BORDER_GLASS_STRETCH = booleanPreferencesKey("border_glass_stretch")
    val LEGACY_LIQUID_GLASS_TRANSPARENCY = floatPreferencesKey("liquid_glass_transparency")
    val LEGACY_REAL_LIQUID_GLASS = booleanPreferencesKey("real_liquid_glass")
    val BOTTOM_SIDE_BUTTONS_ENABLED = booleanPreferencesKey("bottom_side_buttons_enabled")
    val BOTTOM_LEFT_BUTTON_ACTION = stringPreferencesKey("bottom_left_button_action")
    val BOTTOM_RIGHT_BUTTON_ACTION = stringPreferencesKey("bottom_right_button_action")
    val BOTTOM_SIDE_BAR_HEIGHT = floatPreferencesKey("bottom_side_bar_height")
    val BOTTOM_SIDE_TOP_GAP = floatPreferencesKey("bottom_side_top_gap")
    val BOTTOM_SIDE_BOTTOM_PAD = floatPreferencesKey("bottom_side_bottom_pad")
    val BOTTOM_SIDE_HORIZONTAL_PAD = floatPreferencesKey("bottom_side_horizontal_pad")
    val BOTTOM_SIDE_BTN_WIDTH = floatPreferencesKey("bottom_side_btn_width")
    val BOTTOM_SIDE_BTN_HEIGHT = floatPreferencesKey("bottom_side_btn_height")
    val BOTTOM_SIDE_ICON_SIZE = floatPreferencesKey("bottom_side_icon_size")
    val BOTTOM_SIDE_CORNER_RADIUS = floatPreferencesKey("bottom_side_corner_radius")
    val BOTTOM_SIDE_OPACITY = floatPreferencesKey("bottom_side_opacity")
    val BOTTOM_SIDE_PRESS_SCALE = floatPreferencesKey("bottom_side_press_scale")
    val BOTTOM_SIDE_PRESS_GLOW = booleanPreferencesKey("bottom_side_press_glow")
    val BOTTOM_SIDE_FOLLOW_BOTTOM_PAD = booleanPreferencesKey("bottom_side_follow_bottom_pad")
    val VOICE_INPUT_SOURCE = stringPreferencesKey("voice_input_source")
    val VOICE_DICTATION_STYLE = stringPreferencesKey("voice_dictation_style")
    val VOICE_VAD_SILENCE_MS = intPreferencesKey("voice_vad_silence_ms")
    val VOICE_AUTO_PUNCTUATION = booleanPreferencesKey("voice_auto_punctuation")
    val VOICE_STREAMING_PREVIEW = booleanPreferencesKey("voice_streaming_preview")
    val VOICE_AUTO_STOP_ON_SILENCE = booleanPreferencesKey("voice_auto_stop_on_silence")
    val ACTIVE_VOICE_MODEL_ID = stringPreferencesKey("active_voice_model_id")
    val APP_LANGUAGE = stringPreferencesKey("app_language")
    val SMOOTH_VIDEO_LOOP = booleanPreferencesKey("smooth_video_loop")
    val FLOATING_MODE_ENABLED = booleanPreferencesKey("floating_mode_enabled")
    val FLOATING_OFFSET_X = floatPreferencesKey("floating_offset_x")
    val FLOATING_OFFSET_Y = floatPreferencesKey("floating_offset_y")
    val FLOATING_WIDTH_FRACTION = floatPreferencesKey("floating_width_fraction")
    val SPACEBAR_LONG_PRESS = stringPreferencesKey("spacebar_long_press")
    val SNOWFALL_ENABLED = booleanPreferencesKey("snowfall_enabled")
    val SNOWFALL_PARTICLE_THEME = stringPreferencesKey("snowfall_particle_theme")
    val SNOWFALL_LAYER = stringPreferencesKey("snowfall_layer")
    val SNOWFALL_DIRECTION = floatPreferencesKey("snowfall_direction")
    val SNOWFALL_SPEED = floatPreferencesKey("snowfall_speed")
    val KEY_TAP_EFFECT_ENABLED = booleanPreferencesKey("key_tap_effect_enabled")
    val KEY_TAP_EFFECT_STYLE = stringPreferencesKey("key_tap_effect_style")
    val KEY_TAP_EFFECT_COLOR_MODE = stringPreferencesKey("key_tap_effect_color_mode")
    val KEY_TAP_EFFECT_CUSTOM_COLOR = longPreferencesKey("key_tap_effect_custom_color")
    val KEY_TAP_EFFECT_GRADIENT_START = longPreferencesKey("key_tap_effect_gradient_start")
    val KEY_TAP_EFFECT_GRADIENT_END = longPreferencesKey("key_tap_effect_gradient_end")
    val KEY_TAP_EFFECT_ON_BACKDROP = booleanPreferencesKey("key_tap_effect_on_backdrop")
    val KEY_TAP_EFFECT_INTENSITY = floatPreferencesKey("key_tap_effect_intensity")
    val KEY_TAP_EFFECT_DURATION_MS = intPreferencesKey("key_tap_effect_duration_ms")
    val RENDER_QUALITY_MODE = stringPreferencesKey("render_quality_mode")
    val TRANSLATE_PROVIDER_ID = stringPreferencesKey("translate_provider_id")
    val TRANSLATE_SOURCE_LANG = stringPreferencesKey("translate_source_lang")
    val TRANSLATE_TARGET_LANG = stringPreferencesKey("translate_target_lang")
    val TRANSLATE_DONE_ANIM = stringPreferencesKey("translate_done_anim")
    val TRANSLATE_WAIT_ANIM = stringPreferencesKey("translate_wait_anim")
    val TRANSLATE_DONE_HOLD_MS = intPreferencesKey("translate_done_hold_ms")
    val COPY_PASTE_ANIM_STYLE = stringPreferencesKey("copy_paste_anim_style")
    val ENTER_QUICK_ACTIONS_ENABLED = booleanPreferencesKey("enter_quick_actions_enabled")
    val ENTER_QUICK_ACTIONS_DELAY_MS = intPreferencesKey("enter_quick_actions_delay_ms")
    val ENTER_QUICK_ACTIONS = stringPreferencesKey("enter_quick_actions")
    val HAS_SEEN_INTRO = booleanPreferencesKey("has_seen_intro")
}

