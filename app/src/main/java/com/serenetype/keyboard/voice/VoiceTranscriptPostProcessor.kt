package com.serenetype.keyboard.voice

import java.util.Locale

import com.serenetype.keyboard.nlp.NeuralContextEngine
import com.serenetype.keyboard.nlp.NeuralOnnxEngine

/**
 * Post-processes finalized Whisper speech transcripts using contextual disambiguation
 * (`NeuralContextEngine` + `SereneLM-Next` when loaded) before committing text.
 */
object VoiceTranscriptPostProcessor {

    private data class WordToken(
        val leadingPunct: String,
        val core: String,
        val trailingPunct: String,
        val trailingSpace: String,
    )

    private val TOKEN_REGEX = Regex("([^\\p{L}\\p{N}'’-]*?)([\\p{L}\\p{N}]+(?:['’-][\\p{L}\\p{N}]+)*)([^\\p{L}\\p{N}'’-]*)(\\s*)")
    private val WORD_REGEX = Regex("[\\p{L}\\p{N}'’-]+")

    fun extractPriorWords(textBeforeCursor: CharSequence?, maxWords: Int = 6): List<String> {
        if (textBeforeCursor.isNullOrBlank() || maxWords <= 0) return emptyList()
        val words = WORD_REGEX
            .findAll(textBeforeCursor)
            .map { it.value.trim('\'', '’', '-') }
            .filter { it.isNotEmpty() }
            .toList()
        return if (words.size <= maxWords) words else words.takeLast(maxWords)
    }

    fun process(
        rawText: String,
        priorWords: List<String>,
        lang: String,
        enableNeural: Boolean,
        bigramScore: (String, String) -> Int = { _, _ -> 0 },
    ): String {
        val trimmed = rawText.trim()
        if (trimmed.isEmpty() || !enableNeural) return trimmed
        val normalizedLang = lang.lowercase(Locale.ROOT).substringBefore('-').substringBefore('_')
        if (normalizedLang !in setOf("ru", "uk", "en")) return trimmed

        val matches = TOKEN_REGEX.findAll(trimmed).toList()
        if (matches.isEmpty()) return trimmed

        val tokens = matches.map { m ->
            WordToken(
                leadingPunct = m.groupValues[1],
                core = m.groupValues[2],
                trailingPunct = m.groupValues[3],
                trailingSpace = m.groupValues[4],
            )
        }.toMutableList()

        // Reconstruct prefix/suffix if regex skipped trailing punctuation
        val consumedEnd = matches.last().range.last + 1
        val tailRemainder = if (consumedEnd < trimmed.length) trimmed.substring(consumedEnd) else ""

        val history = ArrayList<String>(priorWords.size + tokens.size)
        for (w in priorWords) {
            val clean = w.trim()
            if (clean.isNotEmpty()) history.add(clean)
        }

        for (i in tokens.indices) {
            val current = tokens[i]
            val prev1 = history.lastOrNull()
            val prev2 = if (history.size >= 2) history[history.size - 2] else null
            val nextCore = tokens.getOrNull(i + 1)?.core ?: ""
            val hasSentenceBreakAfter = current.trailingPunct.any { it in ".!?…" }
            val effectiveNext = if (hasSentenceBreakAfter) "" else nextCore

            var updatedCore = current.core

            // 1. Forward contextual correction (preceding words)
            val forwardFix = NeuralContextEngine.checkForwardRealWordCorrection(
                word = updatedCore,
                prevWord1 = prev1,
                prevWord2 = prev2,
                lang = normalizedLang,
                contextScorer = { cand ->
                    if (prev1 != null) bigramScore(prev1.lowercase(Locale.ROOT), cand) else 0
                },
            )
            if (forwardFix != null) {
                updatedCore = forwardFix
            } else if (effectiveNext.isNotEmpty()) {
                // 2. Bidirectional / lookahead disambiguation using next word in transcript
                val retroFix = NeuralContextEngine.checkRetroactiveCorrection(
                    prevWord = updatedCore,
                    currentWord = effectiveNext,
                    earlierWord = prev1,
                    lang = normalizedLang,
                    bigramScore = bigramScore,
                )
                if (retroFix != null) {
                    updatedCore = retroFix
                }
            }

            if (updatedCore != current.core) {
                tokens[i] = current.copy(core = updatedCore)
            }
            if (hasSentenceBreakAfter) {
                history.clear()
            } else {
                history.add(updatedCore)
            }
        }

        val sb = StringBuilder(trimmed.length + 8)
        for (t in tokens) {
            sb.append(t.leadingPunct).append(t.core).append(t.trailingPunct).append(t.trailingSpace)
        }
        sb.append(tailRemainder)
        return sb.toString().trim()
    }
}
