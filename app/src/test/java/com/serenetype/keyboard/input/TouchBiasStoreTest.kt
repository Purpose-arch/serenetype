package com.serenetype.keyboard.input

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class TouchBiasStoreTest {

    @Rule
    @JvmField
    val tempFolder = TemporaryFolder()

    @Test
    fun recordAndRevert_latinRussianAndUkrainian() {
        val store = TouchBiasStore(tempFolder.newFile("touch_bias.json"))

        store.record('a', 10f, -8f, 100f, 100f)
        assertTrue(store.getX('a') > 0f)
        assertTrue(store.getY('a') < 0f)

        // Ukrainian extended Cyrillic fast-path
        store.record('і', 12f, 6f, 100f, 100f)
        assertTrue(store.getX('і') > 0f)
        assertTrue(store.getY('і') > 0f)

        store.revertLast()
        assertEquals(0f, store.getX('і'), 0.001f)
        assertEquals(0f, store.getY('і'), 0.001f)
    }

    @Test
    fun record_clampsExtremeOffsetsToMaxFraction() {
        val store = TouchBiasStore(tempFolder.newFile("clamp_bias.json"))
        repeat(200) {
            store.record('п', 500f, -500f, 100f, 80f)
        }
        assertEquals(22f, store.getX('п'), 0.01f)
        assertEquals(-17.6f, store.getY('п'), 0.01f)
    }
}
