package com.serenetype.keyboard.voice

/**
 * Reusable flat PCM sample buffer avoiding per-frame FloatArray allocations during voice capture.
 */
internal class VoicePcmBuffer(
    private val maxSamples: Int
) {
    private val data = FloatArray(maxSamples.coerceAtLeast(1))
    var sampleCount: Int = 0
        private set

    fun append(src: FloatArray, length: Int = src.size) {
        val count = length.coerceAtMost(src.size).coerceAtLeast(0)
        if (count == 0) return
        val remaining = data.size - sampleCount
        if (remaining <= 0) return
        val toCopy = count.coerceAtMost(remaining)
        src.copyInto(data, destinationOffset = sampleCount, startIndex = 0, endIndex = toCopy)
        sampleCount += toCopy
    }

    fun copyAll(): FloatArray {
        if (sampleCount == 0) return FloatArray(0)
        return data.copyOf(sampleCount)
    }

    fun copyTail(maxSamplesCount: Int): FloatArray {
        if (sampleCount == 0 || maxSamplesCount <= 0) return FloatArray(0)
        val count = maxSamplesCount.coerceAtMost(sampleCount)
        val start = sampleCount - count
        return data.copyOfRange(start, sampleCount)
    }

    fun clear() {
        sampleCount = 0
    }
}
