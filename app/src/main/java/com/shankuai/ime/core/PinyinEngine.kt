package com.shankuai.ime.core

import java.io.BufferedReader
import java.io.InputStream
import java.io.InputStreamReader
import kotlin.math.ln

data class Candidate(
    val text: String,
    val consumedLen: Int,
    val score: Double,
    val isSentence: Boolean = false
)

data class QueryResult(
    val preedit: String,
    val segments: List<String>,
    val candidates: List<Candidate>
)

/**
 * Pure Kotlin Pinyin Engine.
 * Independent of Android Context so it can be loaded from any InputStream/Reader
 * and thoroughly unit tested on the JVM.
 */
class PinyinEngine(private val freqStore: WordFreqStore = WordFreqStore.NoOp) {

    private class Entry(val word: String, val freq: Int, val sylCount: Int)

    @Volatile
    var isReady: Boolean = false
        private set

    var entryCount: Int = 0
        private set

    @Volatile
    private var exactMap: HashMap<String, ArrayList<Entry>> = HashMap()
    @Volatile
    private var jianpinMap: HashMap<String, ArrayList<Entry>> = HashMap()
    @Volatile
    private var prefixCharMap: HashMap<String, ArrayList<Entry>> = HashMap()
    @Volatile
    private var charToPinyinMap: HashMap<String, String> = HashMap()
    @Volatile
    private var validSyllables: HashSet<String> = HashSet()
    @Volatile
    private var syllablePrefixes: HashSet<String> = HashSet()
    @Volatile
    private var maxSyllableLen = 6

    private val bigrams: Map<String, List<String>> = mapOf(
        "你" to listOf("好", "们", "在", "说", "的", "想", "觉得", "看", "知道", "真棒"),
        "我" to listOf("是", "的", "们", "想", "要", "不", "会", "喜欢", "觉得", "爱"),
        "他" to listOf("们", "是", "说", "的", "在", "也", "会", "想"),
        "她" to listOf("们", "是", "说", "的", "在", "真", "好"),
        "这" to listOf("个", "样", "是", "里", "么", "种", "些"),
        "那" to listOf("个", "么", "样", "里", "些", "就"),
        "今" to listOf("天", "年", "晚", "日", "后"),
        "明" to listOf("天", "年", "白", "早", "显"),
        "昨" to listOf("天", "晚", "日"),
        "早" to listOf("上好", "安", "晨", "点"),
        "晚" to listOf("安", "上好", "上", "点"),
        "谢" to listOf("谢", "谢你", "啦", "谢大家"),
        "不" to listOf("错", "会", "知道", "要", "是", "用", "过", "好意思"),
        "好" to listOf("的", "啊", "吧", "看", "像", "吃", "厉害", "玩"),
        "真" to listOf("的", "是", "棒", "可爱", "好看", "不错"),
        "很" to listOf("好", "开心", "可爱", "不错", "棒", "喜欢", "快"),
        "太" to listOf("棒了", "好了", "可爱了", "厉害了", "强了"),
        "没" to listOf("问题", "关系", "事", "有", "想到"),
        "可" to listOf("以", "爱", "能", "是", "惜"),
        "想" to listOf("要", "去", "吃", "你", "法", "象"),
        "喜欢" to listOf("你", "这个", "吃", "看", "画画"),
        "你好" to listOf("呀", "啊", "世界", "！", "请问"),
        "谢谢" to listOf("你", "啦", "！", "大家"),
        "山快" to listOf("手写体", "输入法", "字体")
    )

    fun loadAsync(
        openSyllables: () -> InputStream,
        openDict: () -> InputStream,
        onReady: (() -> Unit)? = null
    ) {
        if (isReady) {
            onReady?.invoke()
            return
        }
        Thread({
            val ok = try {
                openSyllables().use { sylIn ->
                    openDict().use { dictIn ->
                        loadFromStreams(sylIn, dictIn)
                    }
                }
            } catch (_: Throwable) {
                false
            }
            if (ok) {
                onReady?.invoke()
            }
        }, "shankuai-dict-loader").start()
    }

