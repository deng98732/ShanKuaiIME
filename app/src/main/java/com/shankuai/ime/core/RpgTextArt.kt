package com.shankuai.ime.core

/**
 * Pure Kotlin offline generator for retro Unicode RPG text boxes, progress bars,
 * and playful mood mini-scenes. Output is plain Unicode text that renders identically
 * in WeChat, QQ, Xiaohongshu, and browsers without the recipient needing ShanKuaiIME.
 */
object RpgTextArt {

    enum class BoxStyle(val label: String) {
        DOUBLE("双线复古"),
        ROUND("圆角轻柔"),
        HEAVY("厚重像素"),
        BRACKET("重点框")
    }

    enum class BarStyle(val label: String) {
        BLOCK("实心条"),
        SHADE("像素条"),
        DOT("圆点条"),
        BATTERY("电量条")
    }

    data class MoodScene(
        val trigger: String,
        val title: String,
        val text: String
    )

    val DEFAULT_BOX_SAMPLE = "今天开心"
    val BAR_PRESETS: List<Int> = listOf(0, 12, 25, 50, 66, 80, 100)

    val MOOD_SCENES: List<MoodScene> = listOf(
        MoodScene("摸鱼", "摸鱼进度", "┌( ˘_˘ )┘ 摸鱼中...\n灵魂已下班 [░░░░░░░░░░] 0%"),
        MoodScene("破防", "心态电量", "（╯°□°）╯︵ ┻━┻\n心态电量 [█░░░░░░░░░] 10%"),
        MoodScene("暴富", "暴富祈福", "╔══════════════╗\n║ 祝你暴富发财 ║\n╚══════════════╝"),
        MoodScene("续命", "咖啡续命", "[🪫 12% · 急需一杯冰美式续命]"),
        MoodScene("下班", "下班倒计时", "下班进度 [██████████] 100% 🎉\nヾ(●゜▽゜●)♡ 解放啦！"),
        MoodScene("加班", "燃尽警告", "加班进度 [▓▓▓▓▓▓▓▓░░] 80%\n（；´д｀）ゞ 快放我回家"),
        MoodScene("开心", "心情满格", "╭──────────╮\n│ 今天开心 │\n╰──────────╯\n幸福度 [●●●●●●●●●●] 100%"),
        MoodScene("晚安", "电量归档", "晚安存档中 [████████░░] 80%\n(¦3[▓▓] 关机睡觉啦"),
        MoodScene("干杯", "快乐干杯", "┏━━━━━━━━━━┓\n┃ 今晚干杯 ┃\n┗━━━━━━━━━━┛"),
        MoodScene("贴贴", "能量补给", "能量补给 [●●●●●●●●●○] 90%\n(っ´▽`)っ 贴贴！")
    )

    private val MOOD_BY_TRIGGER: Map<String, MoodScene> = MOOD_SCENES.associateBy { it.trigger }

    /** Display column width approximation (ASCII = 1, CJK / wide = 2). */
    fun visualWidth(text: String): Int {
        var width = 0
        var i = 0
        while (i < text.length) {
            val cp = text.codePointAt(i)
            width += if (cp <= 0x00FF) 1 else 2
            i += Character.charCount(cp)
        }
        return width
    }

    /** Wraps single or multi-line text inside a pure Unicode RPG frame. */
    fun formatBox(rawText: String, style: BoxStyle = BoxStyle.DOUBLE): String {
        val cleaned = rawText.trim().ifEmpty { DEFAULT_BOX_SAMPLE }
        if (style == BoxStyle.BRACKET) {
            return "【 $cleaned 】"
        }
        val lines = cleaned.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.toList()
            .ifEmpty { listOf(DEFAULT_BOX_SAMPLE) }
        val maxContentW = lines.maxOf { visualWidth(it) }.coerceAtLeast(4)
        val innerW = maxContentW + 2
        val (tl, tr, bl, br, h, v) = when (style) {
            BoxStyle.DOUBLE -> BoxChars('╔', '╗', '╚', '╝', '═', '║')
            BoxStyle.ROUND -> BoxChars('╭', '╮', '╰', '╯', '─', '│')
            BoxStyle.HEAVY -> BoxChars('┏', '┓', '┗', '┛', '━', '┃')
            BoxStyle.BRACKET -> error("handled above")
        }
        val border = h.toString().repeat(innerW)
        val body = lines.joinToString("\n") { line ->
            val pad = (maxContentW - visualWidth(line)).coerceAtLeast(0)
            "$v $line${" ".repeat(pad)} $v"
        }
        return "$tl$border$tr\n$body\n$bl$border$br"
    }

