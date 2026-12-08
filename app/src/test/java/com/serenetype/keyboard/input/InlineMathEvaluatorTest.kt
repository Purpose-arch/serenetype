package com.serenetype.keyboard.input

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class InlineMathEvaluatorTest {

    @Test
    fun `evaluates arithmetic expressions with equals sign`() {
        assertEquals("24*7=" to "168", InlineMathEvaluator.evaluateBeforeCursor("Price: 24*7="))
        assertEquals("(10+5)*2/3=" to "10", InlineMathEvaluator.evaluateBeforeCursor("(10+5)*2/3="))
        assertEquals("2^10=" to "1024", InlineMathEvaluator.evaluateBeforeCursor("2^10="))
        assertEquals("15×4=" to "60", InlineMathEvaluator.evaluateBeforeCursor("15×4="))
    }

    @Test
    fun `evaluates expressions without equals sign and formats candidate chip`() {
        val res = InlineMathEvaluator.evaluateBeforeCursor("125*8")
        assertEquals("125*8" to "1000", res)
        assertEquals("= 1000", InlineMathEvaluator.formatCandidateChip(res!!.second))
        assertEquals("1000", InlineMathEvaluator.parseCandidateResult("= 1000"))
    }

    @Test
    fun `ignores plain numbers and division by zero`() {
        assertNull(InlineMathEvaluator.evaluateBeforeCursor("12345"))
        assertNull(InlineMathEvaluator.evaluateBeforeCursor("10/0="))
    }
}
