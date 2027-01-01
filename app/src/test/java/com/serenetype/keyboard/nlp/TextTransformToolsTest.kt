package com.serenetype.keyboard.nlp

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

class TextTransformToolsTest {

    @Test
    fun transformsCaseAndTransliteration() {
        val ru = Locale("ru", "RU")
        assertEquals("Привет мир. Как дела?", TextTransformTools.toSentenceCase("ПРИВЕТ МИР. КАК ДЕЛА?", ru))
        assertEquals("Privet, Kyiv!", TextTransformTools.transliterateToLatin("Привет, Київ!"))
        assertEquals("привет мир", TextTransformTools.swapLayout("ghbdtn vbh", targetLang = "ru"))
    }

    @Test
    fun handlesBase64UrlJsonAndStats() {
        val encoded = TextTransformTools.encodeBase64("привет")
        assertEquals("привет", TextTransformTools.decodeBase64OrNull(encoded))

        val urlEnc = TextTransformTools.urlEncode("привет мир")
        assertEquals("привет мир", TextTransformTools.urlDecodeOrNull(urlEnc))

        val pretty = TextTransformTools.prettyJsonOrNull("""{"a":1,"b":[2,3]}""")
        assertNotNull(pretty)
        assertTrue(pretty!!.contains("\n"))
        assertNull(TextTransformTools.prettyJsonOrNull("not json"))

        assertEquals(TextStats(chars = 12, words = 2, lines = 2), TextTransformTools.stats("hello\nworld!"))
    }
}
