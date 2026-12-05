package com.serenetype.keyboard.data

import androidx.compose.runtime.Immutable

@Immutable
internal data class AppStrings(
    // Locale & general actions
    val langSystem: String,
    val appLanguageTitle: String,
    val appLanguageSummaryPrefix: String,
    val actionAdd: String,
    val actionEdit: String,
    val actionDelete: String,
    val actionRemove: String,
    val actionCancel: String,
    val actionSave: String,
    val actionReset: String,
    val actionApply: String,
    val actionClearAll: String,
    val actionOpen: String,

    // Home
    val homeGapLabel: String,

    // Appearance
    val sizeAndSpacing: String,
    val keyRadius: String,
    val funcRadius: String,
    val topBarRadius: String,
    val cardCorners: String,
    val horizontalGap: String,
    val verticalGap: String,
    val keyTextSize: String,
    val stripsAndBorderTitle: String,
    val cardBorder: String,
    val borderThickness: String,
    val topStripToggle: String,
    val topStripToggleSub: String,
    val sharedStripHeight: String,
    val bottomStripHeight: String,
    val bottomBackground: String,
    val topBackground: String,
    val recommendedSizeHint: String,
    val choosePhoto: String,
    val chooseVideoOrGif: String,
    val clearMedia: String,
    val hexColorLabel: String,
    val applyHex: String,
    val backdropModeDefault: String,
    val backdropModeColor: String,
    val backdropModePhoto: String,
    val backdropModeVideo: String,
    val borderModeGlassRim: String,
    val borderModeBorderless: String,
    val smoothVideoLoop: String,
    val floatingModeTitle: String,
    val floatingModeToggle: String,
    val floatingWidthLabel: String,
    val spacebarLongPressTitle: String,
    val bottomStripToggle: String,
    val glassSpecularRim: String,
    val keyBorders: String,
    val keyShadows: String,
    val keyPopup: String,
    val keyHints: String,
    val showOnHardwareKeyboard: String,
    val splitKeyboardTitle: String,
    val splitAuto: String,
    val splitOn: String,
    val splitOff: String,
    val appleColorEmoji: String,
    val emojiDownloadingPct: String,
    val emojiDownloading: String,
    val emojiOfflineActive: String,
    val emojiOfflineDisabled: String,
    val emojiIosActive: String,
    val emojiDownloadedDisabled: String,
    val emojiOptionalDownload: String,
    val emojiRemoveDesc: String,
    val emojiDownloadDesc: String,

    // Themes
    val customThemes: String,
    val addTheme: String,
    val themeNewTitle: String,
    val themeEditTitle: String,
    val themeTray: String,
    val themeKeys: String,
    val themeFuncKeys: String,
    val themeText: String,
    val themeAccent: String,
    val themeNameLabel: String,
    val themePickColor: String,
    val themeBrightness: String,

    // Layout & Symbols
    val interactiveLayout: String,
    val holdDragBottomHint: String,
    val keyLabelLanguage: String,
    val keyLabelEmoji: String,
    val keyLabelEnter: String,
    val keyLabelComma: String,
    val keyLabelPeriod: String,
    val bottomKeys: String,
    val topBar: String,
    val holdDragReorder: String,
    val dimensions: String,
    val keyHeight: String,
    val sidePadding: String,
    val bottomPadding: String,
    val spaceWidth: String,
    val commaAndPeriodWidth: String,
    val enterWidth: String,
    val sym123Width: String,
    val hold123Title: String,
    val symbolsSection: String,
    val tapToEditAdd: String,
    val tapAnyKeyToReplace: String,
    val addQuickSymbol: String,
    val resetSymbols: String,
    val quick123Popup: String,
    val quick123PopupSub: String,
    val holdDelay: String,
    val addSymbolTitle: String,
    val replaceKeyTitle: String,
    val presetsLabel: String,
    val backspaceLabel: String,

    // Animations
    val animPresetTitle: String,
    val animDescOff: String,
    val animDescMinimal: String,
    val animDescApple: String,
    val animDescPlayful: String,
    val animDescCustom: String,
    val animSymbolsHeader: String,
    val animSymEnter: String,
    val animSymEnterSub: String,
    val animSymReturn: String,
    val animSymReturnSub: String,
    val animSymSwitch: String,
    val animSymSwitchSub: String,
    val animPanelsHeader: String,
    val animEmojiPanel: String,
    val animEmojiPanelSub: String,
    val animClipPanel: String,
    val animClipPanelSub: String,
    val animClipDelete: String,
    val animClipDeleteSub: String,
    val animQuickPopup: String,
    val animQuickPopupSub: String,
    val animEmojiScroll: String,
    val animEmojiScrollSub: String,
    val animClipScroll: String,
    val animClipScrollSub: String,

    // Typing, Text Expander & Blacklist
    val typingLanguages: String,
    val typingSection: String,
    val disableAll: String,
    val t9Autocorrect: String,
    val autoCaps: String,
    val doubleSpacePeriod: String,
    val smartPunctuation: String,
    val autocorrectStrength: String,
    val autocorrectStrengthSub: String,
    val smartTapZones: String,
    val smartTapZonesSub: String,
    val suggestionsBar: String,
    val suggestionsBarSub: String,
    val quick123PopupDelay: String,
    val altCharDelay: String,
    val textExpander: String,
    val enableSnippets: String,
    val snippetsCount: String,
    val snippetsSub: String,
    val openSnippets: String,
    val privacyAndBlacklist: String,
    val incognitoMode: String,
    val incognitoAutoSub: String,
    val incognitoOnSub: String,
    val incognitoOffSub: String,
    val wordBlacklistCount: String,
    val wordBlacklistSub: String,
    val openBlacklist: String,
    val dictionariesCount: String,
    val keysAndHaptics: String,
    val instantKeyCommit: String,
    val spacebarLabel: String,
    val swipeSpaceLang: String,
    val holdSpaceCursor: String,
    val swipeBackspaceDelete: String,
    val swipeDownHide: String,
    val otpPasteChip: String,
    val numberRow: String,
    val hapticsTitle: String,
    val hapticStrength: String,
    val hapticLight: String,
    val hapticMedium: String,
    val hapticCrisp: String,
    val expanderSubtitle: String,
    val expanderEmpty: String,
    val expanderEmptySub: String,
    val expanderAddSnippet: String,
    val expanderOnSpace: String,
    val expanderInstant: String,
    val expanderNewSnippet: String,
    val expanderEditSnippet: String,
    val expanderRequireSpace: String,
    val expanderAfterSpaceSub: String,
    val expanderImmediateSub: String,
    val expanderTriggerLabel: String,
    val expanderExpansionLabel: String,
    val blacklistSubtitle: String,
    val blacklistEmpty: String,
    val blacklistEmptySub: String,
    val blacklistWordLabel: String,

    // About
    val openGithub: String
) {
    companion object {
        val EN = AppStrings(
            langSystem = "system",
            appLanguageTitle = "app language",
            appLanguageSummaryPrefix = "active",
            actionAdd = "add",
            actionEdit = "edit",
            actionDelete = "delete",
            actionRemove = "remove",
            actionCancel = "cancel",
            actionSave = "save",
            actionReset = "reset",
            actionApply = "apply",
            actionClearAll = "clear all",
            actionOpen = "open",
            homeGapLabel = "gap",
            sizeAndSpacing = "size & spacing",
            keyRadius = "key radius",
            funcRadius = "func radius",
            topBarRadius = "top bar radius",
            cardCorners = "card corners",
            horizontalGap = "horizontal gap",
            verticalGap = "vertical gap",
            keyTextSize = "font size",
            stripsAndBorderTitle = "top/bottom strips & card border",
            cardBorder = "card border",
            borderThickness = "border thickness",
            topStripToggle = "top strip",
            topStripToggleSub = "independent backdrop above keyboard card",
            sharedStripHeight = "top & bottom strip height",
            bottomStripHeight = "bottom strip height",
            bottomBackground = "bottom strip background",
            topBackground = "top strip background",
            recommendedSizeHint = "recommended size: %d × %d px",
            choosePhoto = "choose photo from gallery",
            chooseVideoOrGif = "choose video or gif",
            clearMedia = "clear",
            hexColorLabel = "hex color",
            applyHex = "apply",
            backdropModeDefault = "default",
            backdropModeColor = "color",
            backdropModePhoto = "photo",
            backdropModeVideo = "video / gif",
            borderModeGlassRim = "glass rim",
            borderModeBorderless = "borderless",
            smoothVideoLoop = "smooth video loop (crossfade)",
            floatingModeTitle = "floating window",
            floatingModeToggle = "floating keyboard",
            floatingWidthLabel = "floating width",
            spacebarLongPressTitle = "spacebar long press",
            bottomStripToggle = "show bottom strip",
            glassSpecularRim = "glass specular rim",
            keyBorders = "key border",
            keyShadows = "key shadow",
            keyPopup = "key popup",
            keyHints = "key hints",
            showOnHardwareKeyboard = "show on hardware keyboard",
            splitKeyboardTitle = "split keyboard",
            splitAuto = "auto",
            splitOn = "on",
            splitOff = "off",
            appleColorEmoji = "apple color emoji",
            emojiDownloadingPct = "downloading %d%%",
            emojiDownloading = "downloading…",
            emojiOfflineActive = "bundled offline · active",
            emojiOfflineDisabled = "bundled offline · disabled",
            emojiIosActive = "ios emoji font active",
            emojiDownloadedDisabled = "downloaded · disabled",
            emojiOptionalDownload = "optional download · uses system font otherwise",
            emojiRemoveDesc = "remove emoji font",
            emojiDownloadDesc = "download",
            customThemes = "custom themes",
            addTheme = "add theme",
            themeNewTitle = "new theme",
            themeEditTitle = "edit theme",
            themeTray = "tray",
            themeKeys = "keys",
            themeFuncKeys = "func keys",
            themeText = "text",
            themeAccent = "accent",
            themeNameLabel = "name",
            themePickColor = "pick %s color",
            themeBrightness = "brightness",
            interactiveLayout = "interactive layout",
            holdDragBottomHint = "hold & drag bottom keys to reorder",
            keyLabelLanguage = "language",
            keyLabelEmoji = "emoji",
            keyLabelEnter = "enter",
            keyLabelComma = "comma (,)",
            keyLabelPeriod = "period (.)",
            bottomKeys = "bottom keys",
            topBar = "top bar",
            holdDragReorder = "hold & drag to reorder",
            dimensions = "dimensions",
            keyHeight = "key height",
            sidePadding = "side padding",
            bottomPadding = "bottom padding",
            spaceWidth = "space width",
            commaAndPeriodWidth = "comma & period",
            enterWidth = "enter width",
            sym123Width = "123 width",
            hold123Title = "hold 123",
            symbolsSection = "symbols",
            tapToEditAdd = "tap to edit · + to add",
            tapAnyKeyToReplace = "tap any key to replace",
            addQuickSymbol = "add quick symbol",
            resetSymbols = "reset symbols",
            quick123Popup = "quick 123 popup",
            quick123PopupSub = "hold 123 and slide to insert",
            holdDelay = "hold delay",
            addSymbolTitle = "add symbol",
            replaceKeyTitle = "replace key",
            presetsLabel = "presets:",
            backspaceLabel = "backspace",
            animPresetTitle = "preset",
            animDescOff = "all keyboard animations disabled",
            animDescMinimal = "clean, fast fades & minimal motion",
            animDescApple = "signature radial wave, slide & fly-out physics",
            animDescPlayful = "bouncy springs & lively key reactions",
            animDescCustom = "custom per-transition configuration",
            animSymbolsHeader = "symbols & layers",
            animSymEnter = "123 enter",
            animSymEnterSub = "opening numbers & symbols",
            animSymReturn = "abc return",
            animSymReturnSub = "returning back to letters",
            animSymSwitch = "123 ↔ #+= switch",
            animSymSwitchSub = "switching between symbol pages",
            animPanelsHeader = "panels & popups",
            animEmojiPanel = "emoji panel",
            animEmojiPanelSub = "opening & grid wave",
            animClipPanel = "clipboard panel",
            animClipPanelSub = "opening & card cascade",
            animClipDelete = "clipboard delete",
            animClipDeleteSub = "swipe-to-delete card exit",
            animQuickPopup = "hold 123 popup",
            animQuickPopupSub = "quick symbol tray when holding 123",
            animEmojiScroll = "emoji scroll",
            animEmojiScrollSub = "animating emojis while scrolling",
            animClipScroll = "clipboard scroll",
            animClipScrollSub = "animating cards while scrolling",
            typingLanguages = "languages",
            typingSection = "typing & t9",
            disableAll = "disable all",
            t9Autocorrect = "t9 autocorrect",
            autoCaps = "auto-caps",
            doubleSpacePeriod = "double-space period",
            smartPunctuation = "smart punctuation",
            autocorrectStrength = "autocorrect strength",
            autocorrectStrengthSub = "how aggressively typos are replaced",
            smartTapZones = "smart tap zones",
            smartTapZonesSub = "expands hitboxes of likely next letters",
            suggestionsBar = "suggestions bar",
            suggestionsBarSub = "word candidates above keyboard",
            quick123PopupDelay = "123 quick popup delay",
            altCharDelay = "alt characters hold delay",
            textExpander = "text expander",
            enableSnippets = "enable snippets",
            snippetsCount = "snippets (%d)",
            snippetsSub = "custom triggers & phrases",
            openSnippets = "open snippets",
            privacyAndBlacklist = "privacy & blacklist",
            incognitoMode = "incognito mode",
            incognitoAutoSub = "auto: activates in password & private browser fields",
            incognitoOnSub = "always on: never learns words, touch bias or clips",
            incognitoOffSub = "always off: only password fields stay protected",
            wordBlacklistCount = "word blacklist (%d)",
            wordBlacklistSub = "hide unwanted words from t9 & autocorrect",
            openBlacklist = "open blacklist",
            dictionariesCount = "dictionaries (%d local)",
            keysAndHaptics = "keys & haptics",
            instantKeyCommit = "instant key commit",
            spacebarLabel = "spacebar label",
            swipeSpaceLang = "swipe space for language",
            holdSpaceCursor = "hold spacebar for cursor",
            swipeBackspaceDelete = "swipe backspace to delete words",
            swipeDownHide = "swipe down top bar to hide",
            otpPasteChip = "one-time password paste chip",
            numberRow = "number row",
            hapticsTitle = "haptics",
            hapticStrength = "haptic strength",
            hapticLight = "light",
            hapticMedium = "medium",
            hapticCrisp = "crisp",
            expanderSubtitle = "expand triggers into phrases",
            expanderEmpty = "no snippets yet",
            expanderEmptySub = "add a trigger like \"omw\" → \"on my way\"",
            expanderAddSnippet = "add snippet",
            expanderOnSpace = "on space",
            expanderInstant = "instant",
            expanderNewSnippet = "new snippet",
            expanderEditSnippet = "edit snippet",
            expanderRequireSpace = "require space",
            expanderAfterSpaceSub = "expands after space",
            expanderImmediateSub = "expands immediately",
            expanderTriggerLabel = "trigger",
            expanderExpansionLabel = "phrase",
            blacklistSubtitle = "blocked words are never suggested or learned",
            blacklistEmpty = "blacklist is empty",
            blacklistEmptySub = "add typos or unwanted words to hide them from t9",
            blacklistWordLabel = "word",
            openGithub = "open github"
        )

        val RU = AppStrings(
            langSystem = "системный",
            appLanguageTitle = "язык приложения",
            appLanguageSummaryPrefix = "выбран",
            actionAdd = "добавить",
            actionEdit = "изменить",
            actionDelete = "удалить",
            actionRemove = "убрать",
            actionCancel = "отмена",
            actionSave = "сохранить",
            actionReset = "сбросить",
            actionApply = "применить",
            actionClearAll = "очистить всё",
            actionOpen = "открыть",
            homeGapLabel = "зазор",
            sizeAndSpacing = "размеры и отступы",
            keyRadius = "скругление клавиш",
            funcRadius = "скругление функц. клавиш",
            topBarRadius = "скругление верхней панели",
            cardCorners = "скругление карточки",
            horizontalGap = "горизонтальный зазор",
            verticalGap = "вертикальный зазор",
            keyTextSize = "размер шрифта",
            stripsAndBorderTitle = "верхняя/нижняя ленты и рамка",
            cardBorder = "граница карточки",
            borderThickness = "толщина границы",
            topStripToggle = "верхняя лента",
            topStripToggleSub = "отдельный фон над карточкой клавиатуры",
            sharedStripHeight = "высота верхней и нижней лент",
            bottomStripHeight = "высота нижней ленты",
            bottomBackground = "фон нижней ленты",
            topBackground = "фон верхней ленты",
            recommendedSizeHint = "рекомендуемый размер: %d × %d px",
            choosePhoto = "выбрать фото из галереи",
            chooseVideoOrGif = "выбрать видео или gif",
            clearMedia = "сбросить",
            hexColorLabel = "hex-цвет",
            applyHex = "применить",
            backdropModeDefault = "обычный",
            backdropModeColor = "цвет",
            backdropModePhoto = "фото",
            backdropModeVideo = "видео / gif",
            borderModeGlassRim = "glass rim",
            borderModeBorderless = "без рамки",
            smoothVideoLoop = "плавный переход видео",
            floatingModeTitle = "плавающее окно",
            floatingModeToggle = "плавающая клавиатура",
            floatingWidthLabel = "ширина окна",
            spacebarLongPressTitle = "долгое зажатие пробела",
            bottomStripToggle = "показывать нижнюю полосу",
            glassSpecularRim = "стеклянный блик рамки",
            keyBorders = "рамка клавиш",
            keyShadows = "тень клавиш",
            keyPopup = "всплывающие клавиши",
            keyHints = "подсказки на клавишах",
            showOnHardwareKeyboard = "показывать с физической клавиатурой",
            splitKeyboardTitle = "раздельная клавиатура",
            splitAuto = "авто",
            splitOn = "вкл",
            splitOff = "выкл",
            appleColorEmoji = "apple color emoji",
            emojiDownloadingPct = "загрузка %d%%",
            emojiDownloading = "загрузка…",
            emojiOfflineActive = "встроен в офлайн-сборку · активен",
            emojiOfflineDisabled = "встроен в офлайн-сборку · выкл",
            emojiIosActive = "шрифт эмодзи ios активен",
            emojiDownloadedDisabled = "загружен · выкл",
            emojiOptionalDownload = "необязательная загрузка · иначе системный шрифт",
            emojiRemoveDesc = "удалить шрифт эмодзи",
            emojiDownloadDesc = "скачать",
            customThemes = "пользовательские темы",
            addTheme = "добавить тему",
            themeNewTitle = "новая тема",
            themeEditTitle = "редактировать тему",
            themeTray = "подложка",
            themeKeys = "клавиши",
            themeFuncKeys = "функц. клавиши",
            themeText = "текст",
            themeAccent = "акцент",
            themeNameLabel = "название",
            themePickColor = "выбор цвета: %s",
            themeBrightness = "яркость",
            interactiveLayout = "интерактивная раскладка",
            holdDragBottomHint = "удерживайте и перетаскивайте нижние клавиши",
            keyLabelLanguage = "язык",
            keyLabelEmoji = "эмодзи",
            keyLabelEnter = "ввод",
            keyLabelComma = "запятая (,)",
            keyLabelPeriod = "точка (.)",
            bottomKeys = "нижние клавиши",
            topBar = "верхняя панель",
            holdDragReorder = "удерживайте и перетаскивайте для порядка",
            dimensions = "размеры",
            keyHeight = "высота клавиш",
            sidePadding = "боковые отступы",
            bottomPadding = "нижний отступ",
            spaceWidth = "ширина пробела",
            commaAndPeriodWidth = "запятая и точка",
            enterWidth = "ширина enter",
            sym123Width = "ширина 123",
            hold123Title = "удержание 123",
            symbolsSection = "символы",
            tapToEditAdd = "нажмите для правки · + чтобы добавить",
            tapAnyKeyToReplace = "нажмите на любую клавишу для замены",
            addQuickSymbol = "добавить быстрый символ",
            resetSymbols = "сбросить символы",
            quick123Popup = "быстрое меню 123",
            quick123PopupSub = "удерживайте 123 и проведите для вставки",
            holdDelay = "задержка удержания",
            addSymbolTitle = "добавить символ",
            replaceKeyTitle = "заменить клавишу",
            presetsLabel = "пресеты:",
            backspaceLabel = "стереть",
            animPresetTitle = "пресет",
            animDescOff = "все анимации клавиатуры отключены",
            animDescMinimal = "быстрое и чистое затухание без лишнего движения",
            animDescApple = "фирменная радиальная волна, скольжение и физика",
            animDescPlayful = "упругие пружины и живая реакция клавиш",
            animDescCustom = "индивидуальная настройка каждого перехода",
            animSymbolsHeader = "символы и слои",
            animSymEnter = "вход в 123",
            animSymEnterSub = "открытие цифр и символов",
            animSymReturn = "возврат abc",
            animSymReturnSub = "возвращение к буквам",
            animSymSwitch = "переключение 123 ↔ #+-",
            animSymSwitchSub = "переход между страницами символов",
            animPanelsHeader = "панели и всплывающие окна",
            animEmojiPanel = "панель эмодзи",
            animEmojiPanelSub = "открытие и волна сетки",
            animClipPanel = "буфер обмена",
            animClipPanelSub = "открытие и каскад карточек",
            animClipDelete = "удаление из буфера",
            animClipDeleteSub = "анимация смахивания карточки",
            animQuickPopup = "меню удержания 123",
            animQuickPopupSub = "быстрая панель при удержании 123",
            animEmojiScroll = "прокрутка эмодзи",
            animEmojiScrollSub = "анимация эмодзи при скролле",
            animClipScroll = "прокрутка буфера",
            animClipScrollSub = "анимация карточек при скролле",
            typingLanguages = "языки",
            typingSection = "ввод и t9",
            disableAll = "отключить всё",
            t9Autocorrect = "автокоррекция t9",
            autoCaps = "авто-заглавные",
            doubleSpacePeriod = "точка двойным пробелом",
            smartPunctuation = "умная пунктуация",
            autocorrectStrength = "сила автокоррекции",
            autocorrectStrengthSub = "насколько активно исправляются опечатки",
            smartTapZones = "умные зоны нажатия",
            smartTapZonesSub = "расширяет область вероятных следующих букв",
            suggestionsBar = "панель подсказок",
            suggestionsBarSub = "кандидаты слов над клавиатурой",
            quick123PopupDelay = "задержка быстрого меню 123",
            altCharDelay = "задержка доп. символов",
            textExpander = "сниппеты текста",
            enableSnippets = "включить сниппеты",
            snippetsCount = "сниппеты (%d)",
            snippetsSub = "быстрые сокращения и фразы",
            openSnippets = "открыть сниппеты",
            privacyAndBlacklist = "приватность и чёрный список",
            incognitoMode = "режим инкогнито",
            incognitoAutoSub = "авто: включается в паролях и приватных вкладках",
            incognitoOnSub = "всегда вкл: не запоминает слова, нажатия и буфер",
            incognitoOffSub = "всегда выкл: защищены только поля паролей",
            wordBlacklistCount = "чёрный список (%d)",
            wordBlacklistSub = "скрыть ненужные слова из t9 и автокоррекции",
            openBlacklist = "открыть список",
            dictionariesCount = "словари (%d локальных слов)",
            keysAndHaptics = "клавиши и отклик",
            instantKeyCommit = "мгновенный ввод при касании",
            spacebarLabel = "подпись на пробеле",
            swipeSpaceLang = "свайп по пробелу для смены языка",
            holdSpaceCursor = "удержание пробела для курсора",
            swipeBackspaceDelete = "свайп по backspace для удаления слов",
            swipeDownHide = "свайп вниз по верхней панели для скрытия",
            otpPasteChip = "быстрая вставка одноразовых кодов",
            numberRow = "цифровой ряд",
            hapticsTitle = "виброотклик",
            hapticStrength = "сила виброотклика",
            hapticLight = "лёгкий",
            hapticMedium = "средний",
            hapticCrisp = "чёткий",
            expanderSubtitle = "разворачивание сокращений в фразы",
            expanderEmpty = "сниппетов пока нет",
            expanderEmptySub = "добавьте триггер вроде «omw» → «on my way»",
            expanderAddSnippet = "добавить сниппет",
            expanderOnSpace = "по пробелу",
            expanderInstant = "мгновенно",
            expanderNewSnippet = "новый сниппет",
            expanderEditSnippet = "изменить сниппет",
            expanderRequireSpace = "требовать пробел",
            expanderAfterSpaceSub = "срабатывает после пробела",
            expanderImmediateSub = "срабатывает мгновенно",
            expanderTriggerLabel = "сокращение",
            expanderExpansionLabel = "фраза",
            blacklistSubtitle = "заблокированные слова не предлагаются и не запоминаются",
            blacklistEmpty = "чёрный список пуст",
            blacklistEmptySub = "добавьте опечатки или лишние слова, чтобы скрыть их в t9",
            blacklistWordLabel = "слово",
            openGithub = "открыть github"
        )

        val UK = AppStrings(
            langSystem = "системна",
            appLanguageTitle = "мова застосунку",
            appLanguageSummaryPrefix = "обрано",
            actionAdd = "додати",
            actionEdit = "змінити",
            actionDelete = "видалити",
            actionRemove = "прибрати",
            actionCancel = "скасувати",
            actionSave = "зберегти",
            actionReset = "скинути",
            actionApply = "застосувати",
            actionClearAll = "очистити все",
            actionOpen = "відкрити",
            homeGapLabel = "проміжок",
            sizeAndSpacing = "розміри та відступи",
            keyRadius = "заокруглення клавіш",
            funcRadius = "заокруглення функц. клавіш",
            topBarRadius = "заокруглення верхньої панелі",
            cardCorners = "заокруглення картки",
            horizontalGap = "горизонтальний проміжок",
            verticalGap = "вертикальний проміжок",
            keyTextSize = "розмір шрифту",
            stripsAndBorderTitle = "верхня/нижня стрічки та рамка",
            cardBorder = "межа картки",
            borderThickness = "товщина межі",
            topStripToggle = "верхня стрічка",
            topStripToggleSub = "окремий фон над карткою клавіатури",
            sharedStripHeight = "висота верхньої та нижньої стрічок",
            bottomStripHeight = "висота нижньої стрічки",
            bottomBackground = "фон нижньої стрічки",
            topBackground = "фон верхньої стрічки",
            recommendedSizeHint = "рекомендований розмір: %d × %d px",
            choosePhoto = "обрати фото з галереї",
            chooseVideoOrGif = "обрати відео або gif",
            clearMedia = "скинути",
            hexColorLabel = "hex-колір",
            applyHex = "застосувати",
            backdropModeDefault = "звичайний",
            backdropModeColor = "колір",
            backdropModePhoto = "фото",
            backdropModeVideo = "відео / gif",
            borderModeGlassRim = "glass rim",
            borderModeBorderless = "без рамки",
            smoothVideoLoop = "плавний перехід відео",
            floatingModeTitle = "плаваюче вікно",
            floatingModeToggle = "плаваюча клавіатура",
            floatingWidthLabel = "ширина вікна",
            spacebarLongPressTitle = "довге затискання пробілу",
            bottomStripToggle = "показувати нижню смугу",
            glassSpecularRim = "скляний відблиск рамки",
            keyBorders = "рамка клавіш",
            keyShadows = "тінь клавіш",
            keyPopup = "спливаючі клавіші",
            keyHints = "підказки на клавішах",
            showOnHardwareKeyboard = "показувати з фізичною клавіатурою",
            splitKeyboardTitle = "розділена клавіатура",
            splitAuto = "авто",
            splitOn = "увімк",
            splitOff = "вимк",
            appleColorEmoji = "apple color emoji",
            emojiDownloadingPct = "завантаження %d%%",
            emojiDownloading = "завантаження…",
            emojiOfflineActive = "вбудовано в офлайн-збірку · активний",
            emojiOfflineDisabled = "вбудовано в офлайн-збірку · вимк",
            emojiIosActive = "шрифт емодзі ios активний",
            emojiDownloadedDisabled = "завантажено · вимк",
            emojiOptionalDownload = "необов'язкове завантаження · інакше системний шрифт",
            emojiRemoveDesc = "видалити шрифт емодзі",
            emojiDownloadDesc = "завантажити",
            customThemes = "власні теми",
            addTheme = "додати тему",
            themeNewTitle = "нова тема",
            themeEditTitle = "редагувати тему",
            themeTray = "підкладка",
            themeKeys = "клавіші",
            themeFuncKeys = "функц. клавіші",
            themeText = "текст",
            themeAccent = "акцент",
            themeNameLabel = "назва",
            themePickColor = "вибір кольору: %s",
            themeBrightness = "яскравість",
            interactiveLayout = "інтерактивна розкладка",
            holdDragBottomHint = "утримуйте й перетягуйте нижні клавіші",
            keyLabelLanguage = "мова",
            keyLabelEmoji = "емодзі",
            keyLabelEnter = "введення",
            keyLabelComma = "кома (,)",
            keyLabelPeriod = "крапка (.)",
            bottomKeys = "нижні клавіші",
            topBar = "верхня панель",
            holdDragReorder = "утримуйте й перетягуйте для порядку",
            dimensions = "розміри",
            keyHeight = "висота клавіш",
            sidePadding = "бічні відступи",
            bottomPadding = "нижній відступ",
            spaceWidth = "ширина пробілу",
            commaAndPeriodWidth = "кома і крапка",
            enterWidth = "ширина enter",
            sym123Width = "ширина 123",
            hold123Title = "утримання 123",
            symbolsSection = "символи",
            tapToEditAdd = "натисніть для правки · + щоб додати",
            tapAnyKeyToReplace = "натисніть на будь-яку клавішу для заміни",
            addQuickSymbol = "додати швидкий символ",
            resetSymbols = "скинути символи",
            quick123Popup = "швидке меню 123",
            quick123PopupSub = "утримуйте 123 і проведіть для вставки",
            holdDelay = "затримка утримання",
            addSymbolTitle = "додати символ",
            replaceKeyTitle = "замінити клавішу",
            presetsLabel = "пресети:",
            backspaceLabel = "стерти",
            animPresetTitle = "пресет",
            animDescOff = "усі анімації клавіатури вимкнено",
            animDescMinimal = "чисте й швидке згасання без зайвого руху",
            animDescApple = "фірмова радіальна хвиля, ковзання та фізика",
            animDescPlayful = "пружні пружини та жива реакція клавіш",
            animDescCustom = "індивідуальне налаштування кожного переходу",
            animSymbolsHeader = "символи та шари",
            animSymEnter = "вхід у 123",
            animSymEnterSub = "відкриття цифр і символів",
            animSymReturn = "повернення abc",
            animSymReturnSub = "повернення до літер",
            animSymSwitch = "перемикання 123 ↔ #+=",
            animSymSwitchSub = "перехід між сторінками символів",
            animPanelsHeader = "панелі та спливаючі вікна",
            animEmojiPanel = "панель емодзі",
            animEmojiPanelSub = "відкриття та хвиля сітки",
            animClipPanel = "буфер обміну",
            animClipPanelSub = "відкриття та каскад карток",
            animClipDelete = "видалення з буфера",
            animClipDeleteSub = "анімація змахування картки",
            animQuickPopup = "меню утримання 123",
            animQuickPopupSub = "швидка панель при утриманні 123",
            animEmojiScroll = "прокрутка емодзі",
            animEmojiScrollSub = "анімація емодзі під час скролу",
            animClipScroll = "прокрутка буфера",
            animClipScrollSub = "анімація карток під час скролу",
            typingLanguages = "мови",
            typingSection = "введення та t9",
            disableAll = "вимкнути все",
            t9Autocorrect = "автокорекція t9",
            autoCaps = "авто-великі літери",
            doubleSpacePeriod = "крапка подвійним пробілом",
            smartPunctuation = "розумна пунктуація",
            autocorrectStrength = "сила автокорекції",
            autocorrectStrengthSub = "наскільки активно виправляються помилки",
            smartTapZones = "розумні зони натискання",
            smartTapZonesSub = "розширює область імовірних наступних літер",
            suggestionsBar = "панель підказок",
            suggestionsBarSub = "кандидати слів над клавіатурою",
            quick123PopupDelay = "затримка швидкого меню 123",
            altCharDelay = "затримка дод. символів",
            textExpander = "сніпети тексту",
            enableSnippets = "увімкнути сніпети",
            snippetsCount = "сніпети (%d)",
            snippetsSub = "швидкі скорочення та фрази",
            openSnippets = "відкрити сніпети",
            privacyAndBlacklist = "приватність і чорний список",
            incognitoMode = "режим інкогніто",
            incognitoAutoSub = "авто: вмикається в паролях і приватних вкладках",
            incognitoOnSub = "завжди увімк: не зберігає слова, натискання та буфер",
            incognitoOffSub = "завжди вимк: захищені лише поля паролів",
            wordBlacklistCount = "чорний список (%d)",
            wordBlacklistSub = "приховати небажані слова з t9 та автокорекції",
            openBlacklist = "відкрити список",
            dictionariesCount = "словники (%d локальних слів)",
            keysAndHaptics = "клавіші та відгук",
            instantKeyCommit = "миттєве введення при дотику",
            spacebarLabel = "підпис на пробілі",
            swipeSpaceLang = "свайп по пробілу для зміни мови",
            holdSpaceCursor = "утримання пробілу для курсора",
            swipeBackspaceDelete = "свайп по backspace для видалення слів",
            swipeDownHide = "свайп вниз по верхній панелі для приховування",
            otpPasteChip = "швидка вставка одноразових кодів",
            numberRow = "цифровий ряд",
            hapticsTitle = "вібровідгук",
            hapticStrength = "сила вібровідгуку",
            hapticLight = "легкий",
            hapticMedium = "середній",
            hapticCrisp = "чіткий",
            expanderSubtitle = "розгортання скорочень у фрази",
            expanderEmpty = "сніпетів поки немає",
            expanderEmptySub = "додайте тригер на кшталт «omw» → «on my way»",
            expanderAddSnippet = "додати сніпет",
            expanderOnSpace = "після пробілу",
            expanderInstant = "миттєво",
            expanderNewSnippet = "новий сніпет",
            expanderEditSnippet = "редагувати сніпет",
            expanderRequireSpace = "вимагати пробіл",
            expanderAfterSpaceSub = "спрацьовує після пробілу",
            expanderImmediateSub = "спрацьовує миттєво",
            expanderTriggerLabel = "скорочення",
            expanderExpansionLabel = "фраза",
            blacklistSubtitle = "заблоковані слова не пропонуються та не запам'ятовуються",
            blacklistEmpty = "чорний список порожній",
            blacklistEmptySub = "додайте помилки чи зайві слова, щоб приховати їх у t9",
            blacklistWordLabel = "слово",
            openGithub = "відкрити github"
        )

        private val byCode: Map<String, AppStrings> = mapOf(
            "en" to EN,
            "ru" to RU,
            "uk" to UK
        )

        fun forCode(resolvedCode: String): AppStrings = byCode[resolvedCode] ?: EN
    }
}

