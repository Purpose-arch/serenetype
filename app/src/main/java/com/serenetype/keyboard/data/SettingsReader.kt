package com.serenetype.keyboard.data

import androidx.datastore.preferences.core.Preferences

internal object SettingsDefaults {
    val DEFAULT_CONFIG = KeyboardConfig()
    val VALID_TOP_BAR_IDS = TopBarButton.entries.map { it.id }.toSet()
    val VALID_BOTTOM_IDS = setOf("123", "COMMA", "SPACE", "PERIOD", "ENTER", "GLOBE", "EMOJI")
    val REQUIRED_BOTTOM_IDS = setOf("123", "SPACE", "ENTER")
    val DEFAULT_RECENT_EMOJIS_STR = DEFAULT_CONFIG.recentEmojis.joinToString("|")
    val DEFAULT_BOTTOM_ORDER_STR = DEFAULT_CONFIG.bottomRowOrder.joinToString(",")
    val DEFAULT_TOP_BAR_STR = DEFAULT_CONFIG.topBarButtons.joinToString(",")
}

internal fun Preferences.toKeyboardConfig(
    serializers: SettingsSerializers,
    default: KeyboardConfig = SettingsDefaults.DEFAULT_CONFIG
): KeyboardConfig {
    val prefs = this
    val DEFAULT_RECENT_EMOJIS_STR = SettingsDefaults.DEFAULT_RECENT_EMOJIS_STR
    val DEFAULT_BOTTOM_ORDER_STR = SettingsDefaults.DEFAULT_BOTTOM_ORDER_STR
    val DEFAULT_TOP_BAR_STR = SettingsDefaults.DEFAULT_TOP_BAR_STR
    val VALID_TOP_BAR_IDS = SettingsDefaults.VALID_TOP_BAR_IDS
    val VALID_BOTTOM_IDS = SettingsDefaults.VALID_BOTTOM_IDS
    val REQUIRED_BOTTOM_IDS = SettingsDefaults.REQUIRED_BOTTOM_IDS
    val themeMode = runCatching {
        ThemeMode.valueOf(prefs[SettingsKeys.THEME_MODE] ?: default.themeMode.name)
    }.getOrDefault(default.themeMode)
    val themeBrightnessMode = ThemeBrightnessMode.fromId(prefs[SettingsKeys.THEME_BRIGHTNESS_MODE])

    val langs = prefs[SettingsKeys.ENABLED_LANGS]
        ?.split(",")
        ?.map { it.trim() }
        ?.filter { it in KeyboardLayouts.languages }
        ?.takeIf { it.isNotEmpty() }
        ?: default.enabledLanguages

    val activeLang = prefs[SettingsKeys.ACTIVE_LANG]?.takeIf { it in langs } ?: langs.first()

    val topButtons = prefs[SettingsKeys.TOP_BAR_BUTTONS]
        ?.split(",")
        ?.map { it.trim() }
        ?.filter { it in VALID_TOP_BAR_IDS }
        ?.distinct()
        ?: default.topBarButtons

    val bottomOrder = prefs[SettingsKeys.BOTTOM_ORDER]
        ?.split(",")
        ?.map { it.trim() }
        ?.filter { it in VALID_BOTTOM_IDS }
        ?.distinct()
        ?.takeIf { it.containsAll(REQUIRED_BOTTOM_IDS) }
        ?: default.bottomRowOrder

    val customThemes = prefs[SettingsKeys.CUSTOM_THEMES_JSON]
        ?.let(serializers::parseCustomThemes)
        ?.takeIf { it.isNotEmpty() }
        ?: default.customThemes

    return KeyboardConfig(
        themeMode = themeMode,
        themeBrightnessMode = themeBrightnessMode,
        activeCustomThemeId = prefs[SettingsKeys.ACTIVE_CUSTOM_ID] ?: default.activeCustomThemeId,
        customThemes = customThemes,
        cornerRadiusDp = (prefs[SettingsKeys.CORNER_RADIUS] ?: default.cornerRadiusDp).coerceIn(0f, 20f),
        funcCornerRadiusDp = (prefs[SettingsKeys.FUNC_CORNER_RADIUS] ?: default.funcCornerRadiusDp).coerceIn(0f, 20f),
        topBarCornerRadiusDp = (prefs[SettingsKeys.TOP_BAR_CORNER_RADIUS] ?: default.topBarCornerRadiusDp).coerceIn(0f, 20f),
        horizontalGapDp = (prefs[SettingsKeys.H_GAP] ?: default.horizontalGapDp).coerceIn(1f, 8f),
        verticalGapDp = (prefs[SettingsKeys.V_GAP] ?: default.verticalGapDp).coerceIn(2f, 14f),
        keyHeightDp = (prefs[SettingsKeys.KEY_HEIGHT] ?: default.keyHeightDp).coerceIn(36f, 62f),
        sidePaddingDp = (prefs[SettingsKeys.SIDE_PAD] ?: default.sidePaddingDp).coerceIn(0f, 24f),
        bottomPaddingDp = (prefs[SettingsKeys.BOTTOM_PAD] ?: default.bottomPaddingDp).coerceIn(2f, 102f),
        topPaddingDp = (prefs[SettingsKeys.TOP_PAD] ?: prefs[SettingsKeys.BOTTOM_PAD] ?: default.topPaddingDp).coerceIn(2f, 102f),
        showKeyShadow = prefs[SettingsKeys.SHOW_SHADOW] ?: default.showKeyShadow,
        showKeyBorder = prefs[SettingsKeys.SHOW_BORDER] ?: default.showKeyBorder,
        topCornerRadiusDp = (prefs[SettingsKeys.TOP_CORNER_RADIUS] ?: default.topCornerRadiusDp).coerceIn(0f, 32f),
        glassSpecularRim = prefs[SettingsKeys.GLASS_SPECULAR_RIM] ?: default.glassSpecularRim,
        showTopBar = prefs[SettingsKeys.SHOW_TOP_BAR] ?: default.showTopBar,
        topBarButtons = topButtons,
        bottomRowOrder = bottomOrder,
        symKeyWeight = (prefs[SettingsKeys.SYM_WEIGHT] ?: default.symKeyWeight).coerceIn(0.9f, 2.2f),
        spaceWeight = (prefs[SettingsKeys.SPACE_WEIGHT] ?: default.spaceWeight).coerceIn(2.4f, 6.5f),
        enterWeight = (prefs[SettingsKeys.ENTER_WEIGHT] ?: default.enterWeight).coerceIn(1.1f, 2.6f),
        punctWeight = (prefs[SettingsKeys.PUNCT_WEIGHT] ?: default.punctWeight).coerceIn(0.6f, 1.5f),
        keyTextSizeSp = (prefs[SettingsKeys.TEXT_SIZE] ?: default.keyTextSizeSp).coerceIn(16f, 30f),
        showKeyPopup = prefs[SettingsKeys.SHOW_POPUP] ?: default.showKeyPopup,
        enabledLanguages = langs,
        activeLanguage = activeLang,
        spacebarSwipeLang = prefs[SettingsKeys.SPACE_SWIPE] ?: default.spacebarSwipeLang,
        showSpacebarLabel = prefs[SettingsKeys.SHOW_SPACE_LABEL] ?: default.showSpacebarLabel,
        showGlobeKey = prefs[SettingsKeys.SHOW_GLOBE] ?: default.showGlobeKey,
        showEmojiKey = prefs[SettingsKeys.SHOW_EMOJI] ?: default.showEmojiKey,
        showNumberRow = prefs[SettingsKeys.SHOW_NUM_ROW] ?: default.showNumberRow,
        autoCap = prefs[SettingsKeys.AUTO_CAP] ?: default.autoCap,
        doubleSpacePeriod = prefs[SettingsKeys.DOUBLE_SPACE_DOT] ?: default.doubleSpacePeriod,
        autocorrectEnabled = prefs[SettingsKeys.AUTOCORRECT] ?: default.autocorrectEnabled,
        glideTypingEnabled = prefs[SettingsKeys.GLIDE_TYPING] ?: default.glideTypingEnabled,
        glideTrailEnabled = prefs[SettingsKeys.GLIDE_TRAIL_ENABLED] ?: default.glideTrailEnabled,
        glideTrailStyle = runCatching {
            GlideTrailStyle.valueOf(prefs[SettingsKeys.GLIDE_TRAIL_STYLE] ?: default.glideTrailStyle.name)
        }.getOrDefault(default.glideTrailStyle),
        glideTrailColorMode = GlideTrailColorMode.fromId(prefs[SettingsKeys.GLIDE_TRAIL_COLOR_MODE]),
        glideTrailCustomColorArgb = prefs[SettingsKeys.GLIDE_TRAIL_CUSTOM_COLOR] ?: default.glideTrailCustomColorArgb,
        glideTrailGradientStartArgb = prefs[SettingsKeys.GLIDE_TRAIL_GRADIENT_START] ?: default.glideTrailGradientStartArgb,
        glideTrailGradientEndArgb = prefs[SettingsKeys.GLIDE_TRAIL_GRADIENT_END] ?: default.glideTrailGradientEndArgb,
        glideTrailLineShape = GlideTrailLineShape.fromId(prefs[SettingsKeys.GLIDE_TRAIL_LINE_SHAPE]),
        glideTrailFadeOut = prefs[SettingsKeys.GLIDE_TRAIL_FADE_OUT] ?: default.glideTrailFadeOut,
        glideTrailTipSpark = prefs[SettingsKeys.GLIDE_TRAIL_TIP_SPARK] ?: default.glideTrailTipSpark,
        glideTrailWidthDp = (prefs[SettingsKeys.GLIDE_TRAIL_WIDTH] ?: default.glideTrailWidthDp).coerceIn(2.5f, 14f),
        glideTrailSymbols = decodeGlideTrailSymbols(prefs[SettingsKeys.GLIDE_TRAIL_SYMBOLS]) ?: default.glideTrailSymbols,
        glideParticleCount = (prefs[SettingsKeys.GLIDE_PARTICLE_COUNT] ?: default.glideParticleCount).coerceIn(6, 48),
        glideParticleBehavior = runCatching {
            GlideParticleBehavior.valueOf(prefs[SettingsKeys.GLIDE_PARTICLE_BEHAVIOR] ?: default.glideParticleBehavior.name)
        }.getOrDefault(default.glideParticleBehavior),
        autocorrectMode = AutocorrectMode.fromId(prefs[SettingsKeys.AUTOCORRECT_MODE] ?: default.autocorrectMode.id),
        smartTapMode = runCatching {
            SmartTapMode.valueOf(prefs[SettingsKeys.SMART_TAP_MODE] ?: default.smartTapMode.name)
        }.getOrDefault(default.smartTapMode),
        candidateBarMode = runCatching {
            CandidateBarMode.valueOf(prefs[SettingsKeys.CANDIDATE_BAR_MODE] ?: default.candidateBarMode.name)
        }.getOrDefault(default.candidateBarMode),
        recentEmojis = default.recentEmojis,
        instantKeyCommit = prefs[SettingsKeys.INSTANT_KEY_COMMIT] ?: default.instantKeyCommit,
        hapticEnabled = prefs[SettingsKeys.HAPTIC_ENABLED] ?: default.hapticEnabled,
        hapticStrength = (prefs[SettingsKeys.HAPTIC_STRENGTH] ?: default.hapticStrength).coerceIn(1, 3),
        sym1Row1 = prefs[SettingsKeys.SYM1_ROW1]?.takeIf { it.isNotBlank() } ?: default.sym1Row1,
        sym1Row2 = prefs[SettingsKeys.SYM1_ROW2]?.takeIf { it.isNotBlank() } ?: default.sym1Row2,
        sym1Row3 = prefs[SettingsKeys.SYM1_ROW3]?.takeIf { it.isNotBlank() } ?: default.sym1Row3,
        sym2Row1 = prefs[SettingsKeys.SYM2_ROW1]?.takeIf { it.isNotBlank() } ?: default.sym2Row1,
        sym2Row2 = prefs[SettingsKeys.SYM2_ROW2]?.takeIf { it.isNotBlank() } ?: default.sym2Row2,
        sym2Row3 = prefs[SettingsKeys.SYM2_ROW3]?.takeIf { it.isNotBlank() } ?: default.sym2Row3,
        quickSymbolPopupEnabled = prefs[SettingsKeys.QUICK_SYM_ENABLED] ?: default.quickSymbolPopupEnabled,
        quickSymbolPopupChars = prefs[SettingsKeys.QUICK_SYM_CHARS]?.takeIf { it.isNotBlank() } ?: default.quickSymbolPopupChars,
        quickSymbolPopupDelayMs = (prefs[SettingsKeys.QUICK_SYM_DELAY] ?: default.quickSymbolPopupDelayMs).coerceIn(80, 500),
        altCharPopupDelayMs = (prefs[SettingsKeys.ALT_CHAR_DELAY] ?: default.altCharPopupDelayMs).coerceIn(80, 600),
        textExpanderEnabled = prefs[SettingsKeys.TEXT_EXPANDER_ENABLED] ?: default.textExpanderEnabled,
        textSnippets = prefs[SettingsKeys.TEXT_SNIPPETS_JSON]?.let(serializers::parseSnippets) ?: default.textSnippets,
        appleEmojiFontEnabled = prefs[SettingsKeys.APPLE_EMOJI_ENABLED] ?: default.appleEmojiFontEnabled,
        neuralT9Enabled = prefs[SettingsKeys.NEURAL_T9_ENABLED] ?: default.neuralT9Enabled,
        disabledExtendedDicts = prefs[SettingsKeys.DISABLED_EXT_DICTS]
            ?.split(",")?.map { it.trim() }?.filter { it.isNotEmpty() }?.toSet()
            ?: default.disabledExtendedDicts,
        animPreset = runCatching { AnimationPreset.valueOf(prefs[SettingsKeys.ANIM_PRESET] ?: default.animPreset.name) }.getOrDefault(default.animPreset),
        symEnterAnim = runCatching { SymEnterAnim.valueOf(prefs[SettingsKeys.SYM_ENTER_ANIM] ?: default.symEnterAnim.name) }.getOrDefault(default.symEnterAnim),
        symReturnAnim = runCatching { SymReturnAnim.valueOf(prefs[SettingsKeys.SYM_RETURN_ANIM] ?: default.symReturnAnim.name) }.getOrDefault(default.symReturnAnim),
        symSwitchAnim = runCatching { SymSwitchAnim.valueOf(prefs[SettingsKeys.SYM_SWITCH_ANIM] ?: default.symSwitchAnim.name) }.getOrDefault(default.symSwitchAnim),
        emojiPanelAnim = runCatching { PanelAnim.valueOf(prefs[SettingsKeys.EMOJI_PANEL_ANIM] ?: default.emojiPanelAnim.name) }.getOrDefault(default.emojiPanelAnim),
        clipboardPanelAnim = runCatching { PanelAnim.valueOf(prefs[SettingsKeys.CLIPBOARD_PANEL_ANIM] ?: default.clipboardPanelAnim.name) }.getOrDefault(default.clipboardPanelAnim),
        clipboardDeleteAnim = runCatching { ClipDeleteAnim.valueOf(prefs[SettingsKeys.CLIPBOARD_DELETE_ANIM] ?: default.clipboardDeleteAnim.name) }.getOrDefault(default.clipboardDeleteAnim),
        keyPreviewAnim = runCatching { KeyPreviewAnim.valueOf(prefs[SettingsKeys.KEY_PREVIEW_ANIM] ?: default.keyPreviewAnim.name) }.getOrDefault(default.keyPreviewAnim),
        quickSymbolPopupAnim = runCatching { QuickPopupAnim.valueOf(prefs[SettingsKeys.QUICK_POPUP_ANIM] ?: default.quickSymbolPopupAnim.name) }.getOrDefault(default.quickSymbolPopupAnim),
        emojiScrollAnim = runCatching { ScrollAnim.valueOf(prefs[SettingsKeys.EMOJI_SCROLL_ANIM] ?: default.emojiScrollAnim.name) }.getOrDefault(default.emojiScrollAnim),
        clipboardScrollAnim = runCatching { ScrollAnim.valueOf(prefs[SettingsKeys.CLIPBOARD_SCROLL_ANIM] ?: default.clipboardScrollAnim.name) }.getOrDefault(default.clipboardScrollAnim),
        incognitoMode = runCatching { IncognitoMode.valueOf(prefs[SettingsKeys.INCOGNITO_MODE] ?: default.incognitoMode.name) }.getOrDefault(default.incognitoMode),
        wordBlacklist = prefs[SettingsKeys.WORD_BLACKLIST_JSON]?.let(serializers::parseBlacklist) ?: default.wordBlacklist,
        spacebarCursorControl = prefs[SettingsKeys.SPACEBAR_CURSOR] ?: default.spacebarCursorControl,
        sensitiveOneTimePaste = prefs[SettingsKeys.SENSITIVE_ONE_TIME_PASTE] ?: default.sensitiveOneTimePaste,
        swipeDownToHide = prefs[SettingsKeys.SWIPE_DOWN_HIDE] ?: default.swipeDownToHide,
        backspaceSwipeDelete = prefs[SettingsKeys.BACKSPACE_SWIPE_DEL] ?: default.backspaceSwipeDelete,
        smartPunctuation = prefs[SettingsKeys.SMART_PUNCTUATION] ?: default.smartPunctuation,
        topBarLongPressActions = prefs[SettingsKeys.TOP_BAR_LONG_PRESS_JSON]?.let(serializers::parseLongPressActions) ?: default.topBarLongPressActions,
        keyFlicksEnabled = prefs[SettingsKeys.KEY_FLICKS] ?: default.keyFlicksEnabled,
        showKeyHints = prefs[SettingsKeys.SHOW_KEY_HINTS] ?: default.showKeyHints,
        oneHandedMode = OneHandedMode.fromId(prefs[SettingsKeys.ONE_HANDED_MODE] ?: default.oneHandedMode.id),
        splitKeyboardMode = SplitKeyboardMode.fromId(prefs[SettingsKeys.SPLIT_KEYBOARD_MODE] ?: default.splitKeyboardMode.id),
        showSoftOnHardwareKeyboard = prefs[SettingsKeys.SHOW_SOFT_ON_HW_KEYBOARD] ?: default.showSoftOnHardwareKeyboard,
        bilingualSuggestionsEnabled = prefs[SettingsKeys.BILINGUAL_SUGGESTIONS] ?: default.bilingualSuggestionsEnabled,
        inlineAutofillEnabled = prefs[SettingsKeys.INLINE_AUTOFILL] ?: default.inlineAutofillEnabled,
        cardBorderMode = CardBorderMode.fromId(prefs[SettingsKeys.CARD_BORDER_MODE] ?: default.cardBorderMode.id),
        cardBorderWidthDp = (prefs[SettingsKeys.CARD_BORDER_WIDTH] ?: default.cardBorderWidthDp).coerceIn(0.5f, 3.0f),
        cardBorderAnimated = prefs[SettingsKeys.CARD_BORDER_ANIMATED] ?: default.cardBorderAnimated,
        bottomStripEnabled = prefs[SettingsKeys.BOTTOM_STRIP_ENABLED] ?: default.bottomStripEnabled,
        bottomBackdropType = BottomBackdropType.fromId(prefs[SettingsKeys.BOTTOM_BACKDROP_TYPE] ?: default.bottomBackdropType.id),
        bottomBackdropColorArgb = prefs[SettingsKeys.BOTTOM_BACKDROP_COLOR] ?: default.bottomBackdropColorArgb,
        bottomBackdropPath = prefs[SettingsKeys.BOTTOM_BACKDROP_PATH] ?: default.bottomBackdropPath,
        topStripEnabled = prefs[SettingsKeys.TOP_STRIP_ENABLED] ?: default.topStripEnabled,
        topBackdropType = BottomBackdropType.fromId(prefs[SettingsKeys.TOP_BACKDROP_TYPE] ?: default.topBackdropType.id),
        topBackdropColorArgb = prefs[SettingsKeys.TOP_BACKDROP_COLOR] ?: default.topBackdropColorArgb,
        topBackdropPath = prefs[SettingsKeys.TOP_BACKDROP_PATH] ?: default.topBackdropPath,
        cardBackdropType = BottomBackdropType.fromId(prefs[SettingsKeys.CARD_BACKDROP_TYPE] ?: default.cardBackdropType.id),
        cardBackdropColorArgb = prefs[SettingsKeys.CARD_BACKDROP_COLOR] ?: default.cardBackdropColorArgb,
        cardBackdropPath = prefs[SettingsKeys.CARD_BACKDROP_PATH] ?: default.cardBackdropPath,
        cardBackdropDimAlpha = (prefs[SettingsKeys.CARD_BACKDROP_DIM] ?: default.cardBackdropDimAlpha).coerceIn(0f, 0.85f),
        cardBackdropBlurDp = (prefs[SettingsKeys.CARD_BACKDROP_BLUR] ?: default.cardBackdropBlurDp).coerceIn(0f, 24f),
        keyOpacity = (prefs[SettingsKeys.KEY_OPACITY] ?: default.keyOpacity).coerceIn(0.12f, 1.0f),
        borderGlassStretchEnabled = prefs[SettingsKeys.BORDER_GLASS_STRETCH]
            ?: prefs[SettingsKeys.LEGACY_REAL_LIQUID_GLASS]
            ?: default.borderGlassStretchEnabled,
        borderGlassIntensity = (
            prefs[SettingsKeys.BORDER_GLASS_INTENSITY]
                ?: prefs[SettingsKeys.LEGACY_LIQUID_GLASS_TRANSPARENCY]
                ?: default.borderGlassIntensity
        ).coerceIn(0f, 1f),
        bottomSideButtonsEnabled = prefs[SettingsKeys.BOTTOM_SIDE_BUTTONS_ENABLED] ?: default.bottomSideButtonsEnabled,
        bottomLeftButtonAction = prefs[SettingsKeys.BOTTOM_LEFT_BUTTON_ACTION]
            ?.let { BottomSideButtonAction.fromId(it) }
            ?: default.bottomLeftButtonAction,
        bottomRightButtonAction = prefs[SettingsKeys.BOTTOM_RIGHT_BUTTON_ACTION]
            ?.let { BottomSideButtonAction.fromId(it) }
            ?: default.bottomRightButtonAction,
        bottomSideBarHeightDp = (prefs[SettingsKeys.BOTTOM_SIDE_BAR_HEIGHT] ?: default.bottomSideBarHeightDp).coerceIn(26f, 64f),
        bottomSideTopGapDp = (prefs[SettingsKeys.BOTTOM_SIDE_TOP_GAP] ?: default.bottomSideTopGapDp).coerceIn(0f, 24f),
        bottomSideBottomPaddingDp = (prefs[SettingsKeys.BOTTOM_SIDE_BOTTOM_PAD] ?: default.bottomSideBottomPaddingDp).coerceIn(0f, 48f),
        bottomSideHorizontalPaddingDp = (prefs[SettingsKeys.BOTTOM_SIDE_HORIZONTAL_PAD] ?: default.bottomSideHorizontalPaddingDp).coerceIn(0f, 32f),
        bottomSideButtonWidthDp = (prefs[SettingsKeys.BOTTOM_SIDE_BTN_WIDTH] ?: default.bottomSideButtonWidthDp).coerceIn(28f, 68f),
        bottomSideButtonHeightDp = (prefs[SettingsKeys.BOTTOM_SIDE_BTN_HEIGHT] ?: default.bottomSideButtonHeightDp).coerceIn(24f, 52f),
        bottomSideIconSizeDp = (prefs[SettingsKeys.BOTTOM_SIDE_ICON_SIZE] ?: default.bottomSideIconSizeDp).coerceIn(14f, 28f),
        bottomSideCornerRadiusDp = (prefs[SettingsKeys.BOTTOM_SIDE_CORNER_RADIUS] ?: default.bottomSideCornerRadiusDp).coerceIn(4f, 28f),
        bottomSideOpacity = (prefs[SettingsKeys.BOTTOM_SIDE_OPACITY] ?: default.bottomSideOpacity).coerceIn(0.15f, 1.0f),
        bottomSidePressScale = (prefs[SettingsKeys.BOTTOM_SIDE_PRESS_SCALE] ?: default.bottomSidePressScale).coerceIn(0.78f, 1.12f),
        bottomSidePressGlowEnabled = prefs[SettingsKeys.BOTTOM_SIDE_PRESS_GLOW] ?: default.bottomSidePressGlowEnabled,
        bottomSideFollowBottomPad = prefs[SettingsKeys.BOTTOM_SIDE_FOLLOW_BOTTOM_PAD] ?: default.bottomSideFollowBottomPad,
        voiceInputSource = VoiceInputSource.fromId(prefs[SettingsKeys.VOICE_INPUT_SOURCE]),
        voiceDictationStyle = VoiceDictationStyle.fromId(prefs[SettingsKeys.VOICE_DICTATION_STYLE]),
        voiceVadSilenceMs = (prefs[SettingsKeys.VOICE_VAD_SILENCE_MS] ?: default.voiceVadSilenceMs).coerceIn(500, 1200),
        voiceAutoPunctuation = prefs[SettingsKeys.VOICE_AUTO_PUNCTUATION] ?: default.voiceAutoPunctuation,
        voiceStreamingPreview = prefs[SettingsKeys.VOICE_STREAMING_PREVIEW] ?: default.voiceStreamingPreview,
        voiceAutoStopOnSilence = prefs[SettingsKeys.VOICE_AUTO_STOP_ON_SILENCE] ?: default.voiceAutoStopOnSilence,
        activeVoiceModelId = prefs[SettingsKeys.ACTIVE_VOICE_MODEL_ID] ?: default.activeVoiceModelId,
        appLanguage = prefs[SettingsKeys.APP_LANGUAGE] ?: default.appLanguage,
        smoothVideoLoop = prefs[SettingsKeys.SMOOTH_VIDEO_LOOP] ?: default.smoothVideoLoop,
        floatingModeEnabled = prefs[SettingsKeys.FLOATING_MODE_ENABLED] ?: default.floatingModeEnabled,
        floatingOffsetX = (prefs[SettingsKeys.FLOATING_OFFSET_X] ?: default.floatingOffsetX).coerceIn(-500f, 500f),
        floatingOffsetY = (prefs[SettingsKeys.FLOATING_OFFSET_Y] ?: default.floatingOffsetY).coerceIn(0f, 700f),
        floatingWidthFraction = (prefs[SettingsKeys.FLOATING_WIDTH_FRACTION] ?: default.floatingWidthFraction).coerceIn(0.68f, 0.94f),
        spacebarLongPressAction = prefs[SettingsKeys.SPACEBAR_LONG_PRESS]?.let { SpacebarLongPressAction.fromId(it) }
            ?: if (prefs[SettingsKeys.SPACEBAR_CURSOR] == false) SpacebarLongPressAction.NONE else default.spacebarLongPressAction,
        snowfallEnabled = prefs[SettingsKeys.SNOWFALL_ENABLED] ?: default.snowfallEnabled,
        snowfallParticleTheme = AmbientParticleTheme.fromId(prefs[SettingsKeys.SNOWFALL_PARTICLE_THEME]),
        snowfallLayer = SnowLayerMode.fromId(prefs[SettingsKeys.SNOWFALL_LAYER]),
        snowfallDirectionDeg = (prefs[SettingsKeys.SNOWFALL_DIRECTION] ?: default.snowfallDirectionDeg).coerceIn(-45f, 45f),
        snowfallSpeed = (prefs[SettingsKeys.SNOWFALL_SPEED] ?: default.snowfallSpeed).coerceIn(0.3f, 2.5f),
        keyTapEffectEnabled = prefs[SettingsKeys.KEY_TAP_EFFECT_ENABLED] ?: default.keyTapEffectEnabled,
        keyTapEffectStyle = KeyTapEffectStyle.fromId(prefs[SettingsKeys.KEY_TAP_EFFECT_STYLE]),
        keyTapEffectColorMode = KeyTapEffectColorMode.fromId(prefs[SettingsKeys.KEY_TAP_EFFECT_COLOR_MODE]),
        keyTapEffectCustomColorArgb = prefs[SettingsKeys.KEY_TAP_EFFECT_CUSTOM_COLOR] ?: default.keyTapEffectCustomColorArgb,
        keyTapEffectGradientStartArgb = prefs[SettingsKeys.KEY_TAP_EFFECT_GRADIENT_START] ?: default.keyTapEffectGradientStartArgb,
        keyTapEffectGradientEndArgb = prefs[SettingsKeys.KEY_TAP_EFFECT_GRADIENT_END] ?: default.keyTapEffectGradientEndArgb,
        keyTapEffectOnBackdrop = prefs[SettingsKeys.KEY_TAP_EFFECT_ON_BACKDROP] ?: default.keyTapEffectOnBackdrop,
        keyTapEffectIntensity = (prefs[SettingsKeys.KEY_TAP_EFFECT_INTENSITY] ?: default.keyTapEffectIntensity).coerceIn(0.25f, 1.0f),
        keyTapEffectDurationMs = (prefs[SettingsKeys.KEY_TAP_EFFECT_DURATION_MS] ?: default.keyTapEffectDurationMs).coerceIn(200, 2500),
        renderQualityMode = RenderQualityMode.fromId(prefs[SettingsKeys.RENDER_QUALITY_MODE]),
        translateProviderId = prefs[SettingsKeys.TRANSLATE_PROVIDER_ID]?.takeIf { it.isNotBlank() } ?: default.translateProviderId,
        translateSourceLang = prefs[SettingsKeys.TRANSLATE_SOURCE_LANG]?.takeIf { it.isNotBlank() } ?: default.translateSourceLang,
        translateTargetLang = prefs[SettingsKeys.TRANSLATE_TARGET_LANG]?.takeIf { it.isNotBlank() } ?: default.translateTargetLang,
        translateDoneAnim = TranslateDoneAnim.fromId(prefs[SettingsKeys.TRANSLATE_DONE_ANIM]),
        translateWaitAnim = TranslateWaitAnim.fromId(prefs[SettingsKeys.TRANSLATE_WAIT_ANIM]),
        translateDoneHoldMs = (prefs[SettingsKeys.TRANSLATE_DONE_HOLD_MS] ?: default.translateDoneHoldMs).coerceIn(400, 3000),
        copyPasteAnimStyle = CopyPasteAnimStyle.fromId(prefs[SettingsKeys.COPY_PASTE_ANIM_STYLE]),
        enterQuickActionsEnabled = prefs[SettingsKeys.ENTER_QUICK_ACTIONS_ENABLED] ?: default.enterQuickActionsEnabled,
        enterQuickActionsDelayMs = (prefs[SettingsKeys.ENTER_QUICK_ACTIONS_DELAY_MS] ?: default.enterQuickActionsDelayMs).coerceIn(160, 450),
        enterQuickActions = prefs[SettingsKeys.ENTER_QUICK_ACTIONS]
            ?.split(",")?.map { it.trim() }?.filter { it in VALID_TOP_BAR_IDS }?.distinct()
            ?.takeIf { it.isNotEmpty() } ?: default.enterQuickActions,
        hasSeenIntro = prefs[SettingsKeys.HAS_SEEN_INTRO] ?: default.hasSeenIntro
    )
}


internal fun encodeGlideTrailSymbols(symbols: List<GlideTrailSymbol>): String {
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

internal fun decodeGlideTrailSymbols(raw: String?): List<GlideTrailSymbol>? {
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
