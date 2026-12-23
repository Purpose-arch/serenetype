package com.serenetype.keyboard.nlp

import android.content.Context
import java.util.Locale

internal object PinyinEngine {

    private data class Snapshot(
        val entries: Map<String, List<String>>,
        val prefixBuckets: Map<String, List<String>>
    )

    @Volatile
    private var loaded = false
    private val lock = Any()

    @Volatile
    private var snapshot = Snapshot(emptyMap(), emptyMap())

    private val SYLLABLES: Set<String> = hashSetOf(
        "a", "ai", "an", "ang", "ao",
        "ba", "bai", "ban", "bang", "bao", "bei", "ben", "beng", "bi", "bian", "biao", "bie", "bin", "bing", "bo", "bu",
        "ca", "cai", "can", "cang", "cao", "ce", "cen", "ceng", "cha", "chai", "chan", "chang", "chao", "che", "chen", "cheng", "chi", "chong", "chou", "chu", "chua", "chuai", "chuan", "chuang", "chui", "chun", "chuo", "ci", "cong", "cou", "cu", "cuan", "cui", "cun", "cuo",
        "da", "dai", "dan", "dang", "dao", "de", "dei", "den", "deng", "di", "dia", "dian", "diao", "die", "ding", "diu", "dong", "dou", "du", "duan", "dui", "dun", "duo",
        "e", "ei", "en", "eng", "er",
        "fa", "fan", "fang", "fei", "fen", "feng", "fo", "fou", "fu",
        "ga", "gai", "gan", "gang", "gao", "ge", "gei", "gen", "geng", "gong", "gou", "gu", "gua", "guai", "guan", "guang", "gui", "gun", "guo",
        "ha", "hai", "han", "hang", "hao", "he", "hei", "hen", "heng", "hong", "hou", "hu", "hua", "huai", "huan", "huang", "hui", "hun", "huo",
        "ji", "jia", "jian", "jiang", "jiao", "jie", "jin", "jing", "jiong", "jiu", "ju", "juan", "jue", "jun",
        "ka", "kai", "kan", "kang", "kao", "ke", "kei", "ken", "keng", "kong", "kou", "ku", "kua", "kuai", "kuan", "kuang", "kui", "kun", "kuo",
        "la", "lai", "lan", "lang", "lao", "le", "lei", "leng", "li", "lia", "lian", "liang", "liao", "lie", "lin", "ling", "liu", "long", "lou", "lu", "luan", "lue", "lun", "luo", "lv", "lve",
        "ma", "mai", "man", "mang", "mao", "me", "mei", "men", "meng", "mi", "mian", "miao", "mie", "min", "ming", "miu", "mo", "mou", "mu",
        "na", "nai", "nan", "nang", "nao", "ne", "nei", "nen", "neng", "ni", "nian", "niang", "niao", "nie", "nin", "ning", "niu", "nong", "nou", "nu", "nuan", "nue", "nuo", "nv", "nve",
        "o", "ou",
        "pa", "pai", "pan", "pang", "pao", "pei", "pen", "peng", "pi", "pian", "piao", "pie", "pin", "ping", "po", "pou", "pu",
        "qi", "qia", "qian", "qiang", "qiao", "qie", "qin", "qing", "qiong", "qiu", "qu", "quan", "que", "qun",
        "ran", "rang", "rao", "re", "ren", "reng", "ri", "rong", "rou", "ru", "rua", "ruan", "rui", "run", "ruo",
        "sa", "sai", "san", "sang", "sao", "se", "sen", "seng", "sha", "shai", "shan", "shang", "shao", "she", "shei", "shen", "sheng", "shi", "shou", "shu", "shua", "shuai", "shuan", "shuang", "shui", "shun", "shuo", "si", "song", "sou", "su", "suan", "sui", "sun", "suo",
        "ta", "tai", "tan", "tang", "tao", "te", "teng", "ti", "tian", "tiao", "tie", "ting", "tong", "tou", "tu", "tuan", "tui", "tun", "tuo",
        "wa", "wai", "wan", "wang", "wei", "wen", "weng", "wo", "wu",
        "xi", "xia", "xian", "xiang", "xiao", "xie", "xin", "xing", "xiong", "xiu", "xu", "xuan", "xue", "xun",
        "ya", "yan", "yang", "yao", "ye", "yi", "yin", "ying", "yo", "yong", "you", "yu", "yuan", "yue", "yun",
        "za", "zai", "zan", "zang", "zao", "ze", "zei", "zen", "zeng", "zha", "zhai", "zhan", "zhang", "zhao", "zhe", "zhei", "zhen", "zheng", "zhi", "zhong", "zhou", "zhu", "zhua", "zhuai", "zhuan", "zhuang", "zhui", "zhun", "zhuo", "zi", "zong", "zou", "zu", "zuan", "zui", "zun", "zuo"
    )

