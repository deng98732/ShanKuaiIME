package com.shankuai.ime.core

/**
 * Pure Kotlin offline text transformations ("离线文字魔法棒").
 * Reuses [PinyinEngine.lookupPinyinForChar] for instant Chinese-to-pinyin annotation
 * with zero network calls or extra dictionary files.
 */
object TextMagicWand {

    const val DEFAULT_SAMPLE = "山快输入法 明天开会 13855661234 预算2500元"

    enum class Transform(val label: String) {
        PINYIN("标拼音"),
        MASK("隐私打码"),
        LIST("列清单"),
        SPACED("间隔氛围"),
        BOX("RPG 对话框"),
        VERTICAL("竖排古风")
    }

    data class Result(
        val transform: Transform,
        val output: String
    )

    private val PHONE_RE = Regex("1[3-9]\\d{9}")
    private val EMAIL_RE = Regex("([A-Za-z0-9._%+-])[A-Za-z0-9._%+-]*(@[A-Za-z0-9.-]+\\.[A-Za-z]{2,})")
    private val AMOUNT_RE = Regex("\\d{2,}(?:\\.\\d+)?(?=元|块|万)")

    fun apply(
        rawText: String,
        transform: Transform,
        charPinyinLookup: (String) -> String? = { null }
    ): String {
        val text = rawText.trim().ifEmpty { DEFAULT_SAMPLE }
        return when (transform) {
            Transform.PINYIN -> annotatePinyin(text, charPinyinLookup)
            Transform.MASK -> maskSensitive(text)
            Transform.LIST -> toChecklist(text)
            Transform.SPACED -> toSpaced(text)
            Transform.BOX -> RpgTextArt.formatBox(text.take(24), RpgTextArt.BoxStyle.DOUBLE)
            Transform.VERTICAL -> toVertical(text)
        }
    }

    fun transformAll(
        rawText: String,
        charPinyinLookup: (String) -> String? = { null }
    ): List<Result> = Transform.values().map { t ->
        Result(t, apply(rawText, t, charPinyinLookup))
    }

    private fun annotatePinyin(text: String, lookup: (String) -> String?): String {
        val sb = StringBuilder()
        var i = 0
        var count = 0
        while (i < text.length && count < 20) {
            val cp = text.codePointAt(i)
            val s = String(Character.toChars(cp))
            val py = if (cp > 0x2E80) lookup(s) else null
            if (sb.isNotEmpty() && !s.isBlank()) sb.append(' ')
            if (py != null) {
                sb.append(s).append('(').append(py).append(')')
            } else {
                sb.append(s)
            }
            i += Character.charCount(cp)
            count++
        }
        return sb.toString().replace(Regex("\\s+"), " ").trim()
    }

    private fun maskSensitive(text: String): String = text
        .replace(PHONE_RE) { m -> m.value.take(3) + "****" + m.value.takeLast(4) }
        .replace(EMAIL_RE) { m -> m.groupValues[1] + "***" + m.groupValues[2] }
        .replace(AMOUNT_RE) { m -> "█".repeat(m.value.length.coerceAtMost(5)) }

    private fun toChecklist(text: String): String {
        val items = text.split(Regex("[\\s，,、；;]+"))
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .take(12)
        return items.mapIndexed { idx, item -> "${idx + 1}. $item" }.joinToString("\n")
    }

    private fun toSpaced(text: String): String {
        val chars = ArrayList<String>()
        var i = 0
        while (i < text.length && chars.size < 16) {
            val cp = text.codePointAt(i)
            val s = String(Character.toChars(cp))
            if (!s.isBlank()) chars.add(s)
            i += Character.charCount(cp)
        }
        return if (chars.isEmpty()) "" else "· ${chars.joinToString(" · ")} ·"
    }

    private fun toVertical(text: String): String {
        val chars = ArrayList<String>()
        var i = 0
        while (i < text.length && chars.size < 12) {
            val cp = text.codePointAt(i)
            val s = String(Character.toChars(cp))
            if (!s.isBlank()) chars.add(s)
            i += Character.charCount(cp)
        }
        return chars.joinToString("\n")
    }
}
