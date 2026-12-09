package com.serenetype.keyboard.nlp

/**
 * POS-aware morphological analyzer for Russian, Ukrainian, and English.
 * - Recognizes valid inflected forms (conjugations, declensions, participles,
 *   -ова-/-ева- stems, and Slavic consonant/fleeting-vowel alternations) so
 *   autocorrect never overrides valid grammar.
 * - Generates POS-consistent inflected correction candidates ranked by
 *   real-dictionary verification and edit proximity.
 */
internal object MorphologyEngine {

    private enum class Pos { VERB, NOUN, ADJ }

    // --- Russian POS-separated paradigms ---
    private val RU_VERB_ENDINGS_CONJ1 = arrayOf(
        "оваться", "еваться", "иваться", "ываться",
        "ешься", "ёшься", "ется", "ётся", "емся", "ёмся", "етесь", "ётесь", "утся", "ются",
        "аться", "яться", "еться", "уться", "ться",
        "алась", "алось", "ались", "ялась", "ялось", "ялись", "елась", "елось", "елись", "улась", "улось", "улись",
        "ался", "ялся", "елся", "улся",
        "ющего", "ющему", "ющем", "ющую", "ющие", "ющих", "ющими", "ющий", "ющая", "ющее",
        "вшего", "вшему", "вшем", "вшую", "вшие", "вших", "вшими", "вший", "вшая", "вшее",
        "вшись", "вши",
        "айте", "яйте", "уйте", "ейте",
        "ешь", "ёшь", "ете", "ёте",
        "ала", "ало", "али", "яла", "яло", "яли", "ела", "ело", "ели", "ула", "уло", "ули",
        "ать", "ять", "еть", "уть", "оть", "ыть",
        "усь", "юсь", "ет", "ёт", "ем", "ём", "ут", "ют", "ал", "ял", "ел", "ул",
        "ай", "яй", "уй", "ей", "у", "ю", "в"
    )

    private val RU_VERB_ENDINGS_CONJ2 = arrayOf(
        "ишься", "ится", "имся", "итесь", "ятся", "атся",
        "илась", "илось", "ились", "ился", "иться",
        "ящего", "ящей", "ящие", "ящих", "ящий", "ящая", "ящее",
        "ащего", "ащей", "ащие", "ащих", "ащий", "ащая", "ащее",
        "ившего", "ившей", "ившие", "ивших", "ивший", "ившая", "ившее",
        "ившись", "ивши",
        "ишь", "ите", "ила", "ило", "или", "ить",
        "юсь", "усь", "ит", "им", "ят", "ат", "ил", "ись", "ю", "у", "и", "ив"
    )

    private val RU_VERB_BASE_CONJ1 = arrayOf("ать", "ять", "еть", "уть", "оть", "ыть", "аться", "яться", "еться", "уться", "ть", "ться")
    private val RU_VERB_BASE_CONJ2 = arrayOf("ить", "иться", "еть", "еться")

    private val RU_ADJ_ENDINGS = arrayOf(
        "ого", "его", "ому", "ему", "ыми", "ими", "ых", "их",
        "ый", "ий", "ой", "ая", "яя", "ое", "ее", "ые", "ие", "ую", "юю", "ым", "им", "ом", "ем", "ей"
    )
    private val RU_ADJ_BASES = arrayOf("ый", "ий", "ой", "ая", "яя", "ое", "ее", "ые", "ие")

    private val RU_NOUN_ENDINGS = arrayOf(
        "остью", "ости", "ость",
        "ением", "ения", "ению", "ении", "ение",
        "анием", "ания", "анию", "ании", "ание",
        "иями", "иям", "иях", "ием", "ии", "ию", "ия", "ие",
        "ями", "ами", "ьем", "ьём", "ью",
        "ов", "ев", "ёв", "ей", "ой", "ёй", "ом", "ем", "ём",
        "ам", "ям", "ах", "ях",
        "а", "я", "у", "ю", "е", "о", "ы", "и", "ь", "й"
    )
    private val RU_NOUN_BASES = arrayOf("", "а", "я", "о", "е", "ь", "й", "ия", "ие")

