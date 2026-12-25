package com.serenetype.keyboard.data

import java.util.Locale

import androidx.datastore.preferences.core.edit
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import org.json.JSONArray

suspend fun SettingsRepository.setCardBorderMode(mode: CardBorderMode) {
    appContext.keyboardDataStore.edit { it[SettingsKeys.CARD_BORDER_MODE] = mode.id }
}

suspend fun SettingsRepository.setCardBorderAnimated(animated: Boolean) {
    appContext.keyboardDataStore.edit { it[SettingsKeys.CARD_BORDER_ANIMATED] = animated }
}

suspend fun SettingsRepository.setSnowfallParticleTheme(theme: AmbientParticleTheme) {
    appContext.keyboardDataStore.edit { it[SettingsKeys.SNOWFALL_PARTICLE_THEME] = theme.id }
}

suspend fun SettingsRepository.setBottomBackdrop(type: BottomBackdropType, colorArgb: Long? = null, path: String? = null) {
    appContext.keyboardDataStore.edit { prefs ->
        prefs[SettingsKeys.BOTTOM_BACKDROP_TYPE] = type.id
        if (colorArgb != null) prefs[SettingsKeys.BOTTOM_BACKDROP_COLOR] = colorArgb
        if (path != null) prefs[SettingsKeys.BOTTOM_BACKDROP_PATH] = path
    }
}

suspend fun SettingsRepository.setBottomSideButtonsEnabled(enabled: Boolean) {
    appContext.keyboardDataStore.edit { it[SettingsKeys.BOTTOM_SIDE_BUTTONS_ENABLED] = enabled }
}

suspend fun SettingsRepository.setBottomSideFloat(key: String, value: Float) {
    appContext.keyboardDataStore.edit { prefs ->
        when (key) {
            "barHeight" -> prefs[SettingsKeys.BOTTOM_SIDE_BAR_HEIGHT] = value.coerceIn(26f, 64f)
            "topGap" -> prefs[SettingsKeys.BOTTOM_SIDE_TOP_GAP] = value.coerceIn(0f, 24f)
            "bottomPad" -> prefs[SettingsKeys.BOTTOM_SIDE_BOTTOM_PAD] = value.coerceIn(0f, 48f)
            "horizontalPad" -> prefs[SettingsKeys.BOTTOM_SIDE_HORIZONTAL_PAD] = value.coerceIn(0f, 32f)
            "btnWidth" -> prefs[SettingsKeys.BOTTOM_SIDE_BTN_WIDTH] = value.coerceIn(28f, 68f)
            "btnHeight" -> prefs[SettingsKeys.BOTTOM_SIDE_BTN_HEIGHT] = value.coerceIn(24f, 52f)
            "iconSize" -> prefs[SettingsKeys.BOTTOM_SIDE_ICON_SIZE] = value.coerceIn(14f, 28f)
            "cornerRadius" -> prefs[SettingsKeys.BOTTOM_SIDE_CORNER_RADIUS] = value.coerceIn(4f, 28f)
            "opacity" -> prefs[SettingsKeys.BOTTOM_SIDE_OPACITY] = value.coerceIn(0.15f, 1.0f)
            "pressScale" -> prefs[SettingsKeys.BOTTOM_SIDE_PRESS_SCALE] = value.coerceIn(0.78f, 1.12f)
        }
    }
}

suspend fun SettingsRepository.setBottomSideBool(key: String, value: Boolean) {
    appContext.keyboardDataStore.edit { prefs ->
        when (key) {
            "pressGlow" -> prefs[SettingsKeys.BOTTOM_SIDE_PRESS_GLOW] = value
            "followBottomPad" -> prefs[SettingsKeys.BOTTOM_SIDE_FOLLOW_BOTTOM_PAD] = value
        }
    }
}

suspend fun SettingsRepository.setBottomStripEnabled(enabled: Boolean) {
    appContext.keyboardDataStore.edit { it[SettingsKeys.BOTTOM_STRIP_ENABLED] = enabled }
}

suspend fun SettingsRepository.setTopStripEnabled(enabled: Boolean) {
    appContext.keyboardDataStore.edit { it[SettingsKeys.TOP_STRIP_ENABLED] = enabled }
}