    private val SYLLABLE_PREFIXES: Set<String> = HashSet<String>(1024).apply {
        for (s in SYLLABLES) {
            for (len in 1..s.length) {
                add(s.substring(0, len))
            }
        }
    }

    fun ensureLoaded(context: Context) {
        if (loaded) return
        synchronized(lock) {
            if (loaded) return
            val temp = LinkedHashMap<String, MutableList<String>>(512)
            runCatching {
                context.assets.open("dict/zh_pinyin.txt").bufferedReader().useLines { lines ->
                    lines.forEach { raw ->
                        val line = raw.trim()
                        if (line.isEmpty() || line.startsWith("#")) return@forEach
                        val sep = line.indexOf('|')
                        if (sep <= 0 || sep >= line.lastIndex) return@forEach
                        val py = line.substring(0, sep).trim().lowercase(Locale.ROOT)
                        val cands = line.substring(sep + 1).trim().split(' ').filter { it.isNotEmpty() }
                        if (py.isNotEmpty() && cands.isNotEmpty()) {
                            val list = temp.getOrPut(py) { ArrayList() }
                            for (c in cands) {
                                if (c !in list) list.add(c)
                            }
                        }
                    }
                }
            }
            val newEntries = HashMap<String, List<String>>(temp.size * 2)
            val newBuckets = HashMap<String, MutableList<String>>(256)
            for ((k, v) in temp) {
                newEntries[k] = v.toList()
                if (k.length >= 2) {
                    newBuckets.getOrPut(k.substring(0, 2)) { ArrayList() }.add(k)
                }
            }
            snapshot = Snapshot(
                entries = newEntries,
                prefixBuckets = newBuckets.mapValues { it.value.toList() }
            )
            loaded = true
        }
    }

    fun segment(rawPinyin: String): List<String> {
        val py = rawPinyin.lowercase(Locale.ROOT).filter { it in 'a'..'z' }
        val n = py.length
        if (n == 0) return emptyList()

        val dp = Array<List<String>?>(n + 1) { null }
        dp[0] = emptyList()

        for (i in 0 until n) {
            val base = dp[i] ?: continue
            val maxLen = minOf(6, n - i)
            for (len in maxLen downTo 1) {
                val sub = py.substring(i, i + len)
                if (sub in SYLLABLES || (i + len == n && isValidPrefix(sub))) {
                    val candidate = base + sub
                    val existing = dp[i + len]
                    if (existing == null || candidate.size < existing.size) {
                        dp[i + len] = candidate
                    }
                }
            }
            if (dp[i + 1] == null) {
                dp[i + 1] = base + py.substring(i, i + 1)
            }
        }
        return dp[n] ?: listOf(py)
    }

    private fun isValidPrefix(prefix: String): Boolean = prefix in SYLLABLE_PREFIXES

    fun formatComposing(rawPinyin: String): String {
        val segs = segment(rawPinyin)
        return if (segs.isEmpty()) rawPinyin else segs.joinToString("'")
    }

    fun suggest(context: Context, rawPinyin: String, maxResults: Int = 8): List<String> {
        ensureLoaded(context)
        val py = rawPinyin.lowercase(Locale.ROOT).filter { it in 'a'..'z' }
        if (py.isEmpty()) return emptyList()
        val snap = snapshot
        val entries = snap.entries
        val prefixBuckets = snap.prefixBuckets

        val out = LinkedHashSet<String>()

        // 1. Exact phrase/syllable match
        entries[py]?.forEach { out.add(it) }

        // 2. Segmented multi-syllable composition (e.g. "ni" + "hao" -> "你好" or "你" + "好")
        val segs = segment(py)
        if (segs.size >= 2) {
            val joined = segs.joinToString("")
            entries[joined]?.forEach { out.add(it) }
            val parts = segs.mapNotNull { entries[it]?.firstOrNull() }
            if (parts.size == segs.size) {
                out.add(parts.joinToString(""))
            }
        }

        // 3. Prefix phrase matches for partial typing (e.g. "niha" -> "你好") via O(1) 2-char bucket
        if (py.length >= 2 && out.size < maxResults) {
            val bucket = prefixBuckets[py.substring(0, 2)]
            if (bucket != null) {
                for (key in bucket) {
                    if (key.length > py.length && key.startsWith(py)) {
                        entries[key]?.forEach { out.add(it) }
                        if (out.size >= maxResults) break
                    }
                }
            }
        }

        // 4. First-syllable single-character candidates so user can pick char-by-char
        if (segs.isNotEmpty() && out.size < maxResults) {
            entries[segs[0]]?.forEach { out.add(it) }
        }

        // 5. Fallback raw pinyin at end if nothing else
        if (out.isEmpty()) {
            out.add(py)
        }
        return out.take(maxResults)
    }
}
