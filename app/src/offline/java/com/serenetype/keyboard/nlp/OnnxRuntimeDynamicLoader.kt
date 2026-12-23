package com.serenetype.keyboard.nlp

import android.content.Context

/**
 * No-op loader for offline flavors where `onnxruntime-android` `.so` libraries
 * are already bundled directly inside the APK.
 */
object OnnxRuntimeDynamicLoader {
    fun isInstalled(@Suppress("UNUSED_PARAMETER") context: Context): Boolean = true
    fun ensureLoaded(@Suppress("UNUSED_PARAMETER") context: Context): Boolean = true
    suspend fun ensureDownloaded(
        @Suppress("UNUSED_PARAMETER") context: Context,
        @Suppress("UNUSED_PARAMETER") aarUrl: String,
        @Suppress("UNUSED_PARAMETER") expectedSha256: String = "",
        onProgress: (Float) -> Unit = {},
    ): Boolean {
        onProgress(1f)
        return true
    }

    fun deleteNativeLibs(@Suppress("UNUSED_PARAMETER") context: Context) {}
}
