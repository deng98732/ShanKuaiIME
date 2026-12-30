package com.shankuai.ime.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CursorMirrorFormatterTest {

    @Test
    fun hidesTextInPasswordFields() {
        assertNull(CursorMirrorFormatter.format("secret", "123", isPasswordField = true))
    }

    @Test
    fun normalizesNewlinesAndClampsByCodePointWithoutSplittingEmoji() {
        val snap = CursorMirrorFormatter.format(
            rawBefore = "line1\nhello😀world",
            rawAfter = "🚀end",
            maxBeforeCodePoints = 8,
            maxAfterCodePoints = 4
        )
        assertNotNull(snap)
        assertTrue(snap!!.before.startsWith("…"))
        assertTrue("Emoji must stay intact", snap.before.contains("😀"))
        assertTrue("After emoji must stay intact", snap.after.contains("🚀"))
    }

    @Test
    fun preservesShortStringsVerbatim() {
        val snap = CursorMirrorFormatter.format("println(", ")")
        assertEquals(CursorMirrorFormatter.Snapshot("println(", ")"), snap)
    }
}
