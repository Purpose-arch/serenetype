package com.serenetype.keyboard.nlp

import java.util.Locale

/**
 * Filters raw text into safe contiguous phrases of validated vocabulary words
 * before updating personal language statistics. Any unknown word, number, URL,
 * email, or secret-like token terminates the current phrase without joining across it.
 */
object TrainingPhraseSanitizer {

    private val EMAIL_REGEX = Regex("[^\\s@]+@[^\\s@]+\\.[^\\s@]+")
    private val URL_REGEX = Regex("^(https?://|www\\.)", RegexOption.IGNORE_CASE)
    private val SECRET_PREFIXES = listOf("sk-", "ghp_", "gho_", "xoxb-", "akia", "aiza")

    fun looksSensitive(chunk: String): Boolean {
        if (chunk.isEmpty()) return true
        val lower = chunk.lowercase(Locale.ROOT)
        if (URL_REGEX.containsMatchIn(chunk)) return true
        if (EMAIL_REGEX.matches(chunk)) return true
        if (SECRET_PREFIXES.any { lower.startsWith(it) }) return true
        if (chunk.any { it.isDigit() }) return true

        val letters = chunk.count { it.isLetter() }
        val symbols = chunk.count { !it.isLetterOrDigit() && it !in setOf('.', ',', '!', '?', ';', ':', '-', '—', '(', ')', '"', '\'', '’', '«', '»') }
        if (symbols >= 2) return true
        if (chunk.length >= 20 && letters > 0 && chunk.any { it.isUpperCase() } && chunk.any { it.isLowerCase() }) {
            return true
        }
        return false
    }

    /**
     * Returns contiguous phrases of at least 2 validated vocabulary words.
     */
    fun extractCleanPhrases(
        text: String,
        isValidWord: (String) -> Boolean,
    ): List<String> {
        if (text.isBlank()) return emptyList()
        val result = ArrayList<String>()
        for (line in text.lineSequence()) {
            val current = StringBuilder()
            var wordCount = 0

            fun flush() {
                if (wordCount >= 2) {
                    result.add(current.toString())
                }
                current.setLength(0)
                wordCount = 0
            }

            for (rawChunk in line.split(Regex("\\s+"))) {
                if (rawChunk.isEmpty()) continue
                if (looksSensitive(rawChunk)) {
                    flush()
                    continue
                }
                val span = LayoutCorrectionHelper.coreSpan(rawChunk)
                if (span.isEmpty()) {
                    flush()
                    continue
                }
                val core = rawChunk.substring(span).lowercase(Locale.ROOT)
                if (!isValidWord(core)) {
                    flush()
                    continue
                }
                if (current.isNotEmpty()) current.append(' ')
                current.append(rawChunk)
                wordCount++
            }
            flush()
        }
        return result
    }
}
