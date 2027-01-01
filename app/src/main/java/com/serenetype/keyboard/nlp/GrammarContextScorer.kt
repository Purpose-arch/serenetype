package com.serenetype.keyboard.nlp

/**
 * Lightweight grammatical agreement scorer for Russian, Ukrainian, and English.
 * Reranks candidate completions and autocorrections using the preceding 1-2 words.
 */
internal object GrammarContextScorer {
    fun score(candLower: String, lang: String, prevWord1: String?, prevWord2: String?): Int {
        if (candLower.length < 2 || prevWord1.isNullOrEmpty()) return 0
        return when (lang) {
            "ru" -> scoreRussian(candLower, prevWord1, prevWord2)
            "uk" -> scoreUkrainian(candLower, prevWord1, prevWord2)
            "en" -> scoreEnglish(candLower, prevWord1, prevWord2)
            "es" -> scoreSpanish(candLower, prevWord1, prevWord2)
            "fr" -> scoreFrench(candLower, prevWord1, prevWord2)
            "de" -> scoreGerman(candLower, prevWord1, prevWord2)
            "pt" -> scorePortuguese(candLower, prevWord1, prevWord2)
            "it" -> scoreItalian(candLower, prevWord1, prevWord2)
            else -> 0
        }
    }

    private fun resolveEffectiveSubject(p1: String, p2: String?, skipSet: Set<String>): String {
        return if (p1 in skipSet && !p2.isNullOrEmpty()) p2 else p1
    }

    private fun endsWithAny(word: String, suffixes: Array<String>, minStem: Int = 2): Boolean {
        for (s in suffixes) {
            if (word.length - s.length >= minStem && word.endsWith(s)) return true
        }
        return false
    }

    private fun isRussianAgreeingModifier(w: String): Boolean =
        w.endsWith("ому") || w.endsWith("ему") || w.endsWith("ого") || w.endsWith("его") ||
            w.endsWith("ым") || w.endsWith("им") || w.endsWith("ой") || w.endsWith("ей") ||
            w.endsWith("ую") || w.endsWith("юю") || w.endsWith("ых") || w.endsWith("их") ||
            w.endsWith("ыми") || w.endsWith("ими") || w.endsWith("ом") || w.endsWith("ем")

    private fun isRussianPreposition(w: String): Boolean =
        w in GrammarContextTables.RU_PREP_PREPOSITIONAL || w in GrammarContextTables.RU_PREP_LOC_ACC || w in GrammarContextTables.RU_PREP_GENITIVE ||
            w in GrammarContextTables.RU_PREP_DATIVE || w in GrammarContextTables.RU_PREP_INSTRUMENTAL || w in GrammarContextTables.RU_PREP_ACC