    private val RU_VELAR_SIBILANT = setOf('г', 'к', 'х', 'ж', 'ш', 'ч', 'щ')

    // Consonant mutation table for Russian 1sg/present verb stems (stemTail -> baseTail)
    private val RU_CONSONANT_ALTERNATIONS = arrayOf(
        "ж" to "з", "ж" to "д", "ж" to "г",
        "ш" to "с", "ш" to "х",
        "ч" to "т", "ч" to "к",
        "щ" to "ст", "щ" to "ск", "щ" to "т",
        "бл" to "б", "пл" to "п", "вл" to "в", "мл" to "м", "фл" to "ф"
    )

    private val RU_CONJ2_EXCEPTIONS = setOf(
        "видеть", "смотреть", "обидеть", "ненавидеть", "зависеть", "терпеть", "вертеть",
        "держать", "слышать", "дышать", "гнать", "лежать", "стоять", "молчать", "кричать",
        "спать", "сидеть", "бояться"
    )

    // --- Ukrainian POS-separated paradigms ---
    private val UK_VERB_ENDINGS = arrayOf(
        "уватися", "юватися", "овувати",
        "єшся", "ешся", "ишся", "їшся", "ється", "иться", "їться",
        "ємося", "емося", "имося", "їмося", "єтеся", "етеся", "итеся", "їтеся",
        "уться", "ються", "аться", "яться", "тися", "ться",
        "лася", "лося", "лися", "вся",
        "ємо", "емо", "имо", "їмо", "єте", "ете", "ите", "їте",
        "уть", "ють", "ать", "ять", "ати", "яти", "ити", "іти", "ути",
        "єш", "еш", "иш", "їш", "ить", "їть", "ла", "ло", "ли", "ти",
        "усь", "юсь", "є", "е", "у", "ю", "в"
    )
    private val UK_VERB_BASES = arrayOf("ати", "яти", "ити", "іти", "ути", "ти", "атися", "ятися", "итися", "тися")

    private val UK_ADJ_ENDINGS = arrayOf(
        "ього", "ого", "ьому", "ому", "ими", "іми", "их", "іх", "ої", "єї",
        "ий", "ій", "а", "я", "е", "є", "у", "ю", "им", "ім", "ій"
    )
    private val UK_ADJ_BASES = arrayOf("ий", "ій", "а", "я", "е", "є")

    private val UK_NOUN_ENDINGS = arrayOf(
        "ністю", "ності", "ність", "анням", "ання", "енням", "ення", "інням", "іння",
        "ові", "еві", "єві", "ями", "ами", "іями", "іям", "іях",
        "ів", "їв", "ей", "ою", "ею", "єю", "ом", "ем", "єм",
        "ам", "ям", "ах", "ях",
        "а", "я", "у", "ю", "е", "є", "о", "и", "і", "ї", "ь", "й"
    )
    private val UK_NOUN_BASES = arrayOf("", "а", "я", "о", "е", "ь", "й", "ія", "іє")

    // --- English ---
    private val EN_INFLECTION_SUFFIXES = arrayOf(
        "ings", "ness", "ment", "less", "able", "ible", "ful",
        "ing", "ies", "ied", "ier", "iest", "ily", "ers", "est", "er", "ed", "es", "ly", "s"
    )

    fun isKnownInflection(lowerWord: String, lang: String, dict: BinaryDict): Boolean {
        if (lowerWord.length < 4) return false
        return when (lang) {
            "ru" -> isKnownRussianInflection(lowerWord, dict)
            "uk" -> isKnownUkrainianInflection(lowerWord, dict)
            "en" -> checkEnglishInflection(lowerWord, dict)
            "es" -> checkSuffixAndBase(lowerWord, ES_SUFFIXES, ES_VERB_BASES, dict)
            "fr" -> checkSuffixAndBase(lowerWord, FR_SUFFIXES, FR_VERB_BASES, dict)
            "de" -> checkGermanInflection(lowerWord, dict)
            "pt" -> checkSuffixAndBase(lowerWord, PT_SUFFIXES, PT_VERB_BASES, dict)
            "it" -> checkSuffixAndBase(lowerWord, IT_SUFFIXES, IT_VERB_BASES, dict)
            "ar" -> checkArabicPrefix(lowerWord, dict)
            else -> false
        }
    }