suspend fun SettingsRepository.setTopBackdrop(type: BottomBackdropType, colorArgb: Long? = null, path: String? = null) {
    appContext.keyboardDataStore.edit { prefs ->
        prefs[SettingsKeys.TOP_BACKDROP_TYPE] = type.id
        if (colorArgb != null) prefs[SettingsKeys.TOP_BACKDROP_COLOR] = colorArgb
        if (path != null) prefs[SettingsKeys.TOP_BACKDROP_PATH] = path
    }
}

suspend fun SettingsRepository.setCardBackdrop(type: BottomBackdropType, colorArgb: Long? = null, path: String? = null) {
    appContext.keyboardDataStore.edit { prefs ->
        prefs[SettingsKeys.CARD_BACKDROP_TYPE] = type.id
        if (colorArgb != null) prefs[SettingsKeys.CARD_BACKDROP_COLOR] = colorArgb
        if (path != null) prefs[SettingsKeys.CARD_BACKDROP_PATH] = path
    }
}

suspend fun SettingsRepository.setCardBackdropDimAlpha(alpha: Float) {
    appContext.keyboardDataStore.edit { prefs ->
        prefs[SettingsKeys.CARD_BACKDROP_DIM] = alpha.coerceIn(0f, 0.85f)
    }
}

suspend fun SettingsRepository.setCardBackdropBlurDp(blurDp: Float) {
    appContext.keyboardDataStore.edit { prefs ->
        prefs[SettingsKeys.CARD_BACKDROP_BLUR] = blurDp.coerceIn(0f, 24f)
    }
}

suspend fun SettingsRepository.setKeyOpacity(opacity: Float) {
    appContext.keyboardDataStore.edit { prefs ->
        prefs[SettingsKeys.KEY_OPACITY] = opacity.coerceIn(0.12f, 1.0f)
    }
}

suspend fun SettingsRepository.setBorderGlassStretch(enabled: Boolean) {
    appContext.keyboardDataStore.edit { prefs ->
        prefs[SettingsKeys.BORDER_GLASS_STRETCH] = enabled
        prefs[SettingsKeys.LEGACY_REAL_LIQUID_GLASS] = enabled
    }
}

suspend fun SettingsRepository.setBorderGlassIntensity(intensity: Float) {
    appContext.keyboardDataStore.edit { prefs ->
        val clamped = intensity.coerceIn(0f, 1f)
        prefs[SettingsKeys.BORDER_GLASS_INTENSITY] = clamped
        prefs[SettingsKeys.LEGACY_LIQUID_GLASS_TRANSPARENCY] = clamped
    }
}

suspend fun SettingsRepository.setRenderQualityMode(mode: RenderQualityMode) {
    appContext.keyboardDataStore.edit { prefs ->
        prefs[SettingsKeys.RENDER_QUALITY_MODE] = mode.id
    }
}

suspend fun SettingsRepository.setBottomSideButtonAction(isLeft: Boolean, action: BottomSideButtonAction) {
    appContext.keyboardDataStore.edit { prefs ->
        val key = if (isLeft) SettingsKeys.BOTTOM_LEFT_BUTTON_ACTION else SettingsKeys.BOTTOM_RIGHT_BUTTON_ACTION
        prefs[key] = action.id
    }
}

suspend fun SettingsRepository.setVoiceInputSource(source: VoiceInputSource) {
    appContext.keyboardDataStore.edit { prefs ->
        prefs[SettingsKeys.VOICE_INPUT_SOURCE] = source.id
    }
}

suspend fun SettingsRepository.setVoiceDictationStyle(style: VoiceDictationStyle) {
    appContext.keyboardDataStore.edit { prefs ->
        prefs[SettingsKeys.VOICE_DICTATION_STYLE] = style.id
    }
}

suspend fun SettingsRepository.setVoiceVadSilenceMs(ms: Int) {
    appContext.keyboardDataStore.edit { prefs ->
        prefs[SettingsKeys.VOICE_VAD_SILENCE_MS] = ms.coerceIn(500, 1200)
    }
}

suspend fun SettingsRepository.setVoiceAutoPunctuation(enabled: Boolean) {
    appContext.keyboardDataStore.edit { prefs ->
        prefs[SettingsKeys.VOICE_AUTO_PUNCTUATION] = enabled
    }
}

suspend fun SettingsRepository.setVoiceStreamingPreview(enabled: Boolean) {
    appContext.keyboardDataStore.edit { prefs ->
        prefs[SettingsKeys.VOICE_STREAMING_PREVIEW] = enabled
    }
}

