package com.serenetype.keyboard.data

import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class AppStringsAccessibilityTest {

    @Test
    fun allAccessibilityDescriptionsAreNonBlankAndLocalized() {
        val en = AppStrings.EN
        val ru = AppStrings.RU

        val enLabels = listOf(
            en.cdShift,
            en.cdBackspace,
            en.cdLanguage,
            en.cdEmoji,
            en.cdReturn,
            en.cdClose,
            en.cdStopDictation,
            en.cdKeyboard,
            en.cdDictate,
            en.cdDeleteWord,
            en.cdSearch,
        )
        val ruLabels = listOf(
            ru.cdShift,
            ru.cdBackspace,
            ru.cdLanguage,
            ru.cdEmoji,
            ru.cdReturn,
            ru.cdClose,
            ru.cdStopDictation,
            ru.cdKeyboard,
            ru.cdDictate,
            ru.cdDeleteWord,
            ru.cdSearch,
        )

        enLabels.forEach { assertTrue("Blank EN label", it.isNotBlank()) }
        ruLabels.forEach { assertTrue("Blank RU label", it.isNotBlank()) }
        enLabels.zip(ruLabels).forEach { (e, r) ->
            assertNotEquals("Expected localized RU label for '$e'", e, r)
        }
    }
}