    private fun isKnownRussianInflection(word: String, dict: BinaryDict): Boolean {
        // 1. Verb conjugations (conj1 & conj2)
        for (suf in RU_VERB_ENDINGS_CONJ1) {
            if (word.length - suf.length < 2 || !word.endsWith(suf)) continue
            val stem = word.substring(0, word.length - suf.length)
            val reqFreq = if (stem.length <= 3) 350 else 140
            if (hasBase(stem, RU_VERB_BASE_CONJ1, dict, minFreq = reqFreq)) return true
            // -ова-/-ева- -> -у-/-ю- (e.g. пользуюсь -> пользоваться, рисую -> рисовать)
            if (stem.endsWith("у") || stem.endsWith("ю")) {
                val ovaBase = stem.dropLast(1) + "ова"
                val evaBase = stem.dropLast(1) + "ева"
                if (hasBase(ovaBase, RU_VERB_BASE_CONJ1, dict, 140) ||
                    hasBase(evaBase, RU_VERB_BASE_CONJ1, dict, 140)
                ) return true
            }
            // Consonant alternations in present/future stem (пишу -> писать, скажу -> сказать)
            if (checkAlternationBase(stem, RU_VERB_BASE_CONJ1, dict)) return true
        }
        for (suf in RU_VERB_ENDINGS_CONJ2) {
            if (word.length - suf.length < 2 || !word.endsWith(suf)) continue
            val stem = word.substring(0, word.length - suf.length)
            val reqFreq = if (stem.length <= 3) 350 else 140
            if (hasBase(stem, RU_VERB_BASE_CONJ2, dict, minFreq = reqFreq)) return true
            if (checkAlternationBase(stem, RU_VERB_BASE_CONJ2, dict)) return true
        }

        // 2. Adjectives
        for (suf in RU_ADJ_ENDINGS) {
            if (word.length - suf.length < 3 || !word.endsWith(suf)) continue
            val stem = word.substring(0, word.length - suf.length)
            val reqFreq = if (stem.length <= 3) 350 else 140
            if (hasBase(stem, RU_ADJ_BASES, dict, minFreq = reqFreq)) return true
        }

        // 3. Nouns (including fleeting vowel stems: дня -> день, сна -> сон, окон -> окно)
        for (suf in RU_NOUN_ENDINGS) {
            if (word.length - suf.length < 2 || !word.endsWith(suf)) continue
            val stem = word.substring(0, word.length - suf.length)
            val reqFreq = if (stem.length <= 3) 400 else 160
            if (stem.length >= 3 && hasBase(stem, RU_NOUN_BASES, dict, minFreq = reqFreq)) return true
            if (stem.length >= 2) {
                val fleetFreq = if (stem.length <= 2) 220 else 140
                val last = stem.last()
                val beforeLast = stem.dropLast(1)
                if (dict.getWordFrequency(beforeLast + "е" + last) >= fleetFreq ||
                    dict.getWordFrequency(beforeLast + "о" + last) >= fleetFreq ||
                    dict.getWordFrequency(beforeLast + "ё" + last) >= fleetFreq ||
                    dict.getWordFrequency(beforeLast + "е" + last + "ь") >= fleetFreq ||
                    dict.getWordFrequency(beforeLast + "о" + last + "ь") >= fleetFreq ||
                    dict.getWordFrequency(beforeLast + "е" + last + "а") >= fleetFreq ||
                    dict.getWordFrequency(beforeLast + "о" + last + "а") >= fleetFreq
                ) return true
            }
        }
        return false
    }

