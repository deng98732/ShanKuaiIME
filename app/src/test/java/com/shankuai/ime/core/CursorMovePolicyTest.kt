package com.shankuai.ime.core

import org.junit.Assert.assertEquals
import org.junit.Test

class CursorMovePolicyTest {

    @Test
    fun moveByCodePoints_movesLeftAndRightAndClamps() {
        val text = "你好世界"
        assertEquals(2, CursorMovePolicy.moveByCodePoints(text, 4, -2))
        assertEquals(0, CursorMovePolicy.moveByCodePoints(text, 1, -5))
        assertEquals(4, CursorMovePolicy.moveByCodePoints(text, 2, 10))
        assertEquals(2, CursorMovePolicy.moveByCodePoints(text, 2, 0))
    }

    @Test
    fun moveByCodePoints_skipsFullEmojiSurrogatePair() {
        // "你" (len 1) + "😀" (len 2) + "好" (len 1) => total UTF-16 length 4
        val text = "你😀好"
        assertEquals(4, text.length)
        // From end (4) left 1 -> index 3 (between emoji and 好)
        assertEquals(3, CursorMovePolicy.moveByCodePoints(text, 4, -1))
        // From 3 left 1 -> index 1 (skips full 2-unit emoji surrogate pair!)
        assertEquals(1, CursorMovePolicy.moveByCodePoints(text, 3, -1))
        // From 1 right 1 -> index 3 (skips full emoji forward!)
        assertEquals(3, CursorMovePolicy.moveByCodePoints(text, 1, 1))
    }

    @Test
    fun moveByCodePoints_handlesEmptyText() {
        assertEquals(0, CursorMovePolicy.moveByCodePoints("", 0, -1))
        assertEquals(0, CursorMovePolicy.moveByCodePoints("", 0, 1))
    }
}
