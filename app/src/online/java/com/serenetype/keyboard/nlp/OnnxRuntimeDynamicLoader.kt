package com.serenetype.keyboard.nlp

import android.content.Context
import android.os.Build
import com.serenetype.keyboard.BuildConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.zip.ZipInputStream

/**
 * Dynamically downloads and loads `libonnxruntime.so` + `libonnxruntime4j_jni.so`
 * for the `online` flavor so the base APK stays <= 2 MB while still supporting
 * full `SereneLM-Next` and `serene_glide_pro.onnx` inference on demand.
 */
object OnnxRuntimeDynamicLoader {

    private const val LIB_ORT = "libonnxruntime.so"
    private const val LIB_JNI = "libonnxruntime4j_jni.so"
    private const val MIN_SO_BYTES = 50_000L

    @Volatile
    private var loaded = false

    private fun rootDir(context: Context): File =
        File(context.applicationContext.filesDir, "onnx_native")

    private fun preferredAbis(): List<String> {
        val supported = Build.SUPPORTED_ABIS?.toList().orEmpty()
        return supported.ifEmpty { listOf("arm64-v8a", "armeabi-v7a") }
    }

    private fun findInstalledAbiDir(context: Context): File? {
        val root = rootDir(context)
        if (!root.exists()) return null
        for (abi in preferredAbis()) {
            val dir = File(root, abi)
            val ort = File(dir, LIB_ORT)
            val jni = File(dir, LIB_JNI)
            if (ort.exists() && ort.length() >= MIN_SO_BYTES && jni.exists() && jni.length() >= MIN_SO_BYTES) {
                return dir
            }
        }
        return null
    }

    fun isInstalled(context: Context): Boolean = findInstalledAbiDir(context) != null

    @Synchronized
    fun ensureLoaded(context: Context): Boolean {
        if (loaded) return true
        val dir = findInstalledAbiDir(context) ?: return false
        val ortLib = File(dir, LIB_ORT)
        val jniLib = File(dir, LIB_JNI)
        return runCatching {
            System.setProperty("onnxruntime.native.onnxruntime.skip", "true")
            System.setProperty("onnxruntime.native.onnxruntime4j_jni.skip", "true")
            System.setProperty("onnxruntime.native.path", dir.absolutePath)
            System.load(ortLib.absolutePath)
            System.load(jniLib.absolutePath)
            loaded = true
            true
        }.getOrDefault(false)
    }

    suspend fun ensureDownloaded(
        context: Context,
        aarUrl: String,
        onProgress: (Float) -> Unit = {},
    ): Boolean = withContext(Dispatchers.IO) {
        if (isInstalled(context)) {
            onProgress(1f)
            return@withContext true
        }
        val abis = preferredAbis()
        val targetAbi = abis.firstOrNull { it in setOf("arm64-v8a", "armeabi-v7a", "x86_64", "x86") }
            ?: "arm64-v8a"
        val abiDir = File(rootDir(context), targetAbi).apply { mkdirs() }
        val aarTmp = File(rootDir(context), "ort-native.aar.tmp")

        val downloaded = runCatching {
            val conn = (URL(aarUrl).openConnection() as HttpURLConnection).apply {
                connectTimeout = 20_000
                readTimeout = 120_000
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", "SereneType-Android/${BuildConfig.VERSION_NAME}")
            }
            try {
                if (conn.responseCode !in 200..299) return@runCatching false
                val total = conn.contentLengthLong
                var readTotal = 0L
                var lastReport = 0L
                BufferedInputStream(conn.inputStream, 32 * 1024).use { input ->
                    BufferedOutputStream(aarTmp.outputStream(), 32 * 1024).use { output ->
                        val buf = ByteArray(32 * 1024)
                        while (true) {
                            val n = input.read(buf)
                            if (n == -1) break
                            output.write(buf, 0, n)
                            readTotal += n
                            if (total > 0L && readTotal - lastReport >= 64 * 1024) {
                                lastReport = readTotal
                                val frac = (readTotal.toFloat() / total.toFloat()).coerceIn(0f, 0.9f)
                                withContext(Dispatchers.Main) { onProgress(frac) }
                            }
                        }
                        output.flush()
                    }
                }
                true
            } finally {
                conn.disconnect()
            }
        }.onFailure { t ->
            if (t is CancellationException) {
                aarTmp.delete()
                throw t
            }
        }.getOrDefault(false)

        if (!downloaded || !aarTmp.exists()) {
            aarTmp.delete()
            return@withContext false
        }

        val extracted = runCatching {
            val prefix = "jni/$targetAbi/"
            var gotOrt = false
            var gotJni = false
            ZipInputStream(BufferedInputStream(aarTmp.inputStream(), 32 * 1024)).use { zis ->
                while (true) {
                    val entry = zis.nextEntry ?: break
                    if (!entry.isDirectory && entry.name.startsWith(prefix)) {
                        val name = entry.name.removePrefix(prefix)
                        if (name == LIB_ORT || name == LIB_JNI) {
                            val dest = File(abiDir, name)
                            val tmpSo = File(abiDir, "$name.tmp")
                            BufferedOutputStream(tmpSo.outputStream(), 32 * 1024).use { out ->
                                val buf = ByteArray(32 * 1024)
                                while (true) {
                                    val n = zis.read(buf)
                                    if (n == -1) break
                                    out.write(buf, 0, n)
                                }
                                out.flush()
                            }
                            if (tmpSo.length() >= MIN_SO_BYTES) {
                                if (dest.exists()) dest.delete()
                                if (!tmpSo.renameTo(dest)) {
                                    tmpSo.copyTo(dest, overwrite = true)
                                    tmpSo.delete()
                                }
                                if (name == LIB_ORT) gotOrt = true
                                if (name == LIB_JNI) gotJni = true
                            } else {
                                tmpSo.delete()
                            }
                        }
                    }
                    zis.closeEntry()
                }
            }
            gotOrt && gotJni
        }.getOrDefault(false)

        aarTmp.delete()
        if (extracted) {
            withContext(Dispatchers.Main) { onProgress(1f) }
        }
        extracted
    }

    fun deleteNativeLibs(context: Context) {
        runCatching { rootDir(context).deleteRecursively() }
    }
}
