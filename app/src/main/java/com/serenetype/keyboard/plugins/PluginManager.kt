package com.serenetype.keyboard.plugins

import android.content.Context
import com.serenetype.keyboard.BuildConfig
import com.serenetype.keyboard.data.HttpDownloadClient
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.io.File
import java.util.concurrent.ConcurrentHashMap

class PluginManager private constructor(context: Context) {

    private val appContext: Context = context.applicationContext
    private val deContext: Context = appContext.createDeviceProtectedStorageContext()
    private val pluginsRootDir: File = File(deContext.filesDir, "plugins").apply { mkdirs() }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val activeJobs = ConcurrentHashMap<String, Job>()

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
            "offline_full", "standard" -> desc.bundledInOfflineFull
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
        if (BuildConfig.BUILD_TIER == "offline_full" || BuildConfig.BUILD_TIER == "standard") return true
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
                            currentCoroutineContext().ensureActive()
                            val remote = if (lang == "zh") "zh_cn" else lang
                            val langUrl = "https://raw.githubusercontent.com/hermitdave/FrequencyWords/master/content/2018/$remote/${remote}_50k.txt"
                            val destExt = File(dictDir, "${lang}_ext.txt")
                            val ok = try {
                                downloadFile(langUrl, destExt, 650_000L, isCancelled = { !coroutineContext.isActive }) { p ->
                                    val overall = (idx + p) / total.toFloat()
                                    updateState(pluginId) { it.copy(progress = overall.coerceIn(0f, 0.98f)) }
                                }
                                true
                            } catch (ce: CancellationException) {
                                throw ce
                            } catch (_: Exception) {
                                false
                            }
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
                        downloadFile(desc.downloadUrl, outFile, desc.estimatedSizeBytes, isCancelled = { !coroutineContext.isActive }) { progress ->
                            updateState(pluginId) { it.copy(progress = progress) }
                        }
                        updateState(pluginId) { it.copy(status = PluginStatus.VERIFYING, progress = 1f) }
                    }
                    else -> {
                        downloadFile(desc.downloadUrl, tmpZip, desc.estimatedSizeBytes, isCancelled = { !coroutineContext.isActive }) { progress ->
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
            } catch (ce: CancellationException) {
                targetDir.deleteRecursively()
                throw ce
            } catch (e: Exception) {
                targetDir.deleteRecursively()
                updateState(pluginId) {
                    it.copy(
                        status = PluginStatus.ERROR,
                        progress = 0f,
                        errorMessage = e.message ?: "Install failed"
                    )
                }
            } finally {
                tmpZip.delete()
                activeJobs.remove(pluginId)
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
        isCancelled: () -> Boolean,
        onProgress: (Float) -> Unit
    ) {
        val ok = HttpDownloadClient.downloadToFile(
            url = urlStr,
            target = dest,
            minBytes = 1L,
            connectTimeoutMs = 15_000,
            readTimeoutMs = 30_000,
            bufferSize = 16 * 1024,
            fallbackExpectedBytes = fallbackExpectedBytes.coerceAtLeast(1L),
            isCancelled = isCancelled,
            onProgress = { p -> if (p != null) onProgress(p.coerceIn(0f, 0.99f)) },
        )
        if (!ok) throw IllegalStateException("Download failed for $urlStr")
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
