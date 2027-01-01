package com.serenetype.keyboard.nlp

import java.util.Locale

data class SpaceRepairSuggestion(
    val tokensToReplace: Int,
    val replacement: String,
    val reason: String,
)

/**
 * Repairs accidental spaces inside finished words ("пр ивет" -> "привет") and
 * single-character boundary shifts into short Russian prepositions
 * ("прост она улице" -> "просто на улице").
 */
object SpaceRepairHelper {

    private val RU_SHORT_PREPOSITIONS = setOf(
        "в", "к", "с", "у", "о", "на", "по", "за", "от", "из", "до",
    )

    private fun matchesLetters(word: String, lang: String): Boolean {
        if (word.isEmpty()) return false
        return when (lang) {
            "ru" -> word.all { it in '\u0400'..'\u04FF' }
            "uk" -> word.all { it in '\u0400'..'\u04FF' }
            "en" -> word.all { it in 'a'..'z' || it in 'A'..'Z' }
            else -> false
        }
    }

    /**
     * Checks whether the current committed word and the preceding word(s) form
     * an accidental space split or a 1-letter boundary shift.
     */
    fun suggestRepair(
        prev2: String?,
        prev1: String?,
        current: String,
        lang: String,
        isKnownWord: (String) -> Boolean,
        wordFrequency: (String) -> Int,
        minJoinedFreq: Int = 600,
    ): SpaceRepairSuggestion? {
        if (prev1.isNullOrEmpty() || current.isEmpty()) return null
        if (!matchesLetters(prev1, lang) || !matchesLetters(current, lang)) return null
        // Preserve deliberate Title Case on the second token (likely a proper noun or start of sentence).
        if (current[0].isUpperCase()) return null

        val a = prev1.lowercase(Locale.ROOT)
        val b = current.lowercase(Locale.ROOT)
        val aKnown = isKnownWord(a)
        val bKnown = isKnownWord(b)

        // 1. Accidental space inside a single word (never join two ordinary valid words).
        if (!aKnown || !bKnown) {
            if (a.length >= 2 && b.length >= 2 && a.length + b.length <= 22) {
                val joined = a + b
                if (isKnownWord(joined) && wordFrequency(joined) >= minJoinedFreq) {
                    val out = if (prev1[0].isUpperCase()) {
                        joined.replaceFirstChar { it.uppercase(Locale.ROOT) }
                    } else {
                        joined
                    }
                    return SpaceRepairSuggestion(
                        tokensToReplace = 2,
                        replacement = out,
                        reason = "accidental_split_join",
                    )
                }
            }
            return null
        }

        // 2. Single-letter boundary shift onto a short Russian preposition:
        //    "прост она улице" -> "просто на улице"
        if (lang == "ru" && !prev2.isNullOrEmpty() && matchesLetters(prev2, lang)) {
            if (a.length in 2..3 && b.length >= 3 && prev2.length in 3..12 && prev1[0].isLowerCase()) {
                val x = prev2.lowercase(Locale.ROOT)
                val movedChar = a[0]
                val shiftedRight = a.substring(1)
                if (shiftedRight in RU_SHORT_PREPOSITIONS) {
                    val shiftedLeft = x + movedChar
                    if (isKnownWord(shiftedLeft) && isKnownWord(shiftedRight)) {
                        val oldScore = wordFrequency(x) + wordFrequency(a)
                        val newScore = wordFrequency(shiftedLeft) + wordFrequency(shiftedRight)
                        if (newScore > oldScore * 2 && wordFrequency(shiftedLeft) >= minJoinedFreq) {
                            val leftOut = if (prev2[0].isUpperCase()) {
                                shiftedLeft.replaceFirstChar { it.uppercase(Locale.ROOT) }
                            } else {
                                shiftedLeft
                            }
                            return SpaceRepairSuggestion(
                                tokensToReplace = 3,
                                replacement = "$leftOut $shiftedRight $current",
                                reason = "boundary_shift",
                            )
                        }
                    }
                }
            }
        }
        return null
    }
}
