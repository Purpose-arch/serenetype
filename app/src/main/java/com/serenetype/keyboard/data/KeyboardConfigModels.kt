package com.serenetype.keyboard.data

import com.serenetype.keyboard.BuildConfig

import androidx.compose.runtime.Immutable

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

enum class StylePreset(val id: String) {
    MINIMAL("minimal"),
    IOS_26_GLASS("ios26_glass"),
    CLASSIC("classic"),
    COMPACT("compact")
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
    LIGHT("light", "light", 1100, 2900),
    BALANCED("balanced", "balanced", 520, 2150),
    AGGRESSIVE("aggressive", "aggressive", 150, 1700);

    companion object {
        fun fromId(id: String?): AutocorrectMode = entries.find { it.id == id } ?: BALANCED
    }
}

enum class BottomSideButtonAction(val id: String) {
    EMOJI("emoji"),
    LANGUAGE("language"),
    VOICE("voice"),
    CLIPBOARD("clipboard"),
    SELECT_ALL("select_all"),
    COPY("copy"),
    PASTE("paste"),
    CUT("cut"),
    UNDO("undo"),
    REDO("redo"),
    FLOATING("floating"),
    SPLIT("split"),
    ONE_HANDED("one_handed"),
    TEXT_EDIT("text_edit"),
    SEARCH_PASTE("search_paste"),
    TRANSLATE("translate"),
    HIDE_KEYBOARD("hide_keyboard"),
    SETTINGS("settings"),
    OFF("off");

    companion object {
        fun fromId(id: String?): BottomSideButtonAction = entries.find { it.id == id } ?: OFF
    }
}

enum class VoiceInputSource(val id: String) {
    WHISPER_LOCAL("whisper_local"),
    FUTO_VOICE("futo_voice"),
    WHISPER_IME("whisper_ime"),
    SYSTEM("system");

    companion object {
        fun fromId(id: String?): VoiceInputSource = entries.find { it.id == id } ?: WHISPER_LOCAL
    }
}

enum class VoiceDictationStyle(val id: String) {
    IOS_18_KEYBOARD("ios_18_keyboard"),
    IOS_15_WAVEFORM("ios_15_waveform");

