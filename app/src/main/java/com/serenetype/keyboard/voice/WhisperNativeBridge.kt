package com.serenetype.keyboard.voice

object WhisperNativeBridge {

    @Volatile
    private var libraryLoaded: Boolean = false

    @Volatile
    private var loadAttempted: Boolean = false

    fun ensureLoaded(): Boolean {
        if (loadAttempted) return libraryLoaded
        synchronized(this) {
            if (!loadAttempted) {
                loadAttempted = true
                libraryLoaded = runCatching {
                    System.loadLibrary("serenetype_whisper")
                    true
                }.getOrDefault(false)
            }
        }
        return libraryLoaded
    }

    fun isSupported(): Boolean {
        if (!ensureLoaded()) return false
        return runCatching { nativeIsSupported() }.getOrDefault(false)
    }

    fun loadModel(modelPath: String, threads: Int = optimalThreadCount()): Long {
        if (!ensureLoaded()) return 0L
        return runCatching { nativeLoadModel(modelPath, threads) }.getOrDefault(0L)
    }

    fun transcribePcm(
        handle: Long,
        samples: FloatArray,
        autoPunctuation: Boolean = true,
        language: String = "auto",
    ): String {
        if (handle == 0L || samples.isEmpty() || !ensureLoaded()) return ""
        return runCatching { nativeTranscribePcm(handle, samples, autoPunctuation, language) }.getOrDefault("")
    }

    fun vadSpeechProbability(frame: FloatArray): Float {
        if (frame.isEmpty()) return 0f
        if (ensureLoaded()) {
            val nativeProb = runCatching { nativeVadSpeechProbability(frame) }.getOrNull()
            if (nativeProb != null) return nativeProb
        }
        return fallbackVadProbability(frame)
    }

    fun release(handle: Long) {
        if (handle == 0L || !ensureLoaded()) return
        runCatching { nativeRelease(handle) }
    }

    internal fun fallbackVadProbability(frame: FloatArray): Float {
        if (frame.isEmpty()) return 0f
        var sumSq = 0.0
        var zeroCrossings = 0
        var prev = frame[0]
        for (i in frame.indices) {
            val s = frame[i]
            sumSq += s.toDouble() * s.toDouble()
            if ((s >= 0f && prev < 0f) || (s < 0f && prev >= 0f)) {
                zeroCrossings++
            }
            prev = s
        }
        val rms = kotlin.math.sqrt(sumSq / frame.size).toFloat()
        val zcr = zeroCrossings.toFloat() / frame.size.toFloat()
        val energyScore = ((rms - 0.008f) / 0.045f).coerceIn(0f, 1f)
        val zcrPenalty = if (zcr > 0.38f) 0.45f else 1f
        return (energyScore * zcrPenalty).coerceIn(0f, 1f)
    }

    fun optimalThreadCount(): Int {
        val cores = Runtime.getRuntime().availableProcessors()
        return (cores / 2).coerceIn(2, 4)
    }

    private external fun nativeIsSupported(): Boolean
    private external fun nativeLoadModel(modelPath: String, threads: Int): Long
    private external fun nativeTranscribePcm(handle: Long, samples: FloatArray, autoPunctuation: Boolean, language: String): String
    private external fun nativeVadSpeechProbability(frame: FloatArray): Float
    private external fun nativeRelease(handle: Long)
}
