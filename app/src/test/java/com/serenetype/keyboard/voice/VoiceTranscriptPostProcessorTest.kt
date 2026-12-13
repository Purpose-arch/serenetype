package com.serenetype.keyboard.voice

import org.junit.Assert.assertEquals
import org.junit.Test

class VoiceTranscriptPostProcessorTest {

    @Test
    fun extractPriorWords_returnsTrailingWordsWithoutPunctuation() {
        val words = VoiceTranscriptPostProcessor.extractPriorWords(
            textBeforeCursor = "Привет! Как дела, я сейчас",
            maxWords = 4,
        )
        assertEquals(listOf("Как", "дела", "я", "сейчас"), words)
    }

    @Test
    fun process_disambiguatesRussianHomophoneWithContext() {
        val result = VoiceTranscriptPostProcessor.process(
            rawText = "Я пищу тебе сообщение.",
            priorWords = emptyList(),
            lang = "ru",
            enableNeural = true,
        )
        assertEquals("Я пишу тебе сообщение.", result)
    }

    @Test
    fun process_usesPriorCursorContextForFirstWord() {
        val result = VoiceTranscriptPostProcessor.process(
            rawText = "пищу код прямо сейчас",
            priorWords = listOf("Привет,", "я"),
            lang = "ru",
            enableNeural = true,
        )
        assertEquals("пишу код прямо сейчас", result)
    }

    @Test
    fun process_disambiguatesEnglishConfusableWithContext() {
        val result = VoiceTranscriptPostProcessor.process(
            rawText = "I cant wait to see you.",
            priorWords = emptyList(),
            lang = "en",
            enableNeural = true,
        )
        assertEquals("I can't wait to see you.", result)
    }

    @Test
    fun process_preservesTextWhenDisabled() {
        val raw = "Я пищу тебе сообщение."
        val result = VoiceTranscriptPostProcessor.process(
            rawText = raw,
            priorWords = emptyList(),
            lang = "ru",
            enableNeural = false,
        )
        assertEquals(raw, result)
    }
}
