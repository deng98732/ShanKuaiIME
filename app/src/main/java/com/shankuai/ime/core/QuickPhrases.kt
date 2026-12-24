package com.shankuai.ime.core

/**
 * Pure Kotlin helper for managing editable quick phrases (email, address, common replies)
 * with optional trigger codes using `code=phrase` syntax (e.g. `yx=hello@example.com`).
 * Backward compatible with plain lines containing no `=`.
 */
object QuickPhrases {
    data class Entry(
        val code: String?,
        val text: String
    )

    val DEFAULTS: List<String> = listOf(
        "好的，收到！",
        "稍等一下，马上回复~",
        "谢谢啦！",
        "没问题",
        "在吗？",
        "辛苦了",
        "麻烦发我一下",
        "正在路上，马上到"
    )

    private val CODE_REGEX = Regex("^[a-zA-Z]{1,10}$")

    fun parseEntries(raw: String?): List<Entry> {
        if (raw.isNullOrBlank()) return DEFAULTS.map { Entry(null, it) }
        val result = ArrayList<Entry>()
        val seen = HashSet<String>()
        for (line in raw.lineSequence()) {
            val trimmed = line.trim()
            if (trimmed.isEmpty()) continue
            val eqIdx = trimmed.indexOf('=')
            val entry = if (eqIdx in 1..10) {
                val maybeCode = trimmed.substring(0, eqIdx).trim()
                val maybeText = trimmed.substring(eqIdx + 1).trim()
                if (CODE_REGEX.matches(maybeCode) && maybeText.isNotEmpty()) {
                    Entry(maybeCode.lowercase(), maybeText)
                } else {
                    Entry(null, trimmed)
                }
            } else {
                Entry(null, trimmed)
            }
            val dedupKey = "${entry.code.orEmpty()}|${entry.text}"
            if (seen.add(dedupKey)) {
                result.add(entry)
                if (result.size >= 40) break
            }
        }
        return if (result.isEmpty()) DEFAULTS.map { Entry(null, it) } else result
    }

    fun parse(raw: String?): List<String> = parseEntries(raw).map { it.text }

    fun matchByCode(raw: String?, typedCode: String): List<String> {
        val code = typedCode.trim().lowercase()
        if (code.isEmpty() || !CODE_REGEX.matches(code)) return emptyList()
        return parseEntries(raw)
            .filter { it.code == code }
            .map { it.text }
    }

    fun serializeEntries(entries: List<Entry>): String {
        return entries
            .filter { it.text.isNotBlank() }
            .take(40)
            .joinToString("\n") { e ->
                if (!e.code.isNullOrBlank()) "${e.code.lowercase()}=${e.text.trim()}" else e.text.trim()
            }
    }

    fun serialize(phrases: List<String>): String {
        return phrases.map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .take(40)
            .joinToString("\n")
    }
}
