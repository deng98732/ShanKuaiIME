package com.shankuai.ime.core

/**
 * Pure Kotlin helper for moving a UTF-16 cursor offset by Unicode code points,
 * ensuring the cursor never lands in the middle of an emoji surrogate pair
 * and stays safely clamped within `[0, text.length]`.
 */
object CursorMovePolicy {

    fun moveByCodePoints(text: CharSequence, currentOffset: Int, steps: Int): Int {
        val len = text.length
        var pos = currentOffset.coerceIn(0, len)
        if (steps == 0 || len == 0) return pos

        if (steps < 0) {
            repeat(-steps) {
                if (pos <= 0) return 0
                pos = Character.offsetByCodePoints(text, pos, -1)
            }
        } else {
            repeat(steps) {
                if (pos >= len) return len
                pos = Character.offsetByCodePoints(text, pos, 1)
            }
        }
        return pos.coerceIn(0, len)
    }
}
