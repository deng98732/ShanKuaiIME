package com.shankuai.ime.core

/**
 * Pure Kotlin quote bank & timing policy for the mascot's four emotional moods:
 * JOY (喜), ANGRY (怒), SAD (哀), FUN (乐).
 */
object MascotQuotes {

    enum class Mood(val label: String) {
        JOY("喜"),
        ANGRY("怒"),
        SAD("哀"),
        FUN("乐")
    }

    data class Config(
        val joy: List<String> = DEFAULT_JOY,
        val angry: List<String> = DEFAULT_ANGRY,
        val sad: List<String> = DEFAULT_SAD,
        val funLines: List<String> = DEFAULT_FUN,
        val intervalSeconds: Int = DEFAULT_INTERVAL_SECONDS,
        val enableIdleGreeting: Boolean = true,
        val enableDragQuotes: Boolean = true
    )

    val DEFAULT_JOY = listOf("好耶！打字超顺~", "写得真棒！", "今天也很厉害呀")
    val DEFAULT_ANGRY = listOf("哎哟！别猛甩我！", "哼，撞墙好痛！", "再甩我就生气了")
    val DEFAULT_SAD = listOf("呜呜，字被删掉了", "冷落我好久了…", "是不是不喜欢我了")
    val DEFAULT_FUN = listOf("快点我，哼！", "咻——滑翔中！", "工具藏我这呢~", "戳一下嘛")

    const val DEFAULT_INTERVAL_SECONDS = 10
    val ALLOWED_INTERVALS = listOf(5, 10, 20, 0)

    fun parseLines(raw: String?, fallback: List<String>): List<String> {
        val parsed = raw
            .orEmpty()
            .lines()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
        return if (parsed.isEmpty()) fallback else parsed
    }

    fun serializeLines(lines: List<String>): String =
        lines.map { it.trim() }.filter { it.isNotEmpty() }.joinToString("\n")

    fun normalizeInterval(seconds: Int): Int =
        if (seconds in ALLOWED_INTERVALS) seconds else DEFAULT_INTERVAL_SECONDS

    fun linesForMood(config: Config, mood: Mood): List<String> = when (mood) {
        Mood.JOY -> config.joy.ifEmpty { DEFAULT_JOY }
        Mood.ANGRY -> config.angry.ifEmpty { DEFAULT_ANGRY }
        Mood.SAD -> config.sad.ifEmpty { DEFAULT_SAD }
        Mood.FUN -> config.funLines.ifEmpty { DEFAULT_FUN }
    }

    fun pick(config: Config, mood: Mood, index: Int): String {
        val list = linesForMood(config, mood)
        val safeIdx = ((index % list.size) + list.size) % list.size
        return list[safeIdx]
    }
}