suspend fun SettingsRepository.setVoiceAutoStopOnSilence(enabled: Boolean) {
    appContext.keyboardDataStore.edit { prefs ->
        prefs[SettingsKeys.VOICE_AUTO_STOP_ON_SILENCE] = enabled
    }
}

suspend fun SettingsRepository.setActiveVoiceModelId(modelId: String) {
    appContext.keyboardDataStore.edit { prefs ->
        prefs[SettingsKeys.ACTIVE_VOICE_MODEL_ID] = modelId
    }
}

suspend fun SettingsRepository.setGlideTrailEnabled(enabled: Boolean) {
    appContext.keyboardDataStore.edit { prefs ->
        prefs[SettingsKeys.GLIDE_TRAIL_ENABLED] = enabled
    }
}

suspend fun SettingsRepository.setGlideTrailStyle(style: GlideTrailStyle) {
    appContext.keyboardDataStore.edit { prefs ->
        prefs[SettingsKeys.GLIDE_TRAIL_STYLE] = style.name
    }
}

suspend fun SettingsRepository.setGlideTrailColorMode(mode: GlideTrailColorMode) {
    appContext.keyboardDataStore.edit { prefs ->
        prefs[SettingsKeys.GLIDE_TRAIL_COLOR_MODE] = mode.id
    }
}

suspend fun SettingsRepository.setGlideTrailCustomColor(argb: Long) {
    appContext.keyboardDataStore.edit { prefs ->
        prefs[SettingsKeys.GLIDE_TRAIL_CUSTOM_COLOR] = argb
    }
}

suspend fun SettingsRepository.setGlideTrailGradient(startArgb: Long, endArgb: Long) {
    appContext.keyboardDataStore.edit { prefs ->
        prefs[SettingsKeys.GLIDE_TRAIL_GRADIENT_START] = startArgb
        prefs[SettingsKeys.GLIDE_TRAIL_GRADIENT_END] = endArgb
    }
}

suspend fun SettingsRepository.setGlideTrailLineShape(shape: GlideTrailLineShape) {
    appContext.keyboardDataStore.edit { prefs ->
        prefs[SettingsKeys.GLIDE_TRAIL_LINE_SHAPE] = shape.id
    }
}

suspend fun SettingsRepository.setGlideTrailFadeOut(enabled: Boolean) {
    appContext.keyboardDataStore.edit { prefs ->
        prefs[SettingsKeys.GLIDE_TRAIL_FADE_OUT] = enabled
    }
}

suspend fun SettingsRepository.setGlideTrailTipSpark(enabled: Boolean) {
    appContext.keyboardDataStore.edit { prefs ->
        prefs[SettingsKeys.GLIDE_TRAIL_TIP_SPARK] = enabled
    }
}

suspend fun SettingsRepository.setGlideTrailWidth(widthDp: Float) {
    appContext.keyboardDataStore.edit { prefs ->
        prefs[SettingsKeys.GLIDE_TRAIL_WIDTH] = widthDp.coerceIn(2.5f, 14f)
    }
}

suspend fun SettingsRepository.setGlideTrailSymbols(symbols: List<GlideTrailSymbol>) {
    appContext.keyboardDataStore.edit { prefs ->
        prefs[SettingsKeys.GLIDE_TRAIL_SYMBOLS] = encodeGlideTrailSymbols(symbols)
    }
}

suspend fun SettingsRepository.setGlideParticleCount(count: Int) {
    appContext.keyboardDataStore.edit { prefs ->
        prefs[SettingsKeys.GLIDE_PARTICLE_COUNT] = count.coerceIn(6, 48)
    }
}

suspend fun SettingsRepository.setGlideParticleBehavior(behavior: GlideParticleBehavior) {
    appContext.keyboardDataStore.edit { prefs ->
        prefs[SettingsKeys.GLIDE_PARTICLE_BEHAVIOR] = behavior.name
    }
}

suspend fun SettingsRepository.setSmoothVideoLoop(enabled: Boolean) {
    appContext.keyboardDataStore.edit { it[SettingsKeys.SMOOTH_VIDEO_LOOP] = enabled }
}

suspend fun SettingsRepository.setHasSeenIntro(seen: Boolean) {
    appContext.keyboardDataStore.edit { it[SettingsKeys.HAS_SEEN_INTRO] = seen }
}

suspend fun SettingsRepository.setAppLanguage(code: String) {
    appContext.keyboardDataStore.edit { it[SettingsKeys.APP_LANGUAGE] = code }
}

