package com.serenetype.keyboard.data

import android.content.Context
import com.serenetype.keyboard.BuildConfig
import com.serenetype.keyboard.nlp.NeuralLanguageModel
import com.serenetype.keyboard.nlp.NeuralOnnxEngine
import com.serenetype.keyboard.nlp.OnnxRuntimeDynamicLoader
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

object NeuralModelManager {
    private const val LITE_FILENAME = "serene_neural_v2.bin"
    private const val T9_PRO_FILENAME = "serene_lm_next_int8.onnx"
    private const val SP_VOCAB_FILENAME = "serene_sp.vocab"
    private const val GLIDE_PRO_FILENAME = "serene_glide_pro.onnx"

    private val LITE_URLS = listOf(
        "https://raw.githubusercontent.com/Purpose-arch/serenetype/main/app/src/offline/assets/models/$LITE_FILENAME",
        "https://github.com/Purpose-arch/serenetype/releases/latest/download/$LITE_FILENAME",
    )
    private val T9_PRO_URLS = listOf(
        "https://raw.githubusercontent.com/Purpose-arch/serenetype/main/app/src/offline/assets/models/$T9_PRO_FILENAME",
        "https://github.com/Purpose-arch/serenetype/releases/latest/download/$T9_PRO_FILENAME",
    )
    private val GLIDE_PRO_URLS = listOf(
        "https://raw.githubusercontent.com/Purpose-arch/serenetype/main/app/src/offline/assets/models/$GLIDE_PRO_FILENAME",
        "https://github.com/Purpose-arch/serenetype/releases/latest/download/$GLIDE_PRO_FILENAME",
    )

    private val SP_VOCAB_URLS: List<String> by lazy {
        LITE_URLS.map { it.replace(LITE_FILENAME, SP_VOCAB_FILENAME) }
    }
    private val ORT_AAR_URL: String =
        "https://" + "repo1.maven.org/maven2/com/microsoft/onnxruntime/onnxruntime-android/1.20.0/onnxruntime-android-1.20.0.aar"

    private const val MIN_LITE_BYTES = 100_000L
    private const val MIN_T9_PRO_BYTES = 500_000L
    private const val MIN_SP_VOCAB_BYTES = 50_000L
    private const val MIN_GLIDE_PRO_BYTES = 30_000L

    private val mutex = Mutex()
    private val _isActiveFlow = MutableStateFlow(false)
    val isActiveFlow: StateFlow<Boolean> = _isActiveFlow.asStateFlow()

    private val _isProActiveFlow = MutableStateFlow(false)
    val isProActiveFlow: StateFlow<Boolean> = _isProActiveFlow.asStateFlow()

    @Volatile
    var loadedModel: NeuralLanguageModel? = null
        private set

    @Volatile
    private var cachedModel: NeuralLanguageModel? = null

    @Volatile
    private var initialized = false

    private fun modelFile(context: Context, filename: String): File {
        val dir = File(context.applicationContext.filesDir, "models").apply { mkdirs() }
        return File(dir, filename)
    }

    private fun hasAsset(context: Context, filename: String): Boolean = runCatching {
        context.applicationContext.assets.list("models")?.contains(filename) == true
    }.getOrDefault(false)

    private fun ensureAssetExtracted(context: Context, filename: String, minBytes: Long): File? {
        val target = modelFile(context, filename)
        if (target.exists() && target.length() >= minBytes) return target
        if (!hasAsset(context, filename)) return null
        val tmp = File(target.parentFile, "$filename.tmp")
        return runCatching {
            context.applicationContext.assets.open("models/$filename").use { input ->
                BufferedOutputStream(tmp.outputStream(), 32 * 1024).use { output ->
                    input.copyTo(output, 32 * 1024)
                    output.flush()
                }
            }
            if (tmp.length() < minBytes) {
                tmp.delete()
                return@runCatching null
            }
            if (target.exists()) target.delete()
            if (!tmp.renameTo(target)) {
                tmp.copyTo(target, overwrite = true)
                tmp.delete()
            }
            target
        }.onFailure { tmp.delete() }.getOrNull()
    }

    fun isDownloaded(context: Context): Boolean {
        if (BuildConfig.HAS_BUNDLED_PRO_NEURAL_MODELS) return true
        val t9 = modelFile(context, T9_PRO_FILENAME)
        val vocab = modelFile(context, SP_VOCAB_FILENAME)
        val glide = modelFile(context, GLIDE_PRO_FILENAME)
        if (t9.exists() && t9.length() >= MIN_T9_PRO_BYTES &&
            vocab.exists() && vocab.length() >= MIN_SP_VOCAB_BYTES &&
            glide.exists() && glide.length() >= MIN_GLIDE_PRO_BYTES &&
            OnnxRuntimeDynamicLoader.isInstalled(context)
        ) {
            return true
        }
        if (BuildConfig.HAS_BUNDLED_NEURAL_MODEL) {
            // In online flavor, Lite is bundled by default; isDownloaded indicates whether Pro pack is also installed
            return false
        }
        val lite = modelFile(context, LITE_FILENAME)
        return (lite.exists() && lite.length() >= MIN_LITE_BYTES) || hasAsset(context, LITE_FILENAME)
    }

