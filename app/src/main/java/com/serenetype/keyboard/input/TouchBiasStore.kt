package com.serenetype.keyboard.input

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import kotlin.math.sqrt

enum class TouchBiasProfile(val key: String) {
    PORTRAIT("portrait"),
    LANDSCAPE("landscape"),
    ONE_HANDED("one_handed"),
}

class TouchBiasStore(private val file: File) {
    private class KeyStats(
        var meanX: Float = 0f,
        var meanY: Float = 0f,
        var varX: Float = DEFAULT_VAR_X,
        var varY: Float = DEFAULT_VAR_Y,
        var count: Int = 0,
    )

    companion object {
        const val DEFAULT_SIGMA_X = 0.55f
        const val DEFAULT_SIGMA_Y = 0.62f
        private const val DEFAULT_VAR_X = DEFAULT_SIGMA_X * DEFAULT_SIGMA_X
        private const val DEFAULT_VAR_Y = DEFAULT_SIGMA_Y * DEFAULT_SIGMA_Y
        private const val MIN_SIGMA_X = 0.42f
        private const val MAX_SIGMA_X = 0.85f
        private const val MIN_SIGMA_Y = 0.48f
        private const val MAX_SIGMA_Y = 0.90f
        private const val ALPHA_MEAN = 0.045f
        private const val ALPHA_VAR = 0.04f
    }

    private val profiles = HashMap<TouchBiasProfile, HashMap<Char, KeyStats>>().apply {
        for (p in TouchBiasProfile.values()) put(p, HashMap())
    }

    @Volatile
    private var activeProfile: TouchBiasProfile = TouchBiasProfile.PORTRAIT

    private val asciiValid = BooleanArray(26)
    private val asciiX = FloatArray(26)
    private val asciiY = FloatArray(26)
    private val asciiSigmaX = FloatArray(26) { DEFAULT_SIGMA_X }
    private val asciiSigmaY = FloatArray(26) { DEFAULT_SIGMA_Y }
    private val cyrValid = BooleanArray(32)
    private val cyrX = FloatArray(32)
    private val cyrY = FloatArray(32)
    private val cyrSigmaX = FloatArray(32) { DEFAULT_SIGMA_X }
    private val cyrSigmaY = FloatArray(32) { DEFAULT_SIGMA_Y }
    private val extCyrValid = BooleanArray(5)
    private val extCyrX = FloatArray(5)
    private val extCyrY = FloatArray(5)
    private val extCyrSigmaX = FloatArray(5) { DEFAULT_SIGMA_X }
    private val extCyrSigmaY = FloatArray(5) { DEFAULT_SIGMA_Y }

    private fun extCyrSlot(ch: Char): Int = when (ch) {
        'ё' -> 0
        'і' -> 1
        'ї' -> 2
        'є' -> 3
        'ґ' -> 4
        else -> -1
    }

    private var lastChar: Char? = null
    private var lastProfile: TouchBiasProfile? = null
    private var lastSnapshot: KeyStats? = null
    @Volatile private var currentKeyW: Float = 0f
    @Volatile private var currentKeyH: Float = 0f
    @Volatile private var dirty: Boolean = false
    @Volatile private var loadedLastModified: Long = 0L
    private val ioLock = Any()

    fun setActiveProfile(profile: TouchBiasProfile) {
        if (activeProfile == profile) return
        activeProfile = profile
        rebuildPrimitivesForActive()
    }

    fun getActiveProfile(): TouchBiasProfile = activeProfile

    fun setCurrentKeySize(keyW: Float, keyH: Float) {
        if (keyW > 1f) currentKeyW = keyW
        if (keyH > 1f) currentKeyH = keyH
    }

    fun get(ch: Char): Pair<Float, Float>? {
        val st = profiles[activeProfile]?.get(ch) ?: return null
        return st.meanX to st.meanY
    }

    fun getX(ch: Char): Float {
        val kw = currentKeyW
        if (kw <= 1f) return 0f
        val c = ch.code
        if (c in 'a'.code..'z'.code) {
            val i = c - 'a'.code
            return if (asciiValid[i]) asciiX[i] * kw else 0f
        }
        if (c in 'а'.code..'я'.code) {
            val i = c - 'а'.code
            return if (cyrValid[i]) cyrX[i] * kw else 0f
        }
        val ext = extCyrSlot(ch)
        if (ext >= 0) {
            return if (extCyrValid[ext]) extCyrX[ext] * kw else 0f
        }
        return (profiles[activeProfile]?.get(ch)?.meanX ?: 0f) * kw
    }

