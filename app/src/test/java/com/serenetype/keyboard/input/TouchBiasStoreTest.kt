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

    @Test
    fun profiles_areIsolatedAcrossOrientationsAndOneHanded() {
        val store = TouchBiasStore(tempFolder.newFile("profiles_bias.json"))
        store.setActiveProfile(TouchBiasProfile.PORTRAIT)
        store.record('e', 15f, -5f, 100f, 100f)
        val portraitX = store.getX('e')
        assertTrue(portraitX > 0f)

        store.setActiveProfile(TouchBiasProfile.LANDSCAPE)
        assertEquals(0f, store.getX('e'), 0.001f)
        store.record('e', -15f, 5f, 100f, 100f)
        assertTrue(store.getX('e') < 0f)

        store.setActiveProfile(TouchBiasProfile.ONE_HANDED)
        assertEquals(0f, store.getX('e'), 0.001f)

        store.setActiveProfile(TouchBiasProfile.PORTRAIT)
        assertEquals(portraitX, store.getX('e'), 0.001f)
    }

    @Test
    fun adaptiveSigma_defaultsUntilEightSamplesAndStaysClamped() {
        val store = TouchBiasStore(tempFolder.newFile("sigma_bias.json"))
        repeat(5) {
            store.record('t', 0f, 0f, 100f, 100f)
        }
        assertEquals(TouchBiasStore.DEFAULT_SIGMA_X, store.getSigmaX('t'), 0.001f)
        assertEquals(TouchBiasStore.DEFAULT_SIGMA_Y, store.getSigmaY('t'), 0.001f)

        repeat(40) { i ->
            val offset = if (i % 2 == 0) 60f else -60f
            store.record('t', offset, offset, 100f, 100f)
        }
        assertTrue(store.getSigmaX('t') > TouchBiasStore.DEFAULT_SIGMA_X)
        assertTrue(store.getSigmaX('t') <= 0.85f)
        assertTrue(store.getSigmaY('t') <= 0.90f)
    }
}
