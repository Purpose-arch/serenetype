package com.serenetype.keyboard.nlp

import java.util.Locale

/**
 * Upgraded keyboard-layout mismatch detector and converter for EN, RU, and UK.
 * Handles edge punctuation stripping, strict case-shape filtering, and common 3-letter allowlists.
 */
object LayoutCorrectionHelper {

    private const val EN_KEYS = "`qwertyuiop[]asdfghjkl;'zxcvbnm,./~QWERTYUIOP{}ASDFGHJKL:\"ZXCVBNM<>?"
    private const val RU_KEYS = "ёйцукенгшщзхъфывапролджэячсмитьбю.ЁЙЦУКЕНГШЩЗХЪФЫВАПРОЛДЖЭЯЧСМИТЬБЮ,"
    private const val UK_KEYS = "'йцукенгшщзхїфівапролджєячсмитьбю.ʼЙЦУКЕНГШЩЗХЇФІВАПРОЛДЖЄЯЧСМИТЬБЮ,"

    private val COMMON_3_LETTER: Map<String, Set<String>> = mapOf(
        "ru" to setOf(
            "как", "что", "это", "все", "всё", "так", "его", "она", "они", "оно",
            "мне", "нет", "был", "уже", "для", "вот", "там", "кто", "где", "еще",
            "ещё", "или", "тут", "вам", "нам", "вас", "нас", "нее", "неё", "них",
            "чем", "мой", "моя", "мое", "моё", "раз", "два", "три", "без", "под",
            "над", "при", "про", "тот", "той", "том", "тем", "эти", "эта", "сам",
            "наш", "ваш", "ага", "ого", "угу", "ура", "щас", "мир",
        ),
        "uk" to setOf(
            "що", "все", "так", "був", "вже", "для", "ось", "там", "хто", "або",
            "тут", "чим", "мій", "моя", "моє", "раз", "два", "три", "без", "під",
            "над", "при", "про", "той", "цей", "сам", "наш", "ваш", "нам", "вам",
            "вас", "нас", "них", "ага", "ого", "ура",
        ),
        "en" to setOf(
            "the", "and", "for", "you", "are", "not", "but", "can", "get", "all",
            "one", "was", "his", "her", "has", "had", "how", "who", "why", "now",
            "new", "way", "any", "our", "out", "see", "use", "may", "day", "too",
            "its", "did", "yes", "she", "him", "let", "put", "say", "set", "try",
            "ask", "own", "few", "big", "old", "far", "off", "top", "run", "end",
        ),
    )

    private fun keysFor(lang: String): String? = when (lang) {
        "en" -> EN_KEYS
        "ru" -> RU_KEYS
        "uk" -> UK_KEYS
        else -> null
    }

    /**
     * Returns the `[start, endExclusive)` range of the word core without surrounding punctuation.
     */
    fun coreSpan(token: String): IntRange {
        var start = 0
        var end = token.length
        while (start < end && !token[start].isLetter()) start++
        while (end > start && !token[end - 1].isLetter()) end--
        return start until end
    }

    /**
     * Accepts only plain casing shapes: all lowercase, Title Case, or ALL CAPS (length > 1).
     * Rejects tokens containing digits or mixed interior capitalization (e.g. camelCase, iPhone).
     */
    fun hasPlainCaseShape(word: String): Boolean {
        if (word.isEmpty()) return false
        var letters = 0
        var uppers = 0
        for (ch in word) {
            if (ch.isDigit()) return false
            if (ch.isLetter()) {
                letters++
                if (ch.isUpperCase()) uppers++
            } else if (ch != '\'' && ch != '’' && ch != 'ʼ' && ch != '-') {
                return false
            }
        }
        if (letters == 0) return false
        return uppers == 0 || (uppers == letters && letters > 1) || (uppers == 1 && word[0].isUpperCase())
    }