    @Synchronized
    fun loadFromStreams(syllablesStream: InputStream, dictStream: InputStream): Boolean {
        if (isReady) return true
        return BufferedReader(InputStreamReader(syllablesStream, Charsets.UTF_8)).use { sylBr ->
            BufferedReader(InputStreamReader(dictStream, Charsets.UTF_8)).use { dictBr ->
                loadFromReaders(sylBr, dictBr)
            }
        }
    }

    @Synchronized
    fun loadFromReaders(syllablesReader: BufferedReader, dictReader: BufferedReader): Boolean {
        if (isReady) return true
        return try {
            val localValid = HashSet<String>(512)
            val localPrefixes = HashSet<String>(2048)
            var localMaxLen = 6

            syllablesReader.lineSequence().forEach { ln ->
                val s = ln.trim()
                if (s.isNotEmpty()) {
                    localValid.add(s)
                    if (s.length > localMaxLen) localMaxLen = s.length
                    for (len in 1 until s.length) {
                        localPrefixes.add(s.substring(0, len))
                    }
                }
            }

            val localExact = HashMap<String, ArrayList<Entry>>(220_000)
            val localJianpin = HashMap<String, ArrayList<Entry>>(48_000)
            val localPrefixChar = HashMap<String, ArrayList<Entry>>(512)
            val localCharPy = HashMap<String, String>(8192)
            val localCharFreq = HashMap<String, Int>(8192)
            val seenPrefixChar = HashSet<String>(8192)
            var count = 0

            dictReader.lineSequence().forEach { line ->
                if (line.isEmpty()) return@forEach
                val tab1 = line.indexOf('\t')
                if (tab1 <= 0) return@forEach
                val tab2 = line.indexOf('\t', tab1 + 1)
                if (tab2 <= tab1 + 1) return@forEach
                val rawPy = line.substring(0, tab1)
                val word = line.substring(tab1 + 1, tab2)
                val tab3 = line.indexOf('\t', tab2 + 1)
                val freqStr = if (tab3 > tab2) line.substring(tab2 + 1, tab3) else line.substring(tab2 + 1)
                val freq = freqStr.toIntOrNull() ?: 1
                val hasApos = rawPy.indexOf('\'') >= 0
                val key: String
                val sylCount: Int
                val jp: String?
                if (!hasApos) {
                    key = rawPy
                    sylCount = 1
                    jp = null
                } else {
                    val syls = rawPy.split('\'')
                    key = buildString(rawPy.length) {
                        for (c in rawPy) if (c != '\'') append(c)
                    }
                    sylCount = syls.size
                    jp = if (sylCount in 2..5 && freq >= 120) {
                        buildString(sylCount) {
                            for (s in syls) if (s.isNotEmpty()) append(s[0])
                        }
                    } else null
                }
                val entry = Entry(word, freq, sylCount)
                count++

                val list = localExact.getOrPut(key) { ArrayList(if (sylCount == 1) 8 else 4) }
                // Keep virtually all single-syllable homophones (max observed in dict is 141 for "yi")
                // so common characters and surnames are never silently dropped.
                insertTopK(list, entry, maxSize = if (sylCount == 1) 200 else 28)

                if (jp != null) {
                    val jpList = localJianpin.getOrPut(jp) { ArrayList(4) }
                    insertTopK(jpList, entry, maxSize = 24)
                }

                if (sylCount == 1 && key.isNotEmpty()) {
                    val prevBestFreq = localCharFreq[word] ?: -1
                    if (freq > prevBestFreq) {
                        localCharFreq[word] = freq
                        localCharPy[word] = key
                    }
                    val p1 = key.substring(0, 1)
                    val p2 = if (key.length >= 2) key.substring(0, 2) else ""
                    if (seenPrefixChar.add("$p1:$word")) {
                        val pl1 = localPrefixChar.getOrPut(p1) { ArrayList(12) }
                        insertTopK(pl1, entry, maxSize = 24)
                    }
                    if (p2.isNotEmpty() && seenPrefixChar.add("$p2:$word")) {
                        val pl2 = localPrefixChar.getOrPut(p2) { ArrayList(12) }
                        insertTopK(pl2, entry, maxSize = 24)
                    }
                }
            }

            localExact.values.forEach { it.sortByDescending { e -> e.freq } }
            localJianpin.values.forEach { it.sortByDescending { e -> e.freq } }
            localPrefixChar.values.forEach { it.sortByDescending { e -> e.freq } }

            validSyllables = localValid
            syllablePrefixes = localPrefixes
            maxSyllableLen = localMaxLen
            exactMap = localExact
            jianpinMap = localJianpin
            prefixCharMap = localPrefixChar
            charToPinyinMap = localCharPy
            entryCount = count
            isReady = true
            true
        } catch (_: Throwable) {
            isReady = false
            false
        }
    }

