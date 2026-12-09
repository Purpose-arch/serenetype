package com.serenetype.keyboard.gesture

import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.ln
import kotlin.math.max
import com.serenetype.keyboard.nlp.NeuralOnnxEngine
import kotlin.math.min

/**
 * Hybrid multi-channel Glide Typing decoder combining 5 complementary signals:
 * 1. Corridor-pruned dictionary retrieval & shape bounding-box / length-ratio filtering
 * 2. Minimum-jerk weighted spatial DTW alignment
 * 3. Unvisited-letter coverage & max-deviation rejection (prevents hallucinating untouched letters)
 * 4. SHARK2 location-invariant tangent-vector shape similarity
 * 5. Monotonic key-sequence alignment, anchor-order disambiguation, dwell/loop & frequency priors
 */
class GlideDecoder {

    fun decode(
        rawPoints: List<GlidePoint>,
        keys: Map<Char, KeyGeometry>,
        corpus: WordCorpusProvider,
        avgKeyWidthPx: Float,
        limit: Int = 5
    ): List<GlideCandidate> {
        if (rawPoints.size < 2 || keys.isEmpty() || avgKeyWidthPx <= 1f) return emptyList()

        var heightSum = 0f
        var heightCount = 0
        for (g in keys.values) {
            if (g.height > 1f) {
                heightSum += g.height
                heightCount++
            }
        }
        val avgKeyHeightPx = if (heightCount > 0) (heightSum / heightCount.toFloat()).coerceAtLeast(avgKeyWidthPx * 0.75f) else avgKeyWidthPx

        val stepPx = (avgKeyWidthPx * 0.25f).coerceIn(5f, 24f)
        val path = GlidePathProcessor.resample(rawPoints, stepPx)
        if (path.size < 2) return emptyList()

        val searchRadius = max(avgKeyWidthPx, avgKeyHeightPx * 0.85f) * 1.50f
        val startChars = expandWithAccentedVariants(
            GlidePathProcessor.nearestKeys(path.first().x, path.first().y, keys, searchRadius)
        )
        val endSearchRadius = max(avgKeyWidthPx, avgKeyHeightPx * 0.85f) * 1.60f
        val endChars = expandWithAccentedVariants(
            GlidePathProcessor.nearestKeys(path.last().x, path.last().y, keys, endSearchRadius)
        )
        if (startChars.isEmpty() || endChars.isEmpty()) return emptyList()

        val corridorChars = expandWithAccentedVariants(
            GlidePathProcessor.extractCorridorChars(path, keys, avgKeyWidthPx * 2.45f)
        )
        val visitedSeq = GlidePathProcessor.extractVisitedKeySequence(path, keys, avgKeyWidthPx * 0.95f)
        val dwellChars = GlidePathProcessor.detectDwellChars(rawPoints, keys)
        val inflectionKeys = GlidePathProcessor.detectInflectionKeys(path, keys, avgKeyWidthPx)
        val anchorSeq = GlidePathProcessor.detectAnchorSequence(path, keys, avgKeyWidthPx)
        val pathBounds = GlidePathProcessor.computeBounds(path)
        val pathWeights = GlidePathProcessor.computePointWeights(path)
        val pathShapeSig = GlidePathProcessor.computePathShapeSignature(path, SHAPE_SAMPLES)
        val boundsTolX = avgKeyWidthPx * 2.60f
        val boundsTolY = avgKeyHeightPx * 2.10f
        val pathLenPx = computePathLength(path)
        val pathTurnEnergy = computePathTurnEnergy(path, avgKeyWidthPx * 0.40f)
        val results = ArrayList<GlideCandidate>(24)

        for ((wordRaw, freq) in corpus.wordsForStartEnd(startChars, endChars, corridorChars)) {
            val word = wordRaw.lowercase()
            if (word.length < 2) continue

            val idealPoints = buildIdealPoints(word, keys, avgKeyWidthPx) ?: continue
            if (!matchesBoundingBox(idealPoints, pathBounds, boundsTolX, boundsTolY)) continue

            val idealLenPx = computeIdealLength(idealPoints)
            if (pathLenPx > 0f && idealLenPx > 0f) {
                val lenRatio = idealLenPx / pathLenPx
                if (lenRatio < 0.35f || lenRatio > 2.55f) continue
            }

            // Channel 1: Monotonic ordered key coverage (anisotropic X/Y, prevents reusing earlier letters like "куртку" on "клавиатуру")
            val orderedCovMean = computeOrderedCoverageCost(word, keys, path, avgKeyWidthPx, avgKeyHeightPx)
            if (orderedCovMean > 2.10f) continue

            // Channel 2: Minimum-jerk weighted spatial DTW (anisotropic X/Y)
            val dtwDist = computeNormalizedDtw(path, idealPoints, avgKeyWidthPx, avgKeyHeightPx, pathWeights)
            if (dtwDist > 2.95f) continue

            // Channel 3: SHARK2 location-invariant tangent shape similarity
            val idealShapeSig = GlidePathProcessor.computeShapeSignature(idealPoints, SHAPE_SAMPLES)
            val shapeCost = computeShapeCost(pathShapeSig, idealShapeSig)
            val shapeWeight = if (word.length <= 3) 0.55f else 1.55f

            // Channel 4: Endpoint precision, length consistency & turn-energy consistency
            val startDist = anisoDist(path.first().x - idealPoints.first().first, path.first().y - idealPoints.first().second, avgKeyWidthPx, avgKeyHeightPx)
            val endDist = anisoDist(path.last().x - idealPoints.last().first, path.last().y - idealPoints.last().second, avgKeyWidthPx, avgKeyHeightPx)
            val lenPenalty = if (pathLenPx > 0f && idealLenPx > 0f) {
                if (idealLenPx > pathLenPx) {
                    val excess = (idealLenPx - pathLenPx * 1.50f).coerceAtLeast(0f)
                    excess / max(idealLenPx, avgKeyWidthPx) * 2.10f
                } else {
                    val ratioOver = pathLenPx / max(idealLenPx, avgKeyWidthPx)
                    (pathLenPx - idealLenPx) / max(pathLenPx, avgKeyWidthPx) * 2.25f + (ratioOver - 1.40f).coerceAtLeast(0f) * 1.35f
                }
            } else 0f

            val idealTurnEnergy = computeWordTurnEnergy(word, keys, avgKeyWidthPx * 0.25f)
            val turnPenalty = when {
                idealTurnEnergy > pathTurnEnergy + 1.15f ->
                    (idealTurnEnergy - pathTurnEnergy - 1.15f) * (if (pathTurnEnergy < 0.45f) 1.65f else 0.85f)
                pathTurnEnergy > idealTurnEnergy * 1.45f + 0.95f ->
                    (pathTurnEnergy - idealTurnEnergy * 1.45f - 0.95f) * 0.95f
                else -> 0f
            }
            val unexplainedTurnPenalty = computeUnexplainedTurnPenalty(word, path, pathWeights, keys, avgKeyWidthPx, avgKeyHeightPx)

            // Channel 5: Monotonic key sequence, anchor order, inflection corners, dwell & frequency
            val seqScore = computeSequenceAlignmentScore(word, visitedSeq, keys, avgKeyWidthPx, avgKeyHeightPx)
            val doubleBonus = computeDoubleLetterBonus(word, dwellChars)
            val cornerBonus = computeInflectionBonus(word, inflectionKeys)
            val orderBonus = computeAnchorOrderScore(word, anchorSeq, keys, avgKeyWidthPx, avgKeyHeightPx)
            val freqBonus = ln((freq.coerceAtLeast(1) + 1).toFloat()) * 0.22f

            val maxDevPenalty = computeMaxDeviationPenalty(path, idealPoints, avgKeyWidthPx, avgKeyHeightPx)
            val endpointCost = (startDist + endDist) * 2.10f + (startDist * startDist + endDist * endDist) * 1.40f
            val spatialCost = dtwDist * 1.85f +
                endpointCost +
                orderedCovMean * 1.95f +
                unexplainedTurnPenalty +
                maxDevPenalty +
                turnPenalty +
                shapeCost * shapeWeight +
                lenPenalty
            val finalScore = freqBonus + doubleBonus * 0.35f + cornerBonus * 0.35f + orderBonus * 0.35f + seqScore * 0.35f - spatialCost

            results.add(
                GlideCandidate(
                    word = wordRaw,
                    score = finalScore,
                    spatialCost = spatialCost,
                    freqBonus = freqBonus
                )
            )
        }

        results.sortByDescending { it.score }
        if (NeuralOnnxEngine.isGlideProLoaded && results.size >= 2) {
            val rescoreCount = min(36, results.size)
            val topWords = ArrayList<String>(rescoreCount)
            for (i in 0 until rescoreCount) topWords.add(results[i].word)
            val neuralScores = NeuralOnnxEngine.scoreGlideCandidates(rawPoints, topWords, keys)
            for (i in 0 until rescoreCount) {
                val c = results[i]
                results[i] = c.copy(score = c.score + neuralScores[i] * 1.45f)
            }
            results.sortByDescending { it.score }
        }
        return if (results.size > limit) results.subList(0, limit) else results
    }

