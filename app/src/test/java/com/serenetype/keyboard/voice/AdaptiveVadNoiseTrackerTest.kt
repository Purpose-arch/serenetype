package com.serenetype.keyboard.voice

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AdaptiveVadNoiseTrackerTest {

    @Test
    fun ambientNoiseRaisesThresholdAboveBase() {
        val tracker = AdaptiveVadNoiseTracker()
        repeat(12) {
            tracker.evaluateAndTrack(speechProb = 0.14f, rms = 0.08f, inSpeech = false)
        }
        assertTrue(tracker.noiseFloorRms > 0.05f)
        assertTrue(tracker.currentThreshold() > AdaptiveVadNoiseTracker.BASE_VAD_THRESHOLD)
    }

    @Test
    fun speechAboveElevatedFloorTriggersDetection() {
        val tracker = AdaptiveVadNoiseTracker()
        repeat(10) {
            tracker.evaluateAndTrack(speechProb = 0.10f, rms = 0.06f, inSpeech = false)
        }
        assertFalse(tracker.evaluateAndTrack(speechProb = 0.12f, rms = 0.07f, inSpeech = false))
        assertTrue(tracker.evaluateAndTrack(speechProb = 0.72f, rms = 0.35f, inSpeech = false))
    }
}
