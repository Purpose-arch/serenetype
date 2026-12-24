package com.serenetype.keyboard.data

import java.util.Locale

internal fun AppStrings.dictDisabledLabel(): String = pick(
    en = "disabled",
    ru = "отключён"
)

internal fun AppStrings.languageDisplayName(code: String): String = when (code) {
    "en" -> pick("english", "английский")
    "ru" -> pick("russian", "русский")
    "uk" -> pick("ukrainian", "украинский")
    "es" -> pick("spanish", "испанский")
    "fr" -> pick("french", "французский")
    "de" -> pick("german", "немецкий")
    "pt" -> pick("portuguese", "португальский")
    "it" -> pick("italian", "итальянский")
    "ar" -> pick("arabic", "арабский")
    "hi" -> pick("hindi", "хинди")
    "zh" -> pick("chinese (pinyin)", "китайский (пиньинь)")
    else -> KeyboardLayouts.languages[code]?.displayName ?: code
}

internal fun AppStrings.labelFor(mode: AutocorrectMode): String = when (mode) {
    AutocorrectMode.LIGHT -> pick("light", "лёгкая")
    AutocorrectMode.BALANCED -> pick("balanced", "средняя")
    AutocorrectMode.AGGRESSIVE -> pick("aggressive", "строгая")
}

internal fun AppStrings.labelFor(mode: SmartTapMode): String = when (mode) {
    SmartTapMode.OFF -> statusOffLabel()
    SmartTapMode.BALANCED -> pick("balanced", "баланс")
    SmartTapMode.STRONG -> pick("strong", "сильно")
}

internal fun AppStrings.labelFor(mode: CandidateBarMode): String = when (mode) {
    CandidateBarMode.OFF -> statusOffLabel()
    CandidateBarMode.SEPARATE -> pick("separate", "отдельно")
    CandidateBarMode.INLINE -> pick("inline", "в строке")
    CandidateBarMode.DYNAMIC -> pick("dynamic", "динамично")
}

internal fun AppStrings.labelFor(mode: IncognitoMode): String = when (mode) {
    IncognitoMode.AUTO -> pick("auto", "авто")
    IncognitoMode.ALWAYS_ON -> pick("always on", "всегда")
    IncognitoMode.ALWAYS_OFF -> statusOffLabel()
}

internal fun AppStrings.labelFor(btn: TopBarButton): String = when (btn) {
    TopBarButton.EMOJI -> pick("emoji", "эмодзи")
    TopBarButton.CLIPBOARD -> pick("clipboard", "буфер")
    TopBarButton.SELECT_ALL -> pick("select all", "выбрать всё")
    TopBarButton.COPY -> pick("copy", "копировать")
    TopBarButton.PASTE -> pick("paste", "вставить")
    TopBarButton.CUT -> pick("cut", "вырезать")
    TopBarButton.UNDO -> pick("undo", "отменить")
    TopBarButton.REDO -> pick("redo", "повторить")
    TopBarButton.FLOATING -> pick("floating", "плавающая")
    TopBarButton.SPLIT -> pick("split", "разделение")
    TopBarButton.ONE_HANDED -> pick("one-handed", "одной рукой")
    TopBarButton.TEXT_EDIT -> pick("cursor", "курсор")
    TopBarButton.TRANSLATE -> pick("translate", "перевод", "переклад")
    TopBarButton.VOICE -> pick("voice", "голос")
}

internal fun AppStrings.labelFor(action: SpacebarLongPressAction): String = when (action) {
    SpacebarLongPressAction.CURSOR -> pick("cursor", "курсор")
    SpacebarLongPressAction.SPLIT_KEYBOARD -> pick("split", "разделить")
    SpacebarLongPressAction.FLOATING_MODE -> pick("floating", "плавающая")
    SpacebarLongPressAction.ONE_HANDED -> pick("one-handed", "одной рукой")
    SpacebarLongPressAction.SWITCH_LANGUAGE -> pick("language", "язык")
    SpacebarLongPressAction.VOICE_INPUT -> pick("voice", "голос")
    SpacebarLongPressAction.NONE -> statusOffLabel()
}

internal fun AppStrings.labelFor(preset: AnimationPreset): String = when (preset) {
    AnimationPreset.OFF -> statusOffLabel()
    AnimationPreset.BALANCED -> pick("balanced", "баланс")
    AnimationPreset.FLUID -> pick("fluid", "плавно")
    AnimationPreset.CUSTOM -> pick("custom", "свои")
}

private fun AppStrings.animCommon(off: String, wave: String, slide: String, scale: String, fade: String, choice: Int): String = when (choice) {
    0 -> off
    1 -> wave
    2 -> slide
    3 -> scale
    else -> fade
}

