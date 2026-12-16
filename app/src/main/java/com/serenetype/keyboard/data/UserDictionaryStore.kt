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


internal fun DictionaryEngine.loadUserDict() {
    if (!userDictFile.exists()) return
    runCatching {
        val obj = JSONObject(userDictFile.readText())
        obj.keys().forEach { k ->
            val v = obj.opt(k)
            if (v is JSONObject) {
                val langMap = userWordsByLang.getOrPut(k) { ConcurrentHashMap() }
                val fcMap = userWordsByFirstChar.getOrPut(k) { ConcurrentHashMap() }
                v.keys().forEach { w ->
                    val cnt = v.optInt(w, 1)
                    if (cnt >= DictionaryTables.STAGING_PROMOTE_THRESHOLD && w.isNotEmpty()) {
                        langMap[w] = cnt
                        fcMap.getOrPut(w[0]) { ConcurrentHashMap() }[w] = cnt
                    }
                }
            } else if (v is Number) {
                val cnt = v.toInt()
                if (cnt >= DictionaryTables.STAGING_PROMOTE_THRESHOLD) {
                    val lang = if (k.any { it in '\u0400'..'\u04FF' }) "ru" else "en"
                    if (k.isNotEmpty()) {
                        userWordsByLang.getOrPut(lang) { ConcurrentHashMap() }[k] = cnt
                        userWordsByFirstChar.getOrPut(lang) { ConcurrentHashMap() }
                            .getOrPut(k[0]) { ConcurrentHashMap() }[k] = cnt
                    }
                }
            }
        }
    }
}

internal fun DictionaryEngine.loadUserBigrams() {
    loadNestedCounts(userBigramsFile, wordBigramsByLang)
}

internal fun DictionaryEngine.loadUserTrigrams() {
    loadNestedCounts(userTrigramsFile, wordTrigramsByLang)
}

internal fun DictionaryEngine.loadPrecalculatedNgrams() {
    runCatching {
        context.assets.open("dict/ngrams_base.txt").bufferedReader().useLines { lines ->
            lines.forEach { rawLine ->
                val line = rawLine.trim()
                if (line.isEmpty() || line.startsWith("#")) return@forEach
                val parts = line.split("|")
                if (parts.size < 3) return@forEach
                val lang = parts[0]
                val ctx = parts[1]
                val nextList = parts.subList(2, parts.size).filter { it.isNotEmpty() }
                if (nextList.isEmpty()) return@forEach
                if (' ' in ctx) {
                    precalcTrigrams.getOrPut(lang) { HashMap() }[ctx] = nextList
                } else {
                    precalcBigrams.getOrPut(lang) { HashMap() }[ctx] = nextList
                }
            }
        }
    }
}

internal fun DictionaryEngine.isBlocked(lowerWord: String): Boolean =
    lowerWord in suppressedWords || lowerWord in blacklistedWords

fun DictionaryEngine.syncBlacklist(words: Set<String>) {
    blacklistedWords.clear()
    words.forEach { raw ->
        val w = raw.trim().lowercase()
        if (w.isNotEmpty()) {
            blacklistedWords.add(w)
            userWordsByLang.values.forEach { it.remove(w) }
            userWordsByFirstChar.values.forEach { fc -> fc[w[0]]?.remove(w) }
            stagingWordsByLang.values.forEach { it.remove(w) }
        }
    }
}

internal fun DictionaryEngine.loadNestedCounts(
    file: File,
    target: ConcurrentHashMap<String, ConcurrentHashMap<String, ConcurrentHashMap<String, Int>>>
) {
    if (!file.exists()) return
    runCatching {
        val root = JSONObject(file.readText())
        root.keys().forEach { lang ->
            val langObj = root.optJSONObject(lang) ?: return@forEach
            val langMap = target.getOrPut(lang) { ConcurrentHashMap() }
            langObj.keys().forEach { prev ->
                val nextObj = langObj.optJSONObject(prev) ?: return@forEach
                val nextMap = langMap.getOrPut(prev) { ConcurrentHashMap() }
                nextObj.keys().forEach { nx -> nextMap[nx] = nextObj.optInt(nx, 1) }
            }
        }
    }
}

internal fun DictionaryEngine.scheduleSave() {
    saveJob?.cancel()
    saveJob = ioScope.launch {
        delay(2500L)
        saveUserDataBlocking()
    }
}

fun DictionaryEngine.flushUserDictAsync() {
    saveJob?.cancel()
    saveJob = ioScope.launch {
        saveUserDataBlocking()
    }
}