    private fun isKnownUkrainianInflection(word: String, dict: BinaryDict): Boolean {
        for (suf in UK_VERB_ENDINGS) {
            if (word.length - suf.length < 2 || !word.endsWith(suf)) continue
            val stem = word.substring(0, word.length - suf.length)
            if (hasBase(stem, UK_VERB_BASES, dict, minFreq = 50)) return true
            if (stem.endsWith("у") || stem.endsWith("ю")) {
                val uva = stem.dropLast(1) + "ува"
                val yuva = stem.dropLast(1) + "юва"
                if (hasBase(uva, UK_VERB_BASES, dict, 50) || hasBase(yuva, UK_VERB_BASES, dict, 50)) return true
            }
        }
        for (suf in UK_ADJ_ENDINGS) {
            if (word.length - suf.length < 3 || !word.endsWith(suf)) continue
            val stem = word.substring(0, word.length - suf.length)
            if (hasBase(stem, UK_ADJ_BASES, dict, minFreq = 50)) return true
        }
        for (suf in UK_NOUN_ENDINGS) {
            if (word.length - suf.length < 3 || !word.endsWith(suf)) continue
            val stem = word.substring(0, word.length - suf.length)
            if (hasBase(stem, UK_NOUN_BASES, dict, minFreq = 50)) return true
        }
        return false
    }

    private fun hasBase(stem: String, baseEndings: Array<String>, dict: BinaryDict, minFreq: Int): Boolean {
        for (end in baseEndings) {
            val cand = if (end.isEmpty()) stem else stem + end
            if (cand.length >= 2 && dict.getWordFrequency(cand) >= minFreq) return true
        }
        return false
    }

    private fun checkAlternationBase(stem: String, baseEndings: Array<String>, dict: BinaryDict): Boolean {
        for ((altTail, origTail) in RU_CONSONANT_ALTERNATIONS) {
            if (stem.endsWith(altTail) && stem.length > altTail.length) {
                val altStem = stem.substring(0, stem.length - altTail.length) + origTail
                if (hasBase(altStem, baseEndings, dict, 60)) return true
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
            ) return true
            if ((suf == "ies" || suf == "ied" || suf == "ier" || suf == "iest" || suf == "ily") &&
                dict.getWordFrequency(stem + "y") >= 60
            ) return true
            if ((suf == "ing" || suf == "ed" || suf == "er" || suf == "est") &&
                stem.length >= 4 && stem[stem.length - 1] == stem[stem.length - 2] &&
                dict.getWordFrequency(stem.substring(0, stem.length - 1)) >= 60
            ) return true
        }
        return false
    }

    /**
     * Generates POS-consistent inflected correction candidates for typos in word endings.
     * Returns (candidate, baseScore) pairs sorted by score; candidates verified in [dict]
     * receive a strong bonus, while unverified synthetic forms stay low enough not to
     * override real dictionary words during autocorrect.
     */
    fun suggestInflectedCorrections(
        lowerWord: String,
        lang: String,
        dict: BinaryDict,
        isBlocked: (String) -> Boolean,
        maxResults: Int = 6
    ): List<Pair<String, Int>> {
        if (lowerWord.length < 5) return emptyList()
        return when (lang) {
            "ru" -> suggestRussianCorrections(lowerWord, dict, isBlocked, maxResults)
            "uk" -> suggestUkrainianCorrections(lowerWord, dict, isBlocked, maxResults)
            "en" -> suggestEnglishCorrections(lowerWord, dict, isBlocked, maxResults)
            "es" -> suggestSuffixCorrections(lowerWord, ES_SUFFIXES, ES_VERB_BASES, dict, isBlocked, maxResults)
            "fr" -> suggestSuffixCorrections(lowerWord, FR_SUFFIXES, FR_VERB_BASES, dict, isBlocked, maxResults)
            "de" -> suggestSuffixCorrections(lowerWord, DE_SUFFIXES, DE_VERB_BASES, dict, isBlocked, maxResults)
            "pt" -> suggestSuffixCorrections(lowerWord, PT_SUFFIXES, PT_VERB_BASES, dict, isBlocked, maxResults)
            "it" -> suggestSuffixCorrections(lowerWord, IT_SUFFIXES, IT_VERB_BASES, dict, isBlocked, maxResults)
            else -> emptyList()
        }
    }

