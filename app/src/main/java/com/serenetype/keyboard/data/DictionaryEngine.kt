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

class DictionaryEngine private constructor(internal val context: Context) {

    companion object {
        @Volatile
        private var instance: DictionaryEngine? = null

        fun getInstance(context: Context): DictionaryEngine {
            return instance ?: synchronized(this) {
                instance ?: DictionaryEngine(context.applicationContext).also { instance = it }
            }
        }
    }

    internal val binaryDicts = ConcurrentHashMap<String, BinaryDict>()
    internal val userWordsByLang = ConcurrentHashMap<String, ConcurrentHashMap<String, Int>>()
    internal val userWordsByFirstChar = ConcurrentHashMap<String, ConcurrentHashMap<Char, ConcurrentHashMap<String, Int>>>()
    internal val stagingWordsByLang = ConcurrentHashMap<String, ConcurrentHashMap<String, Int>>()
    internal val wordBigramsByLang = ConcurrentHashMap<String, ConcurrentHashMap<String, ConcurrentHashMap<String, Int>>>()
    internal val wordTrigramsByLang = ConcurrentHashMap<String, ConcurrentHashMap<String, ConcurrentHashMap<String, Int>>>()
    internal val suppressedWords = ConcurrentHashMap.newKeySet<String>()
    internal val noAutocorrectWords = ConcurrentHashMap.newKeySet<String>()
    internal val rejectedCorrectionPairs = ConcurrentHashMap<String, MutableSet<String>>()
    internal val recentSessionWords = java.util.Collections.synchronizedMap(
        object : LinkedHashMap<String, Long>(128, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Long>?): Boolean = size > 128
        }
    )
    internal val recentSessionBigrams = java.util.Collections.synchronizedMap(
        object : LinkedHashMap<String, Long>(128, 0.75f, true) {
            override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, Long>?): Boolean = size > 128
        }
    )
    internal val blacklistedWords = ConcurrentHashMap.newKeySet<String>()
    internal val disabledExtendedLangs = ConcurrentHashMap.newKeySet<String>()
    internal val precalcBigrams = ConcurrentHashMap<String, MutableMap<String, List<String>>>()
    internal val precalcTrigrams = ConcurrentHashMap<String, MutableMap<String, List<String>>>()

    internal val deContext = context.createDeviceProtectedStorageContext()
    internal val userDictFile = File(context.filesDir, "user_dict.json")
    internal val userBigramsFile = File(context.filesDir, "user_bigrams.json")
    internal val userTrigramsFile = File(context.filesDir, "user_trigrams.json")
    internal val downloadedDir = File(deContext.filesDir, "dicts").apply { mkdirs() }

    internal fun isUserUnlocked(): Boolean =
        context.getSystemService(UserManager::class.java)?.isUserUnlocked != false

    internal val loadMutex = Mutex()
    internal val glideDecoder = GlideDecoder()
    internal val saveLock = Any()
    internal val ioScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    internal var saveJob: Job? = null

    @Volatile
    internal var loaded = false

    val isLoaded: Boolean
        get() = loaded
    @Volatile
    internal var dirtyWords = false
    @Volatile
    internal var dirtyBigrams = false
    @Volatile
    internal var dirtyTrigrams = false

    suspend fun reloadUserData() = withContext(Dispatchers.IO) {
        saveJob?.cancel()
        dirtyWords = false
        dirtyBigrams = false
        dirtyTrigrams = false
        loadMutex.withLock {
            synchronized(saveLock) {
                userWordsByLang.clear()
                userWordsByFirstChar.clear()
                stagingWordsByLang.clear()
                wordBigramsByLang.clear()
                wordTrigramsByLang.clear()
                loadUserDict()
                loadUserBigrams()
                loadUserTrigrams()
            }
        }
    }

    suspend fun ensureLoaded(initialLangs: Collection<String> = listOf("en", "ru", "uk")) = withContext(Dispatchers.IO) {
        val targetLangs = initialLangs.filter { it in DictionaryTables.SUPPORTED_LANGS }.ifEmpty { listOf("en", "ru", "uk") }.distinct()
        loadMutex.withLock {
            if (!loaded) {
                if (isUserUnlocked()) {
                    loadUserDict()
                    loadUserBigrams()
                    loadUserTrigrams()
                }
                loadPrecalculatedNgrams()
                loaded = true
            }
            for (lang in targetLangs) {
                if (!binaryDicts.containsKey(lang)) {
                    ensureBinaryDict(lang, forceRebuild = false)
                }
            }
        }
    }

    fun ensureLanguageLoadedAsync(lang: String) {
        if (lang !in DictionaryTables.SUPPORTED_LANGS || binaryDicts.containsKey(lang)) return
        ioScope.launch {
            loadMutex.withLock {
                if (!binaryDicts.containsKey(lang)) {
                    ensureBinaryDict(lang, forceRebuild = false)
                }
            }
        }
    }

    fun getWordFreq(word: String, lang: String): Int {
        if (!loaded || word.isBlank()) return 0
        val lower = word.lowercase()
        val userFreq = userWordsByLang[lang]?.get(lower) ?: 0
        val dictFreq = getOrLoadBinaryDict(lang)?.getWordFrequency(lower) ?: 0
        return maxOf(userFreq, dictFreq)
    }

    fun isKnown(word: String, lang: String): Boolean {
        val lower = word.lowercase()
        if (lower in blacklistedWords) return false
        if (lang == "en" && lower in DictionaryTables.ENGLISH_CONTRACTION_FORMS) return true
        if (userWordsByLang[lang]?.containsKey(lower) == true) return true
        val dict = getOrLoadBinaryDict(lang) ?: return false
        if (dict.isKnown(lower)) return true
        return MorphologyEngine.isKnownInflection(lower, lang, dict)
    }

    fun getNextCharPriors(prefix: String, lang: String): Map<Char, Float> {
        if (!loaded || prefix.isEmpty()) return emptyMap()
        val lower = prefix.lowercase()
        val dictPriors = getOrLoadBinaryDict(lang)?.getNextCharPriors(lower)
        val bucket = userWordsByFirstChar[lang]?.get(lower[0])
        if (bucket == null || bucket.isEmpty()) {
            return dictPriors ?: emptyMap()
        }
        val merged = dictPriors?.toMutableMap() ?: HashMap()
        for ((w, cnt) in bucket) {
            if (w.length > lower.length && w.startsWith(lower)) {
                val nx = w[lower.length]
                val boost = (cnt * 0.08f).coerceAtMost(0.45f)
                merged[nx] = ((merged[nx] ?: 0f) + boost).coerceAtMost(1f)
            }
        }
        return merged
    }

    internal fun contextBonus(cand: String, lang: String, p1: String?, p2: String?): Int {
        var bonus = GrammarContextScorer.score(cand, lang, p1, p2)
        if (!p1.isNullOrEmpty()) {
            if (DictionaryTables.SEEDED_BIGRAMS[lang]?.get(p1)?.contains(cand) == true ||
                precalcBigrams[lang]?.get(p1)?.contains(cand) == true
            ) {
                bonus += 2200
            }
            val bgHits = wordBigramsByLang[lang]?.get(p1)?.get(cand) ?: 0
            if (bgHits > 0) {
                bonus += (bgHits * 900).coerceAtMost(3600)
            }
            if (!p2.isNullOrEmpty()) {
                val triKey = "$p2 $p1"
                if (DictionaryTables.SEEDED_TRIGRAMS[lang]?.get(triKey)?.contains(cand) == true ||
                    precalcTrigrams[lang]?.get(triKey)?.contains(cand) == true
                ) {
                    bonus += 3000
                }
                val triHits = wordTrigramsByLang[lang]?.get(triKey)?.get(cand) ?: 0
                if (triHits > 0) {
                    bonus += (triHits * 1650).coerceAtMost(5200)
                }
            }
            val hist = if (!p2.isNullOrEmpty()) listOf(p2, p1) else listOf(p1)
            val neuralBigram = NeuralModelManager.loadedModel?.scoreBigram(p1, cand) ?: 0
            bonus += neuralBigram
            val bgRecentMs = recentSessionBigrams["$lang	$p1	$cand"]
            if (bgRecentMs != null) {
                val ageMin = ((System.currentTimeMillis() - bgRecentMs).coerceAtLeast(0L)) / 60_000L
                if (ageMin < 15L) bonus += (1150 - (ageMin * 60L).toInt()).coerceAtLeast(250)
            }
            val neuralAffinity = NeuralContextEngine.scoreLongContext(cand, hist, lang)
            bonus += (neuralAffinity * 650f).toInt()
        }
        val wRecentMs = recentSessionWords["$lang	$cand"]
        if (wRecentMs != null) {
            val ageMin = ((System.currentTimeMillis() - wRecentMs).coerceAtLeast(0L)) / 60_000L
            if (ageMin < 15L) bonus += (650 - (ageMin * 35L).toInt()).coerceAtLeast(120)
        }
        return bonus
    }

    fun getUserWordCount(): Int = userWordsByLang.values.sumOf { it.size }


    fun trimMemory(activeLangs: Set<String>) {
        val keys = binaryDicts.keys.toList()
        for (lang in keys) {
            if (lang !in activeLangs) {
                binaryDicts.remove(lang)
            }
        }
    }
}
