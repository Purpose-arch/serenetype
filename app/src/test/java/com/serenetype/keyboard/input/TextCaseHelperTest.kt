package com.serenetype.keyboard.input

import org.junit.Assert.assertEquals
import org.junit.Test

class TextCaseHelperTest {

    @Test
    fun `cycles lowercase to title case to uppercase and back`() {
        val step1 = TextCaseHelper.cycleCase("hello world")
        assertEquals("Hello World", step1)
        val step2 = TextCaseHelper.cycleCase(step1)
        assertEquals("HELLO WORLD", step2)
        val step3 = TextCaseHelper.cycleCase(step2)
        assertEquals("hello world", step3)
    }

    @Test
    fun `supports cyrillic text case cycling`() {
        val step1 = TextCaseHelper.cycleCase("привет мир")
        assertEquals("Привет Мир", step1)
        val step2 = TextCaseHelper.cycleCase(step1)
        assertEquals("ПРИВЕТ МИР", step2)
        val step3 = TextCaseHelper.cycleCase(step2)
        assertEquals("привет мир", step3)
    }
}
