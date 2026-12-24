package com.shankuai.ime.core

/**
 * Pure Kotlin in-memory ring buffer storing the most recent copied clipboard texts.
 * Independent of Android ClipboardManager so it can be unit tested on the JVM.
 */
class ClipboardHistory(private val maxItems: Int = 25, private val maxTextLength: Int = 2000) {

    private val entries = ArrayDeque<String>()

    fun record(text: String?) {
        if (text.isNullOrBlank()) return
        val normalized = if (text.length > maxTextLength) text.substring(0, maxTextLength) else text
        entries.remove(normalized)
        entries.addFirst(normalized)
        while (entries.size > maxItems) {
            entries.removeLast()
        }
    }

    fun items(): List<String> = entries.toList()

    fun clear() {
        entries.clear()
    }

    fun isEmpty(): Boolean = entries.isEmpty()

    companion object {
        fun preview(text: String, maxLen: Int = 36): String {
            val singleLine = text.replace('\n', ' ').replace('\r', ' ').trim()
            return if (singleLine.length <= maxLen) singleLine else singleLine.substring(0, maxLen) + "…"
        }
    }
}