    private fun expandWithAccentedVariants(baseSet: Set<Char>): Set<Char> {
        if (baseSet.isEmpty()) return baseSet
        val out = HashSet<Char>(baseSet.size + 16)
        out.addAll(baseSet)
        for (ch in baseSet) {
            when (ch) {
                'е' -> { out.add('ё'); out.add('є') }
                'и' -> out.add('й')
                'і' -> out.add('ї')
                'г' -> out.add('ґ')
                'a' -> { out.add('á'); out.add('à'); out.add('â'); out.add('ä'); out.add('ã'); out.add('å'); out.add('ą'); out.add('ă'); out.add('æ') }
                'e' -> { out.add('é'); out.add('è'); out.add('ê'); out.add('ë'); out.add('ę'); out.add('ě') }
                'i' -> { out.add('í'); out.add('ì'); out.add('î'); out.add('ï'); out.add('ı') }
                'o' -> { out.add('ó'); out.add('ò'); out.add('ô'); out.add('ö'); out.add('õ'); out.add('ø'); out.add('ő') }
                'u' -> { out.add('ú'); out.add('ù'); out.add('û'); out.add('ü'); out.add('ů'); out.add('ű') }
                'y' -> { out.add('ý'); out.add('ÿ') }
                'n' -> { out.add('ñ'); out.add('ń'); out.add('ň') }
                'c' -> { out.add('ç'); out.add('ć'); out.add('č') }
                's' -> { out.add('ş'); out.add('ś'); out.add('š'); out.add('ș'); out.add('ß') }
                'g' -> out.add('ğ')
                'l' -> { out.add('ł'); out.add('ľ'); out.add('ĺ') }
                'r' -> { out.add('ř'); out.add('ŕ') }
                'z' -> { out.add('ź'); out.add('ż'); out.add('ž') }
                'd' -> { out.add('ď'); out.add('đ') }
                't' -> { out.add('ť'); out.add('ț'); out.add('ţ') }
                'ا' -> { out.add('أ'); out.add('إ'); out.add('آ'); out.add('ٱ') }
                'ه' -> out.add('ة')
                'ي' -> out.add('ى')
                'ک' -> out.add('ك')
                'ی' -> out.add('ي')
            }
        }
        return out
    }

