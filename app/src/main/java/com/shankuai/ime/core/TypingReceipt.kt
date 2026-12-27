package com.shankuai.ime.core

/**
 * Pure Kotlin daily typing stats & retro thermal receipt generator ("热敏像素小票").
 * All metrics stay 100% local and never record input inside password fields.
 */
object TypingReceipt {

    private const val SEP = "|"
    private const val MAX_TRACKED_WORDS = 40

    data class Snapshot(
        val dayKey: String,
        val charsTyped: Int,
        val backspaceCount: Int,
        val maxBurstPerMin: Int,
        val inkEarned: Int,
        val topWord: String
    )

    fun assignStamp(s: Snapshot, hourOfDay: Int): String = when {
        s.charsTyped <= 0 -> "蓄力待发星"
        s.backspaceCount * 2 >= s.charsTyped && s.backspaceCount >= 10 -> "反复横跳改字侠"
        hourOfDay in 0..5 && s.charsTyped >= 40 -> "深夜话痨王"
        s.maxBurstPerMin >= 80 -> "手速狂飙王者"
        s.backspaceCount <= 3 && s.charsTyped >= 60 -> "一发入魂手"
        else -> "摸鱼氛围大师"
    }

    fun formatShareText(s: Snapshot, stamp: String): String {
        val top = s.topWord.ifEmpty { "暂无" }
        return buildString {
            appendLine("╔══════════════════╗")
            appendLine("║ * 山快热敏小票 * ║")
            appendLine("╠══════════════════╣")
            appendLine("日期：${s.dayKey}")
            appendLine("今日敲字：${s.charsTyped} 字")
            appendLine("最高手速：${s.maxBurstPerMin} 字/分")
            appendLine("退格反悔：${s.backspaceCount} 次")
            appendLine("最爱词语：「$top」")
            appendLine("收获墨滴：+${s.inkEarned} 💧")
            appendLine("────────────────────")
            appendLine("专属印章：[$stamp]")
            append("╚══════════════════╝")
        }
    }

    class Tracker(initialRaw: String?, todayKey: String) {
        var dayKey: String = todayKey
            private set
        var charsTyped: Int = 0
            private set
        var backspaceCount: Int = 0
            private set
        var maxBurstPerMin: Int = 0
            private set
        var inkEarned: Int = 0
            private set
        private val wordCounts = HashMap<String, Int>()
        private val recentHits = ArrayDeque<Pair<Long, Int>>()

        init {
            if (!initialRaw.isNullOrBlank()) {
                val parts = initialRaw.split(SEP)
                if (parts.size >= 6 && parts[0] == todayKey) {
                    dayKey = parts[0]
                    charsTyped = parts[1].toIntOrNull()?.coerceAtLeast(0) ?: 0
                    backspaceCount = parts[2].toIntOrNull()?.coerceAtLeast(0) ?: 0
                    maxBurstPerMin = parts[3].toIntOrNull()?.coerceAtLeast(0) ?: 0
                    inkEarned = parts[4].toIntOrNull()?.coerceAtLeast(0) ?: 0
                    val savedTop = parts[5]
                    if (savedTop.isNotEmpty()) {
                        wordCounts[savedTop] = parts.getOrNull(6)?.toIntOrNull()?.coerceAtLeast(1) ?: 1
                    }
                }
            }
        }

        private fun rollIfNeeded(todayKey: String) {
            if (todayKey != dayKey) {
                dayKey = todayKey
                charsTyped = 0
                backspaceCount = 0
                maxBurstPerMin = 0
                inkEarned = 0
                wordCounts.clear()
                recentHits.clear()
            }
        }

        fun recordCommit(word: String, nowMs: Long, todayKey: String, isPassword: Boolean) {
            if (isPassword || word.isEmpty()) return
            rollIfNeeded(todayKey)
            val len = word.codePointCount(0, word.length).coerceAtLeast(1)
            charsTyped += len
            inkEarned = charsTyped / 10

            // Track rolling 10s window scaled to chars/min for burst speed
            recentHits.addLast(nowMs to len)
            while (recentHits.isNotEmpty() && nowMs - recentHits.first().first > 10_000L) {
                recentHits.removeFirst()
            }
            val burst10s = recentHits.sumOf { it.second }
            val cpm = burst10s * 6
            if (cpm > maxBurstPerMin) maxBurstPerMin = cpm

            val clean = word.trim()
            if (clean.length in 1..6 && clean.none { it == '|' || it == '\n' }) {
                if (clean in wordCounts || wordCounts.size < MAX_TRACKED_WORDS) {
                    wordCounts[clean] = (wordCounts[clean] ?: 0) + 1
                }
            }
        }

        fun recordBackspace(todayKey: String, isPassword: Boolean) {
            if (isPassword) return
            rollIfNeeded(todayKey)
            backspaceCount++
        }

        fun snapshot(todayKey: String): Snapshot {
            rollIfNeeded(todayKey)
            val topEntry = wordCounts.maxByOrNull { it.value }
            return Snapshot(
                dayKey = dayKey,
                charsTyped = charsTyped,
                backspaceCount = backspaceCount,
                maxBurstPerMin = maxBurstPerMin,
                inkEarned = inkEarned,
                topWord = topEntry?.key.orEmpty()
            )
        }

        fun serialize(): String {
            val topEntry = wordCounts.maxByOrNull { it.value }
            val topWord = topEntry?.key.orEmpty()
            val topCnt = topEntry?.value ?: 0
            return listOf(dayKey, charsTyped, backspaceCount, maxBurstPerMin, inkEarned, topWord, topCnt)
                .joinToString(SEP)
        }
    }
}