suspend fun SettingsRepository.setSmartTapMode(mode: SmartTapMode) = appContext.keyboardDataStore.edit {
    it[SettingsKeys.SMART_TAP_MODE] = mode.name
}

suspend fun SettingsRepository.setAutocorrectMode(mode: AutocorrectMode) = appContext.keyboardDataStore.edit {
    it[SettingsKeys.AUTOCORRECT_MODE] = mode.id
}

suspend fun SettingsRepository.setCandidateBarMode(mode: CandidateBarMode) = appContext.keyboardDataStore.edit {
    it[SettingsKeys.CANDIDATE_BAR_MODE] = mode.name
}

suspend fun SettingsRepository.setIncognitoMode(mode: IncognitoMode) = appContext.keyboardDataStore.edit {
    it[SettingsKeys.INCOGNITO_MODE] = mode.name
}

suspend fun SettingsRepository.addBlacklistedWord(word: String) = appContext.keyboardDataStore.edit { prefs ->
    val cleaned = word.trim().lowercase(Locale.ROOT)
    if (cleaned.isEmpty()) return@edit
    val cur = prefs[SettingsKeys.WORD_BLACKLIST_JSON]?.let(serializers::parseBlacklist)?.toMutableSet() ?: mutableSetOf()
    if (cur.add(cleaned)) {
        prefs[SettingsKeys.WORD_BLACKLIST_JSON] = serializers.serializeBlacklist(cur)
    }
}

suspend fun SettingsRepository.removeBlacklistedWord(word: String) = appContext.keyboardDataStore.edit { prefs ->
    val cleaned = word.trim().lowercase(Locale.ROOT)
    val cur = prefs[SettingsKeys.WORD_BLACKLIST_JSON]?.let(serializers::parseBlacklist)?.toMutableSet() ?: return@edit
    if (cur.remove(cleaned)) {
        prefs[SettingsKeys.WORD_BLACKLIST_JSON] = serializers.serializeBlacklist(cur)
    }
}

suspend fun SettingsRepository.clearBlacklist() = appContext.keyboardDataStore.edit { prefs ->
    prefs.remove(SettingsKeys.WORD_BLACKLIST_JSON)
}

suspend fun SettingsRepository.setTopBarLongPressAction(buttonId: String, actionId: String) = appContext.keyboardDataStore.edit { prefs ->
    val cur = (prefs[SettingsKeys.TOP_BAR_LONG_PRESS_JSON]?.let(serializers::parseLongPressActions)
        ?: KeyboardConfig.DEFAULT_TOP_BAR_LONG_PRESS).toMutableMap()
    cur[buttonId] = actionId
    prefs[SettingsKeys.TOP_BAR_LONG_PRESS_JSON] = serializers.serializeLongPressActions(cur)
}

suspend fun SettingsRepository.resetTopBarLongPressActions() = appContext.keyboardDataStore.edit { prefs ->
    prefs.remove(SettingsKeys.TOP_BAR_LONG_PRESS_JSON)
}

val SettingsRepository.pinnedClipsFlow: Flow<List<String>>
    get() = appContext.keyboardDataStore.data
    .map { prefs ->
        val raw = prefs[SettingsKeys.PINNED_CLIPS_JSON] ?: return@map emptyList()
        runCatching {
            val arr = JSONArray(raw)
            List(arr.length()) { i -> arr.getString(i) }.filter { it.isNotEmpty() }
        }.getOrDefault(emptyList())
    }
    .distinctUntilChanged()

suspend fun SettingsRepository.togglePinnedClip(text: String) = appContext.keyboardDataStore.edit { prefs ->
    val list = prefs[SettingsKeys.PINNED_CLIPS_JSON]?.let { raw ->
        runCatching {
            val arr = JSONArray(raw)
            MutableList(arr.length()) { i -> arr.getString(i) }
        }.getOrNull()
    } ?: mutableListOf()
    if (text in list) list.remove(text) else list.add(0, text)
    if (list.size > 30) list.removeAt(list.lastIndex)
    val out = JSONArray()
    list.forEach { out.put(it) }
    prefs[SettingsKeys.PINNED_CLIPS_JSON] = out.toString()
}

suspend fun SettingsRepository.clearPinnedClips() = appContext.keyboardDataStore.edit { prefs ->
    prefs.remove(SettingsKeys.PINNED_CLIPS_JSON)
}

