package com.serenetype.keyboard.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class KeyboardLayoutsTest {

    @Test
    fun `all supported languages have three non-empty letter rows`() {
        assertTrue(KeyboardLayouts.languages.size >= 35)
        for (code in KeyboardLayouts.languages.keys) {
            val layout = KeyboardLayouts.languages[code]
            assertNotNull("Missing layout for $code", layout)
            assertEquals(3, layout!!.rows.size)
            assertTrue(layout.rows.all { it.isNotEmpty() })
        }
    }
}