    /** Maintains at most [maxSize] highest-frequency entries in [list]. */
    private fun insertTopK(list: ArrayList<Entry>, entry: Entry, maxSize: Int) {
        if (list.size < maxSize) {
            list.add(entry)
            return
        }
        var minIdx = 0
        var minFreq = list[0].freq
        for (i in 1 until list.size) {
            val f = list[i].freq
            if (f < minFreq) {
                minFreq = f
                minIdx = i
            }
        }
        if (entry.freq > minFreq) {
            list[minIdx] = entry
        }
    }

    /** Split raw pinyin input into syllables (keeping incomplete trailing chunk cleanly). */
    fun segment(rawInput: String): List<String> {
        val cleaned = rawInput.lowercase().filter { it in 'a'..'z' || it == '\'' }
        if (cleaned.isEmpty()) return emptyList()
        val result = ArrayList<String>()
        for (chunk in cleaned.split('\'')) {
            if (chunk.isNotEmpty()) {
                result.addAll(segmentChunk(chunk))
            }
        }
        return result
    }

    private fun segmentChunk(s: String): List<String> {
        val n = s.length
        val dpScore = DoubleArray(n + 1) { Double.NEGATIVE_INFINITY }
        val prev = IntArray(n + 1) { -1 }
        dpScore[0] = 0.0

        for (i in 0 until n) {
            if (dpScore[i] == Double.NEGATIVE_INFINITY) continue
            val maxEnd = (i + maxSyllableLen).coerceAtMost(n)
            var matchedValid = false
            for (j in i + 1..maxEnd) {
                val sub = s.substring(i, j)
                if (validSyllables.contains(sub)) {
                    matchedValid = true
                    // Prefer fewer, longer complete syllables:
                    // e.g. "hao" (3*8 - 6 = 18.0) strictly beats "ha"+"o" (10.0 + 2.0 = 12.0)
                    val bonus = sub.length * 8.0 - 6.0
                    val cand = dpScore[i] + bonus
                    if (cand > dpScore[j]) {
                        dpScore[j] = cand
                        prev[j] = i
                    }
                } else if (j == n && syllablePrefixes.contains(sub)) {
                    val cand = dpScore[i] + sub.length * 2.5
                    if (cand > dpScore[j]) {
                        dpScore[j] = cand
                        prev[j] = i
                    }
                }
            }
            if (!matchedValid) {
                val cand = dpScore[i] + 0.5
                if (cand > dpScore[i + 1]) {
                    dpScore[i + 1] = cand
                    prev[i + 1] = i
                }
            }
        }

        val out = ArrayList<String>()
        var cur = n
        while (cur > 0) {
            val p = prev[cur]
            if (p < 0) break
            out.add(s.substring(p, cur))
            cur = p
        }
        out.reverse()
        return out
    }

    fun formatPreedit(rawInput: String): String {
        val segs = segment(rawInput)
        return if (segs.isEmpty()) rawInput else segs.joinToString("'")
    }

