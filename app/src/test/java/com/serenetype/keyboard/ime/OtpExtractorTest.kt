package com.serenetype.keyboard.ime

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class OtpExtractorTest {

    @Test
    fun `extracts otp codes from russian and english verification messages`() {
        assertEquals("482910", ClipboardHistoryManager.extractOtpCode("Код подтверждения: 482910"))
        assertEquals("7391", ClipboardHistoryManager.extractOtpCode("Your verification code is 7391."))
        assertEquals("583920", ClipboardHistoryManager.extractOtpCode("583920"))
    }

    @Test
    fun `ignores non-otp sentences`() {
        assertNull(ClipboardHistoryManager.extractOtpCode("Just a normal sentence 12345"))
    }
}
