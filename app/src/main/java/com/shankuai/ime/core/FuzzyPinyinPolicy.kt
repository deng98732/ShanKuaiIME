package com.shankuai.ime.core

/**
 * Pure Kotlin offline fuzzy pinyin & single-key adjacent-typo rescue policy.
 * Generates a small bounded list of alternative raw pinyin strings so normal
 * accurate typing stays fast and unhijacked while forgiving accent quirks
 * (z/zh, c/ch, s/sh, n/l, in/ing, en/eng, an/ang) and fat-finger slips
 * (e.g. "nihso" -> "nihao").
 */
object FuzzyPinyinPolicy {

    private val ADJACENT_KEYS: Map<Char, String> = mapOf(
        'q' to "wa",
        'w' to "qeas",
        'e' to "wrsd",
        'r' to "etdf",
        't' to "ryfg",
        'y' to "tugh",
        'u' to "yihj",
        'i' to "uojk",
        'o' to "ipkl",
        'p' to "ol",
        'a' to "qwsz",
        's' to "awedxz",
        'd' to "serfcx",
        'f' to "drtgvc",
        'g' to "ftyhbv",
        'h' to "gyujnb",
        'j' to "huikmn",
        'k' to "jiolm",
        'l' to "kop",
        'z' to "asx",
        'x' to "zsdc",
        'c' to "xdfv",
        'v' to "cfgb",
        'b' to "vghn",
        'n' to "bhjm",
        'm' to "njk"
    )

    data class GroupConfig(
        val retroflex: Boolean = true, // z/zh, c/ch, s/sh
        val nasalL: Boolean = true,    // n/l
        val backNasal: Boolean = true  // in/ing, en/eng, an/ang
    )

    private val RETROFLEX_SUBS = listOf("zh" to "z", "z" to "zh", "ch" to "c", "c" to "ch", "sh" to "s", "s" to "sh")
    private val BACK_NASAL_SUBS = listOf("ing" to "in", "in" to "ing", "eng" to "en", "en" to "eng", "ang" to "an", "an" to "ang")
    private val NASAL_L_SUBS = listOf("l" to "n", "n" to "l")

    /**
     * Returns up to [maxVariants] fuzzy-pinyin alternatives for [raw] (excluding [raw]),
     * filtered by the user's selected accent [groups].
     */
    fun fuzzyVariants(
        raw: String,
        maxVariants: Int = 4,
        groups: GroupConfig = GroupConfig()
    ): List<String> {
        val clean = raw.lowercase().replace("'", "")
        if (clean.length < 2 || maxVariants <= 0) return emptyList()
        val subs = buildList {
            if (groups.retroflex) addAll(RETROFLEX_SUBS)
            if (groups.backNasal) addAll(BACK_NASAL_SUBS)
            if (groups.nasalL) addAll(NASAL_L_SUBS)
        }
        if (subs.isEmpty()) return emptyList()
        val out = LinkedHashSet<String>()

        // Prefer substitutions near the start (initial fuzzy consonant) or ending (nasal)
        for ((from, to) in subs) {
            if (out.size >= maxVariants) break
            var idx = clean.indexOf(from)
            while (idx >= 0 && out.size < maxVariants) {
                val candidate = clean.substring(0, idx) + to + clean.substring(idx + from.length)
                if (candidate != clean && candidate.isNotEmpty() && !invalidCluster(candidate)) {
                    out += candidate
                }
                idx = clean.indexOf(from, idx + 1)
            }
        }
        return out.toList()
    }

    /**
     * Returns single-character adjacent-key typo corrections for [raw] (excluding [raw]).
     * Intended only as a low-priority rescue when exact segmentation yields no full match.
     */
    fun adjacentTypoVariants(raw: String, validSyllables: Set<String>, maxVariants: Int = 4): List<String> {
        val clean = raw.lowercase().replace("'", "")
        if (clean.length < 3 || validSyllables.isEmpty() || maxVariants <= 0) return emptyList()
        val out = LinkedHashSet<String>()
        for (i in clean.indices) {
            val ch = clean[i]
            val neighbors = ADJACENT_KEYS[ch] ?: continue
            for (alt in neighbors) {
                val candidate = clean.substring(0, i) + alt + clean.substring(i + 1)
                if (canSegmentCleanly(candidate, validSyllables)) {
                    out += candidate
                    if (out.size >= maxVariants) return out.toList()
                }
            }
        }
        return out.toList()
    }

    /** Quick DP check whether [s] decomposes cleanly into valid pinyin syllables. */
    fun canSegmentCleanly(s: String, validSyllables: Set<String>): Boolean {
        if (s.isEmpty()) return false
        val n = s.length
        val dp = BooleanArray(n + 1)
        dp[0] = true
        for (i in 1..n) {
            val start = (i - 6).coerceAtLeast(0)
            for (j in start until i) {
                if (dp[j] && s.substring(j, i) in validSyllables) {
                    dp[i] = true
                    break
                }
            }
        }
        return dp[n]
    }

    private fun invalidCluster(s: String): Boolean =
        s.contains("zhh") || s.contains("chh") || s.contains("shh")
}