    /**
     * Checks that the finger path actually passed near every distinct letter in [word].
     * Returns Float.NaN if any letter is farther than [MAX_LETTER_MISS_KW] key widths from the entire path.
     */
    private fun computeCoveragePenalty(
        word: String,
        keys: Map<Char, KeyGeometry>,
        path: List<GlidePoint>,
        avgKeyWidthPx: Float,
        avgKeyHeightPx: Float
    ): Float {
        var totalPenalty = 0f
        var prevCh = '\u0000'
        for (i in word.indices) {
            val ch = word[i]
            if (isIgnoredGlideChar(ch)) continue
            if (ch == prevCh) continue
            prevCh = ch
            val geom = keys[ch] ?: keys[fallbackBaseChar(ch)] ?: continue
            var minDistSq = Float.POSITIVE_INFINITY
            for (p in path) {
                val dx = (p.x - geom.cx) / avgKeyWidthPx
                val dy = (p.y - geom.cy) / avgKeyHeightPx
                val dSq = dx * dx + dy * dy
                if (dSq < minDistSq) minDistSq = dSq
            }
            val minDistNorm = kotlin.math.sqrt(minDistSq)
            if (minDistNorm > MAX_LETTER_MISS_KW) {
                return Float.NaN
            }
            if (minDistNorm > 0.88f) {
                val excess = minDistNorm - 0.88f
                totalPenalty += excess * 1.85f + excess * excess * 1.45f
            }
        }
        return totalPenalty
    }