    private fun scoreRussian(cand: String, p1: String, p2: String?): Int {
        // 1. Prepositions directly before the word OR propagated through an agreeing adjective/modifier (p2 -> p1 -> cand)
        val effectivePrep = when {
            isRussianPreposition(p1) -> p1
            !p2.isNullOrEmpty() && isRussianPreposition(p2) && isRussianAgreeingModifier(p1) -> p2
            else -> ""
        }
        if (effectivePrep.isNotEmpty()) {
            if (isRussianPreposition(cand)) return -2500
            if (cand in setOf("лез", "нёс", "вёз", "плёл", "сел", "лёг", "мог", "был", "стал")) return -1450
        }
        when (effectivePrep) {
            in GrammarContextTables.RU_PREP_PREPOSITIONAL -> {
                if (cand in GrammarContextTables.HOISTED_SET_1) return 2100
                if (cand.endsWith("ому") || cand.endsWith("ему") || cand.endsWith("ами") || cand.endsWith("ями") || cand.endsWith("ого") || cand.endsWith("его")) return -850
                if (cand.endsWith("ом") || cand.endsWith("ем") || cand.endsWith("ой") || cand.endsWith("ей") ||
                    cand.endsWith("ых") || cand.endsWith("их") || cand.endsWith("ах") || cand.endsWith("ях") ||
                    cand.endsWith("ии") || cand.endsWith("е") || cand.endsWith("и")
                ) return 1450
            }
            in GrammarContextTables.RU_PREP_LOC_ACC -> {
                if (cand in GrammarContextTables.HOISTED_SET_2) return 1850
                if (cand.endsWith("ому") || cand.endsWith("ему") || cand.endsWith("ами") || cand.endsWith("ями")) return -700
                val femPrepAdj = p1.endsWith("ей") || p1.endsWith("ой")
                val femAccAdj = p1.endsWith("ую") || p1.endsWith("юю")
                if (femPrepAdj && (cand.endsWith("у") || cand.endsWith("ю"))) return -450
                if (femAccAdj && (cand.endsWith("е") || cand.endsWith("и"))) return -350
                if (femPrepAdj && (cand.endsWith("е") || cand.endsWith("и") || cand.endsWith("ии"))) return 1450
                if (femAccAdj && (cand.endsWith("у") || cand.endsWith("ю"))) return 1450
                if (cand.endsWith("е") || cand.endsWith("и") || cand.endsWith("ии") ||
                    cand.endsWith("ах") || cand.endsWith("ях") || cand.endsWith("ом") || cand.endsWith("ем") ||
                    cand.endsWith("ой") || cand.endsWith("ей") || cand.endsWith("ую") || cand.endsWith("юю") ||
                    cand.endsWith("у") || cand.endsWith("ю")
                ) return 1200
            }
            in GrammarContextTables.RU_PREP_GENITIVE -> {
                if (cand in GrammarContextTables.HOISTED_SET_3) return 2100
                if (cand.endsWith("ом") || cand.endsWith("ем") || cand.endsWith("ому") || cand.endsWith("ему") || cand.endsWith("ами") || cand.endsWith("ями")) return -750
                val pluralGenAdj = p1.endsWith("ых") || p1.endsWith("их")
                if (pluralGenAdj && (cand.endsWith("а") || cand.endsWith("я"))) return -350
                if (cand.endsWith("ого") || cand.endsWith("его") || cand.endsWith("ов") || cand.endsWith("ев") || cand.endsWith("ёв") ||
                    cand.endsWith("ых") || cand.endsWith("их") || cand.endsWith("ей") || cand.endsWith("ой") ||
                    (!pluralGenAdj && (cand.endsWith("а") || cand.endsWith("я"))) ||
                    cand.endsWith("ы") || cand.endsWith("и")
                ) return 1350
            }
            in GrammarContextTables.RU_PREP_DATIVE -> {
                if (cand in GrammarContextTables.HOISTED_SET_4) return 2100
                if (cand.endsWith("ого") || cand.endsWith("его") || cand.endsWith("ами") || cand.endsWith("ями") || cand.endsWith("ах") || cand.endsWith("ях")) return -750
                if (cand.endsWith("ому") || cand.endsWith("ему") || cand.endsWith("ам") || cand.endsWith("ям") ||
                    cand.endsWith("ым") || cand.endsWith("им") || cand.endsWith("ой") || cand.endsWith("ей") ||
                    cand.endsWith("у") || cand.endsWith("ю") || cand.endsWith("е") || cand.endsWith("и")
                ) return 1350
            }
            in GrammarContextTables.RU_PREP_INSTRUMENTAL -> {
                if (cand in GrammarContextTables.HOISTED_SET_5) return 2100
                if (cand.endsWith("ого") || cand.endsWith("его") || cand.endsWith("ому") || cand.endsWith("ему") || cand.endsWith("ах") || cand.endsWith("ях")) return -800
                if (cand.endsWith("ым") || cand.endsWith("им") || cand.endsWith("ыми") || cand.endsWith("ими") ||
                    cand.endsWith("ами") || cand.endsWith("ями") || cand.endsWith("ом") || cand.endsWith("ем") || cand.endsWith("ём") ||
                    cand.endsWith("ой") || cand.endsWith("ей") || cand.endsWith("ёй") || cand.endsWith("ью")
                ) return 1450
            }
            in GrammarContextTables.RU_PREP_ACC -> {
                if (cand in GrammarContextTables.HOISTED_SET_6) return 1950
                if (cand.endsWith("ую") || cand.endsWith("юю") || cand.endsWith("ого") || cand.endsWith("его") || cand.endsWith("у") || cand.endsWith("ю")) return 1150
            }
        }

        // 2. Auxiliary / modal -> infinitive (only when no stronger subject overrides)
        if (p1 in GrammarContextTables.RU_INFINITIVE_TRIGGERS) {
            if (endsWithAny(cand, GrammarContextTables.RU_INF_ENDINGS, minStem = 2)) return 2100
            if (endsWithAny(cand, GrammarContextTables.RU_2SG_ENDINGS) || endsWithAny(cand, GrammarContextTables.RU_3SG_ENDINGS) || endsWithAny(cand, GrammarContextTables.RU_3PL_ENDINGS)) return -1050
        }

        // 2b. Transitive verbs -> accusative object (-у/-ю/-ию/-о/-е/-ы/-и), penalize nominative -а/-я
        if (p1 in setOf("проверил", "настроил", "открыл", "закрыл", "купил", "взял", "получил", "отправил", "увидел", "нашёл", "нашел", "создал", "удалил", "изменил", "забыл", "написал", "прочитал", "прислал", "заказал", "положил", "сделал")) {
            if (cand.endsWith("ию") || cand.endsWith("ую") || cand.endsWith("юю") || cand.endsWith("у") || cand.endsWith("ю")) return 1450
            if (cand.endsWith("ия") || cand.endsWith("а") || cand.endsWith("я")) return -850
        }

        // 2c. Verbal/process nouns -> genitive complement (-ия/-а/-я/-ов/-ев/-ей), penalize nominative -ие
        if (p1 in setOf("подключение", "настройка", "удаление", "обновление", "проверка", "запуск", "остановка", "установка", "использование", "создание", "ремонт", "замена", "доставка", "оплата")) {
            if (cand.endsWith("ия") || cand.endsWith("ов") || cand.endsWith("ев") || cand.endsWith("ей") || cand.endsWith("а") || cand.endsWith("я") || cand.endsWith("и") || cand.endsWith("ы")) return 1350
            if (cand.endsWith("ие") || cand.endsWith("ое")) return -700
        }

        // 3. Subject pronoun -> verb person/number/gender agreement
        val subj = resolveEffectiveSubject(p1, p2, GrammarContextTables.RU_SKIP_ADVERBS)
        val is1sg = cand in GrammarContextTables.RU_1SG_IRREG || (endsWithAny(cand, GrammarContextTables.RU_1SG_ENDINGS) && !cand.endsWith("ому") && !cand.endsWith("ему"))
        val is2sg = cand in GrammarContextTables.RU_2SG_IRREG || endsWithAny(cand, GrammarContextTables.RU_2SG_ENDINGS)
        val is3sg = endsWithAny(cand, GrammarContextTables.RU_3SG_ENDINGS) && !cand.endsWith("нет") && !cand.endsWith("привет") && !cand.endsWith("ответ") && !cand.endsWith("билет") && !cand.endsWith("совет") && !cand.endsWith("цвет") && !cand.endsWith("свет")
        val is1pl = endsWithAny(cand, GrammarContextTables.RU_1PL_ENDINGS) && !cand.endsWith("ом") && !cand.endsWith("ым") && !cand.endsWith("им")
        val is2pl = endsWithAny(cand, GrammarContextTables.RU_2PL_ENDINGS)
        val is3pl = endsWithAny(cand, GrammarContextTables.RU_3PL_ENDINGS)
        val isInf = endsWithAny(cand, GrammarContextTables.RU_INF_ENDINGS)
        val isPastM = endsWithAny(cand, GrammarContextTables.RU_PAST_M, minStem = 3)
        val isPastF = endsWithAny(cand, GrammarContextTables.RU_PAST_F, minStem = 3)
        val isPastN = endsWithAny(cand, GrammarContextTables.RU_PAST_N, minStem = 3)
        val isPastP = endsWithAny(cand, GrammarContextTables.RU_PAST_P, minStem = 3)

        return when (subj) {
            "я" -> when {
                is1sg || isPastM || isPastF -> 1850
                is2sg || is3sg || is1pl || is2pl || is3pl || isPastN || isPastP -> -1250
                isInf && p1 == "я" -> -700
                else -> 0
            }
            "ты" -> when {
                is2sg || isPastM || isPastF -> 1850
                is1sg || is3sg || is1pl || is2pl || is3pl || isPastN || isPastP -> -1250
                isInf && p1 == "ты" -> -700
                else -> 0
            }
            "он" -> when {
                is3sg || isPastM -> 1850
                is1sg || is2sg || is1pl || is2pl || is3pl || isPastF || isPastN || isPastP -> -1250
                isInf && p1 == "он" -> -700
                else -> 0
            }
            "она" -> when {
                is3sg || isPastF -> 1850
                is1sg || is2sg || is1pl || is2pl || is3pl || isPastM || isPastN || isPastP -> -1250
                isInf && p1 == "она" -> -700
                else -> 0
            }
            "оно", "это", "всё" -> when {
                is3sg || isPastN -> 1650
                is1sg || is2sg || is1pl || is2pl || is3pl -> -1100
                else -> 0
            }
            "мы" -> when {
                is1pl || isPastP -> 1850
                is1sg || is2sg || is3sg || is2pl || is3pl || isPastM || isPastF || isPastN -> -1250
                isInf && p1 == "мы" -> -700
                else -> 0
            }
            "вы" -> when {
                is2pl || isPastP -> 1850
                is1sg || is2sg || is3sg || is1pl || is3pl || isPastM || isPastF || isPastN -> -1250
                isInf && p1 == "вы" -> -700
                else -> 0
            }
            "они" -> when {
                is3pl || isPastP -> 1850
                is1sg || is2sg || is3sg || is1pl || is2pl || isPastM || isPastF || isPastN -> -1250
                isInf && p1 == "они" -> -700
                else -> 0
            }
            else -> {
                if (p1.length >= 4 && !isRussianPreposition(p1) && !isRussianAgreeingModifier(p1) &&
                    p1 !in GrammarContextTables.RU_INFINITIVE_TRIGGERS && p1 !in GrammarContextTables.RU_SKIP_ADVERBS &&
                    "бвгджзклмнпрстфхцчшщ".indexOf(p1.last()) >= 0
                ) {
                    when {
                        isPastM || is3sg -> 950
                        isInf -> -850
                        else -> 0
                    }
                } else 0
            }
        }
    }

