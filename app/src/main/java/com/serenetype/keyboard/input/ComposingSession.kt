package com.serenetype.keyboard.input

data class LastCorrection(
    val originalWord: String,
    val correctedWord: String,
    val separator: String
)

/**
 * Tracks the active word prefix, its exact (x, y) touch trajectory,
 * and a 2-word sentence context window (prevWord2, prevWord1) for phrase-aware T9.
 */
class ComposingSession {
    private val wordBuf = StringBuilder(24)
    private val touches = ArrayList<Pair<Float, Float>?>(24)

    var prevWord2: String = ""
        private set
    var prevWord1: String = ""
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
        wordBuf.append(word.lowercase())
        touches.clear()
    }

    fun seedContext(p2: String, p1: String) {
        if (prevWord1.isEmpty() && p1.isNotEmpty()) {
            prevWord2 = p2.lowercase()
            prevWord1 = p1.lowercase()
            atSentenceStart = false
        }
    }

    fun finishWord(committedWord: String?, separator: String = " ") {
        if (!committedWord.isNullOrEmpty()) {
            if (' ' in committedWord) {
                for (part in committedWord.split(' ')) {
                    if (part.isNotEmpty()) {
                        prevWord2 = prevWord1
                        prevWord1 = part.lowercase()
                    }
                }
            } else {
                prevWord2 = prevWord1
                prevWord1 = committedWord.lowercase()
            }
            atSentenceStart = false
        }
        if (separator == "." || separator == "!" || separator == "?" || separator == "\n") {
            prevWord2 = ""
            prevWord1 = ""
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
        atSentenceStart = true
        lastCorrection = null
    }
}