    fun getY(ch: Char): Float {
        val kh = currentKeyH
        if (kh <= 1f) return 0f
        val c = ch.code
        if (c in 'a'.code..'z'.code) {
            val i = c - 'a'.code
            return if (asciiValid[i]) asciiY[i] * kh else 0f
        }
        if (c in 'а'.code..'я'.code) {
            val i = c - 'а'.code
            return if (cyrValid[i]) cyrY[i] * kh else 0f
        }
        val ext = extCyrSlot(ch)
        if (ext >= 0) {
            return if (extCyrValid[ext]) extCyrY[ext] * kh else 0f
        }
        return (profiles[activeProfile]?.get(ch)?.meanY ?: 0f) * kh
    }

    fun getSigmaX(ch: Char): Float {
        val c = ch.code
        if (c in 'a'.code..'z'.code) {
            val i = c - 'a'.code
            return if (asciiValid[i]) asciiSigmaX[i] else DEFAULT_SIGMA_X
        }
        if (c in 'а'.code..'я'.code) {
            val i = c - 'а'.code
            return if (cyrValid[i]) cyrSigmaX[i] else DEFAULT_SIGMA_X
        }
        val ext = extCyrSlot(ch)
        if (ext >= 0) {
            return if (extCyrValid[ext]) extCyrSigmaX[ext] else DEFAULT_SIGMA_X
        }
        val st = profiles[activeProfile]?.get(ch) ?: return DEFAULT_SIGMA_X
        return sigmaFromVar(st.varX, st.count, MIN_SIGMA_X, MAX_SIGMA_X, DEFAULT_SIGMA_X)
    }

    fun getSigmaY(ch: Char): Float {
        val c = ch.code
        if (c in 'a'.code..'z'.code) {
            val i = c - 'a'.code
            return if (asciiValid[i]) asciiSigmaY[i] else DEFAULT_SIGMA_Y
        }
        if (c in 'а'.code..'я'.code) {
            val i = c - 'а'.code
            return if (cyrValid[i]) cyrSigmaY[i] else DEFAULT_SIGMA_Y
        }
        val ext = extCyrSlot(ch)
        if (ext >= 0) {
            return if (extCyrValid[ext]) extCyrSigmaY[ext] else DEFAULT_SIGMA_Y
        }
        val st = profiles[activeProfile]?.get(ch) ?: return DEFAULT_SIGMA_Y
        return sigmaFromVar(st.varY, st.count, MIN_SIGMA_Y, MAX_SIGMA_Y, DEFAULT_SIGMA_Y)
    }

    private fun sigmaFromVar(variance: Float, count: Int, minS: Float, maxS: Float, defaultS: Float): Float {
        if (count < 8) return defaultS
        val raw = sqrt(variance.coerceAtLeast(0.01f))
        return raw.coerceIn(minS, maxS)
    }

    private fun syncPrimitive(ch: Char, st: KeyStats?, valid: Boolean) {
        val x = st?.meanX ?: 0f
        val y = st?.meanY ?: 0f
        val sx = if (st != null) sigmaFromVar(st.varX, st.count, MIN_SIGMA_X, MAX_SIGMA_X, DEFAULT_SIGMA_X) else DEFAULT_SIGMA_X
        val sy = if (st != null) sigmaFromVar(st.varY, st.count, MIN_SIGMA_Y, MAX_SIGMA_Y, DEFAULT_SIGMA_Y) else DEFAULT_SIGMA_Y
        val c = ch.code
        if (c in 'a'.code..'z'.code) {
            val i = c - 'a'.code
            asciiValid[i] = valid
            asciiX[i] = x
            asciiY[i] = y
            asciiSigmaX[i] = sx
            asciiSigmaY[i] = sy
        } else if (c in 'а'.code..'я'.code) {
            val i = c - 'а'.code
            cyrValid[i] = valid
            cyrX[i] = x
            cyrY[i] = y
            cyrSigmaX[i] = sx
            cyrSigmaY[i] = sy
        } else {
            val ext = extCyrSlot(ch)
            if (ext >= 0) {
                extCyrValid[ext] = valid
                extCyrX[ext] = x
                extCyrY[ext] = y
                extCyrSigmaX[ext] = sx
                extCyrSigmaY[ext] = sy
            }
        }
    }

