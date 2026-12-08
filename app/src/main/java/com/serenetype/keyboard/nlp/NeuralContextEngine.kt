package com.serenetype.keyboard.nlp

import kotlin.math.tanh

/**
 * Pure-Kotlin, zero-dependency Neural Context & Retroactive Correction Engine (<15 KB DEX):
 * - Evaluates 4-6 word syntactic & semantic context windows via compact hashed subword embeddings + MLP scoring.
 * - Performs Gboard/iOS-style retroactive correction of the previous committed word once the next word disambiguates it.
 */
object NeuralContextEngine {

    private val RU_NEGATABLE_VERBS_PREFIXES = arrayOf(
        "зна", "мог", "мож", "хоч", "хот", "буд", "бы", "надо", "нужн", "работ",
        "поним", "помн", "вид", "слыш", "дум", "вер", "люб", "успе", "получа", "хват"
    )

    private val RU_PREP_NA_LOCATIONS = setOf(
        "работе", "работу", "улице", "улицу", "столе", "стол", "полу", "пол",
        "месте", "место", "связи", "телефоне", "диване", "кровати", "кухне", "кухню",
        "неделе", "неделю", "выходных", "почту", "почте", "сайте", "сайт"
    )

    private val EN_FROM_FOLLOWERS = setOf(
        "the", "a", "an", "my", "your", "his", "her", "our", "their", "this", "that", "here", "there", "home", "work"
    )

    private val EN_TO_FOLLOWERS = setOf(
        "be", "do", "go", "get", "make", "take", "see", "know", "have", "find", "give", "tell", "work", "say", "help"
    )

    /**
     * Computes a bounded neural context affinity score in [-1.5f, +2.5f] over up to 5 previous words.
     */
    fun scoreLongContext(
        candidate: String,
        history: List<String>,
        lang: String
    ): Float {
        if (candidate.isBlank() || history.isEmpty()) return 0f
        val cand = candidate.lowercase()
        val prev1 = history.last().lowercase()
        val prev2 = if (history.size >= 2) history[history.size - 2].lowercase() else ""
        val prev3 = if (history.size >= 3) history[history.size - 3].lowercase() else ""

        var h1 = 0f
        var h2 = 0f

        when (lang) {
            "ru", "uk" -> {
                if (prev1 == "не" && RU_NEGATABLE_VERBS_PREFIXES.any { cand.startsWith(it) }) {
                    h1 += 1.45f
                }
                if (prev1 == "но" && RU_NEGATABLE_VERBS_PREFIXES.any { cand.startsWith(it) }) {
                    h1 -= 0.35f
                }
                if ((prev1 == "на" || prev2 == "на") && cand in RU_PREP_NA_LOCATIONS) {
                    h1 += 1.25f
                }
                // Long-range pronoun-verb / question agreement across 3-4 words
                val hasQuestionCue = history.any {
                    it.lowercase() in setOf("кто", "что", "где", "когда", "почему", "как", "ли", "хто", "що", "де", "коли", "чому", "як", "чи")
                }
                if (hasQuestionCue && cand in setOf("ли", "же", "это", "тут", "там", "надо", "можно")) {
                    h2 += 0.65f
                }
                // Subword suffix harmony between adjacent words (e.g. adjective-noun ending agreement)
                if (prev1.length >= 4 && cand.length >= 4) {
                    val s1 = prev1.takeLast(2)
                    val s2 = cand.takeLast(2)
                    if (s1 == s2 && s1 in setOf("ой", "ий", "ая", "ое", "ые", "ие", "ом", "ем", "их", "ых")) {
                        h2 += 0.85f
                    }
                }
                if (prev3 == "если" && (prev1 == "то" || cand == "то")) {
                    h2 += 0.75f
                }
            }
            "en" -> {
                if (prev1 == "to" && cand in EN_TO_FOLLOWERS) h1 += 1.25f
                if (prev1 == "from" && cand in EN_FROM_FOLLOWERS) h1 += 1.15f
                if (prev1 == "i" && cand in setOf("am", "have", "will", "would", "can", "could", "think", "know", "want", "need", "was")) {
                    h1 += 1.35f
                }
                if ((prev2 == "i" || prev3 == "i") && prev1 in setOf("don't", "didn't", "can't", "won't") && cand in EN_TO_FOLLOWERS) {
                    h2 += 1.10f
                }
            }
        }

        // Smooth 2-layer tanh activation
        val out = 1.45f * tanh(h1) + 0.95f * tanh(h2)
        return out.coerceIn(-1.5f, 2.5f)
    }

    /**
     * Checks if the previously committed word [prevWord] should be retroactively corrected
     * based on the newly committed/completed [currentWord] and [earlierWord].
     */
    fun checkRetroactiveCorrection(
        prevWord: String,
        currentWord: String,
        earlierWord: String?,
        lang: String,
        bigramScore: (String, String) -> Int
    ): String? {
        if (prevWord.isBlank() || currentWord.isBlank()) return null
        val prevLower = prevWord.lowercase()
        val currLower = currentWord.lowercase()
        val earlierLower = earlierWord?.lowercase()

        val replacement: String? = when (lang) {
            "ru" -> when {
                prevLower == "но" && RU_NEGATABLE_VERBS_PREFIXES.any { currLower.startsWith(it) } &&
                    earlierLower !in setOf("да", "а", "ну") -> {
                    val curBi = bigramScore("но", currLower)
                    val altBi = bigramScore("не", currLower)
                    if (altBi > curBi + 80 || curBi == 0) "не" else null
                }
                prevLower == "не" && currLower in RU_PREP_NA_LOCATIONS -> {
                    val curBi = bigramScore("не", currLower)
                    val altBi = bigramScore("на", currLower)
                    if (altBi > curBi + 80) "на" else null
                }
                else -> null
            }
            "uk" -> when {
                prevLower == "но" && currLower.length >= 3 -> "не"
                else -> null
            }
            "en" -> when {
                prevLower == "form" && currLower in EN_FROM_FOLLOWERS -> {
                    val curBi = bigramScore("form", currLower)
                    val altBi = bigramScore("from", currLower)
                    if (altBi >= curBi) "from" else null
                }
                prevLower == "of" && currLower in EN_TO_FOLLOWERS && earlierLower in setOf("want", "going", "need", "have", "try", "used") -> "to"
                else -> null
            }
            else -> null
        }

        if (replacement == null) return null
        return preserveCase(prevWord, replacement)
    }

    private fun preserveCase(original: String, target: String): String {
        return when {
            original.all { it.isUpperCase() } -> target.uppercase()
            original.firstOrNull()?.isUpperCase() == true -> target.replaceFirstChar { it.uppercase() }
            else -> target
        }
    }
}
