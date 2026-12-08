package com.serenetype.keyboard.plugins

object PluginCatalog {

    private const val BASE_RELEASE_URL = "https://github.com/Purpose-arch/serenetype/releases/latest/download"

    val all: List<PluginDescriptor> = listOf(
        PluginDescriptor(
            id = "glide_engine",
            type = PluginType.GLIDE_ENGINE,
            titleEn = "Glide Typing (Swipe)",
            titleRu = "Ввод свайпом (Glide Typing)",
            titleUk = "Введення свайпом (Glide Typing)",
            descriptionEn = "100% open-source offline DTW + Trie gesture decoder with double-letter loop detection.",
            descriptionRu = "Полностью открытый офлайн-декодер свайпов (DTW + Trie) с распознаванием петель.",
            descriptionUk = "Повністю відкритий офлайн-декодер свайпів (DTW + Trie) з розпізнаванням петель.",
            version = 1,
            estimatedSizeBytes = 1_800_000L,
            downloadUrl = "https://raw.githubusercontent.com/hermitdave/FrequencyWords/master/content/2018/en/en_50k.txt",
            bundledInOfflineLite = true,
            bundledInOfflineFull = true
        ),
        PluginDescriptor(
            id = "lang_slavic",
            type = PluginType.LANG_PACK,
            titleEn = "Slavic & Cyrillic Pack",
            titleRu = "Славянский и кириллический пак",
            titleUk = "Слов'янський та кириличний пак",
            descriptionEn = "Extended dictionaries and morphology for RU, UK, BE, PL, CS, SK, BG, SR.",
            descriptionRu = "Расширенные словари и морфология: RU, UK, BE, PL, CS, SK, BG, SR.",
            descriptionUk = "Розширені словники та морфологія: RU, UK, BE, PL, CS, SK, BG, SR.",
            version = 1,
            estimatedSizeBytes = 6_400_000L,
            downloadUrl = "$BASE_RELEASE_URL/serenetype-lang-slavic-v1.zip",
            languageGroup = LanguageGroup.SLAVIC,
            languageCodes = listOf("ru", "uk", "be", "pl", "cs", "sk", "bg", "sr"),
            bundledInOfflineLite = true,
            bundledInOfflineFull = true
        ),
        PluginDescriptor(
            id = "lang_west_eu",
            type = PluginType.LANG_PACK,
            titleEn = "Western European Pack",
            titleRu = "Западноевропейский пак",
            titleUk = "Західноєвропейський пак",
            descriptionEn = "Dictionaries for EN, DE, FR, ES, PT, IT, NL, SV, NO, DA, FI.",
            descriptionRu = "Словари: EN, DE, FR, ES, PT, IT, NL, SV, NO, DA, FI.",
            descriptionUk = "Словники: EN, DE, FR, ES, PT, IT, NL, SV, NO, DA, FI.",
            version = 1,
            estimatedSizeBytes = 7_800_000L,
            downloadUrl = "$BASE_RELEASE_URL/serenetype-lang-westeu-v1.zip",
            languageGroup = LanguageGroup.WEST_EU,
            languageCodes = listOf("en", "de", "fr", "es", "pt", "it", "nl", "sv", "no", "da", "fi"),
            bundledInOfflineLite = true,
            bundledInOfflineFull = true
        ),
        PluginDescriptor(
            id = "lang_cjk",
            type = PluginType.LANG_PACK,
            titleEn = "East Asian (CJK) Pack",
            titleRu = "Восточноазиатский пак (CJK)",
            titleUk = "Східноазійський пак (CJK)",
            descriptionEn = "Chinese Pinyin/Zhuyin, Japanese Romaji/Kana, Korean Hangul tables.",
            descriptionRu = "Китайский Pinyin/Zhuyin, японский Romaji/Kana, корейский Hangul.",
            descriptionUk = "Китайська Pinyin/Zhuyin, японська Romaji/Kana, корейська Hangul.",
            version = 1,
            estimatedSizeBytes = 5_200_000L,
            downloadUrl = "$BASE_RELEASE_URL/serenetype-lang-cjk-v1.zip",
            languageGroup = LanguageGroup.CJK,
            languageCodes = listOf("zh", "ja", "ko"),
            bundledInOfflineLite = false,
            bundledInOfflineFull = true
        ),
        PluginDescriptor(
            id = "lang_mena_rtl",
            type = PluginType.LANG_PACK,
            titleEn = "Middle East & RTL Pack",
            titleRu = "Ближний Восток и RTL пак",
            titleUk = "Близький Схід та RTL пак",
            descriptionEn = "Arabic, Hebrew, Persian, Turkish, Urdu dictionaries and RTL layouts.",
            descriptionRu = "Арабский, иврит, персидский, турецкий, урду и RTL-раскладки.",
            descriptionUk = "Арабська, іврит, перська, турецька, урду та RTL-розкладки.",
            version = 1,
            estimatedSizeBytes = 4_900_000L,
            downloadUrl = "$BASE_RELEASE_URL/serenetype-lang-mena-v1.zip",
            languageGroup = LanguageGroup.MENA_RTL,
            languageCodes = listOf("ar", "he", "fa", "tr", "ur"),
            bundledInOfflineLite = false,
            bundledInOfflineFull = true
        ),
        PluginDescriptor(
            id = "lang_indic",
            type = PluginType.LANG_PACK,
            titleEn = "Indic Languages Pack",
            titleRu = "Индийский языковой пак",
            titleUk = "Індійський мовний пак",
            descriptionEn = "Hindi, Bengali, Tamil, Telugu, Marathi dictionaries and phonetic maps.",
            descriptionRu = "Хинди, бенгальский, тамильский, телугу, маратхи.",
            descriptionUk = "Гінді, бенгальська, тамільська, телугу, маратхі.",
            version = 1,
            estimatedSizeBytes = 4_100_000L,
            downloadUrl = "$BASE_RELEASE_URL/serenetype-lang-indic-v1.zip",
            languageGroup = LanguageGroup.INDIC,
            languageCodes = listOf("hi", "bn", "ta", "te", "mr"),
            bundledInOfflineLite = false,
            bundledInOfflineFull = true
        ),
        PluginDescriptor(
            id = "lang_global_ext",
            type = PluginType.LANG_PACK,
            titleEn = "Global Extended (Top 150+)",
            titleRu = "Расширенный глобальный пак (Top 150+)",
            titleUk = "Розширений глобальний пак (Top 150+)",
            descriptionEn = "Additional 120+ world languages and regional layouts.",
            descriptionRu = "Дополнительные 120+ языков мира и региональных раскладок.",
            descriptionUk = "Додаткові 120+ мов світу та регіональних розкладок.",
            version = 1,
            estimatedSizeBytes = 12_500_000L,
            downloadUrl = "$BASE_RELEASE_URL/serenetype-lang-global-v1.zip",
            languageGroup = LanguageGroup.GLOBAL_EXT,
            languageCodes = emptyList(),
            bundledInOfflineLite = false,
            bundledInOfflineFull = true
        )
    )

    fun byId(id: String): PluginDescriptor? = all.find { it.id == id }
}