    private fun rebuildPrimitivesForActive() {
        asciiValid.fill(false)
        asciiSigmaX.fill(DEFAULT_SIGMA_X)
        asciiSigmaY.fill(DEFAULT_SIGMA_Y)
        cyrValid.fill(false)
        cyrSigmaX.fill(DEFAULT_SIGMA_X)
        cyrSigmaY.fill(DEFAULT_SIGMA_Y)
        extCyrValid.fill(false)
        extCyrSigmaX.fill(DEFAULT_SIGMA_X)
        extCyrSigmaY.fill(DEFAULT_SIGMA_Y)
        profiles[activeProfile]?.forEach { (ch, st) -> syncPrimitive(ch, st, true) }
    }

    suspend fun loadAsync() = withContext(Dispatchers.IO) {
        if (!file.exists()) return@withContext
        val fileMod = file.lastModified()
        val loaded = synchronized(ioLock) {
            runCatching {
                val obj = JSONObject(file.readText())
                val out = HashMap<TouchBiasProfile, HashMap<Char, KeyStats>>()
                for (p in TouchBiasProfile.values()) out[p] = HashMap()

                val profilesObj = obj.optJSONObject("profiles")
                if (profilesObj != null) {
                    for (p in TouchBiasProfile.values()) {
                        val pObj = profilesObj.optJSONObject(p.key) ?: continue
                        val target = out.getValue(p)
                        pObj.keys().forEach { k ->
                            if (k.length == 1) {
                                parseKeyStats(pObj.optJSONArray(k))?.let { target[k[0]] = it }
                            }
                        }
                    }
                } else {
                    // Backward compatibility with legacy flat { "a": [dx, dy] } format.
                    val portraitMap = out.getValue(TouchBiasProfile.PORTRAIT)
                    obj.keys().forEach { k ->
                        if (k.length == 1) {
                            parseKeyStats(obj.optJSONArray(k))?.let { portraitMap[k[0]] = it }
                        }
                    }
                }
                out
            }.getOrNull()
        } ?: return@withContext

        withContext(Dispatchers.Main.immediate) {
            for (p in TouchBiasProfile.values()) {
                val dst = profiles.getValue(p)
                dst.clear()
                loaded[p]?.let { dst.putAll(it) }
            }
            rebuildPrimitivesForActive()
            loadedLastModified = fileMod
            dirty = false
        }
    }

    private fun parseKeyStats(arr: JSONArray?): KeyStats? {
        if (arr == null || arr.length() < 2) return null
        var rx = arr.optDouble(0, 0.0).toFloat()
        var ry = arr.optDouble(1, 0.0).toFloat()
        if (kotlin.math.abs(rx) > 0.25f || kotlin.math.abs(ry) > 0.25f) {
            rx = (rx / 100f).coerceIn(-0.22f, 0.22f)
            ry = (ry / 100f).coerceIn(-0.22f, 0.22f)
        }
        val vx = if (arr.length() >= 4) arr.optDouble(2, DEFAULT_VAR_X.toDouble()).toFloat().coerceIn(0.05f, 1.0f) else DEFAULT_VAR_X
        val vy = if (arr.length() >= 4) arr.optDouble(3, DEFAULT_VAR_Y.toDouble()).toFloat().coerceIn(0.05f, 1.0f) else DEFAULT_VAR_Y
        val cnt = if (arr.length() >= 5) arr.optInt(4, 1).coerceAtLeast(1) else 1
        return KeyStats(rx, ry, vx, vy, cnt)
    }

    fun reloadIfModifiedAsync(scope: CoroutineScope) {
        scope.launch(Dispatchers.IO) {
            if (file.exists() && file.lastModified() > loadedLastModified) {
                loadAsync()
            }
        }
    }

