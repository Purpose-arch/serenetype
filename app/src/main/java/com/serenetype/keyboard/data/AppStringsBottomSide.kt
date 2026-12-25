package com.serenetype.keyboard.data

internal fun AppStrings.bottomSideCustomizeLabel(): String = pick(
    "size, spacing & press feel",
    "размеры, отступы и отклик",
    "розміри, відступи та відгук"
)

internal fun AppStrings.bottomSideBarHeightLabel(): String = pick(
    "bar height",
    "высота панели",
    "висота панелі"
)

internal fun AppStrings.bottomSideTopGapLabel(): String = pick(
    "top gap",
    "отступ сверху",
    "відступ зверху"
)

internal fun AppStrings.bottomSideBottomPadLabel(): String = pick(
    "bottom gap (above nav bar)",
    "отступ снизу (над панелью навигации)",
    "відступ знизу (над панеллю навігації)"
)

internal fun AppStrings.bottomSideSidePadLabel(): String = pick(
    "side inset",
    "боковой отступ",
    "бічний відступ"
)

internal fun AppStrings.bottomSideBtnWidthLabel(): String = pick(
    "button width",
    "ширина кнопки",
    "ширина кнопки"
)

internal fun AppStrings.bottomSideBtnHeightLabel(): String = pick(
    "button height",
    "высота кнопки",
    "висота кнопки"
)

internal fun AppStrings.bottomSideIconSizeLabel(): String = pick(
    "icon size",
    "размер иконки",
    "розмір іконки"
)

internal fun AppStrings.bottomSideCornerRadiusLabel(): String = pick(
    "corner radius",
    "скругление",
    "заокруглення"
)

internal fun AppStrings.bottomSideOpacityLabel(): String = pick(
    "background opacity",
    "непрозрачность фона",
    "непрозорість фону"
)

internal fun AppStrings.bottomSidePressScaleLabel(): String = pick(
    "press scale",
    "масштаб нажатия",
    "масштаб натискання"
)

internal fun AppStrings.bottomSidePressGlowLabel(): String = pick(
    "tactile touch glow",
    "блик и резинка при нажатии",
    "відблиск і гумка при натисканні"
)

internal fun AppStrings.bottomSideFollowPadLabel(): String = pick(
    "add bottom padding slider value",
    "добавлять нижний отступ из настроек",
    "додавати нижній відступ із налаштувань"
)

internal fun AppStrings.bottomSideFollowPadSub(): String = pick(
    "off = only nav bar + bottom gap above",
    "выкл = только панель навигации + отступ выше",
    "вимк = лише панель навігації + відступ вище"
)

internal fun AppStrings.bottomStripSideButtonsHint(): String = pick(
    "bottom corner buttons share this bar height when enabled",
    "когда нижние угловые кнопки включены, они учитывают высоту этой полосы",
    "коли нижні кутові кнопки увімкнено, вони враховують висоту цієї смуги"
)

internal fun AppStrings.cdCursorUp(): String = pick("cursor up", "курсор вверх", "курсор вгору")
internal fun AppStrings.cdCursorDown(): String = pick("cursor down", "курсор вниз", "курсор вниз")
internal fun AppStrings.cdCursorLeft(): String = pick("cursor left", "курсор влево", "курсор ліворуч")
internal fun AppStrings.cdCursorRight(): String = pick("cursor right", "курсор вправо", "курсор праворуч")
internal fun AppStrings.cdUndo(): String = pick("undo", "отменить", "скасувати")
internal fun AppStrings.cdRedo(): String = pick("redo", "повторить", "повторити")

internal fun AppStrings.translateSectionTitle(): String = pick(
    "translator",
    "переводчик",
    "перекладач"
)
internal fun AppStrings.translateSectionHint(): String = pick(
    "button selects text, translates via chosen provider and replaces it (undo/redo supported)",
    "кнопка выделяет текст, переводит выбранным провайдером и заменяет его (работает undo/redo)",
    "кнопка виділяє текст, перекладає обраним провайдером і замінює його (працює undo/redo)"
)
internal fun AppStrings.translateProviderLabel(): String = pick(
    "provider",
    "провайдер",
    "провайдер"
)
internal fun AppStrings.translateFromLabel(): String = pick(
    "from",
    "из",
    "з"
)
internal fun AppStrings.translateToLabel(): String = pick(
    "to",
    "в",
    "на"
)
internal fun AppStrings.translateSwapDesc(): String = pick(
    "swap languages",
    "поменять языки местами",
    "поміняти мови місцями"
)

internal fun AppStrings.translateDoneAnimLabel(): String = pick(
    "done animation",
    "анимация готовности",
    "анімація готовності"
)
internal fun AppStrings.translateWaitAnimLabel(): String = pick(
    "waiting indicator (after 250 ms)",
    "индикатор ожидания (после 250 мс)",
    "індикатор очікування (після 250 мс)"
)
internal fun AppStrings.translateDoneHoldLabel(): String = pick(
    "result hold time",
    "удержание результата",
    "утримання результату"
)
internal fun AppStrings.translateCopyPasteAnimLabel(): String = pick(
    "copy & paste animation",
    "анимация copy / paste",
    "анімація copy / paste"
)
internal fun AppStrings.translateAnimPreviewHint(): String = pick(
    "tap preview to play done effect",
    "нажми для предпросмотра",
    "натисни для попереднього перегляду"
)
internal fun AppStrings.translateUndoLabel(): String = pick(
    "undo",
    "откат",
    "відкат"
)
internal fun AppStrings.labelFor(anim: TranslateDoneAnim): String = when (anim) {
    TranslateDoneAnim.GLASS_SWEEP -> pick("glass sweep", "стеклянный блик", "скляний відблиск")
    TranslateDoneAnim.PRISM_WAVE -> pick("prism wave", "волна по панели", "хвиля по панелі")
    TranslateDoneAnim.INK_RESOLVE -> pick("ink resolve", "сборка линии", "збірка лінії")
    TranslateDoneAnim.CAPSULE_UNDO -> pick("undo capsule", "капсула отката", "капсула відкату")
    TranslateDoneAnim.GLYPH_MORPH -> pick("glyph morph", "морф штрихов", "морф штрихів")
    TranslateDoneAnim.SCAN_BEAM -> pick("scan beam", "световой луч", "світловий промінь")
    TranslateDoneAnim.NONE -> pick("off", "выкл", "вимк")
}
internal fun AppStrings.labelFor(anim: TranslateWaitAnim): String = when (anim) {
    TranslateWaitAnim.SHIMMER -> pick("shimmer", "блик", "відблиск")
    TranslateWaitAnim.ORBITAL_RING -> pick("orbital ring", "дуга", "дуга")
    TranslateWaitAnim.NONE -> pick("off", "выкл", "вимк")
}
internal fun AppStrings.labelFor(style: CopyPasteAnimStyle): String = when (style) {
    CopyPasteAnimStyle.LIQUID_GLASS -> pick("liquid glass", "стекло", "скло")
    CopyPasteAnimStyle.MINIMAL -> pick("minimal", "минимал", "мінімал")
    CopyPasteAnimStyle.NONE -> pick("off", "выкл", "вимк")
}
