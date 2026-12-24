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

internal fun AppStrings.pluginsSectionEngines(): String = pick(
    "input engines",
    "движки ввода",
    "рушії введення"
)

internal fun AppStrings.pluginsSectionLangPacks(): String = pick(
    "language packs",
    "языковые паки",
    "мовні паки"
)

internal fun AppStrings.pluginsBuildPrefix(): String = pick(
    "build:",
    "сборка:",
    "збірка:"
)

internal fun AppStrings.pluginsOfflineHint(): String = pick(
    "offline build has zero network permission; features below reflect bundled modules.",
    "офлайн-сборка без доступа к сети; ниже показаны встроенные модули.",
    "офлайн-збірка без доступу до мережі; нижче показані вбудовані модулі."
)

internal fun AppStrings.pluginsOnlineHint(): String = pick(
    "download only the engines and language groups you need.",
    "скачивайте только нужные движки и языковые паки.",
    "завантажуйте лише потрібні рушії та мовні паки."
)

internal fun AppStrings.pluginsStatusBundled(): String = pick("bundled", "встроен", "вбудовано")
internal fun AppStrings.pluginsStatusNotIncluded(): String = pick("not included", "не входит", "не входить")
internal fun AppStrings.pluginsStatusVerifying(): String = pick("verifying", "проверка", "перевірка")
internal fun AppStrings.pluginsTierStandard(): String = pick(
    "standard (neural + online)",
    "standard (нейросеть + онлайн)",
    "standard (нейромережа + онлайн)"
)
internal fun AppStrings.pluginsTierOfflineFull(): String = pick(
    "offline full (all bundled)",
    "offline full (всё встроено)",
    "offline full (усе вбудовано)"
)
internal fun AppStrings.pluginsTierOfflineLite(): String = pick(
    "offline lite (base languages + glide)",
    "offline lite (базовые языки + свайп)",
    "offline lite (базові мови + свайп)"
)
internal fun AppStrings.pluginsTierFoss(): String = pick(
    "foss (open source + bundled onnx)",
    "foss (open source + встроенный onnx)",
    "foss (open source + вбудований onnx)"
)
internal fun AppStrings.pluginsTierOnline(): String = pick(
    "online (~3 MB core + plugins)",
    "online (~3 МБ ядро + плагины)",
    "online (~3 МБ ядро + плагіни)"
)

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