    private fun isUkrainianAgreeingModifier(w: String): Boolean =
        w.endsWith("ому") || w.endsWith("ьому") || w.endsWith("ого") || w.endsWith("ього") ||
            w.endsWith("им") || w.endsWith("ім") || w.endsWith("ій") || w.endsWith("ої") ||
            w.endsWith("єї") || w.endsWith("ую") || w.endsWith("юю") || w.endsWith("их") ||
            w.endsWith("іх") || w.endsWith("ими") || w.endsWith("іми") || w.endsWith("ою") || w.endsWith("ею")

    private fun isUkrainianPreposition(w: String): Boolean =
        w in GrammarContextTables.UK_PREP_LOC || w in GrammarContextTables.UK_PREP_GENITIVE ||
            w in GrammarContextTables.UK_PREP_DATIVE || w in GrammarContextTables.UK_PREP_INSTRUMENTAL

    private fun scoreUkrainian(cand: String, p1: String, p2: String?): Int {
        val effectivePrep = when {
            isUkrainianPreposition(p1) -> p1
            !p2.isNullOrEmpty() && isUkrainianPreposition(p2) && isUkrainianAgreeingModifier(p1) -> p2
            else -> ""
        }
        when (effectivePrep) {
            in GrammarContextTables.UK_PREP_LOC -> {
                if (cand in GrammarContextTables.HOISTED_SET_7) return 2000
                if (cand.endsWith("і") || cand.endsWith("ї") || cand.endsWith("ому") || cand.endsWith("ьому") ||
                    cand.endsWith("ій") || cand.endsWith("ах") || cand.endsWith("ях") || cand.endsWith("у") || cand.endsWith("ю")
                ) return 1300
            }
            in GrammarContextTables.UK_PREP_GENITIVE -> {
                if (cand in GrammarContextTables.HOISTED_SET_8) return 2000
                if (cand.endsWith("ого") || cand.endsWith("ього") || cand.endsWith("ів") || cand.endsWith("їв") ||
                    cand.endsWith("их") || cand.endsWith("іх") || cand.endsWith("ої") || cand.endsWith("єї") ||
                    cand.endsWith("а") || cand.endsWith("я") || cand.endsWith("и") || cand.endsWith("і")
                ) return 1300
            }
            in GrammarContextTables.UK_PREP_DATIVE -> {
                if (cand in GrammarContextTables.HOISTED_SET_9) return 2000
                if (cand.endsWith("ові") || cand.endsWith("еві") || cand.endsWith("єві") || cand.endsWith("ому") ||
                    cand.endsWith("ам") || cand.endsWith("ям") || cand.endsWith("у") || cand.endsWith("ю")
                ) return 1300
            }
            in GrammarContextTables.UK_PREP_INSTRUMENTAL -> {
                if (cand in GrammarContextTables.HOISTED_SET_10) return 2000
                if (cand.endsWith("им") || cand.endsWith("ім") || cand.endsWith("ом") || cand.endsWith("ем") || cand.endsWith("єм") ||
                    cand.endsWith("ою") || cand.endsWith("ею") || cand.endsWith("єю") || cand.endsWith("ами") || cand.endsWith("ями")
                ) return 1400
            }
        }

        if (p1 in GrammarContextTables.UK_INFINITIVE_TRIGGERS) {
            if (cand.endsWith("ти") || cand.endsWith("тися") || cand.endsWith("ться")) return 1800
        }

        val subj = resolveEffectiveSubject(p1, p2, GrammarContextTables.UK_SKIP_ADVERBS)
        return when (subj) {
            "я" -> when {
                cand.endsWith("у") || cand.endsWith("ю") || cand.endsWith("усь") || cand.endsWith("юсь") ||
                    cand.endsWith("уся") || cand.endsWith("юся") || cand.endsWith("ла") || cand.endsWith("в") -> 1650
                cand.endsWith("еш") || cand.endsWith("єш") || cand.endsWith("иш") || cand.endsWith("емо") ||
                    cand.endsWith("ємо") || cand.endsWith("ете") || cand.endsWith("єте") || cand.endsWith("уть") || cand.endsWith("ють") || cand.endsWith("ли") -> -1150
                else -> 0
            }
            "ти" -> when {
                cand.endsWith("еш") || cand.endsWith("єш") || cand.endsWith("иш") || cand.endsWith("їш") ||
                    cand.endsWith("ешся") || cand.endsWith("єшся") || cand.endsWith("ишся") || cand.endsWith("ла") || cand.endsWith("в") -> 1650
                cand.endsWith("емо") || cand.endsWith("ємо") || cand.endsWith("ете") || cand.endsWith("єте") || cand.endsWith("уть") || cand.endsWith("ють") || cand.endsWith("ли") -> -1150
                else -> 0
            }
            "він" -> when {
                cand.endsWith("е") || cand.endsWith("є") || cand.endsWith("ить") || cand.endsWith("їть") ||
                    cand.endsWith("ється") || cand.endsWith("иться") || cand.endsWith("в") || cand.endsWith("вся") -> 1650
                cand.endsWith("ла") || cand.endsWith("ло") || cand.endsWith("ли") || cand.endsWith("еш") || cand.endsWith("емо") || cand.endsWith("ете") -> -1150
                else -> 0
            }
            "вона" -> when {
                cand.endsWith("е") || cand.endsWith("є") || cand.endsWith("ить") || cand.endsWith("їть") ||
                    cand.endsWith("ється") || cand.endsWith("ла") || cand.endsWith("лася") -> 1650
                cand.endsWith("ло") || cand.endsWith("ли") || cand.endsWith("еш") || cand.endsWith("емо") || cand.endsWith("ете") -> -1150
                else -> 0
            }
            "ми" -> when {
                cand.endsWith("емо") || cand.endsWith("ємо") || cand.endsWith("имо") || cand.endsWith("їмо") ||
                    cand.endsWith("ли") || cand.endsWith("лися") -> 1650
                cand.endsWith("еш") || cand.endsWith("єш") || cand.endsWith("ла") || cand.endsWith("ло") -> -1150
                else -> 0
            }
            "ви" -> when {
                cand.endsWith("ете") || cand.endsWith("єте") || cand.endsWith("ите") || cand.endsWith("їте") ||
                    cand.endsWith("ли") || cand.endsWith("лися") -> 1650
                cand.endsWith("еш") || cand.endsWith("єш") || cand.endsWith("емо") || cand.endsWith("ємо") -> -1150
                else -> 0
            }
            "вони" -> when {
                cand.endsWith("уть") || cand.endsWith("ють") || cand.endsWith("ать") || cand.endsWith("ять") ||
                    cand.endsWith("уться") || cand.endsWith("ються") || cand.endsWith("ли") || cand.endsWith("лися") -> 1650
                cand.endsWith("еш") || cand.endsWith("емо") || cand.endsWith("ете") || cand.endsWith("ла") || cand.endsWith("ло") -> -1150
                else -> 0
            }
            else -> 0
        }
    }

