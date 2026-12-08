package com.serenetype.keyboard.nlp

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class BinaryDictTest {

    @Rule
    @JvmField
    val tempFolder = TemporaryFolder()

    @Test
    fun buildAndLookup_exactAndFrequencies() {
        val file = tempFolder.newFile("test_v3.sdict")
        val words = mapOf(
            "hello" to 5000,
            "help" to 3000,
            "world" to 4500,
            "привет" to 6000,
            "привіт" to 4000
        )
        assertTrue(BinaryDict.buildFromWordFreqs(words, file))

        val dict = BinaryDict.open(file)
        assertNotNull(dict)
        dict!!
        dict.warmUp()

        assertTrue(dict.isKnown("hello"))
        assertTrue(dict.isKnown("привет"))
        assertTrue(dict.isKnown("привіт"))
        assertFalse(dict.isKnown("unknownword"))
        assertEquals(5000, dict.getWordFrequency("hello"))
        assertEquals(0, dict.getWordFrequency("missing"))
    }

    @Test
    fun findTopCandidates_correctsTyposAndTranspositions() {
        val file = tempFolder.newFile("corr_v3.sdict")
        val words = mapOf(
            "hello" to 10000,
            "world" to 9000,
            "keyboard" to 8000,
            "привет" to 12000
        )
        assertTrue(BinaryDict.buildFromWordFreqs(words, file))
        val dict = BinaryDict.open(file)!!

        // Transposition: "ehllo" -> "hello"
        val transCands = dict.findTopCandidates("ehllo", emptyList(), emptyMap(), 0f, maxResults = 3)
        assertTrue(transCands.any { it.first == "hello" })

        // Substitution: "hellp" -> "hello"
        val subCands = dict.findTopCandidates("hellp", emptyList(), emptyMap(), 0f, maxResults = 3)
        assertTrue(subCands.any { it.first == "hello" })

        // Cyrillic typo: "превет" -> "привет"
        val ruCands = dict.findTopCandidates("превет", emptyList(), emptyMap(), 0f, maxResults = 3)
        assertTrue(ruCands.any { it.first == "привет" })
    }

    @Test
    fun findPrefixCompletions_andNextCharPriors() {
        val file = tempFolder.newFile("prefix_v3.sdict")
        val words = mapOf(
            "serene" to 8000,
            "serenetype" to 12000,
            "server" to 4000
        )
        assertTrue(BinaryDict.buildFromWordFreqs(words, file))
        val dict = BinaryDict.open(file)!!
        dict.warmUp()

        val completions = dict.findPrefixCompletions("sere", maxResults = 2)
        assertTrue(completions.isNotEmpty())
        assertTrue(completions.any { it.first == "serene" || it.first == "serenetype" })

        val priors = dict.getNextCharPriors("ser")
        assertTrue((priors['e'] ?: 0f) > (priors['v'] ?: 0f))
    }

    @Test
    fun collectWordsByStartEnd_filtersCorrectly() {
        val file = tempFolder.newFile("glide_corpus.sdict")
        val words = mapOf(
            "hello" to 10000,
            "hero" to 5000,
            "help" to 8000,
            "world" to 9000,
            "привет" to 12000
        )
        assertTrue(BinaryDict.buildFromWordFreqs(words, file))
        val dict = BinaryDict.open(file)!!

        val res = dict.collectWordsByStartEnd(setOf('h', 'g'), setOf('o', 'p'))
        assertEquals(listOf("hello" to 10000, "help" to 8000, "hero" to 5000), res)
    }
}