    suspend fun ensureLoaded(context: Context, enabled: Boolean = true) = withContext(Dispatchers.IO) {
        if (!enabled) {
            loadedModel = null
            NeuralOnnxEngine.unloadAll()
            _isActiveFlow.value = false
            _isProActiveFlow.value = false
            initialized = true
            return@withContext
        }
        if (initialized && (loadedModel != null || NeuralOnnxEngine.isT9ProLoaded)) return@withContext
        mutex.withLock {
            val appCtx = context.applicationContext

            // 1. Load lightweight SNLM v2 (bundled in all flavors, fallback downloadable)
            val localLite = modelFile(appCtx, LITE_FILENAME)
            val liteModel = cachedModel ?: runCatching {
                when {
                    localLite.exists() && localLite.length() >= MIN_LITE_BYTES ->
                        NeuralLanguageModel.loadFromFile(localLite)
                    hasAsset(appCtx, LITE_FILENAME) ->
                        appCtx.assets.open("models/$LITE_FILENAME").use { NeuralLanguageModel.loadFromStream(it) }
                    else -> null
                }
            }.getOrNull()?.also { cachedModel = it }
            loadedModel = liteModel

            // 2. Load Pro ONNX models (bundled in offlineLite/offlineFull, downloadable in online)
            val t9File = ensureAssetExtracted(appCtx, T9_PRO_FILENAME, MIN_T9_PRO_BYTES)
                ?: modelFile(appCtx, T9_PRO_FILENAME).takeIf { it.exists() && it.length() >= MIN_T9_PRO_BYTES }
            val vocabFile = ensureAssetExtracted(appCtx, SP_VOCAB_FILENAME, MIN_SP_VOCAB_BYTES)
                ?: modelFile(appCtx, SP_VOCAB_FILENAME).takeIf { it.exists() && it.length() >= MIN_SP_VOCAB_BYTES }
            val glideFile = ensureAssetExtracted(appCtx, GLIDE_PRO_FILENAME, MIN_GLIDE_PRO_BYTES)
                ?: modelFile(appCtx, GLIDE_PRO_FILENAME).takeIf { it.exists() && it.length() >= MIN_GLIDE_PRO_BYTES }

            val ortReady = if ((t9File != null && vocabFile != null) || glideFile != null) {
                OnnxRuntimeDynamicLoader.ensureLoaded(appCtx)
            } else false
            val t9Ok = if (ortReady && t9File != null && vocabFile != null) NeuralOnnxEngine.loadT9Pro(t9File, vocabFile) else false
            val glideOk = if (ortReady && glideFile != null) NeuralOnnxEngine.loadGlidePro(glideFile) else false

            _isProActiveFlow.value = t9Ok || glideOk
            _isActiveFlow.value = liteModel != null || t9Ok || glideOk
            initialized = true
        }
    }

    suspend fun setEnabled(context: Context, enabled: Boolean) = withContext(Dispatchers.IO) {
        initialized = false
        ensureLoaded(context, enabled)
    }

    private fun openWithRedirects(initialUrl: String): HttpURLConnection {
        var current = initialUrl
        for (hop in 0 until 8) {
            val conn = (URL(current).openConnection() as HttpURLConnection).apply {
                connectTimeout = 20_000
                readTimeout = 120_000
                instanceFollowRedirects = false
                setRequestProperty("User-Agent", "SereneType-Android/${BuildConfig.VERSION_NAME}")
                setRequestProperty("Accept", "*/*")
            }
            val code = try {
                conn.connect()
                conn.responseCode
            } catch (t: Throwable) {
                conn.disconnect()
                throw t
            }
            if (code in 300..399) {
                val loc = conn.getHeaderField("Location")
                conn.disconnect()
                if (loc.isNullOrBlank()) throw IllegalStateException("Empty redirect")
                current = URL(URL(current), loc).toString()
            } else {
                return conn
            }
        }
        throw IllegalStateException("Too many redirects")
    }