internal fun AppStrings.dictDisabledLabel(): String = when {
    this === AppStrings.RU -> "отключён"
    this === AppStrings.UK -> "вимкнено"
    else -> "disabled"
}

internal fun AppStrings.languageDisplayName(code: String): String = when (code) {
    "en" -> when {
        this === AppStrings.RU -> "английский"
        this === AppStrings.UK -> "англійська"
        else -> "english"
    }
    "ru" -> when {
        this === AppStrings.RU -> "русский"
        this === AppStrings.UK -> "російська"
        else -> "russian"
    }
    "uk" -> when {
        this === AppStrings.RU -> "украинский"
        this === AppStrings.UK -> "українська"
        else -> "ukrainian"
    }
    else -> KeyboardLayouts.languages[code]?.displayName ?: code
}

internal fun AppStrings.labelFor(mode: AutocorrectMode): String = when (mode) {
    AutocorrectMode.LIGHT -> when {
        this === AppStrings.RU -> "лёгкая"
        this === AppStrings.UK -> "легка"
        else -> "light"
    }
    AutocorrectMode.BALANCED -> when {
        this === AppStrings.RU -> "средняя"
        this === AppStrings.UK -> "середня"
        else -> "balanced"
    }
    AutocorrectMode.AGGRESSIVE -> when {
        this === AppStrings.RU -> "строгая"
        this === AppStrings.UK -> "сувора"
        else -> "aggressive"
    }
}