suspend fun SettingsRepository.setHapticStrength(strength: Int) = appContext.keyboardDataStore.edit {
    it[SettingsKeys.HAPTIC_STRENGTH] = strength.coerceIn(1, 3)
}

suspend fun SettingsRepository.setSymbolRows(
    sym1Row1: String,
    sym1Row2: String,
    sym1Row3: String,
    sym2Row1: String,
    sym2Row2: String,
    sym2Row3: String
) = appContext.keyboardDataStore.edit { prefs ->
    val d = KeyboardConfig()
    prefs[SettingsKeys.SYM1_ROW1] = sym1Row1.trim().ifEmpty { d.sym1Row1 }
    prefs[SettingsKeys.SYM1_ROW2] = sym1Row2.trim().ifEmpty { d.sym1Row2 }
    prefs[SettingsKeys.SYM1_ROW3] = sym1Row3.trim().ifEmpty { d.sym1Row3 }
    prefs[SettingsKeys.SYM2_ROW1] = sym2Row1.trim().ifEmpty { d.sym2Row1 }
    prefs[SettingsKeys.SYM2_ROW2] = sym2Row2.trim().ifEmpty { d.sym2Row2 }
    prefs[SettingsKeys.SYM2_ROW3] = sym2Row3.trim().ifEmpty { d.sym2Row3 }
}

suspend fun SettingsRepository.resetSymbolRows() = appContext.keyboardDataStore.edit { prefs ->
    prefs.remove(SettingsKeys.SYM1_ROW1)
    prefs.remove(SettingsKeys.SYM1_ROW2)
    prefs.remove(SettingsKeys.SYM1_ROW3)
    prefs.remove(SettingsKeys.SYM2_ROW1)
    prefs.remove(SettingsKeys.SYM2_ROW2)
    prefs.remove(SettingsKeys.SYM2_ROW3)
}

suspend fun SettingsRepository.setQuickSymbolPopup(chars: String, delayMs: Int) = appContext.keyboardDataStore.edit { prefs ->
    val d = KeyboardConfig()
    prefs[SettingsKeys.QUICK_SYM_CHARS] = chars.trim().ifEmpty { d.quickSymbolPopupChars }
    prefs[SettingsKeys.QUICK_SYM_DELAY] = delayMs.coerceIn(80, 500)
}

suspend fun SettingsRepository.setQuickSymbolDelay(delayMs: Int) = appContext.keyboardDataStore.edit { prefs ->
    prefs[SettingsKeys.QUICK_SYM_DELAY] = delayMs.coerceIn(80, 500)
}

suspend fun SettingsRepository.setAltCharPopupDelay(delayMs: Int) = appContext.keyboardDataStore.edit { prefs ->
    prefs[SettingsKeys.ALT_CHAR_DELAY] = delayMs.coerceIn(80, 600)
}

suspend fun SettingsRepository.setActiveLanguage(lang: String) = appContext.keyboardDataStore.edit {
    it[SettingsKeys.ACTIVE_LANG] = lang
}

suspend fun SettingsRepository.toggleLanguage(lang: String) = appContext.keyboardDataStore.edit { prefs ->
    val current = (prefs[SettingsKeys.ENABLED_LANGS] ?: "en,ru")
        .split(",").map { it.trim() }.filter { it in KeyboardLayouts.languages }.distinct().toMutableList()
    if (current.isEmpty()) current.addAll(KeyboardConfig().enabledLanguages)
    if (lang in current) {
        if (current.size > 1) {
            current.remove(lang)
            if (prefs[SettingsKeys.ACTIVE_LANG] == lang) {
                prefs[SettingsKeys.ACTIVE_LANG] = current.first()
            }
        }
    } else {
        current.add(lang)
    }
    prefs[SettingsKeys.ENABLED_LANGS] = current.joinToString(",")
}