    private fun computeShapeCost(sigA: FloatArray, sigB: FloatArray): Float {
        val pairs = min(sigA.size, sigB.size) / 2
        if (pairs <= 0) return 0f
        var dotSum = 0f
        var valid = 0
        for (i in 0 until pairs) {
            val ax = sigA[i * 2]
            val ay = sigA[i * 2 + 1]
            val bx = sigB[i * 2]
            val by = sigB[i * 2 + 1]
            if ((ax != 0f || ay != 0f) && (bx != 0f || by != 0f)) {
                dotSum += (ax * bx + ay * by).coerceIn(-1f, 1f)
                valid++
            }
        }
        if (valid == 0) return 0f
        val avgCos = dotSum / valid.toFloat()
        return (1f - avgCos).coerceIn(0f, 2f)
    }

    private fun computeSequenceAlignmentScore(
        word: String,
        visitedSeq: List<Char>,
        keys: Map<Char, KeyGeometry>,
        avgKeyWidthPx: Float,
        avgKeyHeightPx: Float
    ): Float {
        if (visitedSeq.isEmpty()) return 0f
        var seqIdx = 0
        var matchedWeight = 0f
        var letterCount = 0

        for (i in word.indices) {
            val rawCh = word[i]
            if (isIgnoredGlideChar(rawCh)) continue
            letterCount++
            val wc = if (keys.containsKey(rawCh)) rawCh else fallbackBaseChar(rawCh)
            val wg = keys[wc]
            var found = false
            for (j in seqIdx until visitedSeq.size) {
                val vc = visitedSeq[j]
                if (vc == wc) {
                    matchedWeight += 1.0f
                    seqIdx = j
                    found = true
                    break
                }
                if (wg != null) {
                    val vg = keys[vc]
                    if (vg != null && anisoDist(wg.cx - vg.cx, wg.cy - vg.cy, avgKeyWidthPx, avgKeyHeightPx) <= 1.25f) {
                        matchedWeight += 0.45f
                        seqIdx = j
                        found = true
                        break
                    }
                }
            }
            if (!found) {
                matchedWeight -= 0.35f
            }
        }
        if (letterCount == 0) return 0f
        return (matchedWeight / letterCount.toFloat()) * 1.10f
    }

