package com.serenetype.keyboard.data

import android.content.Context
import com.serenetype.keyboard.BuildConfig
import com.serenetype.keyboard.nlp.NeuralLanguageModel
import com.serenetype.keyboard.nlp.NeuralOnnxEngine
import com.serenetype.keyboard.nlp.OnnxRuntimeDynamicLoader
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.BufferedOutputStream
import java.io.File

object NeuralModelManager {
    private const val LITE_FILENAME = "serene_neural_v2.bin"
    private const val T9_PRO_FILENAME = "serene_lm_next_int8.onnx"
    private const val SP_VOCAB_FILENAME = "serene_sp.vocab"
    private const val GLIDE_PRO_FILENAME = "serene_glide_pro.onnx"

    private val LITE_URLS = listOf(
        "https://raw.githubusercontent.com/Purpose-arch/serenetype/main/app/src/offlineModels/assets/models/$LITE_FILENAME",
        "https://github.com/Purpose-arch/serenetype/releases/latest/download/$LITE_FILENAME",
    )
    private val T9_PRO_URLS = listOf(
        "https://raw.githubusercontent.com/Purpose-arch/serenetype/main/app/src/offlineModels/assets/models/$T9_PRO_FILENAME",
        "https://github.com/Purpose-arch/serenetype/releases/latest/download/$T9_PRO_FILENAME",
    )
    private val GLIDE_PRO_URLS = listOf(
        "https://raw.githubusercontent.com/Purpose-arch/serenetype/main/app/src/offlineModels/assets/models/$GLIDE_PRO_FILENAME",
        "https://github.com/Purpose-arch/serenetype/releases/latest/download/$GLIDE_PRO_FILENAME",
    )

    private val SP_VOCAB_URLS: List<String> by lazy {
        LITE_URLS.map { it.replace(LITE_FILENAME, SP_VOCAB_FILENAME) }
    }
    private val ORT_AAR_URL: String =
        "https://repo1.maven.org/maven2/com/microsoft/onnxruntime/onnxruntime-android/1.20.0/onnxruntime-android-1.20.0.aar"

    private const val MIN_LITE_BYTES = 100_000L
    private const val MIN_T9_PRO_BYTES = 500_000L
    private const val MIN_SP_VOCAB_BYTES = 50_000L
    private const val MIN_GLIDE_PRO_BYTES = 30_000L

    private const val LITE_SHA256 = "fabbae14263ea15f24a72942bc3e1c2d3ba80aa11994d9e2b384f7197b79ab83"
    private const val T9_PRO_SHA256 = "7aaf84f535fe3e3e18ed39a52f2d6623a7120f839ca086c9b5cc2b7d0cbc8c8b"
    private const val SP_VOCAB_SHA256 = "57beb22fb7ca6387e5c47e43cad6ad1a7db1f5b20d524acdefa98c6265bb1b7c"
    private const val GLIDE_PRO_SHA256 = "36ca6732cd966be14036074cb9e20d710b18a436e28b848d1fcad4349ac56816"
    private const val ORT_AAR_SHA256 = "07a8f71ef890afed8c6087a56220e6d558a492804276ee2dd7cb7f6262242027"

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

    private fun stampFile(context: Context, filename: String): File {
        val dir = File(context.applicationContext.filesDir, "models").apply { mkdirs() }
        return File(dir, "$filename.sha256")
    }

    private fun sha256Of(file: File): String? = runCatching {
        HttpDownloadClient.computeSha256(file)
    }.getOrNull()

    private fun isUpToDate(
        context: Context,
        filename: String,
        target: File,
        minBytes: Long,
        expectedSha256: String,
    ): Boolean {
        if (!target.exists() || target.length() < minBytes) return false
        val stamp = stampFile(context, filename)
        if (stamp.exists() && runCatching { stamp.readText().trim() }.getOrNull().equals(expectedSha256, ignoreCase = true)) {
            return true
        }
        val actual = sha256Of(target) ?: return false
        if (actual.equals(expectedSha256, ignoreCase = true)) {
            runCatching { stamp.writeText(expectedSha256) }
            return true
        }
        return false
    }

    private fun deleteStaleVocabIndex(target: File) {
        if (target.name == SP_VOCAB_FILENAME) {
            File(target.parentFile, "${target.name}.idx").delete()
        }
    }

    private fun hasAsset(context: Context, filename: String): Boolean = runCatching {
        context.applicationContext.assets.list("models")?.contains(filename) == true
    }.getOrDefault(false)