suspend fun SettingsRepository.resetIosDefaults() = applyStylePreset(StylePreset.CLASSIC).also {
    appContext.keyboardDataStore.edit { prefs ->
        prefs[SettingsKeys.THEME_MODE] = ThemeMode.IOS_CLASSIC.name
        prefs[SettingsKeys.BOTTOM_PAD] = 36.0f
        prefs[SettingsKeys.TOP_PAD] = 36.0f
        prefs[SettingsKeys.BOTTOM_ORDER] = "123,COMMA,SPACE,PERIOD,ENTER"
        prefs[SettingsKeys.SYM_WEIGHT] = 1.4f
        prefs[SettingsKeys.SPACE_WEIGHT] = 4.3f
        prefs[SettingsKeys.ENTER_WEIGHT] = 1.65f
        prefs[SettingsKeys.PUNCT_WEIGHT] = 0.9f
        prefs[SettingsKeys.SHOW_NUM_ROW] = false
        prefs[SettingsKeys.SHOW_SPACE_LABEL] = true
        prefs[SettingsKeys.SHOW_GLOBE] = false
        prefs[SettingsKeys.SHOW_EMOJI] = false
        prefs[SettingsKeys.SHOW_TOP_BAR] = true
        prefs[SettingsKeys.TOP_BAR_BUTTONS] = "EMOJI,CLIPBOARD,SELECT_ALL,COPY,PASTE"
    }
}

suspend fun SettingsRepository.saveTextSnippet(snippet: TextSnippet) = appContext.keyboardDataStore.edit { prefs ->
    val list = prefs[SettingsKeys.TEXT_SNIPPETS_JSON]?.let(serializers::parseSnippets)?.toMutableList() ?: mutableListOf()
    val idx = list.indexOfFirst { it.id == snippet.id }
    if (idx >= 0) list[idx] = snippet else list.add(snippet)
    prefs[SettingsKeys.TEXT_SNIPPETS_JSON] = serializers.serializeSnippets(list)
}

suspend fun SettingsRepository.deleteTextSnippet(id: String) = appContext.keyboardDataStore.edit { prefs ->
    val list = prefs[SettingsKeys.TEXT_SNIPPETS_JSON]?.let(serializers::parseSnippets)?.toMutableList() ?: return@edit
    list.removeAll { it.id == id }
    prefs[SettingsKeys.TEXT_SNIPPETS_JSON] = serializers.serializeSnippets(list)
}

suspend fun SettingsRepository.setAppleEmojiFontEnabled(enabled: Boolean) = appContext.keyboardDataStore.edit {
    it[SettingsKeys.APPLE_EMOJI_ENABLED] = enabled
}

suspend fun SettingsRepository.setNeuralT9Enabled(enabled: Boolean) = appContext.keyboardDataStore.edit {
    it[SettingsKeys.NEURAL_T9_ENABLED] = enabled
}

suspend fun SettingsRepository.setExtendedDictDisabled(lang: String, disabled: Boolean) = appContext.keyboardDataStore.edit { prefs ->
    val cur = (prefs[SettingsKeys.DISABLED_EXT_DICTS] ?: "")
        .split(",").map { it.trim() }.filter { it.isNotEmpty() }.toMutableSet()
    if (disabled) cur.add(lang) else cur.remove(lang)
    prefs[SettingsKeys.DISABLED_EXT_DICTS] = cur.joinToString(",")
}

