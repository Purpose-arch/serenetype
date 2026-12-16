package com.serenetype.keyboard.voice

internal class AdaptiveVadNoiseTracker(
    private val baseVadThreshold: Float = BASE_VAD_THRESHOLD,
    private val maxVadThreshold: Float = MAX_VAD_THRESHOLD,
) {
    companion object {
        const val BASE_VAD_THRESHOLD = 0.18f
        const val MAX_VAD_THRESHOLD = 0.34f
        private const val WARMUP_FRAMES = 6
    }

    var ambientFloorProb: Float = 0f
        private set

    var noiseFloorRms: Float = 0f
        private set

    private var idleFramesSeen: Int = 0

    fun currentThreshold(): Float =
        (baseVadThreshold + ambientFloorProb * 0.45f).coerceIn(baseVadThreshold, maxVadThreshold)

    fun evaluateAndTrack(speechProb: Float, rms: Float, inSpeech: Boolean): Boolean {
        val threshold = currentThreshold()
        val rmsGate = if (!inSpeech && idleFramesSeen >= WARMUP_FRAMES && noiseFloorRms > 0.04f) {
            rms >= noiseFloorRms * 1.45f || speechProb >= (threshold + 0.10f).coerceAtMost(maxVadThreshold + 0.06f)
        } else {
            true
        }
        val isSpeech = speechProb >= threshold && rmsGate
        if (!isSpeech && !inSpeech) {
            idleFramesSeen++
            val alpha = if (idleFramesSeen <= WARMUP_FRAMES) 0.25f else 0.06f
            ambientFloorProb = ambientFloorProb + (speechProb.coerceIn(0f, 0.45f) - ambientFloorProb) * alpha
            noiseFloorRms = noiseFloorRms + (rms.coerceIn(0f, 0.50f) - noiseFloorRms) * alpha
        }
        return isSpeech
    }
}
