package com.serenetype.keyboard.data

/**
 * Extended open-source keyboard layouts for Slavic, European, Nordic,
 * Middle-Eastern (RTL), and East-Asian packs.
 */
internal object ExtendedLanguageLayouts {

    private fun qwerty(
        code: String,
        displayName: String,
        spaceLabel: String,
        extraRow2: String? = null,
        extraRow1: String? = null
    ): Pair<String, LanguageLayout> {
        val r1 = listOf("q", "w", "e", "r", "t", "y", "u", "i", "o", "p") +
            (if (extraRow1 != null) listOf(extraRow1) else emptyList())
        val r2 = listOf("a", "s", "d", "f", "g", "h", "j", "k", "l") +
            (if (extraRow2 != null) listOf(extraRow2) else emptyList())
        val r3 = listOf("SHIFT", "z", "x", "c", "v", "b", "n", "m", "BACK")
        return code to LanguageLayout(code, displayName, spaceLabel, listOf(r1, r2, r3))
    }

    private fun qwertz(
        code: String,
        displayName: String,
        spaceLabel: String,
        r1Tail: List<String> = emptyList(),
        r2Tail: List<String> = emptyList()
    ): Pair<String, LanguageLayout> {
        val r1 = listOf("q", "w", "e", "r", "t", "z", "u", "i", "o", "p") + r1Tail
        val r2 = listOf("a", "s", "d", "f", "g", "h", "j", "k", "l") + r2Tail
        val r3 = listOf("SHIFT", "y", "x", "c", "v", "b", "n", "m", "BACK")
        return code to LanguageLayout(code, displayName, spaceLabel, listOf(r1, r2, r3))
    }

