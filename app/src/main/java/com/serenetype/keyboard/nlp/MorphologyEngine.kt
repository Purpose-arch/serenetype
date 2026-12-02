package com.serenetype.keyboard.nlp

/**
 * Lightweight rule-based morphological analyzer for Russian, Ukrainian, and English.
 * Recognizes inflected forms (declensions & conjugations) against base dictionary stems
 * and generates inflected correction candidates for typos in word endings.
 */
internal object MorphologyEngine {

    private val RU_INFLECTION_SUFFIXES = arrayOf(
        "оваться", "иваться", "еваться", "ешься", "ёшься", "етесь", "ётесь",
        "аться", "яться", "иться", "еться", "уться", "ться",
        "ется", "ётся", "утся", "ются", "атся", "ятся",
        "ость", "ости", "остью", "ение", "ения", "ению", "ением", "ении",
        "ами", "ями", "ого", "его", "ому", "ему", "ыми", "ими", "ьем", "ием",
        "иям", "иях", "иями", "ешь", "ёшь", "ете", "ёте", "ите",
        "ать", "ять", "ить", "еть", "уть", "ати", "ала", "ало", "али",
        "ила", "ило", "или", "ела", "ело", "ели",
        "ый", "ий", "ой", "ая", "яя", "ое", "ее", "ые", "ие", "ую", "юю",
        "ым", "им", "ых", "их", "ов", "ев", "ёв", "ам", "ям", "ах", "ях",
        "ом", "ем", "ём", "ой", "ей", "ёй", "ем", "ёт", "ет", "ут", "ют", "ат", "ят",
        "ть", "ал", "ил", "ел", "ла", "ло", "ли",
        "а", "я", "у", "ю", "е", "о", "ы", "и", "ь", "й", "л"
    )

    private val RU_BASE_ENDINGS = arrayOf(
        "", "а", "я", "о", "е", "ь", "й", "ый", "ий", "ой", "ая", "ое", "ать", "ять", "ить", "еть", "уть", "ть"
    )

    private val UK_INFLECTION_SUFFIXES = arrayOf(
        "уватися", "юватися", "овувати", "ється", "ються", "аться", "яться", "тися", "ться",
        "ність", "ності", "ністю", "ання", "ення", "іння",
        "ами", "ями", "ого", "ього", "ому", "ьому", "ими", "іми", "іям", "іях", "іями",
        "єш", "єте", "їте", "ємо", "емо", "имо", "їмо",
        "ати", "яти", "ити", "іти", "ути", "уть", "ють", "ать", "ять",
        "ий", "ій", "а", "я", "е", "є", "у", "ю", "ою", "ею", "єю",
        "ом", "ем", "єм", "ів", "їв", "ам", "ям", "ах", "ях",
        "ти", "ла", "ло", "ли", "в", "и", "і", "ї", "ь", "й", "о"
    )

    private val UK_BASE_ENDINGS = arrayOf(
        "", "а", "я", "о", "е", "ь", "й", "ий", "ій", "ати", "яти", "ити", "іти", "ути", "ти"
    )

    private val EN_INFLECTION_SUFFIXES = arrayOf(
        "ings", "ness", "ment", "less", "ful", "ing", "ies", "ied", "ers", "est", "er", "ed", "es", "ly", "s"
    )

    fun isKnownInflection(lowerWord: String, lang: String, dict: BinaryDict): Boolean {
        if (lowerWord.length < 4) return false
        return when (lang) {
            "ru" -> checkSlavicInflection(lowerWord, dict, RU_INFLECTION_SUFFIXES, RU_BASE_ENDINGS)
            "uk" -> checkSlavicInflection(lowerWord, dict, UK_INFLECTION_SUFFIXES, UK_BASE_ENDINGS)
            "en" -> checkEnglishInflection(lowerWord, dict)
            else -> false
        }
    }

    private fun checkSlavicInflection(
        word: String,
        dict: BinaryDict,
        suffixes: Array<String>,
        baseEndings: Array<String>
    ): Boolean {
        for (suf in suffixes) {
            if (word.length - suf.length < 3) continue
            if (!word.endsWith(suf)) continue
            val stem = word.substring(0, word.length - suf.length)
            for (end in baseEndings) {
                val candidate = if (end.isEmpty()) stem else stem + end
                if (candidate.length >= 2 && dict.getWordFrequency(candidate) >= 60) {
                    return true
                }
            }
        }
        return false
    }