internal fun AppStrings.labelFor(mode: SmartTapMode): String = when (mode) {
    SmartTapMode.OFF -> when {
        this === AppStrings.RU -> "выкл"
        this === AppStrings.UK -> "вимк"
        else -> "off"
    }
    SmartTapMode.BALANCED -> when {
        this === AppStrings.RU -> "баланс"
        this === AppStrings.UK -> "баланс"
        else -> "balanced"
    }
    SmartTapMode.STRONG -> when {
        this === AppStrings.RU -> "сильно"
        this === AppStrings.UK -> "сильно"
        else -> "strong"
    }
}

internal fun AppStrings.labelFor(mode: CandidateBarMode): String = when (mode) {
    CandidateBarMode.OFF -> when {
        this === AppStrings.RU -> "выкл"
        this === AppStrings.UK -> "вимк"
        else -> "off"
    }
    CandidateBarMode.SEPARATE -> when {
        this === AppStrings.RU -> "отдельно"
        this === AppStrings.UK -> "окремо"
        else -> "separate"
    }
    CandidateBarMode.INLINE -> when {
        this === AppStrings.RU -> "в строке"
        this === AppStrings.UK -> "у рядку"
        else -> "inline"
    }
    CandidateBarMode.DYNAMIC -> when {
        this === AppStrings.RU -> "динамично"
        this === AppStrings.UK -> "динамічно"
        else -> "dynamic"
    }
}

