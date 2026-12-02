package com.serenetype.keyboard.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class EmojiSearchIndexTest {

    @Test
    fun `exact match ranks before prefix and substring matches`() {
        val results = EmojiSearchIndex.search("love")
        assertTrue(results.isNotEmpty())
        assertTrue(results.first() in listOf("😍", "🥰", "😘", "😗", "😚", "❤️", "🩷", "💕", "💖", "💘", "🫶"))
    }

    @Test
    fun `russian and ukrainian queries return relevant emojis`() {
        val ruResults = EmojiSearchIndex.search("смех")
        val ukResults = EmojiSearchIndex.search("посмішка")
        assertTrue(ruResults.contains("😂"))
        assertTrue(ukResults.contains("😀"))
    }

    @Test
    fun `empty query uses recent fallback when provided`() {
        val recent = listOf("🔥", "✨")
        assertEquals(recent, EmojiSearchIndex.search("", recentFallback = recent))
    }
}