suspend fun SettingsRepository.applyAnimationPreset(preset: AnimationPreset) = appContext.keyboardDataStore.edit { prefs ->
    prefs[SettingsKeys.ANIM_PRESET] = preset.name
    when (preset) {
        AnimationPreset.OFF -> {
            prefs[SettingsKeys.SYM_ENTER_ANIM] = SymEnterAnim.NONE.name
            prefs[SettingsKeys.SYM_RETURN_ANIM] = SymReturnAnim.NONE.name
            prefs[SettingsKeys.SYM_SWITCH_ANIM] = SymSwitchAnim.NONE.name
            prefs[SettingsKeys.EMOJI_PANEL_ANIM] = PanelAnim.NONE.name
            prefs[SettingsKeys.CLIPBOARD_PANEL_ANIM] = PanelAnim.NONE.name
            prefs[SettingsKeys.CLIPBOARD_DELETE_ANIM] = ClipDeleteAnim.NONE.name
            prefs[SettingsKeys.KEY_PREVIEW_ANIM] = KeyPreviewAnim.NONE.name
            prefs[SettingsKeys.QUICK_POPUP_ANIM] = QuickPopupAnim.NONE.name
            prefs[SettingsKeys.EMOJI_SCROLL_ANIM] = ScrollAnim.NONE.name
            prefs[SettingsKeys.CLIPBOARD_SCROLL_ANIM] = ScrollAnim.NONE.name
            prefs[SettingsKeys.TRANSLATE_DONE_ANIM] = TranslateDoneAnim.NONE.id
            prefs[SettingsKeys.TRANSLATE_WAIT_ANIM] = TranslateWaitAnim.NONE.id
            prefs[SettingsKeys.COPY_PASTE_ANIM_STYLE] = CopyPasteAnimStyle.NONE.id
        }
        AnimationPreset.BALANCED -> {
            prefs[SettingsKeys.SYM_ENTER_ANIM] = SymEnterAnim.FADE.name
            prefs[SettingsKeys.SYM_RETURN_ANIM] = SymReturnAnim.FADE.name
            prefs[SettingsKeys.SYM_SWITCH_ANIM] = SymSwitchAnim.FADE.name
            prefs[SettingsKeys.EMOJI_PANEL_ANIM] = PanelAnim.FADE.name
            prefs[SettingsKeys.CLIPBOARD_PANEL_ANIM] = PanelAnim.FADE.name
            prefs[SettingsKeys.CLIPBOARD_DELETE_ANIM] = ClipDeleteAnim.SHRINK_FADE.name
            prefs[SettingsKeys.KEY_PREVIEW_ANIM] = KeyPreviewAnim.FADE.name
            prefs[SettingsKeys.QUICK_POPUP_ANIM] = QuickPopupAnim.FADE.name
            prefs[SettingsKeys.EMOJI_SCROLL_ANIM] = ScrollAnim.NONE.name
            prefs[SettingsKeys.CLIPBOARD_SCROLL_ANIM] = ScrollAnim.NONE.name
        }
        AnimationPreset.FLUID -> {
            prefs[SettingsKeys.SYM_ENTER_ANIM] = SymEnterAnim.WAVE.name
            prefs[SettingsKeys.SYM_RETURN_ANIM] = SymReturnAnim.FADE.name
            prefs[SettingsKeys.SYM_SWITCH_ANIM] = SymSwitchAnim.WAVE.name
            prefs[SettingsKeys.EMOJI_PANEL_ANIM] = PanelAnim.WAVE.name
            prefs[SettingsKeys.CLIPBOARD_PANEL_ANIM] = PanelAnim.SLIDE_UP.name
            prefs[SettingsKeys.CLIPBOARD_DELETE_ANIM] = ClipDeleteAnim.FLY_RIGHT.name
            prefs[SettingsKeys.KEY_PREVIEW_ANIM] = KeyPreviewAnim.POP.name
            prefs[SettingsKeys.QUICK_POPUP_ANIM] = QuickPopupAnim.POP.name
            prefs[SettingsKeys.EMOJI_SCROLL_ANIM] = ScrollAnim.NONE.name
            prefs[SettingsKeys.CLIPBOARD_SCROLL_ANIM] = ScrollAnim.NONE.name
        }
        AnimationPreset.CUSTOM -> Unit
    }
}

suspend fun SettingsRepository.setCustomAnimation(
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
) = appContext.keyboardDataStore.edit { prefs ->
    prefs[SettingsKeys.ANIM_PRESET] = AnimationPreset.CUSTOM.name
    symEnter?.let { prefs[SettingsKeys.SYM_ENTER_ANIM] = it.name }
    symReturn?.let { prefs[SettingsKeys.SYM_RETURN_ANIM] = it.name }
    symSwitch?.let { prefs[SettingsKeys.SYM_SWITCH_ANIM] = it.name }
    emojiPanel?.let { prefs[SettingsKeys.EMOJI_PANEL_ANIM] = it.name }
    clipboardPanel?.let { prefs[SettingsKeys.CLIPBOARD_PANEL_ANIM] = it.name }
    clipboardDelete?.let { prefs[SettingsKeys.CLIPBOARD_DELETE_ANIM] = it.name }
    keyPreview?.let { prefs[SettingsKeys.KEY_PREVIEW_ANIM] = it.name }
    quickPopup?.let { prefs[SettingsKeys.QUICK_POPUP_ANIM] = it.name }
    emojiScroll?.let { prefs[SettingsKeys.EMOJI_SCROLL_ANIM] = it.name }
    clipboardScroll?.let { prefs[SettingsKeys.CLIPBOARD_SCROLL_ANIM] = it.name }
}

suspend fun SettingsRepository.setKeyTapEffectEnabled(enabled: Boolean) {
    appContext.keyboardDataStore.edit { it[SettingsKeys.KEY_TAP_EFFECT_ENABLED] = enabled }
}

suspend fun SettingsRepository.setKeyTapEffectStyle(style: KeyTapEffectStyle) {
    appContext.keyboardDataStore.edit { it[SettingsKeys.KEY_TAP_EFFECT_STYLE] = style.id }
}