    val all: Map<String, LanguageLayout> = linkedMapOf(
        // Slavic & Cyrillic
        "be" to LanguageLayout(
            code = "be",
            displayName = "belarusian",
            spaceLabel = "прабел",
            rows = listOf(
                listOf("й", "ц", "у", "к", "е", "н", "г", "ш", "ў", "з", "х"),
                listOf("ф", "ы", "в", "а", "п", "р", "о", "л", "д", "ж", "э"),
                listOf("SHIFT", "я", "ч", "с", "м", "і", "т", "ь", "б", "ю", "BACK")
            )
        ),
        "bg" to LanguageLayout(
            code = "bg",
            displayName = "bulgarian",
            spaceLabel = "интервал",
            rows = listOf(
                listOf("я", "в", "е", "р", "т", "ъ", "у", "и", "о", "п", "ш"),
                listOf("а", "с", "д", "ф", "г", "х", "й", "к", "л", "щ"),
                listOf("SHIFT", "з", "ь", "ц", "ж", "б", "н", "м", "ч", "ю", "BACK")
            )
        ),
        "sr" to LanguageLayout(
            code = "sr",
            displayName = "serbian",
            spaceLabel = "размак",
            rows = listOf(
                listOf("љ", "њ", "е", "р", "т", "з", "у", "и", "о", "п", "ш"),
                listOf("а", "с", "д", "ф", "г", "х", "ј", "к", "л", "ч", "ћ"),
                listOf("SHIFT", "ж", "џ", "ц", "в", "б", "н", "м", "ђ", "BACK")
            )
        ),
        qwerty("pl", "polish", "spacja"),
        qwertz("cs", "czech", "mezerník", r1Tail = listOf("ú"), r2Tail = listOf("ů")),
        qwertz("sk", "slovak", "medzerník", r1Tail = listOf("ú"), r2Tail = listOf("ô")),
        qwertz("hr", "croatian", "razmak", r1Tail = listOf("š"), r2Tail = listOf("č", "ć")),
        qwertz("sl", "slovenian", "presledek", r1Tail = listOf("š"), r2Tail = listOf("č", "ž")),

        // Western, Northern & Baltic European
        qwerty("nl", "dutch", "spatie"),
        "sv" to LanguageLayout(
            code = "sv",
            displayName = "swedish",
            spaceLabel = "mellanslag",
            rows = listOf(
                listOf("q", "w", "e", "r", "t", "y", "u", "i", "o", "p", "å"),
                listOf("a", "s", "d", "f", "g", "h", "j", "k", "l", "ö", "ä"),
                listOf("SHIFT", "z", "x", "c", "v", "b", "n", "m", "BACK")
            )
        ),
        "no" to LanguageLayout(
            code = "no",
            displayName = "norwegian",
            spaceLabel = "mellomrom",
            rows = listOf(
                listOf("q", "w", "e", "r", "t", "y", "u", "i", "o", "p", "å"),
                listOf("a", "s", "d", "f", "g", "h", "j", "k", "l", "ø", "æ"),
                listOf("SHIFT", "z", "x", "c", "v", "b", "n", "m", "BACK")
            )
        ),
        "da" to LanguageLayout(
            code = "da",
            displayName = "danish",
            spaceLabel = "mellemrum",
            rows = listOf(
                listOf("q", "w", "e", "r", "t", "y", "u", "i", "o", "p", "å"),
                listOf("a", "s", "d", "f", "g", "h", "j", "k", "l", "æ", "ø"),
                listOf("SHIFT", "z", "x", "c", "v", "b", "n", "m", "BACK")
            )
        ),
        "fi" to LanguageLayout(
            code = "fi",
            displayName = "finnish",
            spaceLabel = "välilyönti",
            rows = listOf(
                listOf("q", "w", "e", "r", "t", "y", "u", "i", "o", "p", "å"),
                listOf("a", "s", "d", "f", "g", "h", "j", "k", "l", "ö", "ä"),
                listOf("SHIFT", "z", "x", "c", "v", "b", "n", "m", "BACK")
            )
        ),
        "tr" to LanguageLayout(
            code = "tr",
            displayName = "turkish",
            spaceLabel = "boşluk",
            rows = listOf(
                listOf("q", "w", "e", "r", "t", "y", "u", "ı", "o", "p", "ğ", "ü"),
                listOf("a", "s", "d", "f", "g", "h", "j", "k", "l", "ş", "i"),
                listOf("SHIFT", "z", "x", "c", "v", "b", "n", "m", "ö", "ç", "BACK")
            )
        ),
        qwerty("ro", "romanian", "spațiu"),
        qwertz("hu", "hungarian", "szóköz", r1Tail = listOf("ö", "ü"), r2Tail = listOf("é", "á")),
        qwerty("ca", "catalan", "espai", extraRow2 = "ç"),
        qwerty("lt", "lithuanian", "tarpas"),
        qwerty("lv", "latvian", "atstarpe"),
        qwerty("et", "estonian", "tühik", extraRow1 = "ü", extraRow2 = "õ"),
        "el" to LanguageLayout(
            code = "el",
            displayName = "greek",
            spaceLabel = "διάστημα",
            rows = listOf(
                listOf(";", "ς", "ε", "ρ", "τ", "υ", "θ", "ι", "ο", "π"),
                listOf("α", "σ", "δ", "φ", "γ", "η", "ξ", "κ", "λ"),
                listOf("SHIFT", "ζ", "χ", "ψ", "ω", "β", "ν", "μ", "BACK")
            )
        ),

        // Middle East & RTL
        "he" to LanguageLayout(
            code = "he",
            displayName = "hebrew",
            spaceLabel = "רווח",
            hasShift = false,
            isRtl = true,
            rows = listOf(
                listOf("/", "'", "ק", "ר", "א", "ט", "ו", "ן", "ם", "פ"),
                listOf("ש", "ד", "ג", "כ", "ע", "י", "ח", "ל", "ך", "ף"),
                listOf("ז", "ס", "ב", "ה", "נ", "מ", "צ", "ת", "ץ", "BACK")
            )
        ),
        "fa" to LanguageLayout(
            code = "fa",
            displayName = "persian",
            spaceLabel = "فاصله",
            hasShift = false,
            isRtl = true,
            rows = listOf(
                listOf("ض", "ص", "ث", "ق", "ف", "غ", "ع", "ه", "خ", "ح", "ج", "چ"),
                listOf("ش", "س", "ی", "ب", "ل", "ا", "ت", "ن", "م", "ک", "گ"),
                listOf("ظ", "ط", "ز", "ر", "ذ", "د", "پ", "و", "ژ", "BACK")
            )
        ),
        "ur" to LanguageLayout(
            code = "ur",
            displayName = "urdu",
            spaceLabel = "وقفہ",
            hasShift = false,
            isRtl = true,
            rows = listOf(
                listOf("ق", "و", "ع", "ر", "ت", "ے", "ء", "ی", "ہ", "پ"),
                listOf("ا", "س", "د", "ف", "گ", "ح", "ج", "ک", "ل"),
                listOf("ز", "ش", "چ", "ط", "ب", "ن", "م", "BACK")
            )
        ),

        // Global & East Asia
        qwerty("id", "indonesian", "spasi"),
        qwerty("ms", "malay", "ruang"),
        qwerty("vi", "vietnamese", "cách"),
        qwerty("tl", "tagalog", "espasyo"),
        qwerty("ja", "japanese (romaji)", "スペース"),
        "ko" to LanguageLayout(
            code = "ko",
            displayName = "korean",
            spaceLabel = "간격",
            rows = listOf(
                listOf("ㅂ", "ㅈ", "ㄷ", "ㄱ", "ㅅ", "ㅛ", "ㅕ", "ㅑ", "ㅐ", "ㅔ"),
                listOf("ㅁ", "ㄴ", "ㅇ", "ㄹ", "ㅎ", "ㅗ", "ㅓ", "ㅏ", "ㅣ"),
                listOf("SHIFT", "ㅋ", "ㅌ", "ㅊ", "ㅍ", "ㅠ", "ㅜ", "ㅡ", "BACK")
            )
        )
    )
}