    /**
     * Prevents noisy automatic swaps on ultra-short words.
     * Length >= 4 passes freely; length 2..3 must be in the target language's common-word allowlist.
     */
    fun isLongEnoughForAutoLayout(coreWord: String, targetLang: String): Boolean {
        val letterCount = coreWord.count { it.isLetter() }
        if (letterCount >= 4) return true
        if (letterCount in 2..3) {
            return COMMON_3_LETTER[targetLang]?.contains(coreWord.lowercase(Locale.ROOT)) == true
        }
        return false
    }

    /**
     * Converts a single token from `sourceLang` layout to `targetLang` layout.
     * Returns null if either layout is unsupported or if any character cannot be mapped.
     */
    fun mapToken(token: String, sourceLang: String, targetLang: String): String? {
        val from = keysFor(sourceLang) ?: return null
        val to = keysFor(targetLang) ?: return null
        if (from === to) return null
        val sb = StringBuilder(token.length)
        for (ch in token) {
            val idx = from.indexOf(ch)
            if (idx >= 0) {
                sb.append(to[idx])
            } else if (ch == ' ' || ch == '-' || ch == '(' || ch == ')' || ch == '!' || ch == '?') {
                sb.append(ch)
            } else {
                return null
            }
        }
        return sb.toString()
    }

    /**
     * Evaluates whether a typed token (possibly with outer punctuation) should be converted
     * to `targetLang`. Guards against edge punctuation turning into letters when the original
     * core is already a valid word in `sourceLang`.
     */
    fun detectWrongLayout(
        rawToken: String,
        sourceLang: String,
        targetLang: String,
        isKnownWord: (word: String, lang: String) -> Boolean,
    ): String? {
        if (rawToken.isEmpty() || rawToken.any { it.isDigit() }) return null
        val srcSpan = coreSpan(rawToken)
        if (srcSpan.isEmpty()) return null
        val srcCore = rawToken.substring(srcSpan)
        if (!hasPlainCaseShape(srcCore)) return null

        val mapped = mapToken(rawToken, sourceLang, targetLang) ?: return null
        val dstSpan = coreSpan(mapped)
        if (dstSpan.isEmpty()) return null
        val dstCore = mapped.substring(dstSpan)
        if (!hasPlainCaseShape(dstCore)) return null
        if (!isLongEnoughForAutoLayout(dstCore, targetLang)) return null

        // If the mapped word only absorbed edge punctuation while the original core is already valid,
        // keep the user's text untouched (e.g. a trailing backtick or quote turning into a letter).
        val dstAbsorbedEdge = dstSpan.first < srcSpan.first || dstSpan.last > srcSpan.last
        if (!dstAbsorbedEdge && isKnownWord(srcCore.lowercase(Locale.ROOT), sourceLang)) {
            return null
        }
        if (dstAbsorbedEdge && isKnownWord(srcCore.lowercase(Locale.ROOT), sourceLang)) {
            return null
        }
        return if (isKnownWord(dstCore.lowercase(Locale.ROOT), targetLang)) mapped else null
    }

    /**
     * Manual text swap for clipboard/editor utilities: infers direction from script majority
     * when `targetLang` is null.
     */
    fun swapLayoutText(text: String, targetLang: String? = null): String {
        if (text.isEmpty()) return text
        val latin = text.count { it in 'a'..'z' || it in 'A'..'Z' }
        val cyr = text.count { it in '\u0400'..'\u04FF' }
        val (from, to) = when {
            targetLang == "ru" -> EN_KEYS to RU_KEYS
            targetLang == "uk" -> EN_KEYS to UK_KEYS
            targetLang == "en" -> (if (text.any { it == 'і' || it == 'ї' || it == 'є' || it == 'ґ' }) UK_KEYS else RU_KEYS) to EN_KEYS
            latin >= cyr -> EN_KEYS to RU_KEYS
            else -> RU_KEYS to EN_KEYS
        }
        val sb = StringBuilder(text.length)
        for (ch in text) {
            val idx = from.indexOf(ch)
            sb.append(if (idx >= 0) to[idx] else ch)
        }
        return sb.toString()
    }
}