suspend fun SettingsRepository.setKeyTapEffectColorMode(mode: KeyTapEffectColorMode) {
    appContext.keyboardDataStore.edit { it[SettingsKeys.KEY_TAP_EFFECT_COLOR_MODE] = mode.id }
}

suspend fun SettingsRepository.setKeyTapEffectCustomColor(argb: Long) {
    appContext.keyboardDataStore.edit { it[SettingsKeys.KEY_TAP_EFFECT_CUSTOM_COLOR] = argb }
}

suspend fun SettingsRepository.setKeyTapEffectGradient(startArgb: Long, endArgb: Long) {
    appContext.keyboardDataStore.edit {
        it[SettingsKeys.KEY_TAP_EFFECT_GRADIENT_START] = startArgb
        it[SettingsKeys.KEY_TAP_EFFECT_GRADIENT_END] = endArgb
    }
}

suspend fun SettingsRepository.setKeyTapEffectOnBackdrop(enabled: Boolean) {
    appContext.keyboardDataStore.edit { it[SettingsKeys.KEY_TAP_EFFECT_ON_BACKDROP] = enabled }
}

suspend fun SettingsRepository.setKeyTapEffectIntensity(intensity: Float) {
    appContext.keyboardDataStore.edit {
        it[SettingsKeys.KEY_TAP_EFFECT_INTENSITY] = intensity.coerceIn(0.25f, 1.0f)
    }
}

suspend fun SettingsRepository.setKeyTapEffectDurationMs(durationMs: Int) {
    appContext.keyboardDataStore.edit {
        it[SettingsKeys.KEY_TAP_EFFECT_DURATION_MS] = durationMs.coerceIn(200, 2500)
    }
}

suspend fun SettingsRepository.setTranslateProvider(providerId: String) {
    appContext.keyboardDataStore.edit {
        it[SettingsKeys.TRANSLATE_PROVIDER_ID] = providerId.trim().ifEmpty { "yandex" }
    }
}

suspend fun SettingsRepository.setTranslateSourceLang(code: String) {
    appContext.keyboardDataStore.edit {
        it[SettingsKeys.TRANSLATE_SOURCE_LANG] = code.trim().ifEmpty { "auto" }
    }
}

suspend fun SettingsRepository.setTranslateTargetLang(code: String) {
    appContext.keyboardDataStore.edit {
        it[SettingsKeys.TRANSLATE_TARGET_LANG] = code.trim().ifEmpty { "en" }
    }
}

suspend fun SettingsRepository.setTranslateDoneAnim(anim: TranslateDoneAnim) {
    appContext.keyboardDataStore.edit {
        it[SettingsKeys.TRANSLATE_DONE_ANIM] = anim.id
    }
}

suspend fun SettingsRepository.setTranslateWaitAnim(anim: TranslateWaitAnim) {
    appContext.keyboardDataStore.edit {
        it[SettingsKeys.TRANSLATE_WAIT_ANIM] = anim.id
    }
}

suspend fun SettingsRepository.setTranslateDoneHoldMs(holdMs: Int) {
    appContext.keyboardDataStore.edit {
        it[SettingsKeys.TRANSLATE_DONE_HOLD_MS] = holdMs.coerceIn(400, 3000)
    }
}

suspend fun SettingsRepository.setCopyPasteAnimStyle(style: CopyPasteAnimStyle) {
    appContext.keyboardDataStore.edit {
        it[SettingsKeys.COPY_PASTE_ANIM_STYLE] = style.id
    }
}

suspend fun SettingsRepository.setEnterQuickActionsEnabled(enabled: Boolean) {
    appContext.keyboardDataStore.edit {
        it[SettingsKeys.ENTER_QUICK_ACTIONS_ENABLED] = enabled
    }
}

suspend fun SettingsRepository.setEnterQuickActionsDelayMs(delayMs: Int) {
    appContext.keyboardDataStore.edit {
        it[SettingsKeys.ENTER_QUICK_ACTIONS_DELAY_MS] = delayMs.coerceIn(160, 450)
    }
}

suspend fun SettingsRepository.setEnterQuickActions(ids: List<String>) {
    appContext.keyboardDataStore.edit {
        val cleaned = ids.map { id -> id.trim() }.filter { id -> id.isNotEmpty() }.distinct()
        it[SettingsKeys.ENTER_QUICK_ACTIONS] = cleaned.joinToString(",")
    }
}