private fun AppStrings.pickWave(): String = pick("wave", "волна")
private fun AppStrings.pickSlide(): String = pick("slide", "сдвиг")
private fun AppStrings.pickScale(): String = pick("scale", "масштаб")
private fun AppStrings.pickFade(): String = pick("fade", "плавно")

internal fun AppStrings.labelFor(anim: SymEnterAnim): String = when (anim) {
    SymEnterAnim.NONE -> statusOffLabel()
    SymEnterAnim.WAVE -> pickWave()
    SymEnterAnim.SLIDE_UP -> pickSlide()
    SymEnterAnim.SCALE -> pickScale()
    SymEnterAnim.FADE -> pickFade()
}

internal fun AppStrings.labelFor(anim: SymReturnAnim): String = when (anim) {
    SymReturnAnim.NONE -> statusOffLabel()
    SymReturnAnim.WAVE -> pickWave()
    SymReturnAnim.SLIDE_DOWN -> pickSlide()
    SymReturnAnim.SCALE -> pickScale()
    SymReturnAnim.FADE -> pickFade()
}

internal fun AppStrings.labelFor(anim: SymSwitchAnim): String = when (anim) {
    SymSwitchAnim.NONE -> statusOffLabel()
    SymSwitchAnim.WAVE -> pickWave()
    SymSwitchAnim.SLIDE -> pickSlide()
    SymSwitchAnim.SCALE -> pickScale()
    SymSwitchAnim.FADE -> pickFade()
}

internal fun AppStrings.labelFor(anim: PanelAnim): String = when (anim) {
    PanelAnim.NONE -> statusOffLabel()
    PanelAnim.WAVE -> pickWave()
    PanelAnim.SLIDE_UP -> pickSlide()
    PanelAnim.SCALE -> pickScale()
    PanelAnim.FADE -> pickFade()
}

internal fun AppStrings.labelFor(anim: ClipDeleteAnim): String = when (anim) {
    ClipDeleteAnim.NONE -> statusOffLabel()
    ClipDeleteAnim.FLY_RIGHT -> pick("fly right", "вправо")
    ClipDeleteAnim.SHRINK_FADE -> pick("shrink", "сжатие")
    ClipDeleteAnim.SLIDE_LEFT -> pick("slide left", "влево")
}

internal fun AppStrings.labelFor(anim: QuickPopupAnim): String = when (anim) {
    QuickPopupAnim.NONE -> statusOffLabel()
    QuickPopupAnim.POP -> pick("pop", "всплеск")
    QuickPopupAnim.FADE -> pickFade()
    QuickPopupAnim.SLIDE_UP -> pickSlide()
}

internal fun AppStrings.labelFor(anim: ScrollAnim): String = when (anim) {
    ScrollAnim.NONE -> statusOffLabel()
    ScrollAnim.FADE -> pickFade()
    ScrollAnim.SCALE -> pickScale()
    ScrollAnim.SLIDE -> pickSlide()
    ScrollAnim.WAVE -> pickWave()
}

internal fun AppStrings.topStripHeightLabel(): String = pick(
    "top strip height",
    "высота верхней полосы"
)

internal fun AppStrings.bottomStripSectionTitle(): String = pick(
    "bottom strip",
    "нижняя полоса"
)

internal fun AppStrings.topStripSectionTitle(): String = pick(
    "top strip",
    "верхняя полоса"
)

internal fun AppStrings.statusOffLabel(): String = pick(
    "off",
    "выкл"
)

internal fun AppStrings.cornerRadiusHintLabel(stripDp: Int, cornerDp: Int): String = pick(
    "$stripDp dp + $cornerDp dp corner radius",
    "$stripDp dp + $cornerDp dp скругление углов"
)

internal fun AppStrings.allLanguagesToggleLabel(count: Int): String = pick(
    "all languages ($count)",
    "все языки ($count)"
)

internal fun AppStrings.moreDictionariesToggleLabel(count: Int): String = pick(
    "more dictionaries ($count)",
    "другие словари ($count)"
)

internal fun AppStrings.collapseLabel(): String = pick(
    "collapse",
    "свернуть"
)

internal fun AppStrings.expandLabel(): String = pick(
    "expand",
    "развернуть"
)

internal fun AppStrings.labelFor(mode: ThemeMode): String = when (mode) {
    ThemeMode.IOS_CLASSIC -> pick("ios classic", "классическая ios")
    ThemeMode.IOS_26_GLASS -> pick("ios 26", "ios 26 стекло")
    ThemeMode.GRAPHITE_SCREENSHOT -> pick("graphite", "графитовая")
    ThemeMode.MATERIAL_YOU -> "material you"
    ThemeMode.OLED_PURE -> pick("oled black", "oled чёрная")
    ThemeMode.CUSTOM -> pick("custom", "своя тема")
}

internal fun AppStrings.themeBrightnessTitle(): String = pick(
    "appearance mode",
    "режим темы"
)

