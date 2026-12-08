package com.serenetype.keyboard.nlp

import com.serenetype.keyboard.data.AutocorrectMode
import com.serenetype.keyboard.data.DictionaryEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class AutocorrectRegressionTest {

    @Rule
    @JvmField
    val tempFolder = TemporaryFolder()

    @Test
    fun `handles double-letter extra tap, phonetic errors, and transpositions`() {
        val file = tempFolder.newFile("t9_regression.sdict")
        val words = mapOf(
            "привет" to 12000,
            "корова" to 6000,
            "сегодня" to 11000,
            "hello" to 12000,
            "definitely" to 8000,
            "the" to 15000
        )
        assertTrue(BinaryDict.buildFromWordFreqs(words, file))
        val dict = BinaryDict.open(file)!!

        assertEquals(
            "привет",
            dict.findTopCandidates("приветт", emptyList(), emptyMap(), 0f, maxResults = 3).firstOrNull()?.first
        )
        assertEquals(
            "hello",
            dict.findTopCandidates("helllo", emptyList(), emptyMap(), 0f, maxResults = 3).firstOrNull()?.first
        )
        assertTrue(
            dict.findTopCandidates("карова", emptyList(), emptyMap(), 0f, maxResults = 3).any { it.first == "корова" }
        )
        assertTrue(
            dict.findTopCandidates("сигодня", emptyList(), emptyMap(), 0f, maxResults = 3).any { it.first == "сегодня" }
        )
        assertEquals(
            "привет",
            dict.findTopCandidates("приевт", emptyList(), emptyMap(), 0f, maxResults = 3).firstOrNull()?.first
        )
        assertEquals(
            "the",
            dict.findTopCandidates("hte", emptyList(), emptyMap(), 0f, maxResults = 3).firstOrNull()?.first
        )
    }

    @Test
    fun `recognizes russian alternations and ova-eva inflections as valid`() {
        val file = tempFolder.newFile("morph_ru.sdict")
        val words = mapOf(
            "писать" to 8000,
            "сказать" to 10000,
            "любить" to 7000,
            "пользоваться" to 5000,
            "день" to 9000,
            "телефон" to 8000
        )
        assertTrue(BinaryDict.buildFromWordFreqs(words, file))
        val dict = BinaryDict.open(file)!!

        assertTrue(MorphologyEngine.isKnownInflection("пишу", "ru", dict))
        assertTrue(MorphologyEngine.isKnownInflection("скажу", "ru", dict))
        assertTrue(MorphologyEngine.isKnownInflection("люблю", "ru", dict))
        assertTrue(MorphologyEngine.isKnownInflection("пользуюсь", "ru", dict))
        assertTrue(MorphologyEngine.isKnownInflection("пользуешься", "ru", dict))
        assertTrue(MorphologyEngine.isKnownInflection("дней", "ru", dict))

        // POS consistency: noun "телефон" must never produce verb ending "телефонит"
        val nounCands = MorphologyEngine.suggestInflectedCorrections("телефоне", "ru", dict, { false }, maxResults = 6)
        assertFalse(nounCands.any { it.first.endsWith("ит") || it.first.endsWith("ешь") })
    }

    @Test
    fun `grammar context scorer prefers matching conjugations and cases`() {
        // Pronoun -> verb agreement
        assertTrue(
            GrammarContextScorer.score("делаю", "ru", "я", null) >
                GrammarContextScorer.score("делает", "ru", "я", null)
        )
        assertTrue(
            GrammarContextScorer.score("сказала", "ru", "она", null) >
                GrammarContextScorer.score("сказал", "ru", "она", null)
        )
        assertTrue(
            GrammarContextScorer.score("делаем", "ru", "мы", null) >
                GrammarContextScorer.score("делаю", "ru", "мы", null)
        )
        // Transparent adverb between pronoun and verb
        assertTrue(
            GrammarContextScorer.score("знаю", "ru", "не", "я") >
                GrammarContextScorer.score("знает", "ru", "не", "я")
        )
        // Modal -> infinitive
        assertTrue(
            GrammarContextScorer.score("сделать", "ru", "хочу", null) >
                GrammarContextScorer.score("сделает", "ru", "хочу", null)
        )
        // Preposition -> case
        assertTrue(
            GrammarContextScorer.score("другом", "ru", "с", null) >
                GrammarContextScorer.score("друга", "ru", "с", null)
        )
        assertTrue(
            GrammarContextScorer.score("магазине", "ru", "в", null) >
                GrammarContextScorer.score("магазиному", "ru", "в", null)
        )
    }

    @Test
    fun `autocorrect mode thresholds scale monotonically`() {
        assertTrue(AutocorrectMode.LIGHT.marginDelta > AutocorrectMode.BALANCED.marginDelta)
        assertTrue(AutocorrectMode.BALANCED.marginDelta > AutocorrectMode.AGGRESSIVE.marginDelta)
        assertEquals(AutocorrectMode.BALANCED, AutocorrectMode.fromId("unknown"))
    }

    @Test
    fun `translitWrongLayout recovers RU and EN words`() {
        assertEquals("привет" to "ru", DictionaryEngine.translitWrongLayout("ghbdtn", "en"))
        assertEquals("hello" to "en", DictionaryEngine.translitWrongLayout("руддщ", "ru"))
        assertEquals("world" to "en", DictionaryEngine.translitWrongLayout("цщкдв", "ru"))
        assertEquals(null, DictionaryEngine.translitWrongLayout("ab", "en"))
    }

    @Test
    fun `handles 2-edit phonetic errors and universal diacritic folding`() {
        val file = tempFolder.newFile("t9_diacritic_2edit.sdict")
        val words = mapOf(
            "хорошо" to 12000,
            "привет" to 12000,
            "love" to 11000,
            "world" to 10000,
            "también" to 9000,
            "für" to 9500,
            "très" to 9000,
            "dziękuję" to 8000
        )
        assertTrue(BinaryDict.buildFromWordFreqs(words, file))
        val dict = BinaryDict.open(file)!!

        assertEquals(
            "хорошо",
            dict.findTopCandidates("харашо", emptyList(), emptyMap(), 0f, maxResults = 3).firstOrNull()?.first
        )
        assertEquals(
            "también",
            dict.findTopCandidates("tambien", emptyList(), emptyMap(), 0f, maxResults = 3).firstOrNull()?.first
        )
        assertEquals(
            "für",
            dict.findTopCandidates("fur", emptyList(), emptyMap(), 0f, maxResults = 3).firstOrNull()?.first
        )
        assertEquals(
            "très",
            dict.findTopCandidates("tres", emptyList(), emptyMap(), 0f, maxResults = 3).firstOrNull()?.first
        )
        assertEquals(
            "dziękuję",
            dict.findTopCandidates("dziekuje", emptyList(), emptyMap(), 0f, maxResults = 3).firstOrNull()?.first
        )
    }

    @Test
    fun `corrects common russian adjacent typos and ignores rare 3-letter noise stems`() {
        val file = tempFolder.newFile("t9_ru_basic_typos.sdict")
        val words = mapOf(
            "может" to 12000,
            "чтобы" to 12000,
            "тоже" to 12000,
            "нужно" to 10000,
            "модель" to 3000,
            "тод" to 80
        )
        assertTrue(BinaryDict.buildFromWordFreqs(words, file))
        val dict = BinaryDict.open(file)!!

        assertFalse(MorphologyEngine.isKnownInflection("тоде", "ru", dict))
        assertFalse(MorphologyEngine.isKnownInflection("модет", "ru", dict))
        assertFalse(MorphologyEngine.isKnownInflection("чтоьы", "ru", dict))

        assertEquals(
            "может",
            dict.findTopCandidates("модет", emptyList(), emptyMap(), 0f, maxResults = 3).firstOrNull()?.first
        )
        assertEquals(
            "чтобы",
            dict.findTopCandidates("чтоьы", emptyList(), emptyMap(), 0f, maxResults = 3).firstOrNull()?.first
        )
        assertEquals(
            "тоже",
            dict.findTopCandidates("тоде", emptyList(), emptyMap(), 0f, maxResults = 3).firstOrNull()?.first
        )
    }
}