    fun suggestInflectedCorrection(
        lowerWord: String,
        lang: String,
        dict: BinaryDict,
        isBlocked: (String) -> Boolean
    ): String? = suggestInflectedCorrections(lowerWord, lang, dict, isBlocked, maxResults = 1).firstOrNull()?.first

    private fun bestBaseFreq(stem: String, baseEndings: Array<String>, dict: BinaryDict): Int {
        var best = 0
        for (end in baseEndings) {
            val base = if (end.isEmpty()) stem else stem + end
            val f = dict.getWordFrequency(base)
            if (f > best) best = f
        }
        return best
    }

    private fun tryStemFixInto(
        lowerWord: String,
        suffixes: Array<String>,
        baseEndings: Array<String>,
        dict: BinaryDict,
        isBlocked: (String) -> Boolean,
        out: MutableMap<String, Int>,
    ) {
        for (suf in suffixes) {
            if (suf.isEmpty() || lowerWord.length - suf.length < 4 || !lowerWord.endsWith(suf)) continue
            val stem = lowerWord.substring(0, lowerWord.length - suf.length)
            for (baseEnd in baseEndings) {
                val probe = if (baseEnd.isEmpty()) stem else stem + baseEnd
                if (probe.length < 4) continue
                val topBase = dict.findTopCandidates(
                    lowerWord = probe,
                    touchPoints = emptyList(),
                    keyCenters = emptyMap(),
                    avgKeyWidthPx = 0f,
                    maxResults = 1,
                    maxEditsOverride = 1,
                    maxVisitsOverride = 420,
                ).firstOrNull() ?: continue
                val baseWord = topBase.first
                if (baseEnd.isNotEmpty() && !baseWord.endsWith(baseEnd)) continue
                val fixedStem = if (baseEnd.isEmpty()) baseWord else baseWord.dropLast(baseEnd.length)
                if (fixedStem.length < 3 || fixedStem == stem) continue
                val cand = fixedStem + suf
                if (isBlocked(cand)) continue
                val baseFreq = dict.getWordFrequency(baseWord)
                if (baseFreq < 60) continue
                val realFreq = dict.getWordFrequency(cand)
                val score = if (realFreq > 0) {
                    4300 + (kotlin.math.ln((realFreq + 1).toDouble()) * 400.0).toInt()
                } else {
                    3850 + (kotlin.math.ln((baseFreq + 1).toDouble()) * 220.0).toInt()
                }
                val prev = out[cand]
                if (prev == null || score > prev) out[cand] = score
                return
            }
        }
    }

