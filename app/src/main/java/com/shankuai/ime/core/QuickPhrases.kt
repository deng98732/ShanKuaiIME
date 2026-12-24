package com.shankuai.ime.core

/**
 * Pure Kotlin helper for managing editable quick phrases (email, address, common replies).
 */
object QuickPhrases {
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

    fun parse(raw: String?): List<String> {
        if (raw.isNullOrBlank()) return DEFAULTS
        val list = raw.lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .take(30)
            .toList()
        return if (list.isEmpty()) DEFAULTS else list
    }

    fun serialize(phrases: List<String>): String {
        return phrases.map { it.trim() }
            .filter { it.isNotEmpty() }
            .distinct()
            .take(30)
            .joinToString("\n")
    }
}