    private fun scoreEnglish(cand: String, p1: String, p2: String?): Int {
        if (cand == "from" || cand == "form") {
            if (p1 in setOf("since", "away", "back", "far", "different", "come", "came", "coming", "get", "got", "return", "returned", "heard", "learned", "started", "made", "built", "taken")) {
                return if (cand == "from") 1850 else -850
            }
            if (p1 in setOf("fill", "contact")) {
                return if (cand == "form") 950 else -950
            }
            if (p1 in setOf("a", "the", "this", "that", "short", "long", "new", "good", "best", "same", "other")) {
                return if (cand == "form") 200 else -950
            }
        }
        val subj = if (p1 in GrammarContextTables.HOISTED_SET_11 && !p2.isNullOrEmpty()) p2 else p1
        return when (subj) {
            "i" -> when (cand) {
                "am", "was", "have", "had", "do", "did", "will", "would", "can", "could" -> 1600
                "is", "are", "has", "does" -> -1400
                else -> 0
            }
            "you", "we", "they" -> when (cand) {
                "are", "were", "have", "had", "do", "did" -> 1600
                "am", "is", "has", "does" -> -1400
                else -> 0
            }
            "he", "she", "it" -> when (cand) {
                "is", "was", "has", "had", "does", "did" -> 1600
                "am", "are", "have", "do" -> -1400
                else -> 0
            }
            "to", "will", "would", "can", "could", "should", "must", "did", "didn't", "don't", "doesn't", "won't" -> {
                if (cand.endsWith("ing") || cand.endsWith("ed")) -900 else 0
            }
            else -> 0
        }
    }