    /** Formats a Unicode progress bar clamped to [0, 100]. */
    fun formatBar(
        label: String,
        percent: Int,
        style: BarStyle = BarStyle.BLOCK,
        width: Int = 10
    ): String {
        val pct = percent.coerceIn(0, 100)
        val safeWidth = width.coerceIn(4, 16)
        val filled = ((pct / 100.0) * safeWidth + 0.5).toInt().coerceIn(0, safeWidth)
        val empty = safeWidth - filled
        val bar = when (style) {
            BarStyle.BLOCK -> "█".repeat(filled) + "░".repeat(empty)
            BarStyle.SHADE -> "▓".repeat(filled) + "░".repeat(empty)
            BarStyle.DOT -> "●".repeat(filled) + "○".repeat(empty)
            BarStyle.BATTERY -> "🔋 " + "▮".repeat(filled) + "▯".repeat(empty)
        }
        val cleanLabel = label.trim()
        return if (cleanLabel.isEmpty()) "[$bar] $pct%" else "$cleanLabel [$bar] $pct%"
    }

    /** Returns all 4 box styles for [rawText]. */
    fun allBoxes(rawText: String): List<String> =
        BoxStyle.values().map { formatBox(rawText, it) }

    /** Returns all 4 bar styles for [percent] and optional [label]. */
    fun allBars(label: String, percent: Int): List<String> =
        BarStyle.values().map { formatBar(label, percent, it) }

    /** Returns a compact label for a candidate chip representing a multi-line mood scene. */
    fun scenePreviewLabel(scene: MoodScene): String =
        if (scene.trigger == "暴富") "╔═${scene.trigger}═╗" else "✨ ${scene.title}"

    /**
     * When the top candidate matches a mood trigger word (e.g. `摸鱼`), injects the
     * matching Unicode mini-scene at slot #2 without ever overriding the #1 Chinese word.
     */
    fun injectMoodExtra(candidates: List<Candidate>): List<Candidate> {
        if (candidates.isEmpty()) return candidates
        val top = candidates.first()
        val scene = MOOD_BY_TRIGGER[top.text] ?: return candidates
        if (candidates.any { it.text == scene.text }) return candidates
        val extra = Candidate(
            text = scene.text,
            consumedLen = top.consumedLen,
            score = top.score - 0.01,
            isSentence = false
        )
        return buildList(candidates.size + 1) {
            add(top)
            add(extra)
            for (i in 1 until candidates.size) {
                add(candidates[i])
            }
        }
    }

    /** Parses `/box`, `/bar`, `/bar80`, `/emo` commands into offline candidates. */
    fun evaluateSlashCommand(cmd: String, rawLen: Int): List<Candidate> {
        return when {
            cmd == "box" || "box".startsWith(cmd) && cmd.length >= 2 -> {
                allBoxes(DEFAULT_BOX_SAMPLE).mapIndexed { idx, txt ->
                    Candidate(txt, rawLen, 2000.0 - idx * 10.0)
                }
            }
            cmd == "bar" || cmd.matches(Regex("^bar\\d{0,3}$")) -> {
                val pct = cmd.removePrefix("bar").toIntOrNull()?.coerceIn(0, 100) ?: 80
                allBars("进度", pct).mapIndexed { idx, txt ->
                    Candidate(txt, rawLen, 2000.0 - idx * 10.0)
                }
            }
            cmd == "emo" || "emo".startsWith(cmd) && cmd.length >= 2 -> {
                MOOD_SCENES.take(6).mapIndexed { idx, scene ->
                    Candidate(scene.text, rawLen, 2000.0 - idx * 10.0)
                }
            }
            else -> emptyList()
        }
    }

    private data class BoxChars(
        val tl: Char,
        val tr: Char,
        val bl: Char,
        val br: Char,
        val h: Char,
        val v: Char
    )
}