    private fun ensureAssetExtracted(
        context: Context,
        filename: String,
        minBytes: Long,
        expectedSha256: String,
    ): File? {
        val target = modelFile(context, filename)
        if (isUpToDate(context, filename, target, minBytes, expectedSha256)) return target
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
            deleteStaleVocabIndex(target)
            runCatching { stampFile(context, filename).writeText(expectedSha256) }
            target
        }.onFailure { tmp.delete() }.getOrNull()
    }

    fun isDownloaded(context: Context): Boolean {
        if (BuildConfig.HAS_BUNDLED_PRO_NEURAL_MODELS) return true
        val t9 = modelFile(context, T9_PRO_FILENAME)
        val vocab = modelFile(context, SP_VOCAB_FILENAME)
        val glide = modelFile(context, GLIDE_PRO_FILENAME)
        if (isUpToDate(context, T9_PRO_FILENAME, t9, MIN_T9_PRO_BYTES, T9_PRO_SHA256) &&
            isUpToDate(context, SP_VOCAB_FILENAME, vocab, MIN_SP_VOCAB_BYTES, SP_VOCAB_SHA256) &&
            isUpToDate(context, GLIDE_PRO_FILENAME, glide, MIN_GLIDE_PRO_BYTES, GLIDE_PRO_SHA256) &&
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
            val t9File = ensureAssetExtracted(appCtx, T9_PRO_FILENAME, MIN_T9_PRO_BYTES, T9_PRO_SHA256)
                ?: modelFile(appCtx, T9_PRO_FILENAME).takeIf { isUpToDate(appCtx, T9_PRO_FILENAME, it, MIN_T9_PRO_BYTES, T9_PRO_SHA256) }
            val vocabFile = ensureAssetExtracted(appCtx, SP_VOCAB_FILENAME, MIN_SP_VOCAB_BYTES, SP_VOCAB_SHA256)
                ?: modelFile(appCtx, SP_VOCAB_FILENAME).takeIf { isUpToDate(appCtx, SP_VOCAB_FILENAME, it, MIN_SP_VOCAB_BYTES, SP_VOCAB_SHA256) }
            val glideFile = ensureAssetExtracted(appCtx, GLIDE_PRO_FILENAME, MIN_GLIDE_PRO_BYTES, GLIDE_PRO_SHA256)
                ?: modelFile(appCtx, GLIDE_PRO_FILENAME).takeIf { isUpToDate(appCtx, GLIDE_PRO_FILENAME, it, MIN_GLIDE_PRO_BYTES, GLIDE_PRO_SHA256) }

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

    private suspend fun downloadSingleFile(
        context: Context,
        urls: List<String>,
        target: File,
        minBytes: Long,
        expectedSha256: String,
        progressBase: Float,
        progressSpan: Float,
        onProgress: (Float?) -> Unit,
    ): Boolean {
        if (isUpToDate(context, target.name, target, minBytes, expectedSha256)) return true
        val ctx = currentCoroutineContext()
        for (url in urls) {
            ctx.ensureActive()
            val ok = runCatching {
                HttpDownloadClient.downloadToFile(
                    url = url,
                    target = target,
                    minBytes = minBytes,
                    expectedSha256 = expectedSha256,
                    readTimeoutMs = 120_000,
                    bufferSize = 32 * 1024,
                    isCancelled = { !ctx.isActive },
                    onProgress = { frac ->
                        if (frac != null) {
                            val pct = (progressBase + frac * progressSpan).coerceIn(0f, 1f)
                            onProgress(pct)
                        }
                    },
                )
            }.onFailure { t ->
                if (t is CancellationException) throw t
            }.getOrDefault(false)
            if (ok) {
                deleteStaleVocabIndex(target)
                runCatching { stampFile(context, target.name).writeText(expectedSha256) }
                return true
            }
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
            } else if (isUpToDate(appCtx, LITE_FILENAME, liteTarget, MIN_LITE_BYTES, LITE_SHA256)) {
                true
            } else {
                downloadSingleFile(appCtx, LITE_URLS, liteTarget, MIN_LITE_BYTES, LITE_SHA256, 0f, 0.85f, onProgress)
            }

            if (liteOk && liteTarget.exists() && liteTarget.length() >= MIN_LITE_BYTES && cachedModel == null) {
                cachedModel = NeuralLanguageModel.loadFromFile(liteTarget)
                loadedModel = cachedModel
            }

            // Download Pro ONNX Runtime (.so) + SereneLM-Next + Glide Pro in online builds
            val t9Target = modelFile(appCtx, T9_PRO_FILENAME)
            val vocabTarget = modelFile(appCtx, SP_VOCAB_FILENAME)
            val glideTarget = modelFile(appCtx, GLIDE_PRO_FILENAME)
            val ortDownloaded = OnnxRuntimeDynamicLoader.ensureDownloaded(appCtx, ORT_AAR_URL, ORT_AAR_SHA256) { frac ->
                onProgress((0.08f + frac * 0.16f).coerceIn(0f, 1f))
            }
            val ortLoaded = if (ortDownloaded) OnnxRuntimeDynamicLoader.ensureLoaded(appCtx) else false
            val t9Downloaded = downloadSingleFile(appCtx, T9_PRO_URLS, t9Target, MIN_T9_PRO_BYTES, T9_PRO_SHA256, 0.24f, 0.58f, onProgress)
            val vocabDownloaded = downloadSingleFile(appCtx, SP_VOCAB_URLS, vocabTarget, MIN_SP_VOCAB_BYTES, SP_VOCAB_SHA256, 0.82f, 0.06f, onProgress)
            val glideDownloaded = downloadSingleFile(appCtx, GLIDE_PRO_URLS, glideTarget, MIN_GLIDE_PRO_BYTES, GLIDE_PRO_SHA256, 0.88f, 0.12f, onProgress)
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
                File(modelFile(appCtx, SP_VOCAB_FILENAME).parentFile, "$SP_VOCAB_FILENAME.idx").delete()
                modelFile(appCtx, GLIDE_PRO_FILENAME).delete()
                stampFile(appCtx, T9_PRO_FILENAME).delete()
                stampFile(appCtx, SP_VOCAB_FILENAME).delete()
                stampFile(appCtx, GLIDE_PRO_FILENAME).delete()
                NeuralOnnxEngine.unloadAll()
                OnnxRuntimeDynamicLoader.deleteNativeLibs(appCtx)
            }
            if (!BuildConfig.HAS_BUNDLED_NEURAL_MODEL) {
                modelFile(appCtx, LITE_FILENAME).delete()
                stampFile(appCtx, LITE_FILENAME).delete()
                cachedModel = null
                loadedModel = null
            }
            _isProActiveFlow.value = NeuralOnnxEngine.isT9ProLoaded || NeuralOnnxEngine.isGlideProLoaded
            _isActiveFlow.value = loadedModel != null || _isProActiveFlow.value
            initialized = false
        }
    }
}