    private fun scoreSpanish(cand: String, p1: String, p2: String?): Int {
        if (p1 in GrammarContextTables.HOISTED_SET_12) {
            if (cand.endsWith("ar") || cand.endsWith("er") || cand.endsWith("ir")) return 1550
        }
        val subj = resolveEffectiveSubject(p1, p2, GrammarContextTables.HOISTED_SET_13)
        return when (subj) {
            "yo" -> when {
                cand in GrammarContextTables.HOISTED_SET_14 || cand.endsWith("o") -> 1500
                cand.endsWith("amos") || cand.endsWith("emos") || cand.endsWith("imos") || cand.endsWith("an") || cand.endsWith("en") -> -1000
                else -> 0
            }
            "tú" -> when {
                cand in GrammarContextTables.HOISTED_SET_15 || cand.endsWith("as") || cand.endsWith("es") -> 1500
                cand.endsWith("amos") || cand.endsWith("emos") || cand.endsWith("imos") -> -1000
                else -> 0
            }
            "él", "ella", "usted" -> when {
                cand in GrammarContextTables.HOISTED_SET_16 || cand.endsWith("a") || cand.endsWith("e") -> 1250
                cand.endsWith("amos") || cand.endsWith("emos") || cand.endsWith("imos") -> -1000
                else -> 0
            }
            "nosotros", "nosotras" -> when {
                cand in GrammarContextTables.HOISTED_SET_17 ||
                    cand.endsWith("amos") || cand.endsWith("emos") || cand.endsWith("imos") -> 1700
                else -> 0
            }
            "ellos", "ellas", "ustedes" -> when {
                cand in GrammarContextTables.HOISTED_SET_18 ||
                    cand.endsWith("an") || cand.endsWith("en") -> 1550
                else -> 0
            }
            else -> 0
        }
    }