internal fun AppStrings.labelFor(mode: IncognitoMode): String = when (mode) {
    IncognitoMode.AUTO -> when {
        this === AppStrings.RU -> "авто"
        this === AppStrings.UK -> "авто"
        else -> "auto"
    }
    IncognitoMode.ALWAYS_ON -> when {
        this === AppStrings.RU -> "всегда"
        this === AppStrings.UK -> "завжди"
        else -> "always on"
    }
    IncognitoMode.ALWAYS_OFF -> when {
        this === AppStrings.RU -> "выкл"
        this === AppStrings.UK -> "вимк"
        else -> "always off"
    }
}

internal fun AppStrings.labelFor(btn: TopBarButton): String = when (btn) {
    TopBarButton.EMOJI -> when {
        this === AppStrings.RU -> "эмодзи"
        this === AppStrings.UK -> "емодзі"
        else -> "emoji"
    }
    TopBarButton.CLIPBOARD -> when {
        this === AppStrings.RU -> "буфер"
        this === AppStrings.UK -> "буфер"
        else -> "clipboard"
    }
    TopBarButton.SELECT_ALL -> when {
        this === AppStrings.RU -> "выбрать всё"
        this === AppStrings.UK -> "вибрати все"
        else -> "select all"
    }
    TopBarButton.COPY -> when {
        this === AppStrings.RU -> "копировать"
        this === AppStrings.UK -> "копіювати"
        else -> "copy"
    }
    TopBarButton.PASTE -> when {
        this === AppStrings.RU -> "вставить"
        this === AppStrings.UK -> "вставити"
        else -> "paste"
    }
    TopBarButton.CUT -> when {
        this === AppStrings.RU -> "вырезать"
        this === AppStrings.UK -> "вирізати"
        else -> "cut"
    }
    TopBarButton.UNDO -> when {
        this === AppStrings.RU -> "отменить"
        this === AppStrings.UK -> "скасувати"
        else -> "undo"
    }
    TopBarButton.FLOATING -> when {
        this === AppStrings.RU -> "плавающая"
        this === AppStrings.UK -> "плаваюча"
        else -> "floating"
    }
    TopBarButton.SPLIT -> when {
        this === AppStrings.RU -> "разделение"
        this === AppStrings.UK -> "розділення"
        else -> "split"
    }
    TopBarButton.ONE_HANDED -> when {
        this === AppStrings.RU -> "одной рукой"
        this === AppStrings.UK -> "однією рукою"
        else -> "one-handed"
    }
}

