package com.shankuai.ime.core

/**
 * Pure Kotlin formatter for the landscape Geek Mode "Live Cursor Mirror" bar (L1).
 * Safely slices around the cursor by Unicode code points so emojis never break,
 * strips newlines into crisp single-line glyphs, and hides text in password fields.
 */
object CursorMirrorFormatter {

    data class Snapshot(
        val before: String,
        val after: String
    )

    fun format(
        rawBefore: String?,
        rawAfter: String?,
        isPasswordField: Boolean = false,
        maxBeforeCodePoints: Int = 28,
        maxAfterCodePoints: Int = 14
    ): Snapshot? {
        if (isPasswordField) return null
        val beforeClean = normalizeLine(rawBefore.orEmpty())
        val afterClean = normalizeLine(rawAfter.orEmpty())
        val trimmedBefore = takeLastCodePoints(beforeClean, maxBeforeCodePoints)
        val trimmedAfter = takeFirstCodePoints(afterClean, maxAfterCodePoints)
        val prefix = if (beforeClean.codePointCount(0, beforeClean.length) > maxBeforeCodePoints) "…" else ""
        val suffix = if (afterClean.codePointCount(0, afterClean.length) > maxAfterCodePoints) "…" else ""
        return Snapshot(
            before = prefix + trimmedBefore,
            after = trimmedAfter + suffix
        )
    }

    private fun normalizeLine(s: String): String =
        s.replace("\r\n", " ↵ ").replace("\n", " ↵ ").replace("\t", "⇥")

    private fun takeLastCodePoints(s: String, limit: Int): String {
        if (limit <= 0 || s.isEmpty()) return ""
        val count = s.codePointCount(0, s.length)
        if (count <= limit) return s
        val startIdx = s.offsetByCodePoints(0, count - limit)
        return s.substring(startIdx)
    }

    private fun takeFirstCodePoints(s: String, limit: Int): String {
        if (limit <= 0 || s.isEmpty()) return ""
        val count = s.codePointCount(0, s.length)
        if (count <= limit) return s
        val endIdx = s.offsetByCodePoints(0, limit)
        return s.substring(0, endIdx)
    }
}