    /** Single-pass segmentation + candidate generation (avoids double-segmenting per keystroke). */
    fun query(
        rawInput: String,
        limit: Int = 48,
        fuzzyEnabled: Boolean = false,
        fuzzyGroups: FuzzyPinyinPolicy.GroupConfig = FuzzyPinyinPolicy.GroupConfig()
    ): QueryResult {
        val clean = rawInput.lowercase().filter { it in 'a'..'z' }
        if (clean.isEmpty()) return QueryResult("", emptyList(), emptyList())
        if (!isReady) {
            return QueryResult(clean, listOf(clean), listOf(Candidate(clean, clean.length, 1.0)))
        }
        val segs = segment(rawInput)
        val preedit = if (segs.isEmpty()) rawInput else segs.joinToString("'")
        val primary = getCandidatesInternal(clean, segs, limit)
        if (!fuzzyEnabled || clean.length < 2) {
            return QueryResult(preedit, segs, primary)
        }
        val hasStrongExact = primary.any { it.consumedLen == clean.length && it.score >= 1000.0 && it.text.length >= 2 }
        val variants = buildList {
            if (clean.length >= 2) {
                addAll(FuzzyPinyinPolicy.fuzzyVariants(clean, maxVariants = 3, groups = fuzzyGroups))
            }
            if (!hasStrongExact && clean.length >= 3) {
                addAll(FuzzyPinyinPolicy.adjacentTypoVariants(clean, validSyllables, maxVariants = 3))
            }
        }
        if (variants.isEmpty()) return QueryResult(preedit, segs, primary)
        val seen = primary.mapTo(HashSet()) { it.text }
        val rescue = ArrayList<Candidate>()
        for (v in variants) {
            val vExact = exactMap[v] ?: continue
            val best = vExact.maxByOrNull { it.freq + freqStore.getUserBoost(it.word) * 500 } ?: continue
            if (seen.add(best.word)) {
                val baseScore = if (hasStrongExact) 920.0 else 960.0
                rescue += Candidate(
                    text = best.word,
                    consumedLen = clean.length,
                    score = baseScore + ln(best.freq.toDouble() + 1.0)
                )
            }
        }
        if (rescue.isEmpty()) return QueryResult(preedit, segs, primary)
        val merged = (primary + rescue).sortedByDescending { it.score }.distinctBy { it.text }.take(limit)
        return QueryResult(preedit, segs, merged)
    }

    fun getCandidates(rawInput: String, limit: Int = 40): List<Candidate> {
        val clean = rawInput.lowercase().filter { it in 'a'..'z' }
        if (clean.isEmpty()) return emptyList()
        if (!isReady) return listOf(Candidate(clean, clean.length, 1.0))
        return getCandidatesInternal(clean, segment(rawInput), limit)
    }

    private fun getCandidatesInternal(clean: String, segs: List<String>, limit: Int): List<Candidate> {
        val out = ArrayList<Candidate>(limit)
        val seen = HashSet<String>(limit * 2)
        val boostCache = HashMap<String, Int>(64)

        fun addCand(text: String, consumed: Int, score: Double, isSentence: Boolean = false) {
            if (seen.add(text)) {
                out.add(Candidate(text, consumed, score, isSentence))
            }
        }

        fun entryScore(word: String, freq: Int, sylLen: Int): Double {
            val userBoost = boostCache.getOrPut(word) { freqStore.getUserBoost(word) }
            // Logarithmic boost promotes frequent personal choices within the same tier
            // (max ~23.6 at 500) without ever hijacking exact matches or whole sentences.
            return ln(freq.toDouble() + 1.0) + sylLen * 1.15 + ln(userBoost.toDouble() + 1.0) * 3.8
        }

        // 1. Exact full-match words
        exactMap[clean]?.let { list ->
            val scored = list.map { it to entryScore(it.word, it.freq, it.sylCount) }
                .sortedByDescending { it.second }
            for ((e, s) in scored) {
                addCand(e.word, clean.length, 1000.0 + s)
            }
        }

        // 2. Whole-sentence Viterbi DP when multiple syllables exist
        if (segs.size >= 2) {
            val dpBest = composeSentence(segs, ::entryScore)
            if (dpBest != null && dpBest.first.isNotEmpty() && dpBest.first != clean) {
                val fullLen = segs.sumOf { it.length }
                addCand(dpBest.first, fullLen, 950.0 + dpBest.second, isSentence = true)
            }
        }

        // 3. Longest prefix syllable phrases (for partial commit)
        if (segs.size >= 2) {
            for (endIdx in segs.size - 1 downTo 1) {
                val key = segs.subList(0, endIdx).joinToString("")
                val list = exactMap[key] ?: continue
                val scored = list.map { it to entryScore(it.word, it.freq, it.sylCount) }
                    .sortedByDescending { it.second }
                val take = if (endIdx == 1) 14 else 6
                for ((e, s) in scored.take(take)) {
                    addCand(e.word, key.length, 400.0 + endIdx * 80.0 + s)
                }
            }
        }

        // 4. Jianpin abbreviation matches (e.g., "nh" -> "你好")
        if (clean.length in 2..5) {
            jianpinMap[clean]?.let { list ->
                val scored = list.map { it to entryScore(it.word, it.freq, it.sylCount) }
                    .sortedByDescending { it.second }
                for ((e, s) in scored.take(12)) {
                    addCand(e.word, clean.length, 320.0 + s)
                }
            }
        }

        // 5. Prefix-matched single characters for incomplete syllable
        val firstChunk = segs.firstOrNull() ?: clean
        if (firstChunk.length in 1..2 && exactMap[firstChunk] == null) {
            prefixCharMap[firstChunk]?.let { list ->
                val scored = list.map { it to entryScore(it.word, it.freq, it.sylCount) }
                    .sortedByDescending { it.second }
                for ((e, s) in scored.take(14)) {
                    addCand(e.word, firstChunk.length, 150.0 + s)
                }
            }
        }

        // 6. Always offer raw pinyin as a fallback option
        addCand(clean, clean.length, -10.0)

        return out.sortedByDescending { it.score }.take(limit)
    }