internal fun AppStrings.labelFor(action: SpacebarLongPressAction): String = when (action) {
    SpacebarLongPressAction.CURSOR -> when {
        this === AppStrings.RU -> "курсор"
        this === AppStrings.UK -> "курсор"
        else -> "cursor"
    }
    SpacebarLongPressAction.SPLIT_KEYBOARD -> when {
        this === AppStrings.RU -> "разделить"
        this === AppStrings.UK -> "розділити"
        else -> "split"
    }
    SpacebarLongPressAction.FLOATING_MODE -> when {
        this === AppStrings.RU -> "плавающая"
        this === AppStrings.UK -> "плаваюча"
        else -> "floating"
    }
    SpacebarLongPressAction.ONE_HANDED -> when {
        this === AppStrings.RU -> "одной рукой"
        this === AppStrings.UK -> "однією рукою"
        else -> "one-handed"
    }
    SpacebarLongPressAction.SWITCH_LANGUAGE -> when {
        this === AppStrings.RU -> "язык"
        this === AppStrings.UK -> "мова"
        else -> "language"
    }
    SpacebarLongPressAction.NONE -> when {
        this === AppStrings.RU -> "выкл"
        this === AppStrings.UK -> "вимк"
        else -> "off"
    }
}

internal fun AppStrings.labelFor(preset: AnimationPreset): String = when (preset) {
    AnimationPreset.OFF -> when {
        this === AppStrings.RU -> "выкл"
        this === AppStrings.UK -> "вимк"
        else -> "off"
    }
    AnimationPreset.BALANCED -> when {
        this === AppStrings.RU -> "баланс"
        this === AppStrings.UK -> "баланс"
        else -> "balanced"
    }
    AnimationPreset.FLUID -> when {
        this === AppStrings.RU -> "плавно"
        this === AppStrings.UK -> "плавно"
        else -> "fluid"
    }
    AnimationPreset.CUSTOM -> when {
        this === AppStrings.RU -> "свои"
        this === AppStrings.UK -> "власні"
        else -> "custom"
    }
}

internal fun AppStrings.labelFor(anim: SymEnterAnim): String = when (anim) {
    SymEnterAnim.NONE -> when { this === AppStrings.RU -> "выкл"; this === AppStrings.UK -> "вимк"; else -> "off" }
    SymEnterAnim.WAVE -> when { this === AppStrings.RU -> "волна"; this === AppStrings.UK -> "хвиля"; else -> "wave" }
    SymEnterAnim.SLIDE_UP -> when { this === AppStrings.RU -> "сдвиг"; this === AppStrings.UK -> "зсув"; else -> "slide" }
    SymEnterAnim.SCALE -> when { this === AppStrings.RU -> "масштаб"; this === AppStrings.UK -> "масштаб"; else -> "scale" }
    SymEnterAnim.FADE -> when { this === AppStrings.RU -> "плавно"; this === AppStrings.UK -> "згасання"; else -> "fade" }
}