    private fun scoreFrench(cand: String, p1: String, p2: String?): Int {
        if (p1 in GrammarContextTables.HOISTED_SET_19) {
            if (cand.endsWith("er") || cand.endsWith("ir") || cand.endsWith("re")) return 1550
        }
        val subj = resolveEffectiveSubject(p1, p2, GrammarContextTables.HOISTED_SET_20)
        return when (subj) {
            "je", "j'" -> when {
                cand in GrammarContextTables.HOISTED_SET_21 || cand.endsWith("e") -> 1450
                cand.endsWith("ons") || cand.endsWith("ez") || cand.endsWith("ent") -> -1050
                else -> 0
            }
            "tu" -> when {
                cand in GrammarContextTables.HOISTED_SET_22 || cand.endsWith("es") || cand.endsWith("s") -> 1450
                cand.endsWith("ons") || cand.endsWith("ez") -> -1050
                else -> 0
            }
            "il", "elle", "on" -> when {
                cand in GrammarContextTables.HOISTED_SET_23 || cand.endsWith("e") || cand.endsWith("t") -> 1350
                cand.endsWith("ons") || cand.endsWith("ez") -> -1050
                else -> 0
            }
            "nous" -> when {
                cand in GrammarContextTables.HOISTED_SET_24 || cand.endsWith("ons") -> 1750
                else -> 0
            }
            "vous" -> when {
                cand in GrammarContextTables.HOISTED_SET_25 || cand.endsWith("ez") -> 1750
                else -> 0
            }
            "ils", "elles" -> when {
                cand in GrammarContextTables.HOISTED_SET_26 || cand.endsWith("ent") -> 1600
                else -> 0
            }
            else -> 0
        }
    }