    companion object {
        fun fromId(id: String?): VoiceDictationStyle = entries.find { it.id == id } ?: IOS_18_KEYBOARD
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
    ONE_HANDED("one_handed", "one-handed"),
    SWITCH_LANGUAGE("language", "language"),
    VOICE_INPUT("voice_input", "voice"),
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

enum class GlideTrailStyle {
    LINE,
    PARTICLES,
}

enum class GlideTrailColorMode(val id: String) {
    ACCENT("accent"),
    CUSTOM_COLOR("custom_color"),
    CUSTOM_GRADIENT("custom_gradient"),
    IRIDESCENT("iridescent");

    companion object {
        fun fromId(id: String?): GlideTrailColorMode = entries.firstOrNull { it.id == id } ?: ACCENT
    }
}

enum class GlideTrailLineShape(val id: String) {
    NEON("neon"),
    COMET("comet"),
    DASHED("dashed");

    companion object {
        fun fromId(id: String?): GlideTrailLineShape = entries.firstOrNull { it.id == id } ?: NEON
    }
}

enum class AmbientParticleTheme(val id: String) {
    SNOW("snow"),
    SAKURA("sakura"),
    SPARKS("sparks"),
    STARS("stars");

    companion object {
        fun fromId(id: String?): AmbientParticleTheme = entries.firstOrNull { it.id == id } ?: SNOW
    }
}

enum class GlideParticleBehavior {
    FALL,
    SCATTER,
    FLOAT,
    BURST,
}

@Immutable
data class GlideTrailSymbol(
    val symbol: String,
    val sizeSp: Float = 16f,
)

fun splitGraphemeClusters(input: String): List<String> {
    if (input.isEmpty()) return emptyList()
    val it = java.text.BreakIterator.getCharacterInstance()
    it.setText(input)
    val result = ArrayList<String>(input.length)
    var start = it.first()
    var end = it.next()
    while (end != java.text.BreakIterator.DONE) {
        val cluster = input.substring(start, end)
        if (!cluster.isBlank()) {
            result.add(cluster)
        }
        start = end
        end = it.next()
    }
    return result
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
    REDO("REDO", "redo"),
    FLOATING("FLOATING", "floating"),
    SPLIT("SPLIT", "split"),
    ONE_HANDED("ONE_HANDED", "one-handed"),
    TEXT_EDIT("TEXT_EDIT", "cursor"),
    TRANSLATE("TRANSLATE", "translate"),
    VOICE("VOICE", "voice")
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
    val accentColorHex: String,
    val topActionColorHex: String = ""
)

enum class CardBorderMode(val id: String, val label: String) {
    GLASS_RIM("glass_rim", "glass rim"),
    BORDERLESS("borderless", "borderless");

    companion object {
        fun fromId(id: String?): CardBorderMode = entries.firstOrNull { it.id == id } ?: GLASS_RIM
    }
}

enum class BottomBackdropType(val id: String, val label: String) {
    NONE("none", "default"),
    COLOR("color", "color"),
    IMAGE("image", "photo"),
    VIDEO("video", "video / gif");

    companion object {
        fun fromId(id: String?): BottomBackdropType = entries.firstOrNull { it.id == id } ?: NONE
    }
}

enum class SnowLayerMode(val id: String, val label: String) {
    BACKGROUND("background", "background"),
    FOREGROUND("foreground", "foreground"),
    BOTH("both", "all planes");

    companion object {
        fun fromId(id: String?): SnowLayerMode = entries.firstOrNull { it.id == id } ?: BOTH
    }
}

enum class KeyTapEffectStyle(val id: String) {
    RIPPLE("ripple"),
    GLOW("glow"),
    LIQUID("liquid"),
    PARTICLES("particles");

    companion object {
        fun fromId(id: String?): KeyTapEffectStyle = entries.firstOrNull { it.id == id } ?: RIPPLE
    }
}

enum class KeyTapEffectColorMode(val id: String) {
    ACCENT("accent"),
    ICE("ice"),
    PRISM("prism"),
    IRIDESCENT("iridescent"),
    CUSTOM_COLOR("custom_color"),
    CUSTOM_GRADIENT("custom_gradient");

    companion object {
        fun fromId(id: String?): KeyTapEffectColorMode = entries.firstOrNull { it.id == id } ?: ACCENT
    }
}


enum class TranslateDoneAnim(val id: String) {
    GLASS_SWEEP("glass_sweep"),
    PRISM_WAVE("prism_wave"),
    INK_RESOLVE("ink_resolve"),
    CAPSULE_UNDO("capsule_undo"),
    GLYPH_MORPH("glyph_morph"),
    SCAN_BEAM("scan_beam"),
    NONE("none");

    companion object {
        fun fromId(id: String?): TranslateDoneAnim = entries.firstOrNull { it.id == id } ?: GLASS_SWEEP
    }
}

enum class TranslateWaitAnim(val id: String) {
    SHIMMER("shimmer"),
    ORBITAL_RING("orbital_ring"),
    NONE("none");

    companion object {
        fun fromId(id: String?): TranslateWaitAnim = entries.firstOrNull { it.id == id } ?: SHIMMER
    }
}

enum class CopyPasteAnimStyle(val id: String) {
    LIQUID_GLASS("liquid_glass"),
    MINIMAL("minimal"),
    NONE("none");

    companion object {
        fun fromId(id: String?): CopyPasteAnimStyle = entries.firstOrNull { it.id == id } ?: LIQUID_GLASS
    }
}

enum class RenderQualityMode(val id: String) {
    AUTO("auto"),
    HIGH("high"),
    BALANCED("balanced"),
    ECO("eco");

    companion object {
        fun fromId(id: String?): RenderQualityMode = entries.firstOrNull { it.id == id } ?: AUTO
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
    val glideTypingEnabled: Boolean = BuildConfig.HAS_BUNDLED_GLIDE,
    val glideTrailEnabled: Boolean = true,
    val glideTrailStyle: GlideTrailStyle = GlideTrailStyle.LINE,
    val glideTrailColorMode: GlideTrailColorMode = GlideTrailColorMode.ACCENT,
    val glideTrailCustomColorArgb: Long = 0xFF0A84FFL,
    val glideTrailGradientStartArgb: Long = 0xFF0A84FFL,
    val glideTrailGradientEndArgb: Long = 0xFFFF375FL,
    val glideTrailLineShape: GlideTrailLineShape = GlideTrailLineShape.NEON,
    val glideTrailFadeOut: Boolean = true,
    val glideTrailTipSpark: Boolean = true,
    val glideTrailWidthDp: Float = 6.5f,
    val glideTrailSymbols: List<GlideTrailSymbol> = DEFAULT_GLIDE_TRAIL_SYMBOLS,
    val glideParticleCount: Int = 18,
    val glideParticleBehavior: GlideParticleBehavior = GlideParticleBehavior.SCATTER,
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

    val appleEmojiFontEnabled: Boolean = BuildConfig.HAS_BUNDLED_APPLE_EMOJI,
    val neuralT9Enabled: Boolean = BuildConfig.HAS_BUNDLED_NEURAL_MODEL,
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
    val cardBorderAnimated: Boolean = false,
    val bottomStripEnabled: Boolean = true,
    val bottomBackdropType: BottomBackdropType = BottomBackdropType.NONE,
    val bottomBackdropColorArgb: Long = 0xFF10131AL,
    val bottomBackdropPath: String = "",
    val topStripEnabled: Boolean = false,
    val topBackdropType: BottomBackdropType = BottomBackdropType.NONE,
    val topBackdropColorArgb: Long = 0xFF10131AL,
    val topBackdropPath: String = "",
    val cardBackdropType: BottomBackdropType = BottomBackdropType.NONE,
    val cardBackdropColorArgb: Long = 0xFF10131AL,
    val cardBackdropPath: String = "",
    val cardBackdropDimAlpha: Float = 0.28f,
    val cardBackdropBlurDp: Float = 0f,
    val keyOpacity: Float = 1.0f,
    val borderGlassStretchEnabled: Boolean = false,
    val borderGlassIntensity: Float = 0.75f,
    val bottomSideButtonsEnabled: Boolean = true,
    val bottomLeftButtonAction: BottomSideButtonAction = BottomSideButtonAction.EMOJI,
    val bottomRightButtonAction: BottomSideButtonAction = BottomSideButtonAction.VOICE,
    val bottomSideBarHeightDp: Float = 38f,
    val bottomSideTopGapDp: Float = 0f,
    val bottomSideBottomPaddingDp: Float = 4f,
    val bottomSideHorizontalPaddingDp: Float = 10f,
    val bottomSideButtonWidthDp: Float = 42f,
    val bottomSideButtonHeightDp: Float = 32f,
    val bottomSideIconSizeDp: Float = 19f,
    val bottomSideCornerRadiusDp: Float = 16f,
    val bottomSideOpacity: Float = 0.72f,
    val bottomSidePressScale: Float = 0.90f,
    val bottomSidePressGlowEnabled: Boolean = true,
    val bottomSideFollowBottomPad: Boolean = false,
    val voiceInputSource: VoiceInputSource = VoiceInputSource.WHISPER_LOCAL,
    val voiceDictationStyle: VoiceDictationStyle = VoiceDictationStyle.IOS_18_KEYBOARD,
    val voiceVadSilenceMs: Int = 800,
    val voiceAutoPunctuation: Boolean = true,
    val voiceStreamingPreview: Boolean = true,
    val voiceAutoStopOnSilence: Boolean = true,
    val activeVoiceModelId: String = "",
    val appLanguage: String = AppLocaleManager.SYSTEM_CODE,
    val smoothVideoLoop: Boolean = true,
    val floatingModeEnabled: Boolean = false,
    val floatingOffsetX: Float = 0f,
    val floatingOffsetY: Float = 24f,
    val floatingWidthFraction: Float = 0.80f,
    val spacebarLongPressAction: SpacebarLongPressAction = SpacebarLongPressAction.CURSOR,
    val snowfallEnabled: Boolean = false,
    val snowfallParticleTheme: AmbientParticleTheme = AmbientParticleTheme.SNOW,
    val snowfallLayer: SnowLayerMode = SnowLayerMode.BOTH,
    val snowfallDirectionDeg: Float = 12f,
    val snowfallSpeed: Float = 1.0f,
    val keyTapEffectEnabled: Boolean = false,
    val keyTapEffectStyle: KeyTapEffectStyle = KeyTapEffectStyle.RIPPLE,
    val keyTapEffectColorMode: KeyTapEffectColorMode = KeyTapEffectColorMode.ACCENT,
    val keyTapEffectCustomColorArgb: Long = 0xFF0A84FFL,
    val keyTapEffectGradientStartArgb: Long = 0xFF0A84FFL,
    val keyTapEffectGradientEndArgb: Long = 0xFFFF375FL,
    val keyTapEffectOnBackdrop: Boolean = true,
    val keyTapEffectIntensity: Float = 0.72f,
    val keyTapEffectDurationMs: Int = 700,
    val renderQualityMode: RenderQualityMode = RenderQualityMode.AUTO,
    val translateProviderId: String = "yandex",
    val translateSourceLang: String = "auto",
    val translateTargetLang: String = "en",
    val translateDoneAnim: TranslateDoneAnim = TranslateDoneAnim.GLASS_SWEEP,
    val translateWaitAnim: TranslateWaitAnim = TranslateWaitAnim.SHIMMER,
    val translateDoneHoldMs: Int = 1200,
    val copyPasteAnimStyle: CopyPasteAnimStyle = CopyPasteAnimStyle.LIQUID_GLASS,
    val enterQuickActionsEnabled: Boolean = true,
    val enterQuickActionsDelayMs: Int = 240,
    val enterQuickActions: List<String> = DEFAULT_ENTER_QUICK_ACTIONS,
    val hasSeenIntro: Boolean = false
) {
    companion object {
        val DEFAULT_ENTER_QUICK_ACTIONS: List<String> = listOf(
            "TRANSLATE", "CLIPBOARD", "COPY", "PASTE", "SELECT_ALL", "TEXT_EDIT",
        )
        val DEFAULT_GLIDE_TRAIL_SYMBOLS: List<GlideTrailSymbol> = listOf(
            GlideTrailSymbol("✨", 16f),
            GlideTrailSymbol("•", 13f),
        )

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
