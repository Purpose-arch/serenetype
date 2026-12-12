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
    val neuralT9Title: String,
    val neuralT9BundledActive: String,
    val neuralT9BundledDisabled: String,
    val neuralT9Active: String,
    val neuralT9DownloadedDisabled: String,
    val neuralT9OptionalDownload: String,
    val neuralT9Downloading: String,
    val neuralT9DownloadingPct: String,
    val neuralT9DownloadDesc: String,
    val neuralT9RemoveDesc: String,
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
    val glideTyping: String,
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
            neuralT9Title = "neural context t9",
            neuralT9BundledActive = "local neural model · active",
            neuralT9BundledDisabled = "local neural model · disabled",
            neuralT9Active = "local neural model · active (~160 KB)",
            neuralT9DownloadedDisabled = "downloaded · disabled",
            neuralT9OptionalDownload = "optional download (~160 KB) · smarter context & typo fix",
            neuralT9Downloading = "downloading neural model…",
            neuralT9DownloadingPct = "downloading… %d%%",
            neuralT9DownloadDesc = "download neural t9 model",
            neuralT9RemoveDesc = "remove neural t9 model",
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
            glideTyping = "glide typing (swipe)",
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
            neuralT9Title = "нейросетевой т9",
            neuralT9BundledActive = "локальная нейросеть · активна",
            neuralT9BundledDisabled = "локальная нейросеть · отключена",
            neuralT9Active = "локальная нейросеть · активна (~160 КБ)",
            neuralT9DownloadedDisabled = "скачана · отключена",
            neuralT9OptionalDownload = "можно скачать (~160 КБ) · умный контекст и исправление",
            neuralT9Downloading = "загрузка нейросети…",
            neuralT9DownloadingPct = "загрузка… %d%%",
            neuralT9DownloadDesc = "скачать нейросеть т9",
            neuralT9RemoveDesc = "удалить нейросеть т9",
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
            glideTyping = "непрерывный ввод (свайп)",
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

        private val byCode: Map<String, AppStrings> = mapOf(
            "en" to EN,
            "ru" to RU
        )

        fun forCode(resolvedCode: String): AppStrings = byCode[resolvedCode] ?: EN
    }
}

private fun AppStrings.pick(en: String, ru: String): String =
    if (this === AppStrings.RU) ru else en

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
}

