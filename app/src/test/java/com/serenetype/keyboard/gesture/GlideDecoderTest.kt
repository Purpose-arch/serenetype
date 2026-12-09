package com.serenetype.keyboard.gesture

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GlideDecoderTest {

    private fun buildQwertyKeys(): Map<Char, KeyGeometry> {
        val rows = listOf("qwertyuiop", "asdfghjkl", "zxcvbnm")
        val map = HashMap<Char, KeyGeometry>()
        val keyW = 100f
        val keyH = 120f
        rows.forEachIndexed { rIdx, row ->
            val xOffset = if (rIdx == 1) 50f else if (rIdx == 2) 150f else 0f
            row.forEachIndexed { cIdx, ch ->
                map[ch] = KeyGeometry(
                    ch = ch,
                    cx = xOffset + cIdx * keyW + keyW * 0.5f,
                    cy = rIdx * keyH + keyH * 0.5f,
                    width = keyW,
                    height = keyH
                )
            }
        }
        return map
    }

    @Test
    fun `resample produces uniform spacing and preserves endpoints`() {
        val pts = listOf(
            GlidePoint(0f, 0f, 0L),
            GlidePoint(300f, 0f, 100L)
        )
        val resampled = GlidePathProcessor.resample(pts, stepPx = 50f)
        assertTrue(resampled.size >= 7)
        assertEquals(0f, resampled.first().x, 0.1f)
        assertEquals(300f, resampled.last().x, 0.1f)
    }

    @Test
    fun `decode ranks target word hello first on qwerty swipe`() {
        val keys = buildQwertyKeys()
        val corpus = object : WordCorpusProvider {
            private val words = listOf(
                "hello" to 5000,
                "help" to 4000,
                "hero" to 3500,
                "world" to 6000,
                "halo" to 1200
            )
            override fun wordsForStartEnd(startChars: Set<Char>, endChars: Set<Char>): Sequence<Pair<String, Int>> {
                return words.asSequence().filter { it.first.first() in startChars && it.first.last() in endChars }
            }
        }

        val h = keys['h']!!
        val e = keys['e']!!
        val l = keys['l']!!
        val o = keys['o']!!
        val swipe = listOf(
            GlidePoint(h.cx, h.cy, 0L),
            GlidePoint(e.cx, e.cy, 40L),
            GlidePoint(l.cx, l.cy, 80L),
            GlidePoint(l.cx + 4f, l.cy, 230L),
            GlidePoint(o.cx, o.cy, 290L)
        )

        val candidates = GlideDecoder().decode(swipe, keys, corpus, avgKeyWidthPx = 100f)
        assertTrue(candidates.isNotEmpty())
        assertEquals("hello", candidates.first().word)
    }

    @Test
    fun `dwell on o key boosts good over god`() {
        val keys = buildQwertyKeys()
        val corpus = object : WordCorpusProvider {
            private val words = listOf("god" to 2000, "good" to 2000)
            override fun wordsForStartEnd(startChars: Set<Char>, endChars: Set<Char>): Sequence<Pair<String, Int>> {
                return words.asSequence()
            }
        }
        val g = keys['g']!!
        val o = keys['o']!!
        val d = keys['d']!!
        val swipe = listOf(
            GlidePoint(g.cx, g.cy, 0L),
            GlidePoint(o.cx, o.cy, 50L),
            GlidePoint(o.cx + 3f, o.cy + 2f, 220L),
            GlidePoint(d.cx, d.cy, 280L)
        )
        val candidates = GlideDecoder().decode(swipe, keys, corpus, avgKeyWidthPx = 100f)
        assertEquals("good", candidates.first().word)
    }

    @Test
    fun `detects inflection corner keys on sharp direction changes`() {
        val keys = buildQwertyKeys()
        val q = keys['q']!!
        val p = keys['p']!!
        val m = keys['m']!!
        val path = GlidePathProcessor.resample(
            listOf(
                GlidePoint(q.cx, q.cy, 0L),
                GlidePoint(p.cx, p.cy, 100L),
                GlidePoint(m.cx, m.cy, 200L)
            ),
            stepPx = 28f
        )
        val corners = GlidePathProcessor.detectInflectionKeys(path, keys, avgKeyWidthPx = 100f)
        assertTrue(corners.contains('p'))
    }

    @Test
    fun `detects fast reversal loop as double letter dwell`() {
        val keys = buildQwertyKeys()
        val o = keys['o']!!
        val raw = listOf(
            GlidePoint(o.cx - 20f, o.cy, 0L),
            GlidePoint(o.cx, o.cy, 10L),
            GlidePoint(o.cx - 20f, o.cy + 2f, 20L)
        )
        val dwell = GlidePathProcessor.detectDwellChars(raw, keys)
        assertTrue(dwell.contains('o'))
    }

    @Test
    fun `computeBounds and shape pruning filter mismatched words`() {
        val keys = buildQwertyKeys()
        val bounds = GlidePathProcessor.computeBounds(
            listOf(GlidePoint(10f, 20f, 0L), GlidePoint(100f, 80f, 10L))
        )
        assertEquals(PathBounds(10f, 100f, 20f, 80f), bounds)

        val corpus = object : WordCorpusProvider {
            private val words = listOf("qw" to 5000, "qmw" to 9000)
            override fun wordsForStartEnd(startChars: Set<Char>, endChars: Set<Char>): Sequence<Pair<String, Int>> {
                return words.asSequence()
            }
        }
        val q = keys['q']!!
        val w = keys['w']!!
        val swipe = listOf(GlidePoint(q.cx, q.cy, 0L), GlidePoint(w.cx, w.cy, 100L))
        val candidates = GlideDecoder().decode(swipe, keys, corpus, avgKeyWidthPx = 100f)
        assertFalse(candidates.isEmpty())
        assertEquals("qw", candidates.first().word)
        assertFalse(candidates.any { it.word == "qmw" })
    }

    @Test
    fun `decodes word even when swipe starts slightly off key onto neighbor`() {
        val keys = buildQwertyKeys()
        val corpus = object : WordCorpusProvider {
            private val words = listOf("hello" to 5000, "jello" to 800)
            override fun wordsForStartEnd(startChars: Set<Char>, endChars: Set<Char>): Sequence<Pair<String, Int>> {
                return words.asSequence().filter { it.first.first() in startChars && it.first.last() in endChars }
            }
        }
        val j = keys['j']!! // neighbor of h
        val h = keys['h']!!
        val e = keys['e']!!
        val l = keys['l']!!
        val o = keys['o']!!
        val swipe = listOf(
            GlidePoint((j.cx + h.cx) * 0.55f, h.cy, 0L),
            GlidePoint(e.cx, e.cy, 50L),
            GlidePoint(l.cx, l.cy, 100L),
            GlidePoint(l.cx + 2f, l.cy, 250L),
            GlidePoint(o.cx, o.cy, 310L)
        )
        val candidates = GlideDecoder().decode(swipe, keys, corpus, avgKeyWidthPx = 100f)
        assertTrue(candidates.any { it.word == "hello" })
    }

    @Test
    fun `decodes accented words via base key fallback`() {
        val keys = buildQwertyKeys() // has 'e' and 'a', no 'é'
        val corpus = object : WordCorpusProvider {
            private val words = listOf("café" to 5000, "cafe" to 1000)
            override fun wordsForStartEnd(startChars: Set<Char>, endChars: Set<Char>): Sequence<Pair<String, Int>> {
                return words.asSequence()
            }
        }
        val c = keys['c']!!
        val a = keys['a']!!
        val f = keys['f']!!
        val e = keys['e']!!
        val swipe = listOf(
            GlidePoint(c.cx, c.cy, 0L),
            GlidePoint(a.cx, a.cy, 40L),
            GlidePoint(f.cx, f.cy, 80L),
            GlidePoint(e.cx, e.cy, 120L)
        )
        val candidates = GlideDecoder().decode(swipe, keys, corpus, avgKeyWidthPx = 100f)
        assertTrue(candidates.any { it.word == "café" })
    }

    @Test
    fun `decodes how over house even when house has higher frequency`() {
        val keys = buildQwertyKeys()
        val corpus = object : WordCorpusProvider {
            private val words = listOf("house" to 55000, "how" to 12000, "who" to 15000)
            override fun wordsForStartEnd(startChars: Set<Char>, endChars: Set<Char>): Sequence<Pair<String, Int>> {
                return words.asSequence()
            }
        }
        val h = keys['h']!!
        val o = keys['o']!!
        val w = keys['w']!!
        val swipe = listOf(
            GlidePoint(h.cx, h.cy, 0L),
            GlidePoint(o.cx, o.cy, 55L),
            GlidePoint(w.cx, w.cy, 120L)
        )
        val candidates = GlideDecoder().decode(swipe, keys, corpus, avgKeyWidthPx = 100f)
        assertFalse(candidates.isEmpty())
        assertEquals("how", candidates.first().word)
    }

    @Test
    fun `decodes contractions like I'm by skipping apostrophe in ideal path`() {
        val keys = buildQwertyKeys()
        val corpus = object : WordCorpusProvider {
            private val words = listOf("I'm" to 30000, "in" to 45000)
            override fun wordsForStartEnd(startChars: Set<Char>, endChars: Set<Char>): Sequence<Pair<String, Int>> {
                return words.asSequence()
            }
        }
        val iKey = keys['i']!!
        val mKey = keys['m']!!
        val swipe = listOf(
            GlidePoint(iKey.cx, iKey.cy, 0L),
            GlidePoint((iKey.cx + mKey.cx) * 0.5f, (iKey.cy + mKey.cy) * 0.5f, 45L),
            GlidePoint(mKey.cx, mKey.cy, 90L)
        )
        val candidates = GlideDecoder().decode(swipe, keys, corpus, avgKeyWidthPx = 100f)
        assertFalse(candidates.isEmpty())
        assertEquals("I'm", candidates.first().word)
    }

    @Test
    fun `disambiguates chronological corner order for form vs from`() {
        val keys = buildQwertyKeys()
        val corpus = object : WordCorpusProvider {
            private val words = listOf("from" to 40000, "form" to 18000)
            override fun wordsForStartEnd(startChars: Set<Char>, endChars: Set<Char>): Sequence<Pair<String, Int>> {
                return words.asSequence()
            }
        }
        val f = keys['f']!!
        val o = keys['o']!!
        val r = keys['r']!!
        val m = keys['m']!!
        val swipe = listOf(
            GlidePoint(f.cx, f.cy, 0L),
            GlidePoint(o.cx, o.cy, 80L),
            GlidePoint(r.cx, r.cy, 170L),
            GlidePoint(m.cx, m.cy, 250L)
        )
        val candidates = GlideDecoder().decode(swipe, keys, corpus, avgKeyWidthPx = 100f)
        assertFalse(candidates.isEmpty())
        assertEquals("form", candidates.first().word)
    }

    private fun buildRussianJcukenKeys(): Map<Char, KeyGeometry> {
        val rows = listOf("йцукенгшщзх", "фывапролджэ", "ячсмитьбю")
        val map = HashMap<Char, KeyGeometry>()
        val keyW = 90f
        val keyH = 120f
        rows.forEachIndexed { rIdx, row ->
            val xOffset = if (rIdx == 2) 90f else 0f
            row.forEachIndexed { cIdx, ch ->
                map[ch] = KeyGeometry(
                    ch = ch,
                    cx = xOffset + cIdx * keyW + keyW * 0.5f,
                    cy = rIdx * keyH + keyH * 0.5f,
                    width = keyW,
                    height = keyH
                )
            }
        }
        return map
    }

    @Test
    fun `decodes russian short word но over longer words with untouched letters`() {
        val keys = buildRussianJcukenKeys()
        val corpus = object : WordCorpusProvider {
            private val words = listOf(
                "он" to 55000,
                "надо" to 48000,
                "окно" to 32000,
                "много" to 42000,
                "но" to 28000,
                "не" to 52000
            )
            override fun wordsForStartEnd(startChars: Set<Char>, endChars: Set<Char>): Sequence<Pair<String, Int>> {
                return words.asSequence().filter { it.first.first() in startChars && it.first.last() in endChars }
            }
        }
        val n = keys['н']!!
        val o = keys['о']!!
        val swipe = listOf(
            GlidePoint(n.cx, n.cy, 0L),
            GlidePoint((n.cx + o.cx) * 0.5f, (n.cy + o.cy) * 0.5f, 35L),
            GlidePoint(o.cx, o.cy, 70L)
        )
        val candidates = GlideDecoder().decode(swipe, keys, corpus, avgKeyWidthPx = 90f)
        assertFalse(candidates.isEmpty())
        assertEquals("но", candidates.first().word)
        assertFalse(candidates.any { it.word == "окно" || it.word == "много" })
    }

    @Test
    fun `decodes russian привет accurately on jcuken swipe`() {
        val keys = buildRussianJcukenKeys()
        val corpus = object : WordCorpusProvider {
            private val words = listOf(
                "привет" to 35000,
                "приветствую" to 42000,
                "привезти" to 18000,
                "пока" to 45000
            )
            override fun wordsForStartEnd(startChars: Set<Char>, endChars: Set<Char>): Sequence<Pair<String, Int>> {
                return words.asSequence().filter { it.first.first() in startChars && it.first.last() in endChars }
            }
        }
        val pts = listOf('п', 'р', 'и', 'в', 'е', 'т').mapIndexed { idx, ch ->
            val k = keys[ch]!!
            GlidePoint(k.cx, k.cy, idx * 45L)
        }
        val candidates = GlideDecoder().decode(pts, keys, corpus, avgKeyWidthPx = 90f)
        assertFalse(candidates.isEmpty())
        assertEquals("привет", candidates.first().word)
    }

    @Test
    fun `decodes polish and german diacritic words via base keys`() {
        val keys = buildQwertyKeys()
        val corpus = object : WordCorpusProvider {
            private val words = listOf("cześć" to 12000, "straße" to 15000, "mañana" to 14000)
            override fun wordsForStartEnd(startChars: Set<Char>, endChars: Set<Char>): Sequence<Pair<String, Int>> {
                return words.asSequence().filter { it.first.first() in startChars && it.first.last() in endChars }
            }
        }
        val polishPts = listOf('c', 'z', 'e', 's', 'c').mapIndexed { idx, ch ->
            val k = keys[ch]!!
            GlidePoint(k.cx, k.cy, idx * 45L)
        }
        val plCands = GlideDecoder().decode(polishPts, keys, corpus, avgKeyWidthPx = 100f)
        assertFalse(plCands.isEmpty())
        assertEquals("cześć", plCands.first().word)

        val spanishPts = listOf('m', 'a', 'n', 'a', 'n', 'a').mapIndexed { idx, ch ->
            val k = keys[ch]!!
            GlidePoint(k.cx, k.cy, idx * 45L)
        }
        val esCands = GlideDecoder().decode(spanishPts, keys, corpus, avgKeyWidthPx = 100f)
        assertFalse(esCands.isEmpty())
        assertEquals("mañana", esCands.first().word)
    }

    @Test
    fun `common russian words привет как дела beat rare words with similar geometry`() {
        val keys = buildRussianJcukenKeys()
        val corpus = object : WordCorpusProvider {
            private val words = listOf(
                "привет" to 22000,
                "приват" to 120,
                "приют" to 180,
                "как" to 24000,
                "кряк" to 90,
                "дела" to 21000,
                "дула" to 110
            )
            override fun wordsForStartEnd(startChars: Set<Char>, endChars: Set<Char>): Sequence<Pair<String, Int>> {
                return words.asSequence().filter { it.first.first() in startChars && it.first.last() in endChars }
            }
        }
        val kakPts = listOf('к', 'а', 'к').mapIndexed { idx, ch ->
            val k = keys[ch]!!
            GlidePoint(k.cx, k.cy, idx * 45L)
        }
        val kakCands = GlideDecoder().decode(kakPts, keys, corpus, avgKeyWidthPx = 90f)
        assertEquals("как", kakCands.first().word)

        val delaPts = listOf('д', 'е', 'л', 'а').mapIndexed { idx, ch ->
            val k = keys[ch]!!
            GlidePoint(k.cx, k.cy, idx * 45L)
        }
        val delaCands = GlideDecoder().decode(delaPts, keys, corpus, avgKeyWidthPx = 90f)
        assertEquals("дела", delaCands.first().word)
    }

    @Test
    fun `pass-through and coverage penalties prevent боты from beating бы and кому from beating клавиатуру`() {
        val keys = buildRussianJcukenKeys()
        val corpus = object : WordCorpusProvider {
            private val words = listOf(
                "бы" to 42000,
                "боты" to 600,
                "клавиатуру" to 8500,
                "кому" to 28000,
            )
            override fun wordsForStartEnd(startChars: Set<Char>, endChars: Set<Char>): Sequence<Pair<String, Int>> {
                return words.asSequence().filter { it.first.first() in startChars && it.first.last() in endChars }
            }
        }
        val b = keys['б']!!
        val y = keys['ы']!!
        val bySwipe = listOf(
            GlidePoint(b.cx, b.cy, 0L),
            GlidePoint((b.cx + y.cx) * 0.5f, (b.cy + y.cy) * 0.5f, 35L),
            GlidePoint(y.cx, y.cy, 70L)
        )
        val byCands = GlideDecoder().decode(bySwipe, keys, corpus, avgKeyWidthPx = 90f)
        assertEquals("бы", byCands.firstOrNull()?.word)

        val klavPts = "клавиатуру".mapIndexed { idx, ch ->
            val k = keys[ch]!!
            GlidePoint(k.cx, k.cy, idx * 45L)
        }
        val klavCands = GlideDecoder().decode(klavPts, keys, corpus, avgKeyWidthPx = 90f)
        assertEquals("клавиатуру", klavCands.firstOrNull()?.word)
    }

    @Test
    fun `common how beats rare howe on qwerty swipe`() {
        val keys = buildQwertyKeys()
        val corpus = object : WordCorpusProvider {
            private val words = listOf("how" to 45000, "howe" to 220)
            override fun wordsForStartEnd(startChars: Set<Char>, endChars: Set<Char>): Sequence<Pair<String, Int>> {
                return words.asSequence().filter { it.first.first() in startChars && it.first.last() in endChars }
            }
        }
        val pts = listOf('h', 'o', 'w').mapIndexed { idx, ch ->
            val k = keys[ch]!!
            GlidePoint(k.cx, k.cy, idx * 55L)
        }
        val cands = GlideDecoder().decode(pts, keys, corpus, avgKeyWidthPx = 100f)
        assertEquals("how", cands.firstOrNull()?.word)
    }
}