    private fun matchesBoundingBox(
        ideal: List<Pair<Float, Float>>,
        pathBounds: PathBounds,
        tolX: Float,
        tolY: Float
    ): Boolean {
        var minX = Float.POSITIVE_INFINITY
        var maxX = Float.NEGATIVE_INFINITY
        var minY = Float.POSITIVE_INFINITY
        var maxY = Float.NEGATIVE_INFINITY
        for ((x, y) in ideal) {
            if (x < minX) minX = x
            if (x > maxX) maxX = x
            if (y < minY) minY = y
            if (y > maxY) maxY = y
        }
        return abs(minX - pathBounds.minX) <= tolX &&
            abs(maxX - pathBounds.maxX) <= tolX &&
            abs(minY - pathBounds.minY) <= tolY &&
            abs(maxY - pathBounds.maxY) <= tolY
    }

    private fun isIgnoredGlideChar(ch: Char): Boolean {
        if (ch == '\'' || ch == '’' || ch == '-' || ch == 'ـ') return true
        val code = ch.code
        return (code in 0x064B..0x065F) || code == 0x0670 || (code in 0x0591..0x05C7)
    }

    private fun fallbackBaseChar(ch: Char): Char = when (ch) {
        'ё' -> 'е'
        'ї' -> 'і'
        'є' -> 'е'
        'ґ' -> 'г'
        'á', 'à', 'â', 'ä', 'ã', 'å', 'ą', 'ă', 'æ' -> 'a'
        'é', 'è', 'ê', 'ë', 'ę', 'ě' -> 'e'
        'í', 'ì', 'î', 'ï', 'ı' -> 'i'
        'ó', 'ò', 'ô', 'ö', 'õ', 'ø', 'ő' -> 'o'
        'ú', 'ù', 'û', 'ü', 'ů', 'ű' -> 'u'
        'ý', 'ÿ' -> 'y'
        'ñ', 'ń', 'ň' -> 'n'
        'ç', 'ć', 'č' -> 'c'
        'ş', 'ś', 'š', 'ș', 'ß' -> 's'
        'ğ' -> 'g'
        'ł', 'ľ', 'ĺ' -> 'l'
        'ř', 'ŕ' -> 'r'
        'ź', 'ż', 'ž' -> 'z'
        'ď', 'đ' -> 'd'
        'ť', 'ț', 'ţ' -> 't'
        'أ', 'إ', 'آ', 'ٱ' -> 'ا'
        'ة' -> 'ه'
        'ى' -> 'ي'
        'ك' -> 'ک'
        'ي' -> 'ی'
        else -> ch
    }

    /**
     * Penalizes interior letters that only appear along fast straight-line transit
     * (no corner/slowdown anchor nearby), preventing straight swipes like "б->ы" from
     * hallucinating collinear pass-through words like "боты".
     */
    /**
     * Reverse path coverage: every region the finger actually swiped must be within 1.20W
     * of the candidate's ideal polyline, preventing short words like "кому" from beating "клавиатуру".
     */
    private fun computeMaxDeviationPenalty(
        path: List<GlidePoint>,
        ideal: List<Pair<Float, Float>>,
        avgKeyWidthPx: Float,
        avgKeyHeightPx: Float
    ): Float {
        if (path.isEmpty() || ideal.isEmpty()) return 0f
        var maxDev = 0f
        val step = if (path.size > 24) 2 else 1
        var i = 0
        while (i < path.size) {
            val px = path[i].x
            val py = path[i].y
            var minD = Float.POSITIVE_INFINITY
            for (j in ideal.indices) {
                val d = anisoDist(px - ideal[j].first, py - ideal[j].second, avgKeyWidthPx, avgKeyHeightPx)
                if (d < minD) minD = d
            }
            if (minD > maxDev) maxDev = minD
            i += step
        }
        return if (maxDev > 1.05f) (maxDev - 1.05f) * 1.85f else 0f
    }