    private fun composeSentence(
        segs: List<String>,
        scorer: (String, Int, Int) -> Double
    ): Pair<String, Double>? {
        val n = segs.size
        val dp = DoubleArray(n + 1) { Double.NEGATIVE_INFINITY }
        val prev = IntArray(n + 1) { -1 }
        val wordAt = arrayOfNulls<String>(n + 1)
        dp[0] = 0.0

        for (i in 0 until n) {
            if (dp[i] == Double.NEGATIVE_INFINITY) continue
            val maxEnd = (i + 7).coerceAtMost(n)
            var found = false
            for (j in i + 1..maxEnd) {
                val key = segs.subList(i, j).joinToString("")
                val list = exactMap[key]
                if (!list.isNullOrEmpty()) {
                    var bestEntry = list[0]
                    var bestVal = scorer(bestEntry.word, bestEntry.freq, bestEntry.sylCount)
                    for (k in 1 until list.size) {
                        val v = scorer(list[k].word, list[k].freq, list[k].sylCount)
                        if (v > bestVal) {
                            bestVal = v
                            bestEntry = list[k]
                        }
                    }
                    val phraseBonus = (j - i - 1) * 4.2
                    val total = dp[i] + bestVal + phraseBonus
                    if (total > dp[j]) {
                        dp[j] = total
                        prev[j] = i
                        wordAt[j] = bestEntry.word
                    }
                    found = true
                }
            }
            if (!found) {
                val sub = segs[i]
                val pf = if (sub.length >= 2) prefixCharMap[sub.substring(0, 2)] else prefixCharMap[sub.substring(0, 1)]
                val fallback = pf?.firstOrNull()?.word ?: sub
                val total = dp[i] - 5.0
                if (total > dp[i + 1]) {
                    dp[i + 1] = total
                    prev[i + 1] = i
                    wordAt[i + 1] = fallback
                }
            }
        }

        if (prev[n] < 0) return null
        val parts = ArrayList<String>()
        var cur = n
        while (cur > 0) {
            val w = wordAt[cur] ?: return null
            parts.add(w)
            cur = prev[cur]
        }
        parts.reverse()
        return parts.joinToString("") to dp[n]
    }

    fun getNextWordSuggestions(lastWord: String): List<String> {
        if (lastWord.isEmpty()) return emptyList()
        bigrams[lastWord]?.let { return it }
        val lastChar = lastWord.takeLast(1)
        return bigrams[lastChar] ?: emptyList()
    }

    /** Looks up the highest-frequency pinyin reading for a single Chinese character. */
    fun lookupPinyinForChar(ch: String): String? = charToPinyinMap[ch]
}
