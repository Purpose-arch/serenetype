package com.serenetype.keyboard.data
import com.serenetype.keyboard.nlp.*
import com.serenetype.keyboard.gesture.*

import android.content.Context
import com.serenetype.keyboard.BuildConfig
import android.net.Uri
import android.os.UserManager
import com.serenetype.keyboard.gesture.GlideDecoder
import com.serenetype.keyboard.gesture.GlidePoint
import com.serenetype.keyboard.gesture.KeyGeometry
import com.serenetype.keyboard.gesture.WordCorpusProvider
import com.serenetype.keyboard.nlp.BinaryDict
import com.serenetype.keyboard.nlp.GrammarContextScorer
import com.serenetype.keyboard.nlp.MorphologyEngine
import com.serenetype.keyboard.nlp.NeuralContextEngine
import com.serenetype.keyboard.nlp.NeuralOnnxEngine
import com.serenetype.keyboard.nlp.PhraseBeamDecoder
import com.serenetype.keyboard.nlp.PinyinEngine
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs
import kotlin.math.ln
import kotlin.math.pow


internal fun DictionaryEngine.getOrLoadBinaryDict(lang: String): BinaryDict? {
    binaryDicts[lang]?.let { return it }
    if (lang !in DictionaryTables.SUPPORTED_LANGS) return null
    val sdictFile = File(downloadedDir, "${lang}_v6.sdict")
    if (sdictFile.exists()) {
        val opened = BinaryDict.open(sdictFile)
        if (opened != null) {
            opened.warmUp()
            binaryDicts[lang] = opened
            return opened
        }
    }
    ensureLanguageLoadedAsync(lang)
    return binaryDicts[lang]
}

internal fun DictionaryEngine.ensureBinaryDict(lang: String, forceRebuild: Boolean) {
    File(downloadedDir, "${lang}_v3.sdict").delete()
    File(downloadedDir, "${lang}_v4.sdict").delete()
    File(downloadedDir, "${lang}_v5.sdict").delete()
    val sdictFile = File(downloadedDir, "${lang}_v6.sdict")
    val extFile = File(downloadedDir, "${lang}_ext.txt")
    val needsBuild = forceRebuild ||
        !sdictFile.exists() ||
        (extFile.exists() && extFile.lastModified() > sdictFile.lastModified())

    if (needsBuild) {
        val map = HashMap<String, Int>(8192)
        runCatching {
            context.assets.open("dict/${lang}_base.txt").bufferedReader().useLines { lines ->
                var wordIdx = 0
                lines.forEach { line ->
                    var start = -1
                    for (i in 0..line.length) {
                        val isSpace = i == line.length || line[i].isWhitespace()
                        if (!isSpace && start == -1) {
                            start = i
                        } else if (isSpace && start != -1) {
                            val w = line.substring(start, i).lowercase()
                            start = -1
                            val minLen = if (lang == "zh") 1 else 2
                            if (w.length >= minLen && !map.containsKey(w)) {
                                val rank = (22000.0 / (1.0 + kotlin.math.ln(1.0 + wordIdx * 0.08))).toInt().coerceAtLeast(25)
                                map[w] = rank
                                wordIdx++
                            }
                        }
                    }
                }
            }
        }
        val hasBundledExt = BuildConfig.IS_OFFLINE_BUILD &&
            (runCatching { context.assets.list("dict")?.contains("${lang}_ext.txt") == true }.getOrDefault(false))
        if ((extFile.exists() || hasBundledExt) && lang !in disabledExtendedLangs) {
            runCatching {
                val reader = if (extFile.exists()) {
                    extFile.bufferedReader()
                } else {
                    context.assets.open("dict/${lang}_ext.txt").bufferedReader()
                }
                reader.useLines { lines ->
                    var count = 0
                    var fallbackFreq = 18000
                    for (line in lines) {
                        if (count >= DictionaryTables.MAX_EXT_WORDS) break
                        val trimmed = line.trim()
                        if (trimmed.isEmpty()) continue
                        val sepIdx = trimmed.indexOfFirst { it == '\t' || it == ' ' }
                        val w = (if (sepIdx > 0) trimmed.substring(0, sepIdx) else trimmed).lowercase()
                        val minLen = if (lang == "zh") 1 else 2
                        if (w.length < minLen || w.length > 28 || w.any { !DictionaryTables.isWordChar(it) }) continue
                        val rawFreq = if (sepIdx > 0) {
                            trimmed.substring(sepIdx + 1).trim().toLongOrNull() ?: 0L
                        } else 0L
                        val scaledFreq = if (rawFreq > 0L) {
                            ((rawFreq + 1).toDouble().pow(0.42) * 35.0).toInt().coerceIn(10, 65000)
                        } else {
                            fallbackFreq.coerceAtLeast(10).also { if (fallbackFreq > 10) fallbackFreq-- }
                        }
                        val prev = map[w]
                        if (prev == null || scaledFreq > prev) {
                            map[w] = scaledFreq
                        }
                        count++
                    }
                }
            }
        }
        if (map.isNotEmpty()) {
            BinaryDict.buildFromWordFreqs(map, sdictFile)
        }
    }

    var opened = if (sdictFile.exists()) BinaryDict.open(sdictFile) else null
    if (opened == null && !needsBuild) {
        sdictFile.delete()
        ensureBinaryDict(lang, forceRebuild = true)
        return
    }
    if (opened != null) {
        opened.warmUp()
        binaryDicts[lang] = opened
    }
}

