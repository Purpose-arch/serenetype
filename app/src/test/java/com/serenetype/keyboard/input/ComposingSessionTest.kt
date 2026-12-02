package com.serenetype.keyboard.input

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ComposingSessionTest {

    @Test
    fun appendDropAndRestore_updatesWordAndTouches() {
        val session = ComposingSession()
        session.appendChar('H', 10f, 20f)
        session.appendChar('e', 30f, 20f)
        session.appendChar('y', 50f, 20f)
        assertEquals("hey", session.currentWord)
        assertEquals(3, session.touchPoints.size)

        session.dropLastChar()
        assertEquals("he", session.currentWord)
        assertEquals(2, session.touchPoints.size)

        session.restoreWord("Hello")
        assertEquals("hello", session.currentWord)
        assertTrue(session.touchPoints.isEmpty())
    }

    @Test
    fun finishWord_tracksTwoWordContextAndResetsAtSentenceEnd() {
        val session = ComposingSession()
        session.finishWord("Good", " ")
        assertEquals("good", session.prevWord1)
        assertEquals("", session.prevWord2)
        assertFalse(session.atSentenceStart)

        session.finishWord("Morning", " ")
        assertEquals("morning", session.prevWord1)
        assertEquals("good", session.prevWord2)

        session.finishWord("friend", ".")
        assertEquals("", session.prevWord1)
        assertEquals("", session.prevWord2)
        assertTrue(session.atSentenceStart)
    }

    @Test
    fun resetAll_clearsEverything() {
        val session = ComposingSession()
        session.appendChar('a', 1f, 2f)
        session.lastCorrection = LastCorrection("teh", "the", " ")
        session.finishWord("the", " ")
        session.resetAll()

        assertEquals("", session.currentWord)
        assertEquals("", session.prevWord1)
        assertEquals("", session.prevWord2)
        assertTrue(session.atSentenceStart)
        assertNull(session.lastCorrection)
    }
}