    private fun scoreGerman(cand: String, p1: String, p2: String?): Int {
        if (p1 in GrammarContextTables.HOISTED_SET_27) {
            if (cand.endsWith("en") || cand.endsWith("ern") || cand.endsWith("eln")) return 1500
        }
        val subj = resolveEffectiveSubject(p1, p2, GrammarContextTables.HOISTED_SET_28)
        return when (subj) {
            "ich" -> when {
                cand in GrammarContextTables.HOISTED_SET_29 || cand.endsWith("e") -> 1500
                cand.endsWith("st") -> -1050
                else -> 0
            }
            "du" -> when {
                cand in GrammarContextTables.HOISTED_SET_30 || cand.endsWith("st") -> 1650
                cand.endsWith("en") -> -900
                else -> 0
            }
            "er", "sie", "es" -> when {
                cand in GrammarContextTables.HOISTED_SET_31 || cand.endsWith("t") -> 1350
                else -> 0
            }
            "wir" -> when {
                cand in GrammarContextTables.HOISTED_SET_32 || cand.endsWith("en") -> 1600
                else -> 0
            }
            "ihr" -> when {
                cand in GrammarContextTables.HOISTED_SET_33 || cand.endsWith("t") -> 1500
                else -> 0
            }
            else -> 0
        }
    }