    private suspend fun downloadSingleFile(
        urls: List<String>,
        target: File,
        minBytes: Long,
        progressBase: Float,
        progressSpan: Float,
        onProgress: (Float?) -> Unit,
    ): Boolean {
        if (target.exists() && target.length() >= minBytes) return true
        val tmp = File(target.parentFile, "${target.name}.tmp")
        for (url in urls) {
            val ok = runCatching {
                val conn = openWithRedirects(url)
                try {
                    if (conn.responseCode !in 200..299) return@runCatching false
                    val totalBytes = conn.contentLengthLong
                    var downloaded = 0L
                    var lastReport = 0L
                    BufferedInputStream(conn.inputStream, 32 * 1024).use { input ->
                        BufferedOutputStream(tmp.outputStream(), 32 * 1024).use { output ->
                            val buf = ByteArray(32 * 1024)
                            while (true) {
                                val read = input.read(buf)
                                if (read == -1) break
                                output.write(buf, 0, read)
                                downloaded += read
                                if (totalBytes > 0L && downloaded - lastReport >= 32 * 1024) {
                                    lastReport = downloaded
                                    val frac = (downloaded.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
                                    val pct = (progressBase + frac * progressSpan).coerceIn(0f, 1f)
                                    withContext(Dispatchers.Main) { onProgress(pct) }
                                }
                            }
                            output.flush()
                        }
                    }
                    if (tmp.length() < minBytes) {
                        tmp.delete()
                        return@runCatching false
                    }
                    if (target.exists()) target.delete()
                    if (!tmp.renameTo(target)) {
                        tmp.copyTo(target, overwrite = true)
                        tmp.delete()
                    }
                    true
                } finally {
                    conn.disconnect()
                }
            }.onFailure { t ->
                if (t is CancellationException) throw t
                tmp.delete()
            }.getOrDefault(false)
            if (ok) return true
        }
        return false
    }

    suspend fun downloadNeuralModel(
        context: Context,
        onProgress: (Float?) -> Unit = {},
    ): Boolean = withContext(Dispatchers.IO) {
        if (BuildConfig.IS_OFFLINE_BUILD) return@withContext false
        val appCtx = context.applicationContext
        return@withContext mutex.withLock {
            withContext(Dispatchers.Main) { onProgress(0f) }

            // Ensure Lite SNLM v2 is present if missing
            val liteTarget = modelFile(appCtx, LITE_FILENAME)
            val liteOk = if (hasAsset(appCtx, LITE_FILENAME)) {
                true
            } else if (liteTarget.exists() && liteTarget.length() >= MIN_LITE_BYTES) {
                true
            } else {
                downloadSingleFile(LITE_URLS, liteTarget, MIN_LITE_BYTES, 0f, 0.85f, onProgress)
            }

            if (liteOk && liteTarget.exists() && liteTarget.length() >= MIN_LITE_BYTES && cachedModel == null) {
                cachedModel = NeuralLanguageModel.loadFromFile(liteTarget)
                loadedModel = cachedModel
            }

            // Download Pro ONNX Runtime (.so) + SereneLM-Next + Glide Pro in online builds
            val t9Target = modelFile(appCtx, T9_PRO_FILENAME)
            val vocabTarget = modelFile(appCtx, SP_VOCAB_FILENAME)
            val glideTarget = modelFile(appCtx, GLIDE_PRO_FILENAME)
            val ortDownloaded = OnnxRuntimeDynamicLoader.ensureDownloaded(appCtx, ORT_AAR_URL) { frac ->
                onProgress((0.08f + frac * 0.16f).coerceIn(0f, 1f))
            }
            val ortLoaded = if (ortDownloaded) OnnxRuntimeDynamicLoader.ensureLoaded(appCtx) else false
            val t9Downloaded = downloadSingleFile(T9_PRO_URLS, t9Target, MIN_T9_PRO_BYTES, 0.24f, 0.58f, onProgress)
            val vocabDownloaded = downloadSingleFile(SP_VOCAB_URLS, vocabTarget, MIN_SP_VOCAB_BYTES, 0.82f, 0.06f, onProgress)
            val glideDownloaded = downloadSingleFile(GLIDE_PRO_URLS, glideTarget, MIN_GLIDE_PRO_BYTES, 0.88f, 0.12f, onProgress)
            val t9Loaded = if (ortLoaded && t9Downloaded && vocabDownloaded) NeuralOnnxEngine.loadT9Pro(t9Target, vocabTarget) else false
            val glideLoaded = if (ortLoaded && glideDownloaded) NeuralOnnxEngine.loadGlidePro(glideTarget) else false

            val proOk = t9Loaded || glideLoaded
            val anyOk = loadedModel != null || proOk
            _isProActiveFlow.value = proOk
            _isActiveFlow.value = anyOk
            initialized = true
            if (proOk) {
                withContext(Dispatchers.Main) { onProgress(1f) }
            }
            proOk
        }
    }

    suspend fun deleteNeuralModel(context: Context) = withContext(Dispatchers.IO) {
        mutex.withLock {
            val appCtx = context.applicationContext
            if (!BuildConfig.HAS_BUNDLED_PRO_NEURAL_MODELS) {
                modelFile(appCtx, T9_PRO_FILENAME).delete()
                modelFile(appCtx, SP_VOCAB_FILENAME).delete()
                modelFile(appCtx, GLIDE_PRO_FILENAME).delete()
                NeuralOnnxEngine.unloadAll()
                OnnxRuntimeDynamicLoader.deleteNativeLibs(appCtx)
            }
            if (!BuildConfig.HAS_BUNDLED_NEURAL_MODEL) {
                modelFile(appCtx, LITE_FILENAME).delete()
                cachedModel = null
                loadedModel = null
            }
            _isProActiveFlow.value = NeuralOnnxEngine.isT9ProLoaded || NeuralOnnxEngine.isGlideProLoaded
            _isActiveFlow.value = loadedModel != null || _isProActiveFlow.value
            initialized = false
        }
    }
}
