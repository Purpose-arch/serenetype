package com.serenetype.keyboard.plugins

import android.content.Context
import com.serenetype.keyboard.BuildConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL

class PluginManager private constructor(context: Context) {

    private val appContext: Context = context.applicationContext
    private val deContext: Context = appContext.createDeviceProtectedStorageContext()
    private val pluginsRootDir: File = File(deContext.filesDir, "plugins").apply { mkdirs() }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val activeJobs = HashMap<String, Job>()

    private val _states = MutableStateFlow<Map<String, PluginState>>(buildInitialStates())
    val states: StateFlow<Map<String, PluginState>> = _states.asStateFlow()

    companion object {
        @Volatile
        private var instance: PluginManager? = null

        fun getInstance(context: Context): PluginManager {
            return instance ?: synchronized(this) {
                instance ?: PluginManager(context).also { instance = it }
            }
        }
    }

    private fun buildInitialStates(): Map<String, PluginState> {
        return PluginCatalog.all.associate { desc ->
            val status = resolveInitialStatus(desc)
            val dir = pluginDir(desc.id)
            val size = if (status == PluginStatus.INSTALLED) computeDirSize(dir) else 0L
            desc.id to PluginState(desc, status, progress = if (status == PluginStatus.INSTALLED || status == PluginStatus.BUNDLED) 1f else 0f, installedSizeBytes = size)
        }
    }

    private fun resolveInitialStatus(desc: PluginDescriptor): PluginStatus {
        val isBundled = when (BuildConfig.BUILD_TIER) {
            "offline_full" -> desc.bundledInOfflineFull
            "offline_lite" -> desc.bundledInOfflineLite
            "foss" -> desc.type == PluginType.GLIDE_ENGINE && BuildConfig.HAS_BUNDLED_GLIDE
            else -> false
        }
        if (isBundled) return PluginStatus.BUNDLED
        val marker = File(pluginDir(desc.id), ".installed.json")
        return if (marker.exists()) PluginStatus.INSTALLED else PluginStatus.NOT_INSTALLED
    }

    fun isGlideAvailable(): Boolean {
        if (BuildConfig.HAS_BUNDLED_GLIDE) return true
        val st = _states.value["glide_engine"]?.status
        return st == PluginStatus.INSTALLED || st == PluginStatus.BUNDLED
    }

    fun isLanguagePackAvailable(langCode: String): Boolean {
        if (langCode in setOf("en", "ru", "uk")) return true
        if (BuildConfig.BUILD_TIER == "offline_full") return true
        return _states.value.values.any { state ->
            state.descriptor.type == PluginType.LANG_PACK &&
                (state.status == PluginStatus.INSTALLED || state.status == PluginStatus.BUNDLED) &&
                langCode in state.descriptor.languageCodes
        }
    }

    fun pluginDir(pluginId: String): File = File(pluginsRootDir, pluginId)

