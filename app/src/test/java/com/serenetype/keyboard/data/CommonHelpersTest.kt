package com.serenetype.keyboard.data

import org.junit.Assert.assertEquals
import org.junit.Test

class CommonHelpersTest {

    @Test
    fun sharedWhitespaceRegex_splitsMixedWhitespace() {
        val tokens = "  alpha\t\tbeta\n  gamma  ".trim().split(SHARED_WHITESPACE_REGEX)
        assertEquals(listOf("alpha", "beta", "gamma"), tokens)
    }

    @Test
    fun sharedWhitespaceRegex_collapsesRuns() {
        val normalized = "a   b\t\nc".replace(SHARED_WHITESPACE_REGEX, " ")
        assertEquals("a b c", normalized)
    }
}
