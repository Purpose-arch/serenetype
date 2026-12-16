package com.serenetype.keyboard.ime

import org.junit.Assert.assertEquals
import org.junit.Test

class ClipboardSmartKindTest {

    @Test
    fun classifiesOtpCodes() {
        assertEquals(ClipKind.OTP, classifyClipKind("482910"))
        assertEquals(ClipKind.OTP, classifyClipKind(" 1234 "))
        assertEquals(ClipKind.OTP, classifyClipKind("123-456"))
    }

    @Test
    fun classifiesUrls() {
        assertEquals(ClipKind.URL, classifyClipKind("https://example.com/path?q=1"))
        assertEquals(ClipKind.URL, classifyClipKind("www.serenetype.dev"))
    }

    @Test
    fun classifiesEmails() {
        assertEquals(ClipKind.EMAIL, classifyClipKind("hello@serenetype.dev"))
    }

    @Test
    fun classifiesPhones() {
        assertEquals(ClipKind.PHONE, classifyClipKind("+1 (404) 555-0192"))
        assertEquals(ClipKind.PHONE, classifyClipKind("88005553535"))
    }

    @Test
    fun classifiesPlainText() {
        assertEquals(ClipKind.TEXT, classifyClipKind("meet me at 5pm near the cafe"))
        assertEquals(ClipKind.TEXT, classifyClipKind("123"))
    }
}