    fun installPlugin(pluginId: String) {
        if (BuildConfig.IS_OFFLINE_BUILD) return
        val desc = PluginCatalog.byId(pluginId) ?: return
        val cur = _states.value[pluginId]?.status
        if (cur == PluginStatus.DOWNLOADING || cur == PluginStatus.VERIFYING || cur == PluginStatus.BUNDLED) return

        activeJobs[pluginId]?.cancel()
        activeJobs[pluginId] = scope.launch {
            updateState(pluginId) {
                it.copy(status = PluginStatus.DOWNLOADING, progress = 0f, errorMessage = null)
            }
            val tmpZip = File(pluginsRootDir, "${pluginId}.stpack.tmp")
            val targetDir = pluginDir(pluginId)
            try {
                if (targetDir.exists()) targetDir.deleteRecursively()
                targetDir.mkdirs()

                when {
                    desc.type == PluginType.LANG_PACK && desc.languageCodes.isNotEmpty() -> {
                        val dictDir = File(deContext.filesDir, "dicts").apply { mkdirs() }
                        val total = desc.languageCodes.size.coerceAtLeast(1)
                        var downloadedAny = false
                        desc.languageCodes.forEachIndexed { idx, lang ->
                            val remote = if (lang == "zh") "zh_cn" else lang
                            val langUrl = "https://raw.githubusercontent.com/hermitdave/FrequencyWords/master/content/2018/$remote/${remote}_50k.txt"
                            val destExt = File(dictDir, "${lang}_ext.txt")
                            val ok = runCatching {
                                downloadFile(langUrl, destExt, 650_000L) { p ->
                                    val overall = (idx + p) / total.toFloat()
                                    updateState(pluginId) { it.copy(progress = overall.coerceIn(0f, 0.98f)) }
                                }
                            }.isSuccess
                            if (ok && destExt.exists() && destExt.length() > 100L) {
                                downloadedAny = true
                                destExt.copyTo(File(targetDir, "${lang}_ext.txt"), overwrite = true)
                            }
                        }
                        if (!downloadedAny) {
                            throw IllegalStateException("No dictionaries available for $pluginId")
                        }
                        updateState(pluginId) { it.copy(status = PluginStatus.VERIFYING, progress = 1f) }
                    }
                    !desc.downloadUrl.endsWith(".zip", ignoreCase = true) -> {
                        val outFile = File(targetDir, "glide_lexicon.txt")
                        downloadFile(desc.downloadUrl, outFile, desc.estimatedSizeBytes) { progress ->
                            updateState(pluginId) { it.copy(progress = progress) }
                        }
                        updateState(pluginId) { it.copy(status = PluginStatus.VERIFYING, progress = 1f) }
                    }
                    else -> {
                        downloadFile(desc.downloadUrl, tmpZip, desc.estimatedSizeBytes) { progress ->
                            updateState(pluginId) { it.copy(progress = progress) }
                        }
                        updateState(pluginId) { it.copy(status = PluginStatus.VERIFYING, progress = 1f) }
                        if (!PluginVerifier.verifySha256(tmpZip, desc.sha256)) {
                            throw SecurityException("SHA-256 verification failed for $pluginId")
                        }
                        PluginVerifier.extractZipSafely(tmpZip, targetDir)
                    }
                }
                val marker = JSONObject().apply {
                    put("id", desc.id)
                    put("version", desc.version)
                    put("installedAt", System.currentTimeMillis())
                }
                File(targetDir, ".installed.json").writeText(marker.toString())
                val installedBytes = computeDirSize(targetDir)
                updateState(pluginId) {
                    it.copy(
                        status = PluginStatus.INSTALLED,
                        progress = 1f,
                        installedSizeBytes = installedBytes,
                        errorMessage = null
                    )
                }
            } catch (t: Throwable) {
                targetDir.deleteRecursively()
                updateState(pluginId) {
                    it.copy(
                        status = PluginStatus.ERROR,
                        progress = 0f,
                        errorMessage = t.message ?: "Install failed"
                    )
                }
            } finally {
                tmpZip.delete()
            }
        }
    }

    fun uninstallPlugin(pluginId: String) {
        activeJobs[pluginId]?.cancel()
        val desc = PluginCatalog.byId(pluginId) ?: return
        if (resolveInitialStatus(desc) == PluginStatus.BUNDLED) return
        pluginDir(pluginId).deleteRecursively()
        updateState(pluginId) {
            it.copy(status = PluginStatus.NOT_INSTALLED, progress = 0f, installedSizeBytes = 0L, errorMessage = null)
        }
    }

    private fun downloadFile(
        urlStr: String,
        dest: File,
        fallbackExpectedBytes: Long,
        onProgress: (Float) -> Unit
    ) {
        val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
            connectTimeout = 15_000
            readTimeout = 30_000
            instanceFollowRedirects = true
        }
        try {
            val code = conn.responseCode
            if (code !in 200..299) {
                throw IllegalStateException("HTTP $code")
            }
            val total = conn.contentLengthLong.takeIf { it > 0L } ?: fallbackExpectedBytes.coerceAtLeast(1L)
            val buf = ByteArray(16 * 1024)
            var downloaded = 0L
            conn.inputStream.use { input ->
                BufferedOutputStream(FileOutputStream(dest), buf.size).use { out ->
                    while (true) {
                        val read = input.read(buf)
                        if (read <= 0) break
                        out.write(buf, 0, read)
                        downloaded += read
                        onProgress((downloaded.toFloat() / total.toFloat()).coerceIn(0f, 0.99f))
                    }
                }
            }
        } finally {
            conn.disconnect()
        }
    }

    private fun updateState(pluginId: String, transform: (PluginState) -> PluginState) {
        _states.update { current ->
            val prev = current[pluginId] ?: return@update current
            current + (pluginId to transform(prev))
        }
    }

    private fun computeDirSize(dir: File): Long {
        if (!dir.exists()) return 0L
        return dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
    }
}
