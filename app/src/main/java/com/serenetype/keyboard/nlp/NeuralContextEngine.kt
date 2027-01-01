package com.serenetype.keyboard.nlp

import java.util.Locale

import com.serenetype.keyboard.data.NeuralModelManager
import kotlin.math.tanh

/**
 * Neural Context & Retroactive Disambiguation Engine:
 * - Combines structural/morphological context features with the local quantized Int8
 *   NeuralLanguageModel (bundled in standard/offline).
 * - Performs both forward real-word disambiguation (e.g. "я пищу" -> "я пишу") and
 *   retroactive correction of the previous committed word once the next word arrives
 *   (e.g. "пищу с ошибками" -> "пишу с ошибками").
 */
object NeuralContextEngine {

    private val RU_NEGATABLE_VERBS_PREFIXES = arrayOf(
        "зна", "мог", "мож", "хоч", "хот", "буд", "бы", "надо", "нужн",
        "работаю", "работае", "работал", "работать",
        "поним", "помн", "вид", "слыш", "дум", "вер", "люб", "успе", "получа", "хват",
        "исправля", "получ", "смотр", "чита", "пиш", "говор", "дела", "идет", "ид", "стал", "могл"
    )

    private val RU_PREP_NA_LOCATIONS = setOf(
        "работе", "работу", "улице", "улицу", "столе", "стол", "полу", "пол",
        "месте", "место", "связи", "телефоне", "диване", "кровати", "кухне", "кухню",
        "неделе", "неделю", "выходных", "почту", "почте", "сайте", "сайт"
    )

    private val RU_PISHU_LEFT_CUES = setOf(
        "я", "сейчас", "тут", "тебе", "вам", "ему", "ей", "им", "нам", "пока", "вот", "просто", "уже"
    )

    private val RU_PISHU_RIGHT_CUES = setOf(
        "с", "тебе", "вам", "ему", "ей", "им", "код", "текст", "сообщение", "письмо",
        "ответ", "пост", "комментарий", "отчет", "отчёт", "ошибками", "сюда", "туда", "про", "о", "об", "в"
    )

    private val RU_PISCHU_FOOD_CUES = setOf(
        "ем", "есть", "вкусную", "здоровую", "готовлю", "принимать", "принимает", "кушать", "переваривать", "про", "на"
    )

    private val EN_FROM_FOLLOWERS = setOf(
        "the", "a", "an", "my", "your", "his", "her", "our", "their", "this", "that", "here", "there", "home", "work"
    )

    private val EN_TO_FOLLOWERS = setOf(
        "be", "do", "go", "get", "make", "take", "see", "know", "have", "find", "give", "tell", "work", "say", "help"
    )

    private val RU_PREP_MOTION_NOUN_CUES = setOf("в", "во", "на", "из", "под", "через", "около", "возле")
    private val RU_LUK_FOOD_CUES = setOf("зелёный", "зеленый", "свежий", "жареный", "репчатый", "красный", "горький", "суп", "салат", "нарезать")
    private val RU_LYUK_TECH_CUES = setOf("тёмный", "темный", "открытый", "закрытый", "подземный", "металлический", "открыл", "открыть", "закрыл", "закрыть", "посмотреть", "упал")
    private val EN_FROM_LEFT_CUES = setOf("since", "away", "back", "far", "different", "come", "came", "coming", "get", "got", "return", "returned", "heard", "learned", "started", "made", "built", "taken")
    private val EN_FORM_LEFT_CUES = setOf("a", "the", "this", "that", "fill", "contact", "short", "long", "new", "good", "best", "same", "other")

