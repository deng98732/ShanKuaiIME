package com.shankuai.ime.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CampDecorTest {

    @Test
    fun parseAndSerialize_filterInvalidAndPreserveOrder() {
        val parsed = CampDecor.parseUnlocked("lights, unknown, campfire, ")
        assertEquals(setOf("campfire", "lights"), parsed)
        assertEquals("campfire,lights", CampDecor.serializeUnlocked(parsed))
    }

    @Test
    fun tryUnlock_deductsInkAndPreventsDoubleUnlock() {
        val insufficient = CampDecor.tryUnlock(CampDecor.Item.LANTERN, 10, emptySet())
        assertFalse(insufficient.success)
        assertEquals(10, insufficient.remainingInk)

        val ok = CampDecor.tryUnlock(CampDecor.Item.CAMPFIRE, 50, emptySet())
        assertTrue(ok.success)
        assertEquals(30, ok.remainingInk)
        assertTrue("campfire" in ok.unlocked)

        val dup = CampDecor.tryUnlock(CampDecor.Item.CAMPFIRE, ok.remainingInk, ok.unlocked)
        assertFalse(dup.success)
        assertEquals(30, dup.remainingInk)
    }
}