internal fun AppStrings.labelFor(mode: ThemeBrightnessMode): String = when (mode) {
    ThemeBrightnessMode.AUTO -> pick("auto", "авто")
    ThemeBrightnessMode.LIGHT -> pick("light", "светлая")
    ThemeBrightnessMode.DARK -> pick("dark", "тёмная")
}

internal fun AppStrings.imeFullWidthLabel(): String = pick(
    "full width",
    "на всю ширину"
)

internal fun AppStrings.oneHandedFlipLabel(): String = pick(
    "switch side",
    "сменить сторону"
)

internal fun AppStrings.floatingDockLabel(): String = pick(
    "dock",
    "прикрепить"
)

internal fun AppStrings.floatingCenterLabel(): String = pick(
    "center",
    "по центру"
)

internal fun AppStrings.clipClearLabel(): String = pick(
    "clear",
    "очистить"
)

internal fun AppStrings.clipTabLabel(pinned: Boolean): String = if (pinned) {
    pick("pinned", "закреплено")
} else {
    pick("recent", "недавние")
}

internal fun AppStrings.clipEmptyLabel(pinned: Boolean): String = if (pinned) {
    pick("no pinned clips yet", "закреплённых записей нет")
} else {
    pick("clipboard is empty", "буфер обмена пуст")
}

internal fun AppStrings.emojiSearchLabel(): String = pick(
    "search emoji",
    "поиск эмодзи"
)

internal fun AppStrings.clipSearchHint(): String = pick(
    "search clipboard...",
    "поиск в буфере..."
)

internal fun AppStrings.editSelectLabel(): String = pick(
    "select",
    "выбор"
)

internal fun AppStrings.editWordLeftLabel(): String = pick(
    "word ←",
    "слово ←"
)

internal fun AppStrings.editWordRightLabel(): String = pick(
    "word →",
    "слово →"
)

internal fun AppStrings.editHomeLabel(): String = pick(
    "home",
    "начало"
)

internal fun AppStrings.editEndLabel(): String = pick(
    "end",
    "конец"
)

internal fun AppStrings.editAllLabel(): String = pick(
    "all",
    "все"
)

internal fun AppStrings.editCopyLabel(): String = pick(
    "copy",
    "копир."
)

internal fun AppStrings.editCutLabel(): String = pick(
    "cut",
    "вырез."
)

internal fun AppStrings.editPasteLabel(): String = pick(
    "paste",
    "встав."
)

internal fun AppStrings.emojiRecentLabel(): String = pick(
    "recent",
    "недавние"
)

internal fun AppStrings.emojiEmptyRecentLabel(): String = pick(
    "no recent emojis yet",
    "недавних эмодзи пока нет"
)

internal fun AppStrings.emojiNoMatchLabel(): String = pick(
    "no matches",
    "ничего не найдено"
)

internal fun AppStrings.emojiCategoryLabel(rawTitle: String): String = when (rawTitle.lowercase(Locale.ROOT)) {
    "recent" -> emojiRecentLabel()
    "smileys" -> pick("smileys", "смайлы")
    "people" -> pick("people", "люди")
    "animals" -> pick("animals", "животные")
    "food" -> pick("food", "еда")
    "travel" -> pick("travel", "путешествия")
    "activities" -> pick("activities", "занятия")
    "objects" -> pick("objects", "предметы")
    "symbols" -> pick("symbols", "символы")
    "flags" -> pick("flags", "флаги")
    else -> rawTitle.lowercase(Locale.ROOT)
}

internal fun AppStrings.topBarSearchLabel(): String = pick(
    "search",
    "поиск"
)

internal fun AppStrings.topBarCloseSearchDesc(): String = pick(
    "close search",
    "закрыть поиск"
)

internal fun AppStrings.topBarDismissDesc(): String = pick(
    "dismiss",
    "скрыть"
)

internal fun AppStrings.topBarSensitiveDesc(): String = pick(
    "sensitive",
    "приватное поле"
)

internal fun AppStrings.topBarPastePasswordLabel(): String = pick(
    "paste password ••••••••",
    "вставить пароль ••••••••"
)

internal fun AppStrings.spacebarCursorLabel(): String = pick(
    "cursor",
    "курсор"
)

internal fun AppStrings.stylePresetsTitle(): String = pick(
    "style presets",
    "пресеты стиля"
)

internal fun AppStrings.labelFor(preset: StylePreset): String = when (preset) {
    StylePreset.MINIMAL -> pick("minimal", "минимал")
    StylePreset.IOS_26_GLASS -> pick("glass", "стекло")
    StylePreset.CLASSIC -> pick("classic", "классика")
    StylePreset.COMPACT -> pick("compact", "компакт")
}

internal fun AppStrings.formFactorTitle(): String = pick(
    "form factor & modes",
    "форм-фактор и режимы"
)

