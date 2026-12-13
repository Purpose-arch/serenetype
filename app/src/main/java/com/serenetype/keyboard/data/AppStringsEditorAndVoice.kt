package com.serenetype.keyboard.data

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

internal fun AppStrings.borderGlassStretchTitle(): String = pick(
    "border glass stretch",
    "стеклянное растяжение границ",
    "скляне розтягнення меж"
)

internal fun AppStrings.borderGlassIntensityLabel(): String = pick(
    "border glass intensity",
    "интенсивность стекла границ",
    "інтенсивність скла меж"
)

internal fun AppStrings.borderGlassStretchSub(): String = pick(
    "liquid glass refraction along keyboard frame borders and media strips",
    "преломление liquid glass по краям рамки клавиатуры и полос фона",
    "заломлення liquid glass по краях рамки клавіатури та смуг фону"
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

internal fun AppStrings.bottomSideButtonsTitle(): String = pick(
    "bottom side buttons",
    "нижние боковые кнопки",
    "нижні бічні кнопки"
)

internal fun AppStrings.bottomLeftButtonLabel(): String = pick(
    "left button",
    "левая кнопка",
    "ліва кнопка"
)

internal fun AppStrings.bottomRightButtonLabel(): String = pick(
    "right button",
    "правая кнопка",
    "права кнопка"
)

internal fun AppStrings.labelFor(action: BottomSideButtonAction): String = when (action) {
    BottomSideButtonAction.EMOJI -> pick("emoji", "эмодзи", "емодзі")
    BottomSideButtonAction.LANGUAGE -> pick("language (globe)", "язык (глобус)", "мова (глобус)")
    BottomSideButtonAction.VOICE -> pick("voice input", "голосовой ввод", "голосове введення")
    BottomSideButtonAction.CLIPBOARD -> pick("clipboard", "буфер обмена", "буфер обміну")
    BottomSideButtonAction.SELECT_ALL -> pick("select all", "выделить всё", "виділити все")
    BottomSideButtonAction.COPY -> pick("copy", "копировать", "копіювати")
    BottomSideButtonAction.PASTE -> pick("paste", "вставить", "вставити")
    BottomSideButtonAction.CUT -> pick("cut", "вырезать", "вирізати")
    BottomSideButtonAction.UNDO -> pick("undo", "отменить", "скасувати")
    BottomSideButtonAction.REDO -> pick("redo", "повторить", "повторити")
    BottomSideButtonAction.FLOATING -> pick("floating mode", "плавающий режим", "плаваючий режим")
    BottomSideButtonAction.SPLIT -> pick("split keyboard", "разделённая", "розділена")
    BottomSideButtonAction.ONE_HANDED -> pick("one-handed", "одной рукой", "однією рукою")
    BottomSideButtonAction.TEXT_EDIT -> pick("cursor / edit", "курсор / правка", "курсор / правка")
    BottomSideButtonAction.SEARCH_PASTE -> pick("search / paste", "поиск / вставка", "пошук / вставка")
    BottomSideButtonAction.HIDE_KEYBOARD -> pick("hide keyboard", "скрыть", "сховати")
    BottomSideButtonAction.SETTINGS -> pick("settings", "настройки", "налаштування")
    BottomSideButtonAction.OFF -> pick("off", "выкл", "вимк")
}

internal fun AppStrings.voiceSectionTitle(): String = pick(
    "voice input",
    "голосовой ввод",
    "голосове введення"
)

internal fun AppStrings.voiceSourceLabel(): String = pick(
    "voice engine",
    "источник голоса",
    "джерело голосу"
)

internal fun AppStrings.voiceDictationStyleLabel(): String = pick(
    "dictation style",
    "стиль диктовки",
    "стиль диктування"
)

internal fun AppStrings.labelFor(source: VoiceInputSource): String = when (source) {
    VoiceInputSource.WHISPER_LOCAL -> pick("whisper (local)", "whisper (локально)", "whisper (локально)")
    VoiceInputSource.FUTO_VOICE -> "futo voice"
    VoiceInputSource.WHISPER_IME -> "whisper ime"
    VoiceInputSource.SYSTEM -> pick("system", "система", "система")
}

internal fun AppStrings.labelFor(style: VoiceDictationStyle): String = when (style) {
    VoiceDictationStyle.IOS_18_KEYBOARD -> pick("ios 18 · keyboard", "ios 18 · клавиатура", "ios 18 · клавіатура")
    VoiceDictationStyle.IOS_15_WAVEFORM -> pick("ios 15 · wave", "ios 15 · волна", "ios 15 · хвиля")
}

internal fun AppStrings.voiceVadSilenceLabel(): String = pick(
    "vad pause sensitivity",
    "чувствительность паузы vad",
    "чутливість паузи vad"
)

internal fun AppStrings.voiceAutoPunctuationLabel(): String = pick(
    "auto-punctuation",
    "авто-пунктуация",
    "авто-пунктуація"
)

internal fun AppStrings.voiceStreamingPreviewLabel(): String = pick(
    "streaming text preview",
    "потоковый предпросмотр текста",
    "потоковий попередній перегляд"
)

internal fun AppStrings.voiceAutoStopLabel(): String = pick(
    "auto-stop on long silence",
    "авто-стоп при долгой тишине",
    "авто-стоп при довгій тиші"
)

internal fun AppStrings.voiceModelsTitle(): String = pick(
    "whisper models (ggml)",
    "модели whisper (ggml)",
    "моделі whisper (ggml)"
)

internal fun AppStrings.voiceImportModelBtn(): String = pick(
    "import model (.bin) from phone",
    "импортировать модель (.bin) с телефона",
    "імпортувати модель (.bin) з телефону"
)

internal fun AppStrings.voiceCopyLinkBtn(): String = pick(
    "copy link",
    "ссылка",
    "посилання"
)

internal fun AppStrings.voiceDownloadBtn(): String = pick(
    "download",
    "скачать",
    "завантажити"
)

internal fun AppStrings.voiceLinkCopied(): String = pick(
    "direct link copied",
    "прямая ссылка скопирована",
    "пряме посилання скопійовано"
)

internal fun AppStrings.voiceNoModelTitle(): String = pick(
    "no whisper model added",
    "модель whisper не добавлена",
    "модель whisper не додана"
)

internal fun AppStrings.voiceExternalBtn(): String = pick(
    "external (futo / whisper)",
    "внешний (futo / whisper)",
    "зовнішній (futo / whisper)"
)

internal fun AppStrings.voiceListeningLabel(): String = pick(
    "listening...",
    "слушаю...",
    "слухаю..."
)

internal fun AppStrings.voiceLoadingModelLabel(): String = pick(
    "loading model...",
    "загрузка модели...",
    "завантаження моделі..."
)

internal fun AppStrings.voiceStatusInstalledEnabled(): String = pick(
    "installed and enabled",
    "установлен и включён",
    "встановлено та увімкнено"
)

internal fun AppStrings.voiceStatusNeedsEnable(): String = pick(
    "installed, enable in system keyboard settings",
    "установлен, нужно включить в системе",
    "встановлено, потрібно увімкнути в системі"
)

internal fun AppStrings.voiceStatusNotInstalled(): String = pick(
    "not installed",
    "не установлен",
    "не встановлено"
)

internal fun AppStrings.voiceEnableInSystemBtn(): String = pick(
    "open system settings",
    "системные настройки",
    "системні налаштування"
)

internal fun AppStrings.voiceTriggersTitle(): String =
    pick("how to trigger voice input", "как вызывать голосовой ввод", "як викликати голосове введення")

internal fun AppStrings.voiceTopBarMicLabel(): String =
    pick("mic button in top bar", "кнопка микрофона в верхней панели", "кнопка мікрофона у верхній панелі")

internal fun AppStrings.voiceBottomMicLabel(): String =
    pick("bottom bar mic button", "микрофон в нижней полосе", "мікрофон у нижній смузі")

internal fun AppStrings.voiceBottomRightMicLabel(): String =
    pick("right (ios)", "справа (ios)", "справа (ios)")

internal fun AppStrings.voiceBottomLeftMicLabel(): String =
    pick("left", "слева", "зліва")

internal fun AppStrings.voiceBottomOffLabel(): String =
    pick("off", "выкл", "вимк")

internal fun AppStrings.voiceSpacebarHoldLabel(): String =
    pick("hold spacebar for voice", "удержание пробела -> голос", "утримання пробілу -> голос")

internal fun AppStrings.keyTapEffectsTitle(): String = pick(
    "key tap effects",
    "эффекты при нажатии",
    "ефекти при натисканні"
)

internal fun AppStrings.keyTapEffectEnabledTitle(): String = pick(
    "enable tap effects",
    "включить эффекты нажатия",
    "увімкнути ефекти натискання"
)

internal fun AppStrings.keyTapEffectStyleLabel(): String = pick(
    "style",
    "стиль",
    "стиль"
)

internal fun AppStrings.keyTapStyleRipple(): String = pick(
    "ripple",
    "волна",
    "хвиля"
)

internal fun AppStrings.keyTapStyleGlow(): String = pick(
    "glow",
    "свечение",
    "світіння"
)

internal fun AppStrings.keyTapStyleLiquid(): String = pick(
    "liquid",
    "линза",
    "лінза"
)

internal fun AppStrings.keyTapStyleParticles(): String = pick(
    "sparks",
    "искры",
    "іскри"
)

internal fun AppStrings.keyTapEffectColorLabel(): String = pick(
    "color",
    "цвет",
    "колір"
)

internal fun AppStrings.keyTapColorAccent(): String = pick(
    "accent",
    "акцент",
    "акцент"
)

internal fun AppStrings.keyTapColorIce(): String = pick(
    "ice",
    "лёд",
    "лід"
)

internal fun AppStrings.keyTapColorPrism(): String = pick(
    "prism",
    "призма",
    "призма"
)

internal fun AppStrings.keyTapEffectIntensityLabel(): String = pick(
    "intensity",
    "интенсивность",
    "інтенсивність"
)

internal fun AppStrings.keyTapEffectBackdropTitle(): String = pick(
    "react on background",
    "реакция заднего фона",
    "реакція заднього фону"
)

internal fun AppStrings.keyTapEffectBackdropSub(): String = pick(
    "ripples and illuminates video, photo, or solid wallpaper",
    "волна и подсветка по видео, фото или обычному фону",
    "хвиля та підсвітка по відео, фото чи звичайному фону"
)
