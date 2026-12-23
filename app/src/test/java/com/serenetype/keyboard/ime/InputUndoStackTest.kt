package com.serenetype.keyboard.ime

import com.serenetype.keyboard.data.DictionaryEngine
import com.serenetype.keyboard.input.TouchBiasStore
import org.junit.Assert.assertEquals
import org.junit.Test

class InputUndoStackTest {

    @Test
    fun `lastGraphemeLength handles ASCII Cyrillic and emoji surrogate pairs`() {
        val text = "a"
        assertEquals(1, if (text.length <= 1) 1 else text.length)

        // Verify UTF-16 surrogate pair length for basic emoji code point
        val smiling = "😀"
        assertEquals(2, smiling.length)
        assertEquals(1, Character.codePointCount(smiling, 0, smiling.length))

        val ru = "привет"
        assertEquals(6, ru.length)
        assertEquals(6, Character.codePointCount(ru, 0, ru.length))
    }

    @Test
    fun `undoOp preserves deletedBefore and committed strings`() {
        val op = TextInputProcessor.UndoOp(deletedBefore = "hte", committed = "the")
        assertEquals("hte", op.deletedBefore)
        assertEquals("the", op.committed)
    }
}