    private fun computePassThroughPenalty(
        word: String,
        path: List<GlidePoint>,
        pathWeights: FloatArray,
        keys: Map<Char, KeyGeometry>,
        avgKeyWidthPx: Float,
        avgKeyHeightPx: Float
    ): Float {
        if (word.length < 3 || path.size < 3) return 0f
        var penalty = 0f
        var prevCh = word[0]
        for (i in 1 until word.length - 1) {
            val ch = word[i]
            if (isIgnoredGlideChar(ch) || ch == prevCh) continue
            prevCh = ch
            val geom = keys[ch] ?: keys[fallbackBaseChar(ch)] ?: continue
            var minAnchorDist = Float.POSITIVE_INFINITY
            for (pIdx in path.indices) {
                if (pathWeights[pIdx] < 0.72f) continue
                val d = anisoDist(path[pIdx].x - geom.cx, path[pIdx].y - geom.cy, avgKeyWidthPx, avgKeyHeightPx)
                if (d < minAnchorDist) minAnchorDist = d
            }
            if (minAnchorDist > 1.05f) {
                penalty += 0.34f
            }
        }
        return penalty
    }

    private fun computeInflectionBonus(word: String, inflectionKeys: Set<Char>): Float {
        if (inflectionKeys.isEmpty()) return 0f
        var bonus = 0f
        for (ch in inflectionKeys) {
            bonus += if (ch in word) 0.30f else -0.24f
        }
        return bonus
    }

    private fun computeAnchorOrderScore(
        word: String,
        anchorSeq: List<Char>,
        keys: Map<Char, KeyGeometry>,
        avgKeyWidthPx: Float,
        avgKeyHeightPx: Float
    ): Float {
        if (anchorSeq.isEmpty()) return 0f
        var wordIdx = 0
        var bonus = 0f
        for (anchor in anchorSeq) {
            val anchorGeom = keys[anchor]
            var matched = false
            for (i in wordIdx until word.length) {
                val rawCh = word[i]
                if (isIgnoredGlideChar(rawCh)) continue
                val wc = if (keys.containsKey(rawCh)) rawCh else fallbackBaseChar(rawCh)
                if (wc == anchor) {
                    bonus += 0.36f
                    wordIdx = i + 1
                    matched = true
                    break
                }
                if (anchorGeom != null) {
                    val wg = keys[wc]
                    if (wg != null && anisoDist(wg.cx - anchorGeom.cx, wg.cy - anchorGeom.cy, avgKeyWidthPx, avgKeyHeightPx) <= 1.25f) {
                        bonus += 0.14f
                        wordIdx = i + 1
                        matched = true
                        break
                    }
                }
            }
            if (!matched) {
                bonus -= 0.30f
            }
        }
        return bonus
    }

    private fun buildIdealPoints(
        word: String,
        keys: Map<Char, KeyGeometry>,
        avgKeyWidthPx: Float
    ): List<Pair<Float, Float>>? {
        val pts = ArrayList<Pair<Float, Float>>(word.length * 4)
        val segStep = (avgKeyWidthPx * 0.55f).coerceAtLeast(24f)
        for (i in word.indices) {
            val ch = word[i]
            if (isIgnoredGlideChar(ch)) continue
            val geom = keys[ch] ?: keys[fallbackBaseChar(ch)] ?: return null
            if (pts.isNotEmpty()) {
                val prev = pts.last()
                val dx = geom.cx - prev.first
                val dy = geom.cy - prev.second
                val dist = hypot(dx, dy)
                if (dist > 1f) {
                    val steps = kotlin.math.ceil((dist / segStep).toDouble()).toInt().coerceIn(2, 8)
                    for (s in 1 until steps) {
                        val t = s.toFloat() / steps.toFloat()
                        pts.add((prev.first + dx * t) to (prev.second + dy * t))
                    }
                }
            }
            pts.add(geom.cx to geom.cy)
        }
        return if (pts.isEmpty()) null else pts
    }

    private fun anisoDist(dx: Float, dy: Float, normX: Float, normY: Float): Float =
        hypot(dx / normX, dy / normY)

