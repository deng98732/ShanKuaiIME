package com.shankuai.ime.core

/**
 * Pure Kotlin in-memory ring buffer storing the most recent copied clipboard texts.
 * Independent of Android ClipboardManager so it can be unit tested on the JVM.
 */
class ClipboardHistory(private val maxItems: Int = 25, private val maxTextLength: Int = 2000) {

    private val entries = ArrayDeque<String>()
    private val pinned = LinkedHashSet<String>()

    fun record(text: String?) {
        if (text.isNullOrBlank()) return
        val normalized = if (text.length > maxTextLength) text.substring(0, maxTextLength) else text
        if (normalized in pinned) return
        entries.remove(normalized)
        entries.addFirst(normalized)
        trimToLimit()
    }

    fun togglePin(text: String): Boolean {
        return if (pinned.remove(text)) {
            entries.remove(text)
            entries.addFirst(text)
            trimToLimit()
            false
        } else {
            entries.remove(text)
            // Keep pinned order with most-recently pinned on top
            val current = pinned.toList()
            pinned.clear()
            pinned.add(text)
            pinned.addAll(current)
            trimToLimit()
            true
        }
    }

    fun isPinned(text: String): Boolean = text in pinned

    fun remove(text: String) {
        pinned.remove(text)
        entries.remove(text)
    }

    fun items(): List<String> = pinned.toList() + entries.toList()

    fun clear(keepPinned: Boolean = true) {
        entries.clear()
        if (!keepPinned) {
            pinned.clear()
        }
    }

    fun isEmpty(): Boolean = pinned.isEmpty() && entries.isEmpty()

    private fun trimToLimit() {
        val maxEntries = (maxItems - pinned.size).coerceAtLeast(0)
        while (entries.size > maxEntries) {
            entries.removeLast()
        }
    }

    companion object {
        fun preview(text: String, maxLen: Int = 36): String {
            val singleLine = text.replace('\n', ' ').replace('\r', ' ').trim()
            return if (singleLine.length <= maxLen) singleLine else singleLine.substring(0, maxLen) + "…"
        }
    }
}