    fun saveAsync(scope: CoroutineScope) {
        if (!dirty) return
        dirty = false
        val snapshot = HashMap<TouchBiasProfile, Map<Char, KeyStats>>()
        for (p in TouchBiasProfile.values()) {
            val copy = HashMap<Char, KeyStats>()
            profiles.getValue(p).forEach { (ch, st) ->
                copy[ch] = KeyStats(st.meanX, st.meanY, st.varX, st.varY, st.count)
            }
            snapshot[p] = copy
        }
        scope.launch(Dispatchers.IO) {
            val saved = synchronized(ioLock) {
                runCatching {
                    val root = JSONObject()
                    val profilesObj = JSONObject()
                    for (p in TouchBiasProfile.values()) {
                        val pObj = JSONObject()
                        snapshot[p].orEmpty().forEach { (ch, st) ->
                            val arr = JSONArray()
                            arr.put(st.meanX.toDouble())
                            arr.put(st.meanY.toDouble())
                            arr.put(st.varX.toDouble())
                            arr.put(st.varY.toDouble())
                            arr.put(st.count)
                            pObj.put(ch.toString(), arr)
                        }
                        profilesObj.put(p.key, pObj)
                    }
                    root.put("version", 2)
                    root.put("profiles", profilesObj)
                    val tmp = File(file.parentFile, "${file.name}.tmp")
                    tmp.writeText(root.toString())
                    if (!tmp.renameTo(file)) {
                        file.writeText(root.toString())
                        tmp.delete()
                    }
                    loadedLastModified = file.lastModified()
                }.isSuccess
            }
            if (!saved) {
                dirty = true
            }
        }
    }

    fun record(ch: Char, dx: Float, dy: Float, keyW: Float, keyH: Float) {
        if (keyW <= 1f || keyH <= 1f) return
        currentKeyW = keyW
        currentKeyH = keyH
        val lower = ch.lowercaseChar()
        val prof = activeProfile
        val map = profiles.getValue(prof)
        val prev = map[lower]
        lastChar = lower
        lastProfile = prof
        lastSnapshot = prev?.let { KeyStats(it.meanX, it.meanY, it.varX, it.varY, it.count) }

        val normDx = (dx / keyW).coerceIn(-0.6f, 0.6f)
        val normDy = (dy / keyH).coerceIn(-0.6f, 0.6f)

        val st = if (prev == null) {
            KeyStats(
                meanX = (normDx * ALPHA_MEAN).coerceIn(-0.22f, 0.22f),
                meanY = (normDy * ALPHA_MEAN).coerceIn(-0.22f, 0.22f),
                varX = DEFAULT_VAR_X,
                varY = DEFAULT_VAR_Y,
                count = 1,
            ).also { map[lower] = it }
        } else {
            val deltaX = normDx - prev.meanX
            val deltaY = normDy - prev.meanY
            prev.meanX = (prev.meanX * (1f - ALPHA_MEAN) + normDx * ALPHA_MEAN).coerceIn(-0.22f, 0.22f)
            prev.meanY = (prev.meanY * (1f - ALPHA_MEAN) + normDy * ALPHA_MEAN).coerceIn(-0.22f, 0.22f)
            prev.varX = (prev.varX * (1f - ALPHA_VAR) + (deltaX * deltaX) * ALPHA_VAR).coerceIn(0.05f, 1.0f)
            prev.varY = (prev.varY * (1f - ALPHA_VAR) + (deltaY * deltaY) * ALPHA_VAR).coerceIn(0.05f, 1.0f)
            prev.count = (prev.count + 1).coerceAtMost(100_000)
            prev
        }
        syncPrimitive(lower, st, true)
        dirty = true
    }

    fun revertLast() {
        val ch = lastChar ?: return
        val prof = lastProfile ?: return
        val prev = lastSnapshot
        val map = profiles.getValue(prof)
        if (prev == null) {
            map.remove(ch)
            if (prof == activeProfile) syncPrimitive(ch, null, false)
        } else {
            map[ch] = prev
            if (prof == activeProfile) syncPrimitive(ch, prev, true)
        }
        lastChar = null
        lastProfile = null
        lastSnapshot = null
        dirty = true
    }

    fun calibratedKeyCount(): Int = profiles.getValue(activeProfile).size

    fun resetAll(scope: CoroutineScope) {
        profiles.values.forEach { it.clear() }
        rebuildPrimitivesForActive()
        lastChar = null
        lastProfile = null
        lastSnapshot = null
        dirty = false
        scope.launch(Dispatchers.IO) {
            synchronized(ioLock) {
                runCatching {
                    if (file.exists()) file.delete()
                }
                loadedLastModified = 0L
            }
        }
    }
}
