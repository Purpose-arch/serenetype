package com.serenetype.keyboard.nlp
import com.serenetype.keyboard.data.*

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
        assertEquals("привет" to "ru", DictionaryTables.translitWrongLayout("ghbdtn", "en"))
        assertEquals("hello" to "en", DictionaryTables.translitWrongLayout("руддщ", "ru"))
        assertEquals("world" to "en", DictionaryTables.translitWrongLayout("цщкдв", "ru"))
        assertEquals(null, DictionaryTables.translitWrongLayout("ab", "en"))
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

    @Test
    fun `fixes user prompt adjacent typos and stem-inflected forms`() {
        val file = tempFolder.newFile("t9_ru_prompt_typos.sdict")
        val words = mapOf(
            "проведи" to 6000,
            "нормальный" to 9000,
            "однозначный" to 4000,
            "переделывание" to 3000,
            "переделыванию" to 2500,
            "онлайн" to 8000,
            "также" to 12000,
            "по" to 15000,
            "оно" to 12000,
            "так" to 15000
        )
        assertTrue(BinaryDict.buildFromWordFreqs(words, file))
        val dict = BinaryDict.open(file)!!

        assertEquals(
            "проведи",
            dict.findTopCandidates("пооведи", emptyList(), emptyMap(), 0f, maxResults = 3).firstOrNull()?.first
        )
        assertEquals(
            "однозначный",
            dict.findTopCandidates("однощначный", emptyList(), emptyMap(), 0f, maxResults = 3).firstOrNull()?.first
        )
        assertEquals(
            "переделыванию",
            dict.findTopCandidates("переделываниб", emptyList(), emptyMap(), 0f, maxResults = 3).firstOrNull()?.first
        )
        assertEquals(
            "также",
            dict.findTopCandidates("такюе", emptyList(), emptyMap(), 0f, maxResults = 3).firstOrNull()?.first
        )
        // Inflected words whose exact form is not in dict still recover via stem-typo morphology
        val normCands = MorphologyEngine.suggestInflectedCorrections("нориальные", "ru", dict, { false }, maxResults = 4)
        assertTrue(normCands.any { it.first == "нормальные" })
        val onlineCands = MorphologyEngine.suggestInflectedCorrections("оноайне", "ru", dict, { false }, maxResults = 4)
        assertTrue(onlineCands.any { it.first == "онлайне" })
    }

    @Test
    fun `personalized touch bias shifts spatial scoring toward user drift`() {
        val file = tempFolder.newFile("t9_touch_bias.sdict")
        val words = mapOf("bat" to 8000, "cat" to 8000)
        assertTrue(BinaryDict.buildFromWordFreqs(words, file))
        val dict = BinaryDict.open(file)!!

        val centers = mapOf(
            'b' to (100f to 100f),
            'c' to (200f to 100f),
            'a' to (50f to 50f),
            't' to (150f to 50f),
        )
        // Tap at x=142f (between b=100 and c=200), but user habitually drifts +38px on 'b'
        val touches = listOf(142f to 100f, 50f to 50f, 150f to 50f)
        val unbiased = dict.findTopCandidates("xat", touches, centers, avgKeyWidthPx = 100f, maxResults = 2)
        val biased = dict.findTopCandidates(
            "xat",
            touches,
            centers,
            avgKeyWidthPx = 100f,
            maxResults = 2,
            keyBiasX = { ch -> if (ch == 'b') 38f else 0f },
            keyBiasY = { 0f },
        )
        assertEquals("bat", biased.firstOrNull()?.first)
        assertTrue(biased.first().second > unbiased.first().second)
    }

    @Test
    fun `multilingual stem-typo morphology recovers inflected forms across EN, ES, DE, and UK`() {
        val enFile = tempFolder.newFile("morph_en_stem.sdict")
        assertTrue(BinaryDict.buildFromWordFreqs(mapOf("work" to 10000, "play" to 9000), enFile))
        val enDict = BinaryDict.open(enFile)!!
        val enCands = MorphologyEngine.suggestInflectedCorrections("wroking", "en", enDict, { false }, maxResults = 4)
        assertTrue(enCands.any { it.first == "working" })

        val esFile = tempFolder.newFile("morph_es_stem.sdict")
        assertTrue(BinaryDict.buildFromWordFreqs(mapOf("hablar" to 9000), esFile))
        val esDict = BinaryDict.open(esFile)!!
        val esCands = MorphologyEngine.suggestInflectedCorrections("hablamis", "es", esDict, { false }, maxResults = 4)
        assertTrue(esCands.any { it.first == "hablamos" })

        val deFile = tempFolder.newFile("morph_de_stem.sdict")
        assertTrue(BinaryDict.buildFromWordFreqs(mapOf("arbeiten" to 9000), deFile))
        val deDict = BinaryDict.open(deFile)!!
        val deCands = MorphologyEngine.suggestInflectedCorrections("arbwiten", "de", deDict, { false }, maxResults = 4)
        assertTrue(deCands.any { it.first == "arbeiten" })

        val ukFile = tempFolder.newFile("morph_uk_stem.sdict")
        assertTrue(BinaryDict.buildFromWordFreqs(mapOf("нормальний" to 9000), ukFile))
        val ukDict = BinaryDict.open(ukFile)!!
        val ukCands = MorphologyEngine.suggestInflectedCorrections("нориальні", "uk", ukDict, { false }, maxResults = 4)
        assertTrue(ukCands.any { it.first == "нормальні" })
    }

    @Test
    fun `russian user-reported 1-edit, 2-edit, and 3-edit adjacent typos recover accurately`() {
        val rows = listOf("йцукенгшщзх", "фывапролджэ", "ячсмитьбю")
        val centers = HashMap<Char, Pair<Float, Float>>()
        rows.forEachIndexed { r, row ->
            val xOff = if (r == 2) 90f else 0f
            row.forEachIndexed { c, ch -> centers[ch] = (xOff + c * 90f + 45f) to (r * 120f + 60f) }
        }
        val words = mapOf(
            "пустынному" to 1200, "исправляется" to 3500, "замениться" to 2800,
            "здесь" to 25000, "должно" to 18000, "это" to 55000,
            "почему" to 22000, "включил" to 9000, "качественными" to 2200, "хочешь" to 16000
        )
        val file = tempFolder.newFile("ru_user_regressions.sdict")
        assertTrue(BinaryDict.buildFromWordFreqs(words, file))
        val dict = BinaryDict.open(file)!!
        val cases = listOf(
            "ацстынносу" to "пустынному",
            "исправляетчя" to "исправляется",
            "заменитьчя" to "замениться",
            "щдесь" to "здесь",
            "доджно" to "должно",
            "жто" to "это",
            "почеиу" to "почему",
            "вклбчил" to "включил",
            "качественными".replace("ч", "я") to "качественными",
            "зочешь" to "хочешь",
        )
        for ((typo, expected) in cases) {
            val touches = typo.map { ch -> centers[ch] }
            val cands = dict.findTopCandidates(typo, touches, centers, avgKeyWidthPx = 90f, maxResults = 4)
            assertEquals("Failed for $typo", expected, cands.firstOrNull()?.first)
        }
    }

    @Test
    fun `grammar context scorer prefers infinitive купить over купит after решил`() {
        val infScore = GrammarContextScorer.score("купить", "ru", "решил", null)
        val finScore = GrammarContextScorer.score("купит", "ru", "решил", null)
        assertTrue("Expected купить ($infScore) > купит ($finScore)", infScore > finScore + 2000)
    }
}
