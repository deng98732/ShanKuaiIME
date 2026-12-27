package com.shankuai.ime.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TimeMailboxTest {

    @Test
    fun createDeliverOpenAndSerialize_roundTripsCleanly() {
        val t0 = 1_700_000_000_000L
        val letter7 = TimeMailbox.createLetter("l1", "7天后记得喝热拿铁 ☕", t0, delayDays = 7)
        val letterNow = TimeMailbox.createLetter("l2", "马上拆开这封惊喜信", t0, delayDays = 0)
        assertNotNull(letter7)
        assertNotNull(letterNow)
        assertNull(TimeMailbox.createLetter("l3", "   ", t0, delayDays = 7))

        var list = TimeMailbox.addLetter(emptyList(), letter7!!)
        list = TimeMailbox.addLetter(list, letterNow!!)
        val restored = TimeMailbox.parse(TimeMailbox.serialize(list))
        assertEquals(2, restored.size)

        // Immediately: only letterNow is due, letter7 is pending
        assertEquals(listOf("l2"), TimeMailbox.dueLetters(restored, t0).map { it.id })
        assertEquals(1, TimeMailbox.pendingCount(restored, t0))

        // Open l2
        val opened = TimeMailbox.markOpened(restored, "l2")
        assertTrue(TimeMailbox.dueLetters(opened, t0).isEmpty())

        // 7 days later: l1 arrives
        val t7 = t0 + 7L * 24L * 60L * 60L * 1000L
        assertEquals(listOf("l1"), TimeMailbox.dueLetters(opened, t7).map { it.id })
        assertEquals(0, TimeMailbox.pendingCount(opened, t7))
    }

    @Test
    fun drawDailyFortune_isDeterministicPerDayAndRotatesWithOffset() {
        val a = TimeMailbox.drawDailyFortune("2026-12-27")
        val b = TimeMailbox.drawDailyFortune("2026-12-27")
        assertEquals(a, b)
        val alt = TimeMailbox.drawDailyFortune("2026-12-27", offset = 1)
        assertTrue(alt.title != a.title || TimeMailbox.FORTUNES.size == 1)
    }
}
