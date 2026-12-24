package com.serenetype.keyboard.input

import java.util.Locale

data class LastCorrection(
    val originalWord: String,
    val correctedWord: String,
    val separator: String
)

/**
 * Tracks the active word prefix, its exact (x, y) touch trajectory,
 * and a 2-word sentence context window (prevWord2, prevWord1) + beam candidates for joint phrase T9.
 */
class ComposingSession {
    private val wordBuf = StringBuilder(24)
    private val touches = ArrayList<Pair<Float, Float>?>(24)

    var prevWord2: String = ""
        private set
    var prevWord1: String = ""
        private set
    var prevWordOriginalCase: String = ""
        private set
    var prevWordCandidates: List<Pair<String, Int>> = emptyList()
        private set
    var atSentenceStart: Boolean = true
        private set
    var lastCorrection: LastCorrection? = null

    val currentWord: String
        get() = wordBuf.toString()

    val touchPoints: List<Pair<Float, Float>?>
        get() = touches

    fun appendChar(ch: Char, touchX: Float?, touchY: Float?) {
        if (wordBuf.length >= 32) return
        wordBuf.append(ch.lowercaseChar())
        touches.add(if (touchX != null && touchY != null) touchX to touchY else null)
    }

    fun dropLastChar() {
        if (wordBuf.isNotEmpty()) {
            wordBuf.deleteCharAt(wordBuf.length - 1)
        }
        if (touches.isNotEmpty()) {
            touches.removeAt(touches.lastIndex)
        }
    }

    fun restoreWord(word: String) {
        wordBuf.clear()
        wordBuf.append(word.lowercase(Locale.ROOT))
        touches.clear()
    }

    fun seedContext(p2: String, p1: String) {
        if (prevWord1.isEmpty() && p1.isNotEmpty()) {
            prevWord2 = p2.lowercase(Locale.ROOT)
            prevWord1 = p1.lowercase(Locale.ROOT)
            prevWordOriginalCase = p1
            prevWordCandidates = emptyList()
            atSentenceStart = false
        }
    }

    fun updatePrevBeam(originalCaseWord: String, candidates: List<Pair<String, Int>>) {
        if (originalCaseWord.isNotEmpty()) {
            prevWordOriginalCase = originalCaseWord
            prevWord1 = originalCaseWord.lowercase(Locale.ROOT)
            prevWordCandidates = candidates
        }
    }

    fun finishWord(
        committedWord: String?,
        separator: String = " ",
        beamCandidates: List<Pair<String, Int>> = emptyList(),
    ) {
        if (!committedWord.isNullOrEmpty()) {
            if (' ' in committedWord) {
                for (part in committedWord.split(' ')) {
                    if (part.isNotEmpty()) {
                        prevWord2 = prevWord1
                        prevWord1 = part.lowercase(Locale.ROOT)
                        prevWordOriginalCase = part
                    }
                }
                prevWordCandidates = emptyList()
            } else {
                prevWord2 = prevWord1
                prevWord1 = committedWord.lowercase(Locale.ROOT)
                prevWordOriginalCase = committedWord
                prevWordCandidates = beamCandidates
            }
            atSentenceStart = false
        }
        if (separator == "." || separator == "!" || separator == "?" || separator == "\n") {
            prevWord2 = ""
            prevWord1 = ""
            prevWordOriginalCase = ""
            prevWordCandidates = emptyList()
            atSentenceStart = true
        }
        wordBuf.clear()
        touches.clear()
    }

    fun resetAll() {
        wordBuf.clear()
        touches.clear()
        prevWord2 = ""
        prevWord1 = ""
        prevWordOriginalCase = ""
        prevWordCandidates = emptyList()
        atSentenceStart = true
        lastCorrection = null
    }
}