internal fun AppStrings.labelFor(action: SpacebarLongPressAction): String = when (action) {
    SpacebarLongPressAction.CURSOR -> pick("cursor", "курсор")
    SpacebarLongPressAction.SPLIT_KEYBOARD -> pick("split", "разделить")
    SpacebarLongPressAction.FLOATING_MODE -> pick("floating", "плавающая")
    SpacebarLongPressAction.ONE_HANDED -> pick("one-handed", "одной рукой")
    SpacebarLongPressAction.SWITCH_LANGUAGE -> pick("language", "язык")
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

internal fun AppStrings.emojiCategoryLabel(rawTitle: String): String = when (rawTitle.lowercase()) {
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
    else -> rawTitle.lowercase()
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

internal fun AppStrings.oneHandedModeTitle(): String = pick(
    "one-handed mode",
    "управление одной рукой"
)

internal fun AppStrings.labelFor(mode: OneHandedMode): String = when (mode) {
    OneHandedMode.OFF -> statusOffLabel()
    OneHandedMode.LEFT -> pick("left", "слева")
    OneHandedMode.RIGHT -> pick("right", "справа")
}

internal fun AppStrings.visualDetailsTitle(): String = pick(
    "visual details",
    "детали и эффекты"
)

internal fun AppStrings.syncConcentricLabel(): String = pick(
    "sync concentric radii",
    "синхронизировать концентричность"
)

internal fun AppStrings.introSkip(): String = pick(
    "skip",
    "пропустить"
)

internal fun AppStrings.introNext(): String = pick(
    "next",
    "далее"
)

internal fun AppStrings.introDone(): String = pick(
    "get started",
    "начать"
)

internal fun AppStrings.introReplayTitle(): String = pick(
    "interactive gesture tour",
    "гид по жестам и фишкам"
)

internal fun AppStrings.introReplaySubtitle(): String = pick(
    "quick visual walkthrough of hidden gestures",
    "короткий обзор неочевидных возможностей"
)

internal fun AppStrings.introSlide1Title(): String = pick(
    "swipe on backspace",
    "свайп по backspace"
)

internal fun AppStrings.introSlide1Desc(): String = pick(
    "slide left to delete word by word, then slide right without lifting to restore what you just removed.",
    "тяните влево для удаления по словам, а вправо не отрывая палец — чтобы мгновенно вернуть удалённое."
)

internal fun AppStrings.introSlide2Title(): String = pick(
    "quick symbols on 123",
    "быстрые символы на 123"
)

internal fun AppStrings.introSlide2Desc(): String = pick(
    "hold 123 to pop up quick symbols without leaving letters — just like alternate characters on letter keys.",
    "удерживайте 123 для мгновенной вставки * \" ` без переключения раскладки — как альт-символы на буквах."
)

internal fun AppStrings.introSlide3Title(): String = pick(
    "spacebar trackpad & language",
    "пробел: язык и курсор"
)

internal fun AppStrings.introSlide3Desc(): String = pick(
    "swipe across the spacebar to switch languages, or hold it to scrub the cursor and toggle modes.",
    "свайпайте пробел влево/вправо для смены языка или удерживайте, чтобы двигать курсор и менять режим."
)

internal fun AppStrings.introSlide4Title(): String = pick(
    "top bar dual actions",
    "двойные действия в топ-баре"
)

internal fun AppStrings.introSlide4Desc(): String = pick(
    "tap any top-bar button for its primary tool, or press and hold to trigger a custom secondary action.",
    "короткое нажатие открывает инструмент, а долгое удержание любой кнопки запускает второе настраиваемое действие."
)

internal fun AppStrings.introSlide5Title(): String = pick(
    "smart clipboard manager",
    "умный буфер обмена"
)

internal fun AppStrings.introSlide5Desc(): String = pick(
    "press and hold any clip to pin it, or swipe right to reveal the delete button.",
    "удерживайте запись, чтобы закрепить её навсегда, или смахните вправо для быстрого удаления."
)

internal fun AppStrings.introSlide6Title(): String = pick(
    "floating card & snap dock",
    "плавающий режим и стыковка"
)

internal fun AppStrings.introSlide6Desc(): String = pick(
    "drag the bottom pill to float anywhere on screen, or pull down until it snaps back into place.",
    "перетаскивайте клавиатуру за нижнюю ручку в любое место экрана или потяните вниз до щелчка для возврата."
)

internal fun AppStrings.introDemoTopTap(): String = pick("tap → clipboard", "нажатие → буфер обмена")
internal fun AppStrings.introDemoTopHold(): String = pick("hold → secondary action", "удержание → второе действие")
internal fun AppStrings.introDemoClip1(): String = pick("hold to pin clip", "закрепить удержанием")
internal fun AppStrings.introDemoClip2(): String = pick("swipe right → delete", "свайп вправо → удалить")

internal fun AppStrings.backupExportedMsg(): String = pick("backup exported", "бэкап сохранён")
internal fun AppStrings.backupExportFailedMsg(): String = pick("export failed", "ошибка экспорта")
internal fun AppStrings.backupRestoredMsg(applied: Int, skipped: Int): String = pick(
    if (skipped > 0) "restored $applied settings · $skipped skipped" else "restored $applied settings",
    if (skipped > 0) "восстановлено $applied настроек · пропущено $skipped" else "восстановлено $applied настроек"
)
internal fun AppStrings.backupInvalidMsg(): String = pick("invalid backup file", "неверный файл бэкапа")
internal fun AppStrings.emojiFontDownloadFailedMsg(): String = pick(
    "failed to download apple emoji font",
    "не удалось скачать шрифт apple emoji"
)
internal fun AppStrings.dictDownloadFailedMsg(title: String): String = pick(
    "failed to download $title dictionary",
    "не удалось скачать словарь: $title"
)

internal fun AppStrings.introDemoWord1(): String = pick("hello", "привет")
internal fun AppStrings.introDemoWord2(): String = pick("world", "мир")
internal fun AppStrings.introDemoLangSwitch(): String = pick("en  ⇄  ru", "ru  ⇄  en")
internal fun AppStrings.introDemoCursor(): String = pick("←  cursor  →", "←  курсор  →")
internal fun AppStrings.introDemoSpaceLabel(): String = pick("space", "пробел")
internal fun AppStrings.introDemoTapOpen(): String = pick("tap → open", "нажатие → открыть")
internal fun AppStrings.introDemoHoldPastePin(): String = pick("hold → paste / pin", "удержание → вставить / закрепить")

internal fun AppStrings.searchSettingsPlaceholder(): String = pick(
    "search settings or test typing...",
    "поиск по настройкам или тест ввода..."
)
internal fun AppStrings.searchClearDesc(): String = pick("clear search", "очистить поиск")
internal fun AppStrings.searchNoResults(query: String): String = pick(
    "no settings found for \"$query\"",
    "по запросу «$query» настройки не найдены"
)
internal fun AppStrings.searchTryKeywordsHint(): String = pick(
    "try: glass, cursor, otp, haptic, backdrop, backup",
    "попробуйте: стекло, курсор, otp, вибро, фон, бекап"
)
internal fun AppStrings.searchBlacklistTitle(): String = pick("word blacklist", "чёрный список слов")
internal fun AppStrings.searchDictionariesTitle(): String = pick("dictionaries & learning", "словари и обучение")

internal fun AppStrings.voiceListeningLabel(): String = pick(
    "listening...",
    "слушаю..."
)

internal fun AppStrings.voiceDeleteWordDesc(): String = pick(
    "delete word",
    "удалить слово"
)

internal fun AppStrings.voiceStopDesc(): String = pick(
    "stop voice",
    "остановить диктовку"
)

internal fun AppStrings.cardBackdropTitle(): String = pick(
    "keyboard wallpaper",
    "обои клавиатуры"
)

internal fun AppStrings.cardBackdropMediaTitle(): String = pick(
    "keyboard background",
    "задний фон клавиатуры"
)

internal fun AppStrings.cardBackdropDimLabel(): String = pick(
    "background dim",
    "затемнение фона"
)

internal fun AppStrings.cardBackdropStretchHint(): String = pick(
    "stretches to the bottom edge when bottom strip is off, or clips cleanly to the rounded card when on",
    "тянется до самого низа при выключенной нижней ленте или обрезается по скруглённой границе при включённой"
)

internal fun AppStrings.keyOpacityLabel(): String = pick(
    "key transparency",
    "прозрачность клавиш"
)

internal fun AppStrings.realLiquidGlassTitle(): String = pick(
    "real liquid glass",
    "реальный liquid glass"
)

internal fun AppStrings.liquidGlassTransparencyLabel(): String = pick(
    "liquid glass transparency",
    "прозрачность liquid glass"
)

internal fun AppStrings.realLiquidGlassSub(): String = pick(
    "keys refract and adapt live to photo or animated video background",
    "клавиши реагируют на фото и анимированный видео-фон в реальном времени"
)

internal fun AppStrings.cardBackdropBlurLabel(): String = pick(
    "wallpaper blur",
    "размытие обоев"
)

internal fun AppStrings.glideTrailAppearanceTitle(): String = pick(
    "glide typing trail",
    "след при свайпе"
)

internal fun AppStrings.glideTrailEnabledTitle(): String = pick(
    "show swipe trail",
    "показывать след свайпа"
)

internal fun AppStrings.glideTrailEnabledSub(): String = pick(
    "turn off for invisible gesture typing",
    "выключите для скрытого ввода жестами"
)

internal fun AppStrings.glideTrailStyleLabel(): String = pick(
    "trail style",
    "стиль следа"
)

internal fun AppStrings.glideTrailStyleLine(): String = pick(
    "line",
    "линия"
)

internal fun AppStrings.glideTrailStyleParticles(): String = pick(
    "custom symbols",
    "свои символы"
)

internal fun AppStrings.glideTrailWidthLabel(): String = pick(
    "line thickness",
    "толщина линии"
)

internal fun AppStrings.glideTrailSymbolsLabel(): String = pick(
    "letters, symbols or emojis",
    "буквы, символы или эмодзи"
)

internal fun AppStrings.glideTrailSymbolsHint(): String = pick(
    "type any letters, symbols or emojis (e.g. ✨❄️★a)",
    "введите буквы, символы или эмодзи (например ✨❄️★a)"
)

internal fun AppStrings.glideTrailPerSymbolSizeLabel(): String = pick(
    "selected symbol size",
    "размер выбранного символа"
)

internal fun AppStrings.glideTrailApplyAllSize(): String = pick(
    "all",
    "всем"
)

internal fun AppStrings.glideParticleCountLabel(): String = pick(
    "particle amount",
    "количество частиц"
)

internal fun AppStrings.glideParticleBehaviorLabel(): String = pick(
    "particle motion",
    "поведение частиц"
)

internal fun AppStrings.glideBehaviorFall(): String = pick(
    "fall",
    "падают"
)

internal fun AppStrings.glideBehaviorScatter(): String = pick(
    "scatter",
    "распыление"
)

internal fun AppStrings.glideBehaviorFloat(): String = pick(
    "float",
    "парят"
)

internal fun AppStrings.glideBehaviorBurst(): String = pick(
    "burst",
    "вспышка"
)


internal fun AppStrings.neuralModelDownloadFailedMsg(): String = pick(
    "could not download neural t9 model — check internet connection",
    "не удалось скачать нейросеть т9 — проверьте интернет",
)

internal fun AppStrings.winterSnowTitle(): String = pick(
    "winter snow",
    "новогодний снег"
)

internal fun AppStrings.snowfallTitle(): String = pick(
    "falling snow",
    "падающий снег"
)

internal fun AppStrings.snowfallSub(): String = pick(
    "snowflakes drifting across the keyboard",
    "снежинки на фоне и поверх клавиатуры"
)

internal fun AppStrings.snowLayerLabel(): String = pick(
    "layer",
    "план"
)

internal fun AppStrings.snowLayerBackground(): String = pick(
    "background",
    "задний"
)

internal fun AppStrings.snowLayerForeground(): String = pick(
    "foreground",
    "передний"
)

internal fun AppStrings.snowLayerBoth(): String = pick(
    "all planes",
    "все планы"
)

internal fun AppStrings.snowDirectionLabel(): String = pick(
    "direction",
    "направление"
)

internal fun AppStrings.snowDirectionStraight(): String = pick(
    "straight",
    "прямо"
)

internal fun AppStrings.snowDirectionLeft(deg: Int): String = pick(
    "$deg° left",
    "$deg° влево"
)

internal fun AppStrings.snowDirectionRight(deg: Int): String = pick(
    "$deg° right",
    "$deg° вправо"
)

internal fun AppStrings.snowSpeedLabel(): String = pick(
    "speed",
    "скорость"
)

internal fun AppStrings.keySnowCapsTitle(): String = pick(
    "snow on keys",
    "снег на клавишах"
)

internal fun AppStrings.keySnowCapsSub(): String = pick(
    "sculpted snow caps on every key",
    "объёмные снежные шапочки на всех кнопках"
)
