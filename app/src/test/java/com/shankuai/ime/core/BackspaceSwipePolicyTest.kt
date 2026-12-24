package com.shankuai.ime.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BackspaceSwipePolicyTest {

    @Test
    fun isLeftSwipeTriggered_respectsThresholdAndDensity() {
        assertFalse(BackspaceSwipePolicy.isLeftSwipeTriggered(-100f, 3f))
        assertTrue(BackspaceSwipePolicy.isLeftSwipeTriggered(-156f, 3f))
        assertFalse(BackspaceSwipePolicy.isLeftSwipeTriggered(100f, 3f))
    }

    @Test
    fun computeDeleteCodePoints_deletesWholeAsciiWord() {
        assertEquals(5, BackspaceSwipePolicy.computeDeleteCodePoints("hello world"))
        assertEquals(6, BackspaceSwipePolicy.computeDeleteCodePoints("hello world "))
        assertEquals(3, BackspaceSwipePolicy.computeDeleteCodePoints("foo"))
    }

    @Test
    fun computeDeleteCodePoints_deletesCjkChunkStoppingAtPunctuation() {
        assertEquals(4, BackspaceSwipePolicy.computeDeleteCodePoints("今天天气真不错"))
        assertEquals(2, BackspaceSwipePolicy.computeDeleteCodePoints("你好，世界"))
        assertEquals(1, BackspaceSwipePolicy.computeDeleteCodePoints(""))
        assertEquals(1, BackspaceSwipePolicy.computeDeleteCodePoints(null))
    }

    @Test
    fun computeDeleteCodePoints_handlesEmojiCodePoints() {
        // "你好😀" is 3 Unicode code points; chunk delete removes all 3 cleanly (<= 4)
        assertEquals(3, BackspaceSwipePolicy.computeDeleteCodePoints("你好😀"))
        assertEquals(1, BackspaceSwipePolicy.computeDeleteCodePoints("😀"))
    }
}