internal fun AppStrings.labelFor(anim: SymReturnAnim): String = when (anim) {
    SymReturnAnim.NONE -> when { this === AppStrings.RU -> "выкл"; this === AppStrings.UK -> "вимк"; else -> "off" }
    SymReturnAnim.WAVE -> when { this === AppStrings.RU -> "волна"; this === AppStrings.UK -> "хвиля"; else -> "wave" }
    SymReturnAnim.SLIDE_DOWN -> when { this === AppStrings.RU -> "сдвиг"; this === AppStrings.UK -> "зсув"; else -> "slide" }
    SymReturnAnim.SCALE -> when { this === AppStrings.RU -> "масштаб"; this === AppStrings.UK -> "масштаб"; else -> "scale" }
    SymReturnAnim.FADE -> when { this === AppStrings.RU -> "плавно"; this === AppStrings.UK -> "згасання"; else -> "fade" }
}

internal fun AppStrings.labelFor(anim: SymSwitchAnim): String = when (anim) {
    SymSwitchAnim.NONE -> when { this === AppStrings.RU -> "выкл"; this === AppStrings.UK -> "вимк"; else -> "off" }
    SymSwitchAnim.WAVE -> when { this === AppStrings.RU -> "волна"; this === AppStrings.UK -> "хвиля"; else -> "wave" }
    SymSwitchAnim.SLIDE -> when { this === AppStrings.RU -> "сдвиг"; this === AppStrings.UK -> "зсув"; else -> "slide" }
    SymSwitchAnim.SCALE -> when { this === AppStrings.RU -> "масштаб"; this === AppStrings.UK -> "масштаб"; else -> "scale" }
    SymSwitchAnim.FADE -> when { this === AppStrings.RU -> "плавно"; this === AppStrings.UK -> "згасання"; else -> "fade" }
}

internal fun AppStrings.labelFor(anim: PanelAnim): String = when (anim) {
    PanelAnim.NONE -> when { this === AppStrings.RU -> "выкл"; this === AppStrings.UK -> "вимк"; else -> "off" }
    PanelAnim.WAVE -> when { this === AppStrings.RU -> "волна"; this === AppStrings.UK -> "хвиля"; else -> "wave" }
    PanelAnim.SLIDE_UP -> when { this === AppStrings.RU -> "сдвиг"; this === AppStrings.UK -> "зсув"; else -> "slide" }
    PanelAnim.SCALE -> when { this === AppStrings.RU -> "масштаб"; this === AppStrings.UK -> "масштаб"; else -> "scale" }
    PanelAnim.FADE -> when { this === AppStrings.RU -> "плавно"; this === AppStrings.UK -> "згасання"; else -> "fade" }
}

internal fun AppStrings.labelFor(anim: ClipDeleteAnim): String = when (anim) {
    ClipDeleteAnim.NONE -> when { this === AppStrings.RU -> "выкл"; this === AppStrings.UK -> "вимк"; else -> "off" }
    ClipDeleteAnim.FLY_RIGHT -> when { this === AppStrings.RU -> "вправо"; this === AppStrings.UK -> "праворуч"; else -> "fly right" }
    ClipDeleteAnim.SHRINK_FADE -> when { this === AppStrings.RU -> "сжатие"; this === AppStrings.UK -> "стиснення"; else -> "shrink" }
    ClipDeleteAnim.SLIDE_LEFT -> when { this === AppStrings.RU -> "влево"; this === AppStrings.UK -> "ліворуч"; else -> "slide left" }
}

internal fun AppStrings.labelFor(anim: QuickPopupAnim): String = when (anim) {
    QuickPopupAnim.NONE -> when { this === AppStrings.RU -> "выкл"; this === AppStrings.UK -> "вимк"; else -> "off" }
    QuickPopupAnim.POP -> when { this === AppStrings.RU -> "всплеск"; this === AppStrings.UK -> "поява"; else -> "pop" }
    QuickPopupAnim.FADE -> when { this === AppStrings.RU -> "плавно"; this === AppStrings.UK -> "згасання"; else -> "fade" }
    QuickPopupAnim.SLIDE_UP -> when { this === AppStrings.RU -> "сдвиг"; this === AppStrings.UK -> "зсув"; else -> "slide" }
}

internal fun AppStrings.labelFor(anim: ScrollAnim): String = when (anim) {
    ScrollAnim.NONE -> when { this === AppStrings.RU -> "выкл"; this === AppStrings.UK -> "вимк"; else -> "off" }
    ScrollAnim.FADE -> when { this === AppStrings.RU -> "плавно"; this === AppStrings.UK -> "згасання"; else -> "fade" }
    ScrollAnim.SCALE -> when { this === AppStrings.RU -> "масштаб"; this === AppStrings.UK -> "масштаб"; else -> "scale" }
    ScrollAnim.SLIDE -> when { this === AppStrings.RU -> "сдвиг"; this === AppStrings.UK -> "зсув"; else -> "slide" }
    ScrollAnim.WAVE -> when { this === AppStrings.RU -> "волна"; this === AppStrings.UK -> "хвиля"; else -> "wave" }
}

internal fun AppStrings.topStripHeightLabel(): String = when {
    this === AppStrings.RU -> "высота верхней полосы"
    this === AppStrings.UK -> "висота верхньої смуги"
    else -> "top strip height"
}

internal fun AppStrings.bottomStripSectionTitle(): String = when {
    this === AppStrings.RU -> "нижняя полоса"
    this === AppStrings.UK -> "нижня смуга"
    else -> "bottom strip"
}

internal fun AppStrings.topStripSectionTitle(): String = when {
    this === AppStrings.RU -> "верхняя полоса"
    this === AppStrings.UK -> "верхня смуга"
    else -> "top strip"
}

internal fun AppStrings.statusOffLabel(): String = when {
    this === AppStrings.RU -> "выкл"
    this === AppStrings.UK -> "вимк"
    else -> "off"
}

internal fun AppStrings.cornerRadiusHintLabel(stripDp: Int, cornerDp: Int): String = when {
    this === AppStrings.RU -> "$stripDp dp + $cornerDp dp скругление углов"
    this === AppStrings.UK -> "$stripDp dp + $cornerDp dp заокруглення кутів"
    else -> "$stripDp dp + $cornerDp dp corner radius"
}

internal fun AppStrings.collapseLabel(): String = when {
    this === AppStrings.RU -> "свернуть"
    this === AppStrings.UK -> "згорнути"
    else -> "collapse"
}

internal fun AppStrings.expandLabel(): String = when {
    this === AppStrings.RU -> "развернуть"
    this === AppStrings.UK -> "розгорнути"
    else -> "expand"
}

internal fun AppStrings.labelFor(mode: ThemeMode): String = when (mode) {
    ThemeMode.IOS_CLASSIC -> when { this === AppStrings.RU -> "классическая ios"; this === AppStrings.UK -> "класична ios"; else -> "ios classic" }
    ThemeMode.IOS_26_GLASS -> when { this === AppStrings.RU -> "ios 26 стекло"; this === AppStrings.UK -> "ios 26 скло"; else -> "ios 26" }
    ThemeMode.GRAPHITE_SCREENSHOT -> when { this === AppStrings.RU -> "графитовая"; this === AppStrings.UK -> "графітова"; else -> "graphite" }
    ThemeMode.MATERIAL_YOU -> "material you"
    ThemeMode.OLED_PURE -> when { this === AppStrings.RU -> "oled чёрная"; this === AppStrings.UK -> "oled чорна"; else -> "oled black" }
    ThemeMode.CUSTOM -> when { this === AppStrings.RU -> "своя тема"; this === AppStrings.UK -> "власна тема"; else -> "custom" }
}

internal fun AppStrings.themeBrightnessTitle(): String = when {
    this === AppStrings.RU -> "режим темы"
    this === AppStrings.UK -> "режим теми"
    else -> "appearance mode"
}

internal fun AppStrings.labelFor(mode: ThemeBrightnessMode): String = when (mode) {
    ThemeBrightnessMode.AUTO -> when { this === AppStrings.RU -> "авто"; this === AppStrings.UK -> "авто"; else -> "auto" }
    ThemeBrightnessMode.LIGHT -> when { this === AppStrings.RU -> "светлая"; this === AppStrings.UK -> "світла"; else -> "light" }
    ThemeBrightnessMode.DARK -> when { this === AppStrings.RU -> "тёмная"; this === AppStrings.UK -> "темна"; else -> "dark" }
}

internal fun AppStrings.imeFullWidthLabel(): String = when {
    this === AppStrings.RU -> "на всю ширину"
    this === AppStrings.UK -> "на всю ширину"
    else -> "full width"
}

internal fun AppStrings.oneHandedFlipLabel(): String = when {
    this === AppStrings.RU -> "сменить сторону"
    this === AppStrings.UK -> "змінити сторону"
    else -> "switch side"
}

internal fun AppStrings.floatingDockLabel(): String = when {
    this === AppStrings.RU -> "прикрепить"
    this === AppStrings.UK -> "закріпити"
    else -> "dock"
}