    private val CONFUSABLES_RU = mapOf(
        "пищу" to listOf("пишу"),
        "стад" to listOf("стал"),
        "будит" to listOf("будет"),
        "сем" to listOf("чем"),
        "тв" to listOf("ты"),
        "дед" to listOf("дел"),
        "бил" to listOf("был"),
        "но" to listOf("не"),
        "лез" to listOf("лес"),
        "лес" to listOf("лез"),
        "люк" to listOf("лук"),
        "лук" to listOf("люк"),
        "код" to listOf("кот"),
        "кот" to listOf("код"),
        "род" to listOf("рот"),
        "рот" to listOf("род"),
        "пруд" to listOf("прут"),
        "прут" to listOf("пруд"),
        "плод" to listOf("плот"),
        "плот" to listOf("плод"),
        "порог" to listOf("порок"),
        "порок" to listOf("порог"),
    )

    private val CONFUSABLES_EN = mapOf(
        "form" to listOf("from"),
        "quite" to listOf("quiet"),
        "quiet" to listOf("quite"),
        "peace" to listOf("piece"),
        "piece" to listOf("peace"),
        "loose" to listOf("lose"),
        "lose" to listOf("loose"),
        "write" to listOf("right"),
        "right" to listOf("write"),
        "cant" to listOf("can't"),
        "wont" to listOf("won't"),
        "ill" to listOf("I'll"),
        "were" to listOf("we're"),
        "lets" to listOf("let's"),
        "its" to listOf("it's"),
    )

