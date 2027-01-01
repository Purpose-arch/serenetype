package com.serenetype.keyboard.nlp

import java.net.URLDecoder
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.Base64
import java.util.Locale

data class TextStats(
    val chars: Int,
    val words: Int,
    val lines: Int,
)

/**
 * Local, offline text transformation utilities for clipboard and quick-edit actions.
 */
object TextTransformTools {

    private val CYR_TO_LAT: Map<Char, String> = mapOf(
        'а' to "a", 'б' to "b", 'в' to "v", 'г' to "g", 'д' to "d",
        'е' to "e", 'ё' to "yo", 'ж' to "zh", 'з' to "z", 'и' to "i",
        'й' to "y", 'к' to "k", 'л' to "l", 'м' to "m", 'н' to "n",
        'о' to "o", 'п' to "p", 'р' to "r", 'с' to "s", 'т' to "t",
        'у' to "u", 'ф' to "f", 'х' to "kh", 'ц' to "ts", 'ч' to "ch",
        'ш' to "sh", 'щ' to "shch", 'ъ' to "", 'ы' to "y", 'ь' to "",
        'э' to "e", 'ю' to "yu", 'я' to "ya",
        'і' to "i", 'ї' to "yi", 'є' to "ye", 'ґ' to "g",
    )

    fun swapLayout(text: String, targetLang: String? = null): String =
        LayoutCorrectionHelper.swapLayoutText(text, targetLang)

    fun toUpper(text: String, locale: Locale = Locale.getDefault()): String =
        text.uppercase(locale)

    fun toLower(text: String, locale: Locale = Locale.getDefault()): String =
        text.lowercase(locale)

    fun toSentenceCase(text: String, locale: Locale = Locale.getDefault()): String {
        if (text.isEmpty()) return text
        val chars = text.lowercase(locale).toCharArray()
        var capitalizeNext = true
        for (i in chars.indices) {
            val c = chars[i]
            if (c.isLetter()) {
                if (capitalizeNext) {
                    chars[i] = c.titlecaseChar()
                    capitalizeNext = false
                }
            } else if (c == '.' || c == '!' || c == '?' || c == '\n') {
                capitalizeNext = true
            }
        }
        return String(chars)
    }

    fun transliterateToLatin(text: String): String {
        if (text.isEmpty()) return text
        val sb = StringBuilder(text.length * 2)
        var i = 0
        while (i < text.length) {
            if (!text[i].isLetter()) {
                sb.append(text[i])
                i++
                continue
            }
            val start = i
            while (i < text.length && text[i].isLetter()) i++
            val end = i
            var isUkWord = false
            for (k in start until end) {
                val l = text[k].lowercaseChar()
                if (l == 'і' || l == 'ї' || l == 'є' || l == 'ґ') {
                    isUkWord = true
                    break
                }
            }
            for (k in start until end) {
                val c = text[k]
                val lower = c.lowercaseChar()
                val mapped = when {
                    lower == 'ї' && k > start -> "i"
                    lower == 'и' && isUkWord -> "y"
                    else -> CYR_TO_LAT[lower]
                }
                if (mapped == null) {
                    sb.append(c)
                } else if (c.isUpperCase() && mapped.isNotEmpty()) {
                    sb.append(mapped[0].uppercaseChar())
                    if (mapped.length > 1) sb.append(mapped.substring(1))
                } else {
                    sb.append(mapped)
                }
            }
        }
        return sb.toString()
    }

    fun prettyJsonOrNull(text: String): String? {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return null
        if (!(trimmed.startsWith('{') && trimmed.endsWith('}')) &&
            !(trimmed.startsWith('[') && trimmed.endsWith(']'))
        ) return null
        val sb = StringBuilder(trimmed.length * 2)
        var indent = 0
        var inStr = false
        var esc = false
        for (c in trimmed) {
            if (inStr) {
                sb.append(c)
                if (esc) esc = false
                else if (c == '\\') esc = true
                else if (c == '"') inStr = false
            } else {
                when (c) {
                    '"' -> {
                        inStr = true
                        sb.append(c)
                    }
                    '{', '[' -> {
                        sb.append(c)
                        indent++
                        sb.append('\n').append("  ".repeat(indent))
                    }
                    '}', ']' -> {
                        indent = (indent - 1).coerceAtLeast(0)
                        sb.append('\n').append("  ".repeat(indent)).append(c)
                    }
                    ',' -> {
                        sb.append(c).append('\n').append("  ".repeat(indent))
                    }
                    ':' -> sb.append(": ")
                    ' ', '\n', '\r', '\t' -> Unit
                    else -> sb.append(c)
                }
            }
        }
        return if (!inStr && indent == 0) sb.toString() else null
    }

    fun encodeBase64(text: String): String =
        Base64.getEncoder().encodeToString(text.toByteArray(StandardCharsets.UTF_8))

    fun decodeBase64OrNull(text: String): String? = runCatching {
        String(Base64.getDecoder().decode(text.trim()), StandardCharsets.UTF_8)
    }.getOrNull()

    fun urlEncode(text: String): String =
        URLEncoder.encode(text, StandardCharsets.UTF_8.name())

    fun urlDecodeOrNull(text: String): String? = runCatching {
        URLDecoder.decode(text, StandardCharsets.UTF_8.name())
    }.getOrNull()

    fun stats(text: String): TextStats {
        if (text.isEmpty()) return TextStats(chars = 0, words = 0, lines = 0)
        val wordCount = text.split(Regex("\\s+")).count { it.isNotEmpty() }
        val lineCount = text.count { it == '\n' } + 1
        return TextStats(chars = text.length, words = wordCount, lines = lineCount)
    }
}