internal fun AppStrings.floatingCenterLabel(): String = when {
    this === AppStrings.RU -> "по центру"
    this === AppStrings.UK -> "по центру"
    else -> "center"
}

internal fun AppStrings.clipClearLabel(): String = when {
    this === AppStrings.RU -> "очистить"
    this === AppStrings.UK -> "очистити"
    else -> "clear"
}

internal fun AppStrings.clipTabLabel(pinned: Boolean): String = if (pinned) {
    when { this === AppStrings.RU -> "закреплено"; this === AppStrings.UK -> "закріплено"; else -> "pinned" }
} else {
    when { this === AppStrings.RU -> "недавние"; this === AppStrings.UK -> "нещодавні"; else -> "recent" }
}

internal fun AppStrings.clipEmptyLabel(pinned: Boolean): String = if (pinned) {
    when { this === AppStrings.RU -> "закреплённых записей нет"; this === AppStrings.UK -> "закріплених записів немає"; else -> "no pinned clips yet" }
} else {
    when { this === AppStrings.RU -> "буфер обмена пуст"; this === AppStrings.UK -> "буфер обміну порожній"; else -> "clipboard is empty" }
}

internal fun AppStrings.emojiSearchLabel(): String = when {
    this === AppStrings.RU -> "поиск эмодзи"
    this === AppStrings.UK -> "пошук емодзі"
    else -> "search emoji"
}

internal fun AppStrings.emojiRecentLabel(): String = when {
    this === AppStrings.RU -> "недавние"
    this === AppStrings.UK -> "нещодавні"
    else -> "recent"
}

internal fun AppStrings.emojiEmptyRecentLabel(): String = when {
    this === AppStrings.RU -> "недавних эмодзи пока нет"
    this === AppStrings.UK -> "нещодавніх емодзі поки немає"
    else -> "no recent emojis yet"
}

internal fun AppStrings.emojiNoMatchLabel(): String = when {
    this === AppStrings.RU -> "ничего не найдено"
    this === AppStrings.UK -> "нічого не знайдено"
    else -> "no matches"
}

internal fun AppStrings.emojiCategoryLabel(rawTitle: String): String = when (rawTitle.lowercase()) {
    "recent" -> emojiRecentLabel()
    "smileys" -> when { this === AppStrings.RU -> "смайлы"; this === AppStrings.UK -> "смайли"; else -> "smileys" }
    "people" -> when { this === AppStrings.RU -> "люди"; this === AppStrings.UK -> "люди"; else -> "people" }
    "animals" -> when { this === AppStrings.RU -> "животные"; this === AppStrings.UK -> "тварини"; else -> "animals" }
    "food" -> when { this === AppStrings.RU -> "еда"; this === AppStrings.UK -> "їжа"; else -> "food" }
    "travel" -> when { this === AppStrings.RU -> "путешествия"; this === AppStrings.UK -> "подорожі"; else -> "travel" }
    "activities" -> when { this === AppStrings.RU -> "занятия"; this === AppStrings.UK -> "заняття"; else -> "activities" }
    "objects" -> when { this === AppStrings.RU -> "предметы"; this === AppStrings.UK -> "предмети"; else -> "objects" }
    "symbols" -> when { this === AppStrings.RU -> "символы"; this === AppStrings.UK -> "символи"; else -> "symbols" }
    "flags" -> when { this === AppStrings.RU -> "флаги"; this === AppStrings.UK -> "прапори"; else -> "flags" }
    else -> rawTitle.lowercase()
}

internal fun AppStrings.topBarSearchLabel(): String = when {
    this === AppStrings.RU -> "поиск"
    this === AppStrings.UK -> "пошук"
    else -> "search"
}

internal fun AppStrings.topBarCloseSearchDesc(): String = when {
    this === AppStrings.RU -> "закрыть поиск"
    this === AppStrings.UK -> "закрити пошук"
    else -> "close search"
}

internal fun AppStrings.topBarDismissDesc(): String = when {
    this === AppStrings.RU -> "скрыть"
    this === AppStrings.UK -> "приховати"
    else -> "dismiss"
}

internal fun AppStrings.topBarSensitiveDesc(): String = when {
    this === AppStrings.RU -> "приватное поле"
    this === AppStrings.UK -> "приватне поле"
    else -> "sensitive"
}

internal fun AppStrings.topBarPastePasswordLabel(): String = when {
    this === AppStrings.RU -> "вставить пароль ••••••••"
    this === AppStrings.UK -> "вставити пароль ••••••••"
    else -> "paste password ••••••••"
}

internal fun AppStrings.spacebarCursorLabel(): String = when {
    this === AppStrings.RU -> "курсор"
    this === AppStrings.UK -> "курсор"
    else -> "cursor"
}

internal fun AppStrings.stylePresetsTitle(): String = when {
    this === AppStrings.RU -> "пресеты стиля"
    this === AppStrings.UK -> "пресети стилю"
    else -> "style presets"
}

internal fun AppStrings.labelFor(preset: StylePreset): String = when (preset) {
    StylePreset.MINIMAL -> when { this === AppStrings.RU -> "минимал"; this === AppStrings.UK -> "мінімал"; else -> "minimal" }
    StylePreset.IOS_26_GLASS -> when { this === AppStrings.RU -> "стекло"; this === AppStrings.UK -> "скло"; else -> "glass" }
    StylePreset.CLASSIC -> when { this === AppStrings.RU -> "классика"; this === AppStrings.UK -> "класика"; else -> "classic" }
    StylePreset.COMPACT -> when { this === AppStrings.RU -> "компакт"; this === AppStrings.UK -> "компакт"; else -> "compact" }
}

internal fun AppStrings.formFactorTitle(): String = when {
    this === AppStrings.RU -> "форм-фактор и режимы"
    this === AppStrings.UK -> "форм-фактор і режими"
    else -> "form factor & modes"
}

internal fun AppStrings.oneHandedModeTitle(): String = when {
    this === AppStrings.RU -> "управление одной рукой"
    this === AppStrings.UK -> "керування однією рукою"
    else -> "one-handed mode"
}

internal fun AppStrings.labelFor(mode: OneHandedMode): String = when (mode) {
    OneHandedMode.OFF -> when { this === AppStrings.RU -> "выкл"; this === AppStrings.UK -> "вимк"; else -> "off" }
    OneHandedMode.LEFT -> when { this === AppStrings.RU -> "слева"; this === AppStrings.UK -> "ліворуч"; else -> "left" }
    OneHandedMode.RIGHT -> when { this === AppStrings.RU -> "справа"; this === AppStrings.UK -> "праворуч"; else -> "right" }
}

internal fun AppStrings.visualDetailsTitle(): String = when {
    this === AppStrings.RU -> "детали и эффекты"
    this === AppStrings.UK -> "деталі та ефекти"
    else -> "visual details"
}

internal fun AppStrings.syncConcentricLabel(): String = when {
    this === AppStrings.RU -> "синхронизировать концентричность"
    this === AppStrings.UK -> "синхронізувати концентричність"
    else -> "sync concentric radii"
}

internal fun AppStrings.introSkip(): String = when {
    this === AppStrings.RU -> "пропустить"
    this === AppStrings.UK -> "пропустити"
    else -> "skip"
}

internal fun AppStrings.introNext(): String = when {
    this === AppStrings.RU -> "далее"
    this === AppStrings.UK -> "далі"
    else -> "next"
}

internal fun AppStrings.introDone(): String = when {
    this === AppStrings.RU -> "начать"
    this === AppStrings.UK -> "почати"
    else -> "get started"
}

internal fun AppStrings.introReplayTitle(): String = when {
    this === AppStrings.RU -> "гид по жестам и фишкам"
    this === AppStrings.UK -> "гід по жестах і фішках"
    else -> "interactive gesture tour"
}

internal fun AppStrings.introReplaySubtitle(): String = when {
    this === AppStrings.RU -> "короткий обзор неочевидных возможностей"
    this === AppStrings.UK -> "короткий огляд неочевидних можливостей"
    else -> "quick visual walkthrough of hidden gestures"
}

internal fun AppStrings.introSlide1Title(): String = when {
    this === AppStrings.RU -> "свайп по backspace"
    this === AppStrings.UK -> "свайп по backspace"
    else -> "swipe on backspace"
}

internal fun AppStrings.introSlide1Desc(): String = when {
    this === AppStrings.RU -> "тяните влево для удаления по словам, а вправо не отрывая палец — чтобы мгновенно вернуть удалённое."
    this === AppStrings.UK -> "тягніть ліворуч для видалення по словах, а праворуч не відриваючи палець — щоб миттєво повернути видалене."
    else -> "slide left to delete word by word, then slide right without lifting to restore what you just removed."
}

internal fun AppStrings.introSlide2Title(): String = when {
    this === AppStrings.RU -> "быстрые символы на 123"
    this === AppStrings.UK -> "швидкі символи на 123"
    else -> "quick symbols on 123"
}