internal fun DictionaryEngine.saveUserDataBlocking() = synchronized(saveLock) {
    if (!isUserUnlocked()) return@synchronized
    if (dirtyWords) {
        dirtyWords = false
        runCatching {
            val root = JSONObject()
            userWordsByLang.forEach { (lang, words) ->
                val langObj = JSONObject()
                words.forEach { (k, v) -> langObj.put(k, v) }
                root.put(lang, langObj)
            }
            val tmp = File(userDictFile.parentFile, "${userDictFile.name}.tmp")
            tmp.writeText(root.toString())
            if (!tmp.renameTo(userDictFile)) {
                userDictFile.writeText(root.toString())
                tmp.delete()
            }
        }
    }
    if (dirtyBigrams) {
        dirtyBigrams = false
        saveNestedCounts(userBigramsFile, wordBigramsByLang)
    }
    if (dirtyTrigrams) {
        dirtyTrigrams = false
        saveNestedCounts(userTrigramsFile, wordTrigramsByLang)
    }
}

internal fun DictionaryEngine.saveNestedCounts(
    file: File,
    src: ConcurrentHashMap<String, ConcurrentHashMap<String, ConcurrentHashMap<String, Int>>>
) {
    runCatching {
        val bRoot = JSONObject()
        src.forEach { (lang, prevs) ->
            val langObj = JSONObject()
            prevs.forEach { (prev, nexts) ->
                val nObj = JSONObject()
                nexts.forEach { (nx, cnt) -> nObj.put(nx, cnt) }
                langObj.put(prev, nObj)
            }
            bRoot.put(lang, langObj)
        }
        val tmp = File(file.parentFile, "${file.name}.tmp")
        tmp.writeText(bRoot.toString())
        if (!tmp.renameTo(file)) {
            file.writeText(bRoot.toString())
            tmp.delete()
        }
    }
}

fun DictionaryEngine.learnWord(rawWord: String, lang: String = "en", prevWord1: String? = null, prevWord2: String? = null) {
    val trimmed = rawWord.trim()
    if (hasAccidentalMidUpper(trimmed)) return
    val w = trimmed.lowercase()
    if (w.length < 2 || w.length > 32 || !DictionaryTables.isValidWordToken(w)) return
    for (i in 0 until w.length - 2) {
        if (w[i] == w[i + 1] && w[i + 1] == w[i + 2]) return
    }
    if (isBlocked(w)) return

    val knownInBase = getOrLoadBinaryDict(lang)?.isKnown(w) == true
    if (!knownInBase) {
        val langMap = userWordsByLang.getOrPut(lang) { ConcurrentHashMap() }
        val fcMap = userWordsByFirstChar.getOrPut(lang) { ConcurrentHashMap() }
        if (langMap.containsKey(w)) {
            val updated = langMap.merge(w, 1, Int::plus) ?: 1
            fcMap.getOrPut(w[0]) { ConcurrentHashMap() }[w] = updated
            dirtyWords = true
            scheduleSave()
        } else {
            // Quarantine staging buffer: promote only after DictionaryTables.STAGING_PROMOTE_THRESHOLD independent uses
            val staging = stagingWordsByLang.getOrPut(lang) { ConcurrentHashMap() }
            if (staging.size > 4000) staging.clear()
            val hits = staging.merge(w, 1, Int::plus) ?: 1
            if (hits >= DictionaryTables.STAGING_PROMOTE_THRESHOLD) {
                staging.remove(w)
                langMap.putIfAbsent(w, DictionaryTables.STAGING_PROMOTE_THRESHOLD)
                fcMap.getOrPut(w[0]) { ConcurrentHashMap() }.putIfAbsent(w, DictionaryTables.STAGING_PROMOTE_THRESHOLD)
                if (langMap.size > 10_000) {
                    langMap.entries.sortedBy { it.value }.take(langMap.size - 9_500).forEach { (rmWord, _) ->
                        langMap.remove(rmWord)
                        if (rmWord.isNotEmpty()) fcMap[rmWord[0]]?.remove(rmWord)
                    }
                }
                dirtyWords = true
                scheduleSave()
            }
        }
    }

    val nowMs = System.currentTimeMillis()
    recentSessionWords["$lang	$w"] = nowMs
    val wKnownForNgram = knownInBase || userWordsByLang[lang]?.containsKey(w) == true
    val p1 = prevWord1?.trim()?.lowercase()
    if (!p1.isNullOrEmpty() && p1.length >= 2) {
        recentSessionBigrams["$lang	$p1	$w"] = nowMs
    }
    if (wKnownForNgram && !p1.isNullOrEmpty() && p1.length >= 2) {
        val langBigrams = wordBigramsByLang.getOrPut(lang) { ConcurrentHashMap() }
        val nextMap = langBigrams.getOrPut(p1) { ConcurrentHashMap() }
        nextMap.merge(w, 1, Int::plus)
        if (nextMap.size > 24) {
            nextMap.minByOrNull { it.value }?.key?.let { nextMap.remove(it) }
        }
        dirtyBigrams = true
        if (langBigrams.size > 2000) {
            langBigrams.entries
                .sortedBy { e -> e.value.values.sum() }
                .take(langBigrams.size - 1800)
                .forEach { langBigrams.remove(it.key) }
        }

        val p2 = prevWord2?.trim()?.lowercase()
        if (!p2.isNullOrEmpty() && p2.length >= 2) {
            val triKey = "$p2 $p1"
            val langTrigrams = wordTrigramsByLang.getOrPut(lang) { ConcurrentHashMap() }
            val triNext = langTrigrams.getOrPut(triKey) { ConcurrentHashMap() }
            triNext.merge(w, 1, Int::plus)
            if (triNext.size > 20) {
                triNext.minByOrNull { it.value }?.key?.let { triNext.remove(it) }
            }
            dirtyTrigrams = true
            if (langTrigrams.size > 1500) {
                langTrigrams.entries
                    .sortedBy { e -> e.value.values.sum() }
                    .take(langTrigrams.size - 1350)
                    .forEach { langTrigrams.remove(it.key) }
            }
        }
        scheduleSave()
    }
}

