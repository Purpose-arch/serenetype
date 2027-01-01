package com.serenetype.keyboard.nlp

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TrainingPhraseSanitizerTest {

    @Test
    fun splitsOnUnknownAndSensitiveTokensWithoutJoiningAcrossThem() {
        val valid = setOf("привет", "мир", "как", "дела", "hello", "world")
        val text = "Привет, мир! првиет как дела user@example.com как 12345 дела\nhello world https://example.com"
        val phrases = TrainingPhraseSanitizer.extractCleanPhrases(text) { it in valid }
        assertEquals(listOf("Привет, мир!", "как дела", "hello world"), phrases)
    }

    @Test
    fun detectsSensitiveTokens() {
        assertTrue(TrainingPhraseSanitizer.looksSensitive("user@domain.com"))
        assertTrue(TrainingPhraseSanitizer.looksSensitive("https://site.org/path"))
        assertTrue(TrainingPhraseSanitizer.looksSensitive("123456"))
        assertTrue(TrainingPhraseSanitizer.looksSensitive("sk-abc123456789"))
        assertTrue(TrainingPhraseSanitizer.looksSensitive("aB3defGhijKlmnOpQrStUv"))
        assertFalse(TrainingPhraseSanitizer.looksSensitive("привет"))
        assertFalse(TrainingPhraseSanitizer.looksSensitive("world!"))
    }
}
