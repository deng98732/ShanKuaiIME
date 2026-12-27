package com.shankuai.ime.core

/**
 * Pure Kotlin 3-slot sticky-note draft pad ("隐形便利贴草稿纸").
 * Lets users compose sensitive messages using the full Chinese IME pipeline
 * before explicitly launching the finished text into the target app.
 */
object DraftPad {

    const val SLOT_COUNT = 3
    const val MAX_DRAFT_LEN = 600
    private const val RECORD_SEP = "\u001E"

    data class Stats(
        val charCount: Int,
        val nonSpaceCount: Int,
        val readSeconds: Int
    )

    fun statsFor(text: String): Stats {
        if (text.isEmpty()) return Stats(0, 0, 0)
        val cpCount = text.codePointCount(0, text.length)
        val nonSpace = text.count { !it.isWhitespace() }
        val seconds = if (nonSpace == 0) 0 else ((nonSpace / 4.5) + 0.999).toInt().coerceAtLeast(1)
        return Stats(cpCount, nonSpace, seconds)
    }

    /** Truncates to at most [maxLen] UTF-16 chars without splitting an emoji surrogate pair. */
    fun safeTake(text: String, maxLen: Int = MAX_DRAFT_LEN): String {
        if (text.length <= maxLen) return text
        var end = maxLen
        if (end > 0 && Character.isHighSurrogate(text[end - 1])) {
            end--
        }
        return text.substring(0, end)
    }

    fun parseSlots(raw: String?): MutableList<String> {
        val out = MutableList(SLOT_COUNT) { "" }
        if (raw.isNullOrEmpty()) return out
        val parts = raw.split(RECORD_SEP)
        for (i in 0 until SLOT_COUNT) {
            if (i < parts.size) {
                out[i] = safeTake(parts[i], MAX_DRAFT_LEN)
            }
        }
        return out
    }

    fun serializeSlots(slots: List<String>): String =
        (0 until SLOT_COUNT)
            .joinToString(RECORD_SEP) { idx ->
                safeTake(slots.getOrElse(idx) { "" }.replace(RECORD_SEP, ""), MAX_DRAFT_LEN)
            }

    class Session(initialRaw: String? = null) {
        private val slots: MutableList<String> = parseSlots(initialRaw)
        var activeSlot: Int = 0
            private set
        var isCapturing: Boolean = false
            private set

        fun selectSlot(index: Int) {
            activeSlot = index.coerceIn(0, SLOT_COUNT - 1)
        }

        fun setCapturing(enabled: Boolean) {
            isCapturing = enabled
        }

        fun textOf(slot: Int = activeSlot): String =
            slots[slot.coerceIn(0, SLOT_COUNT - 1)]

        fun append(text: String) {
            if (text.isEmpty()) return
            val sanitized = text.replace(RECORD_SEP, "")
            val cur = slots[activeSlot]
            if (cur.length >= MAX_DRAFT_LEN) return
            slots[activeSlot] = safeTake(cur + sanitized, MAX_DRAFT_LEN)
        }

        fun backspace() {
            val cur = slots[activeSlot]
            if (cur.isEmpty()) return
            val lastCp = cur.codePointBefore(cur.length)
            slots[activeSlot] = cur.substring(0, cur.length - Character.charCount(lastCp))
        }

        fun deleteWordBackward() {
            val cur = slots[activeSlot]
            if (cur.isEmpty()) return
            val count = BackspaceSwipePolicy.computeDeleteCodePoints(cur)
            var end = cur.length
            var removed = 0
            while (end > 0 && removed < count) {
                end -= Character.charCount(cur.codePointBefore(end))
                removed++
            }
            slots[activeSlot] = cur.substring(0, end)
        }

        fun newline() {
            append("\n")
        }

        fun replaceActive(text: String) {
            slots[activeSlot] = safeTake(text.replace(RECORD_SEP, ""), MAX_DRAFT_LEN)
        }

        fun clearActive() {
            slots[activeSlot] = ""
        }

        fun consumeForLaunch(wrapInBox: Boolean = false): String {
            val raw = slots[activeSlot].trim()
            if (raw.isEmpty()) {
                isCapturing = false
                return ""
            }
            val payload = if (wrapInBox) RpgTextArt.formatBox(raw, RpgTextArt.BoxStyle.DOUBLE) else raw
            slots[activeSlot] = ""
            isCapturing = false
            return payload
        }

        fun stats(): Stats = statsFor(slots[activeSlot])

        fun serialize(): String = serializeSlots(slots)
    }
}
