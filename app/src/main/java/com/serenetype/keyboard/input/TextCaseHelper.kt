package com.serenetype.keyboard.input

import java.util.Locale

/**
 * Cycles selected text through lowercase -> Title Case -> UPPERCASE
 * when the user taps Shift while text is highlighted.
 */
object TextCaseHelper {

    fun cycleCase(text: String): String {
        if (text.isEmpty()) return text
        val letters = text.filter { it.isLetter() }
        if (letters.isEmpty()) return text

        val allLower = letters.all { it.isLowerCase() }
        val allUpper = letters.all { it.isUpperCase() }

        return when {
            allLower -> toTitleCase(text)
            allUpper -> text.lowercase(Locale.ROOT)
            else -> text.uppercase(Locale.ROOT)
        }
    }

    private fun toTitleCase(text: String): String {
        val sb = StringBuilder(text.length)
        var capNext = true
        for (ch in text) {
            if (ch.isLetter()) {
                sb.append(if (capNext) ch.uppercaseChar() else ch.lowercaseChar())
                capNext = false
            } else {
                sb.append(ch)
                capNext = ch.isWhitespace() || ch == '-' || ch == '/' || ch == '(' || ch == '"' || ch == '«'
            }
        }
        return sb.toString()
    }
}