    private fun suggestRussianCorrections(
        lowerWord: String,
        dict: BinaryDict,
        isBlocked: (String) -> Boolean,
        maxResults: Int
    ): List<Pair<String, Int>> {
        val out = HashMap<String, Int>(12)
        val maxTail = minOf(5, lowerWord.length - 3)
        for (tailLen in 1..maxTail) {
            val stem = lowerWord.substring(0, lowerWord.length - tailLen)
            val typedTail = lowerWord.substring(lowerWord.length - tailLen)

            // Determine which POS bases actually exist for this stem
            val verb1Freq = bestBaseFreq(stem, RU_VERB_BASE_CONJ1, dict)
            val verb2Freq = bestBaseFreq(stem, RU_VERB_BASE_CONJ2, dict)
            val adjFreq = bestBaseFreq(stem, RU_ADJ_BASES, dict)
            val nounFreq = if (stem.length >= 3) bestBaseFreq(stem, RU_NOUN_BASES, dict) else 0

            val isConj2Exception = RU_CONJ2_EXCEPTIONS.any { it.startsWith(stem) && it.length <= stem.length + 3 }

            fun collect(suffixes: Array<String>, baseFreq: Int, pos: Pos) {
                if (baseFreq < 40) return
                for (suf in suffixes) {
                    if (kotlin.math.abs(suf.length - typedTail.length) > 1 || suf == typedTail) continue
                    if (pos == Pos.ADJ && stem.isNotEmpty() && stem.last() in RU_VELAR_SIBILANT && suf.startsWith("ы")) continue
                    if (!isEditDistanceOne(typedTail, suf)) continue
                    val cand = stem + suf
                    if (isBlocked(cand)) continue
                    val realFreq = dict.getWordFrequency(cand)
                    if (realFreq == 0 && baseFreq < 60) continue
                    val score = if (realFreq > 0) {
                        4350 + (kotlin.math.ln((realFreq + 1).toDouble()) * 420.0).toInt() + if (suf.length == typedTail.length) 250 else 0
                    } else {
                        3250 + (kotlin.math.ln((baseFreq + 1).toDouble()) * 160.0).toInt() + if (suf.length == typedTail.length) 150 else 0
                    }
                    val prev = out[cand]
                    if (prev == null || score > prev) out[cand] = score
                }
            }

            if (verb1Freq >= 40 && !isConj2Exception) collect(RU_VERB_ENDINGS_CONJ1, verb1Freq, Pos.VERB)
            if (verb2Freq >= 40 || isConj2Exception) collect(RU_VERB_ENDINGS_CONJ2, maxOf(verb2Freq, verb1Freq), Pos.VERB)
            if (adjFreq >= 40) collect(RU_ADJ_ENDINGS, adjFreq, Pos.ADJ)
            if (nounFreq >= 40) collect(RU_NOUN_ENDINGS, nounFreq, Pos.NOUN)
        }

        // Stem-typo inflection recovery: e.g. "нориальные" -> "нормальные", "оноайне" -> "онлайне"
        if (out.isEmpty() && lowerWord.length >= 6) {
            tryStemFixInto(lowerWord, RU_ADJ_ENDINGS, arrayOf("ый", "ий", "ой"), dict, isBlocked, out)
            if (out.isEmpty()) tryStemFixInto(lowerWord, RU_NOUN_ENDINGS, arrayOf("", "а", "я", "о", "е", "ь"), dict, isBlocked, out)
            if (out.isEmpty()) tryStemFixInto(lowerWord, RU_VERB_ENDINGS_CONJ1, RU_VERB_BASE_CONJ1, dict, isBlocked, out)
        }
        return out.entries
            .sortedByDescending { it.value }
            .take(maxResults)
            .map { it.key to it.value }
    }

    private fun suggestUkrainianCorrections(
        lowerWord: String,
        dict: BinaryDict,
        isBlocked: (String) -> Boolean,
        maxResults: Int
    ): List<Pair<String, Int>> {
        val out = HashMap<String, Int>(12)
        val maxTail = minOf(5, lowerWord.length - 3)
        for (tailLen in 1..maxTail) {
            val stem = lowerWord.substring(0, lowerWord.length - tailLen)
            val typedTail = lowerWord.substring(lowerWord.length - tailLen)
            val verbFreq = bestBaseFreq(stem, UK_VERB_BASES, dict)
            val adjFreq = bestBaseFreq(stem, UK_ADJ_BASES, dict)
            val nounFreq = if (stem.length >= 3) bestBaseFreq(stem, UK_NOUN_BASES, dict) else 0

            fun collect(suffixes: Array<String>, baseFreq: Int) {
                if (baseFreq < 120) return
                for (suf in suffixes) {
                    if (kotlin.math.abs(suf.length - typedTail.length) > 1 || suf == typedTail) continue
                    if (!isEditDistanceOne(typedTail, suf)) continue
                    val cand = stem + suf
                    if (isBlocked(cand)) continue
                    val realFreq = dict.getWordFrequency(cand)
                    val score = if (realFreq > 0) {
                        4300 + (kotlin.math.ln((realFreq + 1).toDouble()) * 420.0).toInt()
                    } else {
                        3100 + (kotlin.math.ln((baseFreq + 1).toDouble()) * 140.0).toInt()
                    }
                    val prev = out[cand]
                    if (prev == null || score > prev) out[cand] = score
                }
            }

            collect(UK_VERB_ENDINGS, verbFreq)
            collect(UK_ADJ_ENDINGS, adjFreq)
            collect(UK_NOUN_ENDINGS, nounFreq)
        }
        if (out.isEmpty() && lowerWord.length >= 6) {
            tryStemFixInto(lowerWord, UK_ADJ_ENDINGS, UK_ADJ_BASES, dict, isBlocked, out)
            if (out.isEmpty()) tryStemFixInto(lowerWord, UK_NOUN_ENDINGS, UK_NOUN_BASES, dict, isBlocked, out)
            if (out.isEmpty()) tryStemFixInto(lowerWord, UK_VERB_ENDINGS, UK_VERB_BASES, dict, isBlocked, out)
        }
        return out.entries.sortedByDescending { it.value }.take(maxResults).map { it.key to it.value }
    }

