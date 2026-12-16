package com.serenetype.keyboard.data

internal fun AppStrings.renderQualityTitle(): String = pick(
    "render quality & battery",
    "качество графики и заряд",
    "якість графіки та заряд"
)

internal fun AppStrings.renderQualitySub(): String = pick(
    "auto lowers shader and particle load in power saver or thermal throttling",
    "авто снижает нагрузку шейдеров и частиц в энергосбережении или при нагреве",
    "авто знижує навантаження шейдерів і частинок в енергозбереженні або при нагріванні"
)

internal fun AppStrings.labelFor(mode: RenderQualityMode): String = when (mode) {
    RenderQualityMode.AUTO -> pick("auto", "авто", "авто")
    RenderQualityMode.HIGH -> pick("high", "макс", "макс")
    RenderQualityMode.BALANCED -> pick("balanced", "баланс", "баланс")
    RenderQualityMode.ECO -> pick("eco", "эко", "еко")
}

internal fun AppStrings.userDictTitle(): String = pick(
    "personal dictionary",
    "личный словарь",
    "особистий словник"
)

internal fun AppStrings.userDictSub(): String = pick(
    "manage learned words and adaptive touch calibration",
    "управление выученными словами и калибровкой нажатий",
    "керування вивченими словами та калібруванням натискань"
)

internal fun AppStrings.userDictEmpty(): String = pick(
    "no learned words for this language yet",
    "для этого языка пока нет выученных слов",
    "для цієї мови поки немає вивчених слів"
)

internal fun AppStrings.userDictAddWordHint(): String = pick(
    "add word",
    "добавить слово",
    "додати слово"
)

internal fun AppStrings.touchCalibTitle(): String = pick(
    "adaptive touch calibration",
    "адаптивная калибровка клавиш",
    "адаптивне калібрування клавіш"
)

internal fun AppStrings.touchCalibCount(keys: Int): String = pick(
    "$keys keys calibrated",
    "откалибровано клавиш: $keys",
    "відкалібровано клавіш: $keys"
)

internal fun AppStrings.touchCalibResetBtn(): String = pick(
    "reset calibration",
    "сбросить",
    "скинути"
)

internal fun AppStrings.touchCalibResetDone(): String = pick(
    "touch calibration reset",
    "калибровка сброшена",
    "калібрування скинуто"
)

internal fun AppStrings.clipKindLabel(kind: String): String = when (kind) {
    "URL" -> pick("link", "ссылка", "посилання")
    "EMAIL" -> pick("email", "почта", "пошта")
    "PHONE" -> pick("phone", "телефон", "телефон")
    "OTP" -> pick("code", "код", "код")
    else -> ""
}

internal fun AppStrings.clipEditTitle(): String = pick(
    "edit before paste",
    "правка перед вставкой",
    "редагування перед вставкою"
)

internal fun AppStrings.clipEditPasteBtn(): String = pick(
    "paste",
    "вставить",
    "вставити"
)

internal fun AppStrings.clipEditCancelBtn(): String = pick(
    "cancel",
    "отмена",
    "скасувати"
)

internal fun AppStrings.liveTestBarPlaceholder(): String = pick(
    "test keyboard here...",
    "проверьте клавиатуру здесь...",
    "перевірте клавіатуру тут..."
)

internal fun AppStrings.liveTestBarShow(): String = pick(
    "test input",
    "тест ввода",
    "тест введення"
)

internal fun AppStrings.liveTestBarHide(): String = pick(
    "hide test",
    "скрыть тест",
    "сховати тест"
)