    private fun computeNormalizedDtw(
        path: List<GlidePoint>,
        ideal: List<Pair<Float, Float>>,
        normX: Float,
        normY: Float,
        weights: FloatArray
    ): Float {
        val n = path.size
        val m = ideal.size
        var prev = FloatArray(m) { Float.POSITIVE_INFINITY }
        var curr = FloatArray(m) { Float.POSITIVE_INFINITY }

        var totalWeight = weights[0]
        for (j in 0 until m) {
            val d = anisoDist(path[0].x - ideal[j].first, path[0].y - ideal[j].second, normX, normY) * weights[0]
            prev[j] = if (j == 0) d else prev[j - 1] + d
        }

        for (i in 1 until n) {
            val px = path[i].x
            val py = path[i].y
            val w = weights[i]
            totalWeight += w
            for (j in 0 until m) {
                val cost = anisoDist(px - ideal[j].first, py - ideal[j].second, normX, normY) * w
                val bestPrev = min(
                    prev[j],
                    if (j > 0) min(prev[j - 1], curr[j - 1]) else prev[j]
                )
                curr[j] = cost + bestPrev
            }
            val tmp = prev
            prev = curr
            curr = tmp
        }
        return prev[m - 1] / totalWeight.coerceAtLeast(1f)
    }

    private fun computeDoubleLetterBonus(word: String, dwellChars: Set<Char>): Float {
        if (dwellChars.isEmpty()) return 0f
        var bonus = 0f
        for (i in 1 until word.length) {
            if (word[i] == word[i - 1] && word[i] in dwellChars) {
                bonus += 0.45f
            }
        }
        return bonus
    }

    private fun computePathLength(path: List<GlidePoint>): Float {
        var total = 0f
        for (i in 1 until path.size) {
            total += hypot(path[i].x - path[i - 1].x, path[i].y - path[i - 1].y)
        }
        return total
    }

    private fun computeIdealLength(pts: List<Pair<Float, Float>>): Float {
        var total = 0f
        for (i in 1 until pts.size) {
            total += hypot(pts[i].first - pts[i - 1].first, pts[i].second - pts[i - 1].second)
        }
        return total
    }

    private fun computeOrderedCoverageCost(
        word: String,
        keys: Map<Char, KeyGeometry>,
        path: List<GlidePoint>,
        avgKeyWidthPx: Float,
        avgKeyHeightPx: Float
    ): Float {
        val gPts = ArrayList<KeyGeometry>(word.length)
        var prevCh = '\u0000'
        for (i in word.indices) {
            val ch = word[i]
            if (isIgnoredGlideChar(ch) || ch == prevCh) continue
            prevCh = ch
            val geom = keys[ch] ?: keys[fallbackBaseChar(ch)] ?: return 9f
            gPts.add(geom)
        }
        val m = gPts.size
        val n = path.size
        if (m == 0 || n == 0) return 0f
        var prev = FloatArray(n)
        var curr = FloatArray(n)
        val g0 = gPts[0]
        var best0 = Float.POSITIVE_INFINITY
        for (i in 0 until n) {
            val d = anisoDist(path[i].x - g0.cx, path[i].y - g0.cy, avgKeyWidthPx, avgKeyHeightPx)
            if (d < best0) best0 = d
            prev[i] = best0
        }
        for (j in 1 until m) {
            val gj = gPts[j]
            var runMin = Float.POSITIVE_INFINITY
            for (i in 0 until n) {
                val d = anisoDist(path[i].x - gj.cx, path[i].y - gj.cy, avgKeyWidthPx, avgKeyHeightPx)
                val cand = prev[i] + d
                if (cand < runMin) runMin = cand
                curr[i] = runMin
            }
            val tmp = prev
            prev = curr
            curr = tmp
        }
        return prev[n - 1] / m.toFloat()
    }