    private fun suggestEnglishCorrections(
        lowerWord: String,
        dict: BinaryDict,
        isBlocked: (String) -> Boolean,
        maxResults: Int
    ): List<Pair<String, Int>> {
        val out = HashMap<String, Int>(8)
        val maxTail = minOf(4, lowerWord.length - 3)
        for (tailLen in 1..maxTail) {
            val stem = lowerWord.substring(0, lowerWord.length - tailLen)
            val stemFreq = maxOf(dict.getWordFrequency(stem), dict.getWordFrequency(stem + "e"))
            if (stemFreq < 120) continue
            val typedTail = lowerWord.substring(lowerWord.length - tailLen)
            for (suf in EN_INFLECTION_SUFFIXES) {
                if (kotlin.math.abs(suf.length - typedTail.length) > 1 || suf == typedTail) continue
                if (!isEditDistanceOne(typedTail, suf)) continue
                val cand = stem + suf
                if (isBlocked(cand)) continue
                val realFreq = dict.getWordFrequency(cand)
                val score = if (realFreq > 0) {
                    4300 + (kotlin.math.ln((realFreq + 1).toDouble()) * 420.0).toInt()
                } else {
                    3100 + (kotlin.math.ln((stemFreq + 1).toDouble()) * 140.0).toInt()
                }
                val prev = out[cand]
                if (prev == null || score > prev) out[cand] = score
            }
        }
        if (out.isEmpty() && lowerWord.length >= 6) {
            tryStemFixInto(lowerWord, EN_INFLECTION_SUFFIXES, arrayOf("", "e"), dict, isBlocked, out)
        }
        return out.entries.sortedByDescending { it.value }.take(maxResults).map { it.key to it.value }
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

    private val ES_SUFFIXES = arrayOf(
        "amos", "emos", "imos", "aron", "ieron", "ando", "iendo", "mente",
        "es", "as", "os", "an", "en", "ar", "er", "ir", "o", "a", "s"
    )
    private val ES_VERB_BASES = arrayOf("", "ar", "er", "ir", "o", "a", "e")

    private val FR_SUFFIXES = arrayOf(
        "ions", "iez", "aient", "ement", "ons", "ez", "ent", "ais", "ait",
        "er", "ir", "re", "ée", "és", "ées", "es", "e", "s"
    )
    private val FR_VERB_BASES = arrayOf("", "er", "ir", "re", "e")

    private val DE_SUFFIXES = arrayOf(
        "ung", "heit", "keit", "schaft", "chen", "lein", "lich", "isch",
        "ten", "test", "tet", "en", "er", "es", "em", "st", "te", "e", "n", "s", "t"
    )
    private val DE_VERB_BASES = arrayOf("", "en", "ern", "eln", "e")

    private val PT_SUFFIXES = arrayOf(
        "amos", "emos", "imos", "aram", "eram", "iram", "ando", "endo", "indo", "mente",
        "ões", "ães", "es", "as", "os", "am", "em", "ar", "er", "ir", "o", "a", "s"
    )
    private val PT_VERB_BASES = arrayOf("", "ar", "er", "ir", "o", "a", "e", "ão")

    private val IT_SUFFIXES = arrayOf(
        "iamo", "avano", "evano", "ivano", "ando", "endo", "mente",
        "ate", "ete", "ite", "ano", "ono", "are", "ere", "ire", "i", "e", "a", "o"
    )
    private val IT_VERB_BASES = arrayOf("", "are", "ere", "ire", "o", "a", "e")

    private fun checkSuffixAndBase(
        word: String,
        suffixes: Array<String>,
        baseEndings: Array<String>,
        dict: BinaryDict
    ): Boolean {
        for (suf in suffixes) {
            if (word.length - suf.length < 3 || !word.endsWith(suf)) continue
            val stem = word.substring(0, word.length - suf.length)
            if (hasBase(stem, baseEndings, dict, minFreq = 50)) return true
        }
        return false
    }

    private fun checkGermanInflection(word: String, dict: BinaryDict): Boolean {
        if (checkSuffixAndBase(word, DE_SUFFIXES, DE_VERB_BASES, dict)) return true
        if (word.startsWith("ge") && word.length >= 6) {
            val noGe = word.substring(2)
            if (dict.getWordFrequency(noGe) >= 50 || checkSuffixAndBase(noGe, DE_SUFFIXES, DE_VERB_BASES, dict)) {
                return true
            }
        }
        return false
    }

    private fun checkArabicPrefix(word: String, dict: BinaryDict): Boolean {
        if (word.length >= 4 && word.startsWith("ال")) {
            if (dict.getWordFrequency(word.substring(2)) >= 40) return true
        }
        if (word.length >= 5 && (word.startsWith("وال") || word.startsWith("بال") || word.startsWith("كال") || word.startsWith("فال") || word.startsWith("لل"))) {
            val rest = if (word.startsWith("لل")) word.substring(2) else word.substring(3)
            if (dict.getWordFrequency(rest) >= 40) return true
        }
        return false
    }

    private fun suggestSuffixCorrections(
        lowerWord: String,
        suffixes: Array<String>,
        baseEndings: Array<String>,
        dict: BinaryDict,
        isBlocked: (String) -> Boolean,
        maxResults: Int
    ): List<Pair<String, Int>> {
        val out = HashMap<String, Int>(8)
        val maxTail = minOf(4, lowerWord.length - 3)
        for (tailLen in 1..maxTail) {
            val stem = lowerWord.substring(0, lowerWord.length - tailLen)
            val baseFreq = bestBaseFreq(stem, baseEndings, dict)
            if (baseFreq < 120) continue
            val typedTail = lowerWord.substring(lowerWord.length - tailLen)
            for (suf in suffixes) {
                if (kotlin.math.abs(suf.length - typedTail.length) > 1 || suf == typedTail) continue
                if (!isEditDistanceOne(typedTail, suf)) continue
                val cand = stem + suf
                if (isBlocked(cand)) continue
                val realFreq = dict.getWordFrequency(cand)
                val score = if (realFreq > 0) {
                    4300 + (kotlin.math.ln((realFreq + 1).toDouble()) * 420.0).toInt()
                } else {
                    3100 + (kotlin.math.ln((baseFreq + 1).toDouble()) * 140.0).toInt()
                }
                val prev = out[cand]
                if (prev == null || score > prev) out[cand] = score
            }
        }
        if (out.isEmpty() && lowerWord.length >= 6) {
            tryStemFixInto(lowerWord, suffixes, baseEndings, dict, isBlocked, out)
        }
        return out.entries.sortedByDescending { it.value }.take(maxResults).map { it.key to it.value }
    }
}
