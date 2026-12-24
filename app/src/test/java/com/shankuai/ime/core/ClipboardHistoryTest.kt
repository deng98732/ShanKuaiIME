package com.shankuai.ime.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ClipboardHistoryTest {

    @Test
    fun record_defaultCapacityHoldsAtLeastTwentyFiveItems() {
        val history = ClipboardHistory()
        for (i in 1..30) {
            history.record("item-$i")
        }
        val items = history.items()
        assertEquals(25, items.size)
        assertEquals("item-30", items.first())
        assertEquals("item-6", items.last())
    }

    @Test
    fun record_keepsNewestFirstAndCapsAtFive() {
        val history = ClipboardHistory(maxItems = 5)
        history.record("one")
        history.record("two")
        history.record("three")
        history.record("four")
        history.record("five")
        history.record("six")

        assertEquals(listOf("six", "five", "four", "three", "two"), history.items())
    }

    @Test
    fun record_deduplicatesAndMovesToFront() {
        val history = ClipboardHistory(maxItems = 5)
        history.record("a")
        history.record("b")
        history.record("c")
        history.record("a")

        assertEquals(listOf("a", "c", "b"), history.items())
    }

    @Test
    fun record_ignoresNullAndBlank() {
        val history = ClipboardHistory(maxItems = 5)
        history.record(null)
        history.record("")
        history.record("   \n\t  ")
        assertTrue(history.isEmpty())
    }

    @Test
    fun clear_emptiesHistory() {
        val history = ClipboardHistory(maxItems = 5)
        history.record("hello")
        history.clear()
        assertTrue(history.isEmpty())
    }

    @Test
    fun preview_flattensNewlinesAndTruncates() {
        assertEquals("hello world", ClipboardHistory.preview("hello\nworld"))
        assertEquals("abcdef…", ClipboardHistory.preview("abcdefghij", maxLen = 6))
    }
}