    private fun computeUnexplainedTurnPenalty(
        word: String,
        path: List<GlidePoint>,
        pathWeights: FloatArray,
        keys: Map<Char, KeyGeometry>,
        avgKeyWidthPx: Float,
        avgKeyHeightPx: Float
    ): Float {
        if (path.size < 3) return 0f
        val wPts = ArrayList<KeyGeometry>(word.length)
        for (i in word.indices) {
            val ch = word[i]
            if (isIgnoredGlideChar(ch)) continue
            val g = keys[ch] ?: keys[fallbackBaseChar(ch)] ?: continue
            wPts.add(g)
        }
        if (wPts.isEmpty()) return 0f
        var pen = 0f
        for (i in 1 until path.size - 1) {
            if (pathWeights[i] < 0.85f) continue
            val px = path[i].x
            val py = path[i].y
            var md = Float.POSITIVE_INFINITY
            for (g in wPts) {
                val d = anisoDist(px - g.cx, py - g.cy, avgKeyWidthPx, avgKeyHeightPx)
                if (d < md) md = d
            }
            if (md > 0.85f) {
                pen += (md - 0.85f) * 1.45f
            }
        }
        return pen
    }

    private fun computePathTurnEnergy(path: List<GlidePoint>, minSeg: Float): Float {
        if (path.size < 3) return 0f
        val simp = ArrayList<Pair<Float, Float>>(path.size)
        simp.add(path.first().x to path.first().y)
        for (i in 1 until path.size - 1) {
            val last = simp.last()
            if (hypot(path[i].x - last.first, path[i].y - last.second) >= minSeg) {
                simp.add(path[i].x to path[i].y)
            }
        }
        simp.add(path.last().x to path.last().y)
        if (simp.size < 3) return 0f
        var energy = 0f
        for (i in 1 until simp.size - 1) {
            val v1x = simp[i].first - simp[i - 1].first
            val v1y = simp[i].second - simp[i - 1].second
            val v2x = simp[i + 1].first - simp[i].first
            val v2y = simp[i + 1].second - simp[i].second
            val l1 = hypot(v1x, v1y)
            val l2 = hypot(v2x, v2y)
            if (l1 > 1f && l2 > 1f) {
                val cosT = ((v1x * v2x + v1y * v2y) / (l1 * l2)).coerceIn(-1f, 1f)
                energy += (1f - cosT).coerceAtLeast(0f)
            }
        }
        return energy
    }

    private fun computeWordTurnEnergy(word: String, keys: Map<Char, KeyGeometry>, minSeg: Float): Float {
        val pts = ArrayList<Pair<Float, Float>>(word.length)
        for (i in word.indices) {
            val ch = word[i]
            if (isIgnoredGlideChar(ch)) continue
            val g = keys[ch] ?: keys[fallbackBaseChar(ch)] ?: continue
            pts.add(g.cx to g.cy)
        }
        if (pts.size < 3) return 0f
        val simp = ArrayList<Pair<Float, Float>>(pts.size)
        simp.add(pts.first())
        for (i in 1 until pts.size - 1) {
            val last = simp.last()
            if (hypot(pts[i].first - last.first, pts[i].second - last.second) >= minSeg) {
                simp.add(pts[i])
            }
        }
        simp.add(pts.last())
        if (simp.size < 3) return 0f
        var energy = 0f
        for (i in 1 until simp.size - 1) {
            val v1x = simp[i].first - simp[i - 1].first
            val v1y = simp[i].second - simp[i - 1].second
            val v2x = simp[i + 1].first - simp[i].first
            val v2y = simp[i + 1].second - simp[i].second
            val l1 = hypot(v1x, v1y)
            val l2 = hypot(v2x, v2y)
            if (l1 > 1f && l2 > 1f) {
                val cosT = ((v1x * v2x + v1y * v2y) / (l1 * l2)).coerceIn(-1f, 1f)
                energy += (1f - cosT).coerceAtLeast(0f)
            }
        }
        return energy
    }

    private companion object {
        const val SHAPE_SAMPLES = 12
        const val MAX_LETTER_MISS_KW = 2.45f
    }
}
