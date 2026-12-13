package com.serenetype.keyboard.nlp

import com.serenetype.keyboard.gesture.GlidePoint
import com.serenetype.keyboard.gesture.KeyGeometry
import java.io.File

/**
 * Lightweight no-op stub for the `online` flavor (keeps APK < 2 MB without native ONNX Runtime `.so` libs).
 * Context scoring in `online` uses downloadable `serene_neural_v2.bin` via `NeuralLanguageModel`.
 */
object NeuralOnnxEngine {
    val isT9ProLoaded: Boolean = false
    val isGlideProLoaded: Boolean = false

    fun loadT9Pro(file: File, vocabFile: File? = null): Boolean = false
    fun loadGlidePro(file: File): Boolean = false
    fun unloadAll() {}

    fun scoreT9Context(
        history: List<String>,
        candidate: String,
        nextWord: String = "",
    ): Float = 0f

    fun scoreT9ContextBatch(
        history: List<String>,
        candidates: List<String>,
        nextWord: String = "",
    ): FloatArray = FloatArray(candidates.size)

    fun predictNextWords(
        history: List<String>,
        maxResults: Int = 5,
    ): List<Pair<String, Float>> = emptyList()

    fun scoreGlideCandidates(
        rawPoints: List<GlidePoint>,
        candidates: List<String>,
        keys: Map<Char, KeyGeometry>,
    ): FloatArray = FloatArray(candidates.size)

    internal fun wordToBuckets(word: String, out: LongArray, offset: Int) {
        val len = 6
        for (i in 0 until len) out[offset + i] = 0L
    }
}
