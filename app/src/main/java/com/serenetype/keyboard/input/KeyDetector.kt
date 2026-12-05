package com.serenetype.keyboard.input

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import kotlin.math.abs
import kotlin.math.ln

/**
 * Spatial key detector with:
 * 1. 60% Sacred Core: inner 60% of any key is 100% immune to dictionary override.
 * 2. Bounded Border Arbitration: outer 40% / gap blends spatial Gaussian distance with
 *    bounded language priors (never overpowering actual touch position).
 * 3. Slide Hysteresis: prevents key preview flicker when finger moves near a border.
 */
class KeyDetector {
    class KeyDrawEntry(
        val key: String,
        val rect: Rect,
        val cx: Float,
        val cy: Float,
        val coreHalfW: Float,
        val coreHalfH: Float,
        val maxDx: Float,
        val maxDy: Float,
        val invHalfW: Float,
        val invHalfH: Float,
        val lowerChar: Char,
        val hasChar: Boolean,
        val isLetter: Boolean
    )

    private val keyBounds = HashMap<String, Rect>(40)
    private val keyCenters = HashMap<Char, Pair<Float, Float>>(40)
    private var entries: Array<KeyDrawEntry> = emptyArray()
    private var entriesDirty = false

    var avgKeyWidthPx: Float = 0f
        private set
    var avgKeyHeightPx: Float = 0f
        private set
    var boundsVersion: Int by mutableIntStateOf(0)
        private set

    fun updateKeyBounds(key: String, rect: Rect) {
        val prev = keyBounds[key]
        if (prev != rect) {
            keyBounds[key] = rect
            entriesDirty = true
            boundsVersion++
        }
    }

    fun clear() {
        keyBounds.clear()
        keyCenters.clear()
        entries = emptyArray()
        entriesDirty = false
        avgKeyWidthPx = 0f
        avgKeyHeightPx = 0f
        boundsVersion++
    }

    fun getDrawEntries(): Array<KeyDrawEntry> {
        if (!entriesDirty) return entries
        val arr = ArrayList<KeyDrawEntry>(keyBounds.size)
        for ((k, r) in keyBounds) {
            val w = r.width.coerceAtLeast(1f)
            val h = r.height.coerceAtLeast(1f)
            val hasCh = k.length == 1
            val ch = if (hasCh) k[0].lowercaseChar() else '\u0000'
            arr.add(
                KeyDrawEntry(
                    key = k,
                    rect = r,
                    cx = r.center.x,
                    cy = r.center.y,
                    coreHalfW = w * 0.30f,
                    coreHalfH = h * 0.30f,
                    maxDx = w * 1.40f,
                    maxDy = h * 0.85f,
                    invHalfW = 1f / (w * 0.50f),
                    invHalfH = 1f / (h * 0.52f),
                    lowerChar = ch,
                    hasChar = hasCh,
                    isLetter = hasCh && ch.isLetter()
                )
            )
        }
        arr.sortWith(compareBy<KeyDrawEntry>({ it.rect.top }, { it.rect.left }, { it.key }))
        entries = arr.toTypedArray()
        entriesDirty = false
        return entries
    }

    fun snapshotGeometry(): Pair<Map<Char, Pair<Float, Float>>, Float> {
        if (keyBounds.isEmpty()) return emptyMap<Char, Pair<Float, Float>>() to 0f
        keyCenters.clear()
        var sumW = 0f
        var sumH = 0f
        var cnt = 0
        keyBounds.forEach { (k, r) ->
            if (k.length == 1 && k[0].isLetter()) {
                keyCenters[k[0].lowercaseChar()] = r.center.x to r.center.y
                sumW += r.width
                sumH += r.height
                cnt++
            }
        }
        if (cnt > 0) {
            avgKeyWidthPx = sumW / cnt
            avgKeyHeightPx = sumH / cnt
        }
        return HashMap(keyCenters) to avgKeyWidthPx
    }

    fun detectKey(
        rootPos: Offset,
        priors: Map<Char, Float>,
        alphaWeight: Float,
        biasXProvider: (Char) -> Float,
        biasYProvider: (Char) -> Float
    ): Pair<String, Rect>? {
        val list = getDrawEntries()
        if (list.isEmpty()) return null

        // Combined single-pass: 60% Sacred Core early-return + border/gap arbitration
        var bestEntry: KeyDrawEntry? = null
        var bestScore = Float.NEGATIVE_INFINITY
        val usePriors = alphaWeight > 0f && priors.isNotEmpty()
        val rx = rootPos.x
        val ry = rootPos.y

        for (i in list.indices) {
            val e = list[i]
            if (abs(rx - e.cx) <= e.coreHalfW && abs(ry - e.cy) <= e.coreHalfH) {
                return e.key to e.rect
            }

            val cx = if (e.hasChar) e.cx + biasXProvider(e.lowerChar) else e.cx
            val cy = if (e.hasChar) e.cy + biasYProvider(e.lowerChar) else e.cy
            val rawDx = abs(rx - cx)
            val rawDy = abs(ry - cy)
            if (rawDx > e.maxDx || rawDy > e.maxDy) continue

            val nx = rawDx * e.invHalfW
            val ny = rawDy * e.invHalfH
            val spatialScore = -0.5f * (nx * nx + ny * ny)

            val priorBonus = if (usePriors && e.isLetter) {
                val p = (priors[e.lowerChar] ?: 0.01f).coerceAtLeast(0.01f)
                (alphaWeight * 0.32f * ln(p)).coerceIn(-1.35f, 1.35f)
            } else 0f

            val score = spatialScore + priorBonus
            if (score > bestScore) {
                bestScore = score
                bestEntry = e
            }
        }
        return bestEntry?.let { it.key to it.rect }
    }

    fun isMajorEnoughMove(currentRect: Rect, rootPos: Offset): Boolean {
        val hysteresis = (currentRect.width * 0.15f).coerceAtLeast(6f)
        return rootPos.x < currentRect.left - hysteresis ||
            rootPos.x > currentRect.right + hysteresis ||
            rootPos.y < currentRect.top - hysteresis ||
            rootPos.y > currentRect.bottom + hysteresis
    }

    fun getAllBounds(): Map<String, Rect> = keyBounds
}
