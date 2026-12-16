package com.serenetype.keyboard.input

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

class TouchBiasStore(private val file: File) {
    private val map = HashMap<Char, Pair<Float, Float>>()
    private val asciiValid = BooleanArray(26)
    private val asciiX = FloatArray(26)
    private val asciiY = FloatArray(26)
    private val cyrValid = BooleanArray(32)
    private val cyrX = FloatArray(32)
    private val cyrY = FloatArray(32)
    private val extCyrValid = BooleanArray(5)
    private val extCyrX = FloatArray(5)
    private val extCyrY = FloatArray(5)

    private fun extCyrSlot(ch: Char): Int = when (ch) {
        'ё' -> 0
        'і' -> 1
        'ї' -> 2
        'є' -> 3
        'ґ' -> 4
        else -> -1
    }
    private var lastChar: Char? = null
    private var lastDelta: Pair<Float, Float>? = null
    @Volatile private var currentKeyW: Float = 0f
    @Volatile private var currentKeyH: Float = 0f
    @Volatile private var dirty: Boolean = false
    @Volatile private var loadedLastModified: Long = 0L
    private val ioLock = Any()

    fun setCurrentKeySize(keyW: Float, keyH: Float) {
        if (keyW > 1f) currentKeyW = keyW
        if (keyH > 1f) currentKeyH = keyH
    }

    fun get(ch: Char): Pair<Float, Float>? = map[ch]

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
        return (map[ch]?.first ?: 0f) * kw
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
        return (map[ch]?.second ?: 0f) * kh
    }

    private fun syncPrimitive(ch: Char, x: Float, y: Float, valid: Boolean) {
        val c = ch.code
        if (c in 'a'.code..'z'.code) {
            val i = c - 'a'.code
            asciiValid[i] = valid
            asciiX[i] = x
            asciiY[i] = y
        } else if (c in 'а'.code..'я'.code) {
            val i = c - 'а'.code
            cyrValid[i] = valid
            cyrX[i] = x
            cyrY[i] = y
        } else {
            val ext = extCyrSlot(ch)
            if (ext >= 0) {
                extCyrValid[ext] = valid
                extCyrX[ext] = x
                extCyrY[ext] = y
            }
        }
    }

    suspend fun loadAsync() = withContext(Dispatchers.IO) {
        if (!file.exists()) return@withContext
        val fileMod = file.lastModified()
        val loaded = synchronized(ioLock) { runCatching {
            val obj = JSONObject(file.readText())
            val out = HashMap<Char, Pair<Float, Float>>()
            obj.keys().forEach { k ->
                if (k.length == 1) {
                    val arr = obj.optJSONArray(k)
                    if (arr != null && arr.length() == 2) {
                        var rx = arr.optDouble(0, 0.0).toFloat()
                        var ry = arr.optDouble(1, 0.0).toFloat()
                        if (kotlin.math.abs(rx) > 0.25f || kotlin.math.abs(ry) > 0.25f) {
                            rx = (rx / 100f).coerceIn(-0.22f, 0.22f)
                            ry = (ry / 100f).coerceIn(-0.22f, 0.22f)
                        }
                        out[k[0]] = rx to ry
                    }
                }
            }
            out
        }.getOrNull() } ?: return@withContext
        withContext(Dispatchers.Main.immediate) {
            map.clear()
            asciiValid.fill(false)
            cyrValid.fill(false)
            extCyrValid.fill(false)
            map.putAll(loaded)
            loaded.forEach { (ch, pair) -> syncPrimitive(ch, pair.first, pair.second, true) }
            loadedLastModified = fileMod
            dirty = false
        }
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
        val snapshot = HashMap(map)
        scope.launch(Dispatchers.IO) {
            synchronized(ioLock) {
                runCatching {
                val obj = JSONObject()
                snapshot.forEach { (ch, pair) ->
                    val arr = JSONArray()
                    arr.put(pair.first.toDouble())
                    arr.put(pair.second.toDouble())
                    obj.put(ch.toString(), arr)
                }
                val tmp = File(file.parentFile, "${file.name}.tmp")
                tmp.writeText(obj.toString())
                if (!tmp.renameTo(file)) {
                    file.writeText(obj.toString())
                    tmp.delete()
                }
                loadedLastModified = file.lastModified()
                }
            }
        }
    }

    fun record(ch: Char, dx: Float, dy: Float, keyW: Float, keyH: Float) {
        if (keyW <= 1f || keyH <= 1f) return
        currentKeyW = keyW
        currentKeyH = keyH
        val lower = ch.lowercaseChar()
        val prev = map[lower]
        val alpha = 0.045f
        val normDx = dx / keyW
        val normDy = dy / keyH
        val nx = ((prev?.first ?: 0f) * (1f - alpha) + normDx * alpha).coerceIn(-0.22f, 0.22f)
        val ny = ((prev?.second ?: 0f) * (1f - alpha) + normDy * alpha).coerceIn(-0.22f, 0.22f)
        lastChar = lower
        lastDelta = prev
        map[lower] = nx to ny
        syncPrimitive(lower, nx, ny, true)
        dirty = true
    }

    fun revertLast() {
        val ch = lastChar ?: return
        val prev = lastDelta
        if (prev == null) {
            map.remove(ch)
            syncPrimitive(ch, 0f, 0f, false)
        } else {
            map[ch] = prev
            syncPrimitive(ch, prev.first, prev.second, true)
        }
        lastChar = null
        lastDelta = null
        dirty = true
    }

    fun calibratedKeyCount(): Int = map.size

    fun resetAll(scope: CoroutineScope) {
        map.clear()
        asciiValid.fill(false)
        cyrValid.fill(false)
        extCyrValid.fill(false)
        lastChar = null
        lastDelta = null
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
