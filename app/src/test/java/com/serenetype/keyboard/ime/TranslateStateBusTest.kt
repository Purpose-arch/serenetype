package com.serenetype.keyboard.ime

import com.serenetype.keyboard.data.CopyPasteAnimStyle
import com.serenetype.keyboard.data.TranslateDoneAnim
import com.serenetype.keyboard.data.TranslateWaitAnim
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TranslateStateBusTest {

    @Test
    fun `done anim enum roundtrips and defaults to glass sweep`() {
        TranslateDoneAnim.entries.forEach { anim ->
            assertEquals(anim, TranslateDoneAnim.fromId(anim.id))
        }
        assertEquals(TranslateDoneAnim.GLASS_SWEEP, TranslateDoneAnim.fromId("unknown"))
        assertEquals(TranslateDoneAnim.GLASS_SWEEP, TranslateDoneAnim.fromId(null))
    }

    @Test
    fun `wait anim and copy paste enums roundtrip safely`() {
        TranslateWaitAnim.entries.forEach { anim ->
            assertEquals(anim, TranslateWaitAnim.fromId(anim.id))
        }
        assertEquals(TranslateWaitAnim.SHIMMER, TranslateWaitAnim.fromId("missing"))

        CopyPasteAnimStyle.entries.forEach { style ->
            assertEquals(style, CopyPasteAnimStyle.fromId(style.id))
        }
        assertEquals(CopyPasteAnimStyle.LIQUID_GLASS, CopyPasteAnimStyle.fromId("missing"))
    }

    @Test
    fun `state bus transitions and dismisses done cleanly`() {
        val tick = TranslateStateBus.nextTick()
        val done = TranslateUiState.Done(
            targetLang = "en",
            original = "привет",
            translated = "hello",
            tick = tick,
        )
        TranslateStateBus.set(done)
        assertEquals(done, TranslateStateBus.state.value)

        TranslateStateBus.markReverted(done)
        val reverted = TranslateStateBus.state.value
        assertTrue(reverted is TranslateUiState.Done && reverted.reverted)

        TranslateStateBus.dismissDone()
        assertEquals(TranslateUiState.Idle, TranslateStateBus.state.value)
    }

    @Test
    fun `clip feedback bus increments copy and paste ticks monotonically`() {
        val copyBefore = ClipFeedbackBus.copyTick.value
        val pasteBefore = ClipFeedbackBus.pasteTick.value
        ClipFeedbackBus.emitCopy()
        ClipFeedbackBus.emitPaste()
        assertEquals(copyBefore + 1, ClipFeedbackBus.copyTick.value)
        assertEquals(pasteBefore + 1, ClipFeedbackBus.pasteTick.value)
    }
}