    private fun checkEnglishInflection(word: String, dict: BinaryDict): Boolean {
        for (suf in EN_INFLECTION_SUFFIXES) {
            if (word.length - suf.length < 2) continue
            if (!word.endsWith(suf)) continue
            val stem = word.substring(0, word.length - suf.length)
            if (stem.length >= 2 && dict.getWordFrequency(stem) >= 60) return true
            if ((suf == "ing" || suf == "ings" || suf == "ed" || suf == "er" || suf == "ers" || suf == "est" || suf == "es") &&
                dict.getWordFrequency(stem + "e") >= 60
            ) {
                return true
            }
            if ((suf == "ies" || suf == "ied" || suf == "ier" || suf == "iest" || suf == "ily") &&
                dict.getWordFrequency(stem + "y") >= 60
            ) {
                return true
            }
            if ((suf == "ing" || suf == "ed" || suf == "er" || suf == "est") &&
                stem.length >= 4 && stem[stem.length - 1] == stem[stem.length - 2] &&
                dict.getWordFrequency(stem.substring(0, stem.length - 1)) >= 60
            ) {
                return true
            }
        }
        return false
    }

    /**
     * Generates plausible inflected corrections when the user made a 1-edit typo
     * in the ending of an inflected word (e.g., "клавиатуроф" -> "клавиатурой", "телефонамт" -> "телефонами").
     */
    fun suggestInflectedCorrection(
        lowerWord: String,
        lang: String,
        dict: BinaryDict,
        isBlocked: (String) -> Boolean
    ): String? {
        if (lowerWord.length < 5) return null
        val suffixes: Array<String>
        val baseEndings: Array<String>
        when (lang) {
            "ru" -> {
                suffixes = RU_INFLECTION_SUFFIXES
                baseEndings = RU_BASE_ENDINGS
            }
            "uk" -> {
                suffixes = UK_INFLECTION_SUFFIXES
                baseEndings = UK_BASE_ENDINGS
            }
            "en" -> return suggestEnglishInflectedCorrection(lowerWord, dict, isBlocked)
            else -> return null
        }

        var bestCand: String? = null
        var bestScore = Int.MIN_VALUE
        val maxTail = minOf(4, lowerWord.length - 3)
        for (tailLen in 1..maxTail) {
            val stem = lowerWord.substring(0, lowerWord.length - tailLen)
            var stemFreq = 0
            for (end in baseEndings) {
                val base = if (end.isEmpty()) stem else stem + end
                val f = dict.getWordFrequency(base)
                if (f > stemFreq) stemFreq = f
            }
            if (stemFreq < 120) continue
            val typedTail = lowerWord.substring(lowerWord.length - tailLen)
            for (suf in suffixes) {
                if (kotlin.math.abs(suf.length - typedTail.length) > 1) continue
                if (suf == typedTail) continue
                if (isEditDistanceOne(typedTail, suf)) {
                    val cand = stem + suf
                    if (isBlocked(cand)) continue
                    val score = stemFreq + if (suf.length == typedTail.length) 400 else 150
                    if (score > bestScore) {
                        bestScore = score
                        bestCand = cand
                    }
                }
            }
        }
        return bestCand
    }

    private fun suggestEnglishInflectedCorrection(
        lowerWord: String,
        dict: BinaryDict,
        isBlocked: (String) -> Boolean
    ): String? {
        var bestCand: String? = null
        var bestScore = Int.MIN_VALUE
        val maxTail = minOf(4, lowerWord.length - 3)
        for (tailLen in 1..maxTail) {
            val stem = lowerWord.substring(0, lowerWord.length - tailLen)
            val stemFreq = maxOf(dict.getWordFrequency(stem), dict.getWordFrequency(stem + "e"))
            if (stemFreq < 120) continue
            val typedTail = lowerWord.substring(lowerWord.length - tailLen)
            for (suf in EN_INFLECTION_SUFFIXES) {
                if (kotlin.math.abs(suf.length - typedTail.length) > 1 || suf == typedTail) continue
                if (isEditDistanceOne(typedTail, suf)) {
                    val cand = stem + suf
                    if (isBlocked(cand)) continue
                    val score = stemFreq + if (suf.length == typedTail.length) 400 else 150
                    if (score > bestScore) {
                        bestScore = score
                        bestCand = cand
                    }
                }
            }
        }
        return bestCand
    }

    private fun isEditDistanceOne(a: String, b: String): Boolean {
        val la = a.length
        val lb = b.length
        if (kotlin.math.abs(la - lb) > 1) return false
        if (la == lb) {
            var diffs = 0
            for (i in 0 until la) {
                if (a[i] != b[i]) {
                    diffs++
                    if (diffs > 1) return false
                }
            }
            return diffs == 1
        }
        val shorter = if (la < lb) a else b
        val longer = if (la < lb) b else a
        var i = 0
        var j = 0
        var skipped = false
        while (i < shorter.length && j < longer.length) {
            if (shorter[i] != longer[j]) {
                if (skipped) return false
                skipped = true
                j++
            } else {
                i++
                j++
            }
        }
        return true
    }
}