fun DictionaryEngine.hasExtendedDict(lang: String): Boolean = BuildConfig.IS_OFFLINE_BUILD || File(downloadedDir, "${lang}_ext.txt").exists()

fun DictionaryEngine.getDownloadedExtendedLangs(): List<String> = DictionaryTables.SUPPORTED_LANGS.filter { hasExtendedDict(it) }

fun DictionaryEngine.syncDisabledExtendedLangs(disabled: Set<String>) {
    disabledExtendedLangs.clear()
    disabledExtendedLangs.addAll(disabled)
}

suspend fun DictionaryEngine.setExtendedDictEnabled(lang: String, enabled: Boolean) = withContext(Dispatchers.IO) {
    if (enabled) {
        disabledExtendedLangs.remove(lang)
    } else {
        disabledExtendedLangs.add(lang)
    }
    loadMutex.withLock {
        ensureBinaryDict(lang, forceRebuild = true)
    }
}

suspend fun DictionaryEngine.deleteExtendedDictionary(lang: String) = withContext(Dispatchers.IO) {
    if (BuildConfig.IS_OFFLINE_BUILD) return@withContext
    disabledExtendedLangs.remove(lang)
    val extFile = File(downloadedDir, "${lang}_ext.txt")
    if (extFile.exists()) extFile.delete()
    loadMutex.withLock {
        ensureBinaryDict(lang, forceRebuild = true)
    }
}

internal fun DictionaryEngine.openWithRedirects(initialUrl: String): HttpURLConnection {
    var current = initialUrl
    for (hop in 0 until 8) {
        val conn = (URL(current).openConnection() as HttpURLConnection).apply {
            connectTimeout = 20_000
            readTimeout = 60_000
            instanceFollowRedirects = false
            setRequestProperty("User-Agent", "SereneType-Android/1.2.5")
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

suspend fun DictionaryEngine.downloadExtendedDictionary(
    lang: String,
    onProgress: (Float?) -> Unit = {}
): Boolean = withContext(Dispatchers.IO) {
    if (BuildConfig.IS_OFFLINE_BUILD) return@withContext false
    val remoteCode = if (lang == "zh") "zh_cn" else lang
    val urls = if (lang in DictionaryTables.SUPPORTED_LANGS || lang in KeyboardLayouts.languages) {
        listOf(
            "https://raw.githubusercontent.com/hermitdave/FrequencyWords/master/content/2018/$remoteCode/${remoteCode}_full.txt",
            "https://raw.githubusercontent.com/hermitdave/FrequencyWords/master/content/2018/$remoteCode/${remoteCode}_50k.txt"
        )
    } else {
        return@withContext false
    }

    for (url in urls) {
        val ok = runCatching {
            val conn = openWithRedirects(url)
            val extFile = File(downloadedDir, "${lang}_ext.txt")
            val tmpFile = File(downloadedDir, "${lang}_ext.tmp")
            var linesWritten = 0
            try {
                if (conn.responseCode !in 200..299) {
                    return@runCatching false
                }
                withContext(Dispatchers.Main) { onProgress(0f) }
                conn.inputStream.bufferedReader().use { reader ->
                    tmpFile.bufferedWriter().use { writer ->
                        while (linesWritten < DictionaryTables.MAX_EXT_WORDS) {
                            val line = reader.readLine() ?: break
                            if (line.isNotBlank()) {
                                writer.write(line)
                                writer.newLine()
                                linesWritten++
                                if (linesWritten % 3000 == 0) {
                                    val p = (linesWritten.toFloat() / DictionaryTables.MAX_EXT_WORDS.toFloat()).coerceIn(0f, 0.92f)
                                    withContext(Dispatchers.Main) { onProgress(p) }
                                }
                            }
                        }
                    }
                }
            } finally {
                conn.disconnect()
            }
            if (linesWritten < 500) {
                tmpFile.delete()
                return@runCatching false
            }
            if (extFile.exists()) extFile.delete()
            if (!tmpFile.renameTo(extFile)) {
                tmpFile.delete()
                return@runCatching false
            }
            disabledExtendedLangs.remove(lang)
            loadMutex.withLock {
                ensureBinaryDict(lang, forceRebuild = true)
            }
            withContext(Dispatchers.Main) { onProgress(1f) }
            true
        }.getOrElse { t ->
            if (t is CancellationException) throw t
            false
        }
        if (ok) return@withContext true
    }
    false
}

suspend fun DictionaryEngine.importDictionaryFromUri(uri: Uri, lang: String): Boolean = withContext(Dispatchers.IO) {
    if (lang !in DictionaryTables.SUPPORTED_LANGS) return@withContext false
    val target = File(downloadedDir, "${lang}_ext.txt")
    val tmp = File(downloadedDir, "${lang}_ext.txt.tmp")
    val ok = runCatching {
        context.contentResolver.openInputStream(uri)?.use { input ->
            tmp.outputStream().use { output -> input.copyTo(output, 64 * 1024) }
        } ?: return@withContext false
        if (!tmp.exists() || tmp.length() < 16L) {
            tmp.delete()
            return@withContext false
        }
        if (target.exists()) target.delete()
        if (!tmp.renameTo(target)) {
            tmp.delete()
            return@withContext false
        }
        disabledExtendedLangs.remove(lang)
        ensureBinaryDict(lang, forceRebuild = true)
        true
    }.getOrElse {
        tmp.delete()
        false
    }
    ok
}