internal fun AppStrings.introSlide2Desc(): String = when {
    this === AppStrings.RU -> "удерживайте 123 для мгновенной вставки * \" ` без переключения раскладки — как альт-символы на буквах."
    this === AppStrings.UK -> "утримуйте 123 для миттєвої вставки * \" ` без перемикання розкладки — як альт-символи на літерах."
    else -> "hold 123 to pop up quick symbols without leaving letters — just like alternate characters on letter keys."
}

internal fun AppStrings.introSlide3Title(): String = when {
    this === AppStrings.RU -> "пробел: язык и курсор"
    this === AppStrings.UK -> "пробіл: мова і курсор"
    else -> "spacebar trackpad & language"
}

internal fun AppStrings.introSlide3Desc(): String = when {
    this === AppStrings.RU -> "свайпайте пробел влево/вправо для смены языка или удерживайте, чтобы двигать курсор и менять режим."
    this === AppStrings.UK -> "свайпайте пробіл ліворуч/праворуч для зміни мови або утримуйте, щоб рухати курсор і змінювати режим."
    else -> "swipe across the spacebar to switch languages, or hold it to scrub the cursor and toggle modes."
}

internal fun AppStrings.introSlide4Title(): String = when {
    this === AppStrings.RU -> "двойные действия в топ-баре"
    this === AppStrings.UK -> "подвійні дії в топ-барі"
    else -> "top bar dual actions"
}

internal fun AppStrings.introSlide4Desc(): String = when {
    this === AppStrings.RU -> "короткое нажатие открывает инструмент, а долгое удержание любой кнопки запускает второе настраиваемое действие."
    this === AppStrings.UK -> "коротке натискання відкриває інструмент, а довге утримання будь-якої кнопки запускає другу налаштовувану дію."
    else -> "tap any top-bar button for its primary tool, or press and hold to trigger a custom secondary action."
}

internal fun AppStrings.introSlide5Title(): String = when {
    this === AppStrings.RU -> "умный буфер обмена"
    this === AppStrings.UK -> "розумний буфер обміну"
    else -> "smart clipboard manager"
}

internal fun AppStrings.introSlide5Desc(): String = when {
    this === AppStrings.RU -> "удерживайте запись, чтобы закрепить её навсегда, или смахните вправо для быстрого удаления."
    this === AppStrings.UK -> "утримуйте запис, щоб закріпити його назавжди, або змахніть праворуч для швидкого видалення."
    else -> "press and hold any clip to pin it, or swipe right to reveal the delete button."
}

internal fun AppStrings.introSlide6Title(): String = when {
    this === AppStrings.RU -> "плавающий режим и стыковка"
    this === AppStrings.UK -> "плаваючий режим і стикування"
    else -> "floating card & snap dock"
}

internal fun AppStrings.introSlide6Desc(): String = when {
    this === AppStrings.RU -> "перетаскивайте клавиатуру за нижнюю ручку в любое место экрана или потяните вниз до щелчка для возврата."
    this === AppStrings.UK -> "перетягуйте клавіатуру за нижню ручку в будь-яке місце екрана або потягніть донизу до клацання для повернення."
    else -> "drag the bottom pill to float anywhere on screen, or pull down until it snaps back into place."
}

internal fun AppStrings.introDemoTopTap(): String = when {
    this === AppStrings.RU -> "нажатие → буфер обмена"
    this === AppStrings.UK -> "натиск → буфер обміну"
    else -> "tap → clipboard"
}

internal fun AppStrings.introDemoTopHold(): String = when {
    this === AppStrings.RU -> "удержание → второе действие"
    this === AppStrings.UK -> "утримання → друга дія"
    else -> "hold → secondary action"
}

internal fun AppStrings.introDemoClip1(): String = when {
    this === AppStrings.RU -> "закрепить удержанием"
    this === AppStrings.UK -> "закріпити утриманням"
    else -> "hold to pin clip"
}

internal fun AppStrings.introDemoClip2(): String = when {
    this === AppStrings.RU -> "свайп вправо → удалить"
    this === AppStrings.UK -> "свайп праворуч → видалити"
    else -> "swipe right → delete"
}

internal fun AppStrings.backupExportedMsg(): String = when {
    this === AppStrings.RU -> "бэкап сохранён"
    this === AppStrings.UK -> "бекап збережено"
    else -> "backup exported"
}

internal fun AppStrings.backupExportFailedMsg(): String = when {
    this === AppStrings.RU -> "ошибка экспорта"
    this === AppStrings.UK -> "помилка експорту"
    else -> "export failed"
}

internal fun AppStrings.backupRestoredMsg(applied: Int, skipped: Int): String = when {
    this === AppStrings.RU -> if (skipped > 0) "восстановлено $applied настроек · пропущено $skipped" else "восстановлено $applied настроек"
    this === AppStrings.UK -> if (skipped > 0) "відновлено $applied налаштувань · пропущено $skipped" else "відновлено $applied налаштувань"
    else -> if (skipped > 0) "restored $applied settings · $skipped skipped" else "restored $applied settings"
}

internal fun AppStrings.backupInvalidMsg(): String = when {
    this === AppStrings.RU -> "неверный файл бэкапа"
    this === AppStrings.UK -> "невірний файл бекапу"
    else -> "invalid backup file"
}

internal fun AppStrings.emojiFontDownloadFailedMsg(): String = when {
    this === AppStrings.RU -> "не удалось скачать шрифт apple emoji"
    this === AppStrings.UK -> "не вдалося завантажити шрифт apple emoji"
    else -> "failed to download apple emoji font"
}

internal fun AppStrings.dictDownloadFailedMsg(title: String): String = when {
    this === AppStrings.RU -> "не удалось скачать словарь: $title"
    this === AppStrings.UK -> "не вдалося завантажити словник: $title"
    else -> "failed to download $title dictionary"
}

internal fun AppStrings.introDemoWord1(): String = when {
    this === AppStrings.RU -> "привет"
    this === AppStrings.UK -> "привіт"
    else -> "hello"
}

internal fun AppStrings.introDemoWord2(): String = when {
    this === AppStrings.RU -> "мир"
    this === AppStrings.UK -> "світ"
    else -> "world"
}

internal fun AppStrings.introDemoLangSwitch(): String = when {
    this === AppStrings.RU -> "ru  ⇄  en"
    this === AppStrings.UK -> "uk  ⇄  en"
    else -> "en  ⇄  ru"
}

internal fun AppStrings.introDemoCursor(): String = when {
    this === AppStrings.RU -> "←  курсор  →"
    this === AppStrings.UK -> "←  курсор  →"
    else -> "←  cursor  →"
}

internal fun AppStrings.introDemoSpaceLabel(): String = when {
    this === AppStrings.RU -> "пробел"
    this === AppStrings.UK -> "пробіл"
    else -> "space"
}

internal fun AppStrings.introDemoTapOpen(): String = when {
    this === AppStrings.RU -> "нажатие → открыть"
    this === AppStrings.UK -> "натиск → відкрити"
    else -> "tap → open"
}

internal fun AppStrings.introDemoHoldPastePin(): String = when {
    this === AppStrings.RU -> "удержание → вставить / закрепить"
    this === AppStrings.UK -> "утримання → вставити / закріпити"
    else -> "hold → paste / pin"
}

internal fun AppStrings.searchSettingsPlaceholder(): String = when {
    this === AppStrings.RU -> "поиск по настройкам или тест ввода..."
    this === AppStrings.UK -> "пошук по налаштуваннях або тест вводу..."
    else -> "search settings or test typing..."
}

internal fun AppStrings.searchClearDesc(): String = when {
    this === AppStrings.RU -> "очистить поиск"
    this === AppStrings.UK -> "очистити пошук"
    else -> "clear search"
}

internal fun AppStrings.searchNoResults(query: String): String = when {
    this === AppStrings.RU -> "по запросу «$query» настройки не найдены"
    this === AppStrings.UK -> "за запитом «$query» налаштування не знайдено"
    else -> "no settings found for \"$query\""
}

internal fun AppStrings.searchTryKeywordsHint(): String = when {
    this === AppStrings.RU -> "попробуйте: стекло, курсор, otp, вибро, фон, бекап"
    this === AppStrings.UK -> "спробуйте: скло, курсор, otp, вібро, фон, бекап"
    else -> "try: glass, cursor, otp, haptic, backdrop, backup"
}

internal fun AppStrings.searchBlacklistTitle(): String = when {
    this === AppStrings.RU -> "чёрный список слов"
    this === AppStrings.UK -> "чорний список слів"
    else -> "word blacklist"
}

internal fun AppStrings.searchDictionariesTitle(): String = when {
    this === AppStrings.RU -> "словари и обучение"
    this === AppStrings.UK -> "словники та навчання"
    else -> "dictionaries & learning"
}