fun DictionaryEngine.suppressCorrection(rawWord: String, lang: String = "en", rejectedReplacement: String? = null) {
    val w = rawWord.trim().lowercase()
    if (w.isEmpty()) return
    noAutocorrectWords.add(w)
    val rej = rejectedReplacement?.trim()?.lowercase()
    if (!rej.isNullOrEmpty() && rej != w) {
        rejectedCorrectionPairs.getOrPut(w) { ConcurrentHashMap.newKeySet() }.add(rej)
    }
    // Learn user's preference when they explicitly undo an autocorrect
    if (w.length >= 2 && DictionaryTables.isValidWordToken(w) && w !in blacklistedWords) {
        val staging = stagingWordsByLang.getOrPut(lang) { ConcurrentHashMap() }
        val hits = staging.merge(w, 1, Int::plus) ?: 1
        if (hits >= DictionaryTables.STAGING_PROMOTE_THRESHOLD) {
            staging.remove(w)
            userWordsByLang.getOrPut(lang) { ConcurrentHashMap() }.putIfAbsent(w, DictionaryTables.STAGING_PROMOTE_THRESHOLD)
            userWordsByFirstChar.getOrPut(lang) { ConcurrentHashMap() }
                .getOrPut(w[0]) { ConcurrentHashMap() }.putIfAbsent(w, DictionaryTables.STAGING_PROMOTE_THRESHOLD)
            dirtyWords = true
            scheduleSave()
        }
    }
}

fun DictionaryEngine.rejectWord(rawWord: String, lang: String = "en") {
    val w = rawWord.trim().lowercase()
    if (w.isEmpty()) return
    suppressedWords.add(w)
    stagingWordsByLang[lang]?.remove(w)
    val userMap = userWordsByLang[lang]
    if (userMap != null) {
        val cur = userMap[w]
        if (cur != null && cur <= 5) {
            userMap.remove(w)
            if (w.isNotEmpty()) userWordsByFirstChar[lang]?.get(w[0])?.remove(w)
            dirtyWords = true
            scheduleSave()
        }
    }
}

fun DictionaryEngine.getUserWordsSnapshot(lang: String): List<Pair<String, Int>> {
    val map = userWordsByLang[lang] ?: return emptyList()
    return map.entries
        .map { it.key to it.value }
        .sortedWith(compareByDescending<Pair<String, Int>> { it.second }.thenBy { it.first })
}

fun DictionaryEngine.removeUserWord(rawWord: String, lang: String) {
    val w = rawWord.trim().lowercase()
    if (w.isEmpty()) return
    stagingWordsByLang[lang]?.remove(w)
    val removed = userWordsByLang[lang]?.remove(w) != null
    if (removed) {
        userWordsByFirstChar[lang]?.get(w[0])?.remove(w)
        dirtyWords = true
        scheduleSave()
    }
}

fun DictionaryEngine.addUserWordManual(rawWord: String, lang: String): Boolean {
    val w = rawWord.trim().lowercase()
    if (w.length < 2 || w.length > 32 || !DictionaryTables.isValidWordToken(w) || isBlocked(w)) {
        return false
    }
    val langMap = userWordsByLang.getOrPut(lang) { ConcurrentHashMap() }
    val fcMap = userWordsByFirstChar.getOrPut(lang) { ConcurrentHashMap() }
    val nextCount = maxOf(langMap[w] ?: 0, DictionaryTables.STAGING_PROMOTE_THRESHOLD)
    langMap[w] = nextCount
    fcMap.getOrPut(w[0]) { ConcurrentHashMap() }[w] = nextCount
    dirtyWords = true
    scheduleSave()
    return true
}

