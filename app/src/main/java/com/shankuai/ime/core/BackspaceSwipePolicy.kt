package com.shankuai.ime.core

/**
 * Pure Kotlin policy for Backspace left-swipe gesture and smart word/chunk deletion length.
 */
object BackspaceSwipePolicy {
    private const val SWIPE_THRESHOLD_DP = 52f
    private const val PUNCTUATION = " \t\n\r,.;:!?，。；：！？、（）()【】[]\"'“”‘’"

    fun isLeftSwipeTriggered(deltaX: Float, density: Float): Boolean {
        val thresholdPx = SWIPE_THRESHOLD_DP * density.coerceAtLeast(1f)
        return deltaX <= -thresholdPx
    }

    /**
     * Computes how many Unicode code points to delete when the user left-swipes Backspace
     * while idle (no composing pinyin).
     * - Trailing whitespace/punctuation is removed first.
     * - An ASCII word (letters/digits/_) is deleted as a whole word.
     * - CJK/other text is deleted in a crisp chunk of up to 4 code points (stopping at punctuation/space).
     */
    fun computeDeleteCodePoints(textBeforeCursor: CharSequence?): Int {
        if (textBeforeCursor.isNullOrEmpty()) return 1
        val text = textBeforeCursor.toString()
        val codePoints = text.codePoints().toArray()
        if (codePoints.isEmpty()) return 1

        var idx = codePoints.size - 1
        var count = 0

        // 1. Eat trailing whitespace / punctuation if present
        while (idx >= 0 && isDelimiter(codePoints[idx])) {
            idx--
            count++
            if (count >= 4) return count
        }
        if (count > 0 && idx < 0) return count

        // 2. If immediately before cursor (after any trimmed delimiter) is ASCII word char, eat full word
        if (idx >= 0 && isAsciiWordChar(codePoints[idx])) {
            while (idx >= 0 && isAsciiWordChar(codePoints[idx])) {
                idx--
                count++
                if (count >= 16) break
            }
            return count.coerceAtLeast(1)
        }

        // 3. Otherwise eat up to 4 CJK / symbol code points until hitting a delimiter
        var cjkTaken = 0
        while (idx >= 0 && !isDelimiter(codePoints[idx]) && cjkTaken < 4) {
            idx--
            count++
            cjkTaken++
        }
        return count.coerceAtLeast(1)
    }

    private fun isDelimiter(cp: Int): Boolean {
        return cp <= 0xFFFF && PUNCTUATION.indexOf(cp.toChar()) >= 0
    }

    private fun isAsciiWordChar(cp: Int): Boolean {
        return (cp in 'a'.code..'z'.code) ||
            (cp in 'A'.code..'Z'.code) ||
            (cp in '0'.code..'9'.code) ||
            cp == '_'.code
    }
}