    private fun scorePortuguese(cand: String, p1: String, p2: String?): Int {
        if (p1 in GrammarContextTables.HOISTED_SET_34) {
            if (cand.endsWith("ar") || cand.endsWith("er") || cand.endsWith("ir")) return 1550
        }
        val subj = resolveEffectiveSubject(p1, p2, GrammarContextTables.HOISTED_SET_35)
        return when (subj) {
            "eu" -> when {
                cand in GrammarContextTables.HOISTED_SET_36 || cand.endsWith("o") -> 1500
                cand.endsWith("amos") || cand.endsWith("emos") || cand.endsWith("imos") || cand.endsWith("am") -> -1000
                else -> 0
            }
            "você", "ele", "ela" -> when {
                cand in GrammarContextTables.HOISTED_SET_37 || cand.endsWith("a") || cand.endsWith("e") -> 1250
                cand.endsWith("amos") || cand.endsWith("emos") || cand.endsWith("imos") -> -1000
                else -> 0
            }
            "nós" -> when {
                cand in GrammarContextTables.HOISTED_SET_38 ||
                    cand.endsWith("amos") || cand.endsWith("emos") || cand.endsWith("imos") -> 1700
                else -> 0
            }
            "eles", "elas", "vocês" -> when {
                cand in GrammarContextTables.HOISTED_SET_39 ||
                    cand.endsWith("am") || cand.endsWith("em") -> 1550
                else -> 0
            }
            else -> 0
        }
    }

    private fun scoreItalian(cand: String, p1: String, p2: String?): Int {
        if (p1 in GrammarContextTables.HOISTED_SET_40) {
            if (cand.endsWith("are") || cand.endsWith("ere") || cand.endsWith("ire")) return 1550
        }
        val subj = resolveEffectiveSubject(p1, p2, GrammarContextTables.HOISTED_SET_41)
        return when (subj) {
            "io" -> when {
                cand in GrammarContextTables.HOISTED_SET_42 || cand.endsWith("o") -> 1500
                cand.endsWith("iamo") || cand.endsWith("ano") || cand.endsWith("ono") -> -1000
                else -> 0
            }
            "tu" -> when {
                cand in GrammarContextTables.HOISTED_SET_43 || cand.endsWith("i") -> 1450
                cand.endsWith("iamo") -> -1000
                else -> 0
            }
            "lui", "lei" -> when {
                cand in GrammarContextTables.HOISTED_SET_44 || cand.endsWith("a") || cand.endsWith("e") -> 1300
                cand.endsWith("iamo") -> -1000
                else -> 0
            }
            "noi" -> when {
                cand in GrammarContextTables.HOISTED_SET_45 || cand.endsWith("iamo") -> 1750
                else -> 0
            }
            "voi" -> when {
                cand in GrammarContextTables.HOISTED_SET_46 || cand.endsWith("ate") || cand.endsWith("ete") || cand.endsWith("ite") -> 1650
                else -> 0
            }
            "loro" -> when {
                cand in GrammarContextTables.HOISTED_SET_47 || cand.endsWith("ano") || cand.endsWith("ono") -> 1550
                else -> 0
            }
            else -> 0
        }
    }
}
