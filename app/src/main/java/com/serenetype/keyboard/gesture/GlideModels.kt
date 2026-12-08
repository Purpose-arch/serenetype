package com.serenetype.keyboard.gesture

data class GlidePoint(
    val x: Float,
    val y: Float,
    val tMs: Long
)

data class KeyGeometry(
    val ch: Char,
    val cx: Float,
    val cy: Float,
    val width: Float,
    val height: Float
)

data class GlideCandidate(
    val word: String,
    val score: Float,
    val spatialCost: Float,
    val freqBonus: Float
)

interface WordCorpusProvider {
    fun wordsForStartEnd(startChars: Set<Char>, endChars: Set<Char>): Sequence<Pair<String, Int>>

    fun wordsForStartEnd(
        startChars: Set<Char>,
        endChars: Set<Char>,
        allowedChars: Set<Char>?
    ): Sequence<Pair<String, Int>> = wordsForStartEnd(startChars, endChars)
}