    /**
     * Computes a bounded neural context affinity score in [-3.0f, +4.0f] over up to 5 previous words.
     */
    fun scoreLongContext(
        candidate: String,
        history: List<String>,
        lang: String,
        nextWord: String = "",
    ): Float {
        if (candidate.isBlank() || history.isEmpty()) return 0f
        val cand = candidate.lowercase(Locale.ROOT)
        val prev1 = history.last().lowercase(Locale.ROOT)
        val prev2 = if (history.size >= 2) history[history.size - 2].lowercase(Locale.ROOT) else ""
        val prev3 = if (history.size >= 3) history[history.size - 3].lowercase(Locale.ROOT) else ""

        var h1 = 0f
        var h2 = 0f

        when (lang) {
            "ru", "uk" -> {
                if (prev1 == "не" && RU_NEGATABLE_VERBS_PREFIXES.any { cand.startsWith(it) }) {
                    h1 += 1.45f
                }
                if (prev1 == "но" && RU_NEGATABLE_VERBS_PREFIXES.any { cand.startsWith(it) }) {
                    h1 -= 0.45f
                }
                if ((prev1 == "на" || prev2 == "на") && cand in RU_PREP_NA_LOCATIONS) {
                    h1 += 1.25f
                }
                if (cand == "пишу" && prev1 in RU_PISHU_LEFT_CUES) {
                    h1 += 1.60f
                }
                if (cand == "пищу" && prev1 in RU_PISHU_LEFT_CUES && prev1 !in RU_PISCHU_FOOD_CUES) {
                    h1 -= 1.35f
                }
                if (prev1 in RU_PREP_MOTION_NOUN_CUES) {
                    if (cand == "лес") h1 += 1.35f
                    if (cand == "лез") h1 -= 1.45f
                }
                if (prev1 in RU_LUK_FOOD_CUES) {
                    if (cand == "лук") h1 += 1.65f
                    if (cand == "люк") h1 -= 1.35f
                }
                if (prev1 in RU_LYUK_TECH_CUES) {
                    if (cand == "люк") h1 += 1.65f
                    if (cand == "лук") h1 -= 1.35f
                }
                if (cand == "будет" && prev1 in setOf("он", "она", "оно", "это", "всё", "все", "завтра", "скоро", "тут", "там", "отлично", "хорошо", "плохо")) {
                    h1 += 1.60f
                }
                if (cand == "будит" && prev1 in setOf("он", "она", "оно", "это", "всё", "все", "завтра", "скоро", "тут", "там", "отлично", "хорошо", "плохо")) {
                    h1 -= 1.25f
                }
                if (cand == "стал" && prev1 in setOf("он", "я", "ты", "кто", "который")) {
                    h1 += 1.65f
                }
                if (cand == "стад" && prev1 in setOf("он", "я", "ты", "кто", "который")) {
                    h1 -= 1.40f
                }
                val hasQuestionCue = history.any {
                    it.lowercase(Locale.ROOT) in setOf("кто", "что", "где", "когда", "почему", "как", "ли", "хто", "що", "де", "коли", "чому", "як", "чи")
                }
                if (hasQuestionCue && cand in setOf("ли", "же", "это", "тут", "там", "надо", "можно")) {
                    h2 += 0.65f
                }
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
                if (prev1 in EN_FROM_LEFT_CUES) {
                    if (cand == "from") h1 += 1.70f
                    if (cand == "form") h1 -= 1.30f
                }
                if (prev1 in EN_FORM_LEFT_CUES) {
                    if (cand == "form") h1 += 0.35f
                    if (cand == "from") h1 -= 1.35f
                }
                if (cand == "quiet" || cand == "quite") {
                    if (prev1 in setOf("a", "an", "very", "so") && prev2 != "it") {
                        if (cand == "quiet") h1 += 1.55f else h1 -= 1.20f
                    } else if (prev1 in setOf("is", "was", "are", "were", "seems", "looks", "feels")) {
                        if (cand == "quite") h1 += 1.55f else h1 -= 1.20f
                    }
                }
                if (cand == "piece" || cand == "peace") {
                    if (prev1 in setOf("a", "one", "this", "that", "every", "another", "small", "big")) {
                        if (cand == "piece") h1 += 1.60f else h1 -= 1.25f
                    }
                }
                if (cand == "lose" || cand == "loose") {
                    if (prev1 in setOf("to", "not", "dont", "don't", "will", "would", "can", "could", "should", "might", "never")) {
                        if (cand == "lose") h1 += 1.65f else h1 -= 1.35f
                    } else if (prev1 in setOf("a", "the", "too", "very")) {
                        if (cand == "loose") h1 += 1.55f else h1 -= 1.25f
                    }
                }
                if (cand == "write" || cand == "right") {
                    if (prev1 in setOf("will", "would", "can", "could", "should", "must", "to", "please", "did")) {
                        if (cand == "write") h1 += 1.55f else h1 -= 1.15f
                    } else if (prev1 in setOf("the", "your", "my", "our", "their", "is", "are", "was", "were")) {
                        if (cand == "right") h1 += 1.55f else h1 -= 1.15f
                    }
                }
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

        val ruleScore = 1.45f * tanh(h1) + 0.95f * tanh(h2)
        val model = NeuralModelManager.loadedModel
        val snlmScore = model?.scoreContext(prev2 = prev2, prev1 = prev1, candidate = cand, nextWord = nextWord) ?: 0f
        val onnxScore = if (NeuralOnnxEngine.isT9ProLoaded) {
            NeuralOnnxEngine.scoreT9Context(history = history, candidate = cand, nextWord = nextWord)
        } else 0f

        return when {
            NeuralOnnxEngine.isT9ProLoaded && model != null ->
                (ruleScore * 0.40f + snlmScore * 0.45f + onnxScore * 0.75f).coerceIn(-3.5f, 4.5f)
            NeuralOnnxEngine.isT9ProLoaded ->
                (ruleScore * 0.45f + onnxScore * 0.85f).coerceIn(-3.5f, 4.5f)
            model != null ->
                (ruleScore * 0.55f + snlmScore * 0.75f).coerceIn(-3.0f, 4.0f)
            else ->
                ruleScore.coerceIn(-1.5f, 2.5f)
        }
    }

    /**
     * Checks if a known dictionary word should still be replaced by a confusable adjacent-key
     * neighbor based on strong preceding context (e.g. "я пищу" -> "я пишу").
     */
    fun checkForwardRealWordCorrection(
        word: String,
        prevWord1: String?,
        prevWord2: String?,
        lang: String,
        history: List<String> = emptyList(),
        contextScorer: (candidate: String) -> Int,
    ): String? {
        val lower = word.lowercase(Locale.ROOT)
        val p1 = prevWord1?.trim()?.lowercase(Locale.ROOT)?.ifEmpty { null } ?: return null
        val p2 = prevWord2?.trim()?.lowercase(Locale.ROOT)?.ifEmpty { null } ?: ""
        val alts = when (lang) {
            "ru", "uk" -> CONFUSABLES_RU[lower]
            "en" -> CONFUSABLES_EN[lower]
            else -> null
        } ?: return null

        val effectiveHistory = if (history.isNotEmpty()) {
            history.takeLast(14)
        } else {
            if (p2.isNotEmpty()) listOf(p2, p1) else listOf(p1)
        }
        val origNeural = scoreLongContext(lower, effectiveHistory, lang)
        val origTotal = contextScorer(lower) + (origNeural * 900f).toInt()

        var bestAlt: String? = null
        var bestScore = origTotal
        for (alt in alts) {
            if (lower == "пищу" && alt == "пишу" && p1 in RU_PISCHU_FOOD_CUES) continue
            if (lower == "но" && alt == "не") continue // handled retroactively when verb follows
            if (lower == "не" && alt == "на") continue // handled retroactively when location follows
            if (lower == "form" && alt == "from" && p1 in setOf("a", "the", "this", "fill", "out", "contact")) continue
            if (lower in setOf("cant", "wont", "ill", "were", "lets", "its")) continue
            val altNeural = scoreLongContext(alt, effectiveHistory, lang)
            val altTotal = contextScorer(alt) + (altNeural * 900f).toInt()
            if (altTotal - origTotal >= 1400 && altTotal > bestScore) {
                bestScore = altTotal
                bestAlt = alt
            }
        }
        return bestAlt?.let { preserveCase(word, it) }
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
        history: List<String> = emptyList(),
        bigramScore: (String, String) -> Int,
    ): String? {
        if (prevWord.isBlank() || currentWord.isBlank()) return null
        val prevLower = prevWord.lowercase(Locale.ROOT)
        val currLower = currentWord.lowercase(Locale.ROOT)
        val earlierLower = earlierWord?.lowercase(Locale.ROOT)

        val model = NeuralModelManager.loadedModel

        val replacement: String? = when (lang) {
            "ru" -> when {
                prevLower == "будит" && currLower in setOf("хорошо", "круто", "отлично", "нормально", "лучше", "проще", "быстрее", "удобно", "так") -> "будет"
                prevLower == "сем" && earlierLower == "в" && currLower in setOf("дело", "проблема", "смысл", "разница", "причина") -> "чем"
                prevLower == "стад" && earlierLower in setOf("он", "она", "и") -> "стал"
                prevLower == "пищу" && (
                    currLower in RU_PISHU_RIGHT_CUES ||
                        (earlierLower != null && earlierLower in RU_PISHU_LEFT_CUES && earlierLower !in RU_PISCHU_FOOD_CUES)
                    ) && earlierLower !in RU_PISCHU_FOOD_CUES -> {
                    "пишу"
                }
                prevLower == "но" && RU_NEGATABLE_VERBS_PREFIXES.any { currLower.startsWith(it) } &&
                    earlierLower !in setOf("да", "а", "ну") -> {
                    val curBi = bigramScore("но", currLower)
                    val altBi = bigramScore("не", currLower)
                    if (altBi > curBi + 80 || curBi == 0) "не" else null
                }
                model != null && prevLower != "но" && prevLower != "не" && CONFUSABLES_RU.containsKey(prevLower) -> {
                    val alts = CONFUSABLES_RU[prevLower].orEmpty()
                    val e = earlierLower ?: ""
                    val origS = model.scoreContext(prev2 = "", prev1 = e, candidate = prevLower, nextWord = currLower)
                    alts.firstOrNull { alt ->
                        if (prevLower == "пищу" && e in RU_PISCHU_FOOD_CUES) return@firstOrNull false
                        val altS = model.scoreContext(prev2 = "", prev1 = e, candidate = alt, nextWord = currLower)
                        altS - origS >= 1.8f && bigramScore(alt, currLower) >= bigramScore(prevLower, currLower)
                    }
                }
                else -> null
            }
            "uk" -> when {
                prevLower == "пищу" && (currLower in setOf("з", "тобі", "вам", "код", "текст") || earlierLower == "я") -> "пишу"
                prevLower == "но" && RU_NEGATABLE_VERBS_PREFIXES.any { currLower.startsWith(it) } && earlierLower !in setOf("да", "та", "а", "ну") -> "не"
                else -> null
            }
            "en" -> when {
                prevLower == "cant" && currLower in setOf("wait", "believe", "do", "be", "get", "find", "see", "help", "even", "stop") -> "can't"
                prevLower == "wont" && currLower in setOf("work", "be", "do", "let", "have", "get", "happen") -> "won't"
                prevLower == "ill" && currLower in setOf("be", "do", "go", "have", "see", "get", "make", "try", "send", "check") -> "I'll"
                prevLower == "lets" && currLower in setOf("go", "see", "do", "try", "get", "make", "talk", "check", "start") -> "let's"
                prevLower == "were" && currLower in setOf("going", "trying", "working", "doing", "getting", "here", "there") && earlierLower !in setOf("they", "you", "we", "who", "what") -> "we're"
                prevLower == "its" && currLower in setOf("a", "the", "not", "so", "very", "good", "great", "ok", "fine", "true", "hard", "easy", "been", "going") -> "it's"
                prevLower == "form" && currLower in EN_FROM_FOLLOWERS && earlierLower !in setOf("fill", "out", "the", "a") -> {
                    val curBi = bigramScore("form", currLower)
                    val altBi = bigramScore("from", currLower)
                    if (altBi >= curBi) "from" else null
                }
                prevLower == "of" && currLower in EN_TO_FOLLOWERS && earlierLower in setOf("want", "going", "need", "have", "try", "used") -> "to"
                else -> null
            }
            else -> null
        }

        if (replacement != null) {
            return preserveCase(prevWord, replacement)
        }
        val onnxReplacement = pickRetroactiveOnnxReplacement(prevLower, currLower, earlierLower, lang, history, bigramScore)
        return onnxReplacement?.let { preserveCase(prevWord, it) }
    }

    private fun pickRetroactiveOnnxReplacement(
        prevLower: String,
        currLower: String,
        earlierLower: String?,
        lang: String,
        history: List<String> = emptyList(),
        bigramScore: (String, String) -> Int,
    ): String? {
        if (!NeuralOnnxEngine.isT9ProLoaded) return null
        val alts = when (lang) {
            "ru", "uk" -> CONFUSABLES_RU[prevLower]
            "en" -> CONFUSABLES_EN[prevLower]
            else -> null
        } ?: return null

        if (prevLower == "пищу" && earlierLower in RU_PISCHU_FOOD_CUES) return null
        if (prevLower in setOf("но", "не", "на", "of", "to")) return null
        if (prevLower == "form" && earlierLower in setOf("fill", "out", "the", "a")) return null

        val effectiveHistory = if (history.isNotEmpty()) {
            history.takeLast(12)
        } else {
            if (!earlierLower.isNullOrEmpty()) listOf(earlierLower) else emptyList()
        }
        val origScore = NeuralOnnxEngine.scoreT9Context(effectiveHistory, prevLower, nextWord = currLower)
        val origBi = bigramScore(prevLower, currLower)

        var bestAlt: String? = null
        var bestGain = 0f
        for (alt in alts) {
            val altScore = NeuralOnnxEngine.scoreT9Context(effectiveHistory, alt, nextWord = currLower)
            val gain = altScore - origScore
            val altBi = bigramScore(alt, currLower)
            val passes = (gain >= 0.90f && altBi >= origBi) || gain >= 1.25f
            if (passes && gain > bestGain) {
                bestGain = gain
                bestAlt = alt
            }
        }
        return bestAlt
    }

    private fun preserveCase(original: String, target: String): String {
        return when {
            original.all { it.isUpperCase() } -> target.uppercase(Locale.ROOT)
            original.firstOrNull()?.isUpperCase() == true -> target.replaceFirstChar { it.uppercase(Locale.ROOT) }
            else -> target
        }
    }
}
