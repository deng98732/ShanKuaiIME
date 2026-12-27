package com.shankuai.ime.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TypingReceiptTest {

    @Test
    fun tracker_recordsMetricsSkipsPasswordsAndRollsOverDay() {
        val t = TypingReceipt.Tracker(null, "2026-12-27")
        t.recordCommit("你好", 1000L, "2026-12-27", isPassword = false)
        t.recordCommit("哈哈", 1500L, "2026-12-27", isPassword = false)
        t.recordCommit("哈哈", 2000L, "2026-12-27", isPassword = false)
        t.recordCommit("SECRET", 2500L, "2026-12-27", isPassword = true)
        t.recordBackspace("2026-12-27", isPassword = false)
        t.recordBackspace("2026-12-27", isPassword = true)

        val snap = t.snapshot("2026-12-27")
        assertEquals(6, snap.charsTyped)
        assertEquals(1, snap.backspaceCount)
        assertEquals("哈哈", snap.topWord)
        assertTrue(snap.maxBurstPerMin >= 36)

        // Round-trip persistence
        val restored = TypingReceipt.Tracker(t.serialize(), "2026-12-27").snapshot("2026-12-27")
        assertEquals(snap, restored)

        // Day rollover resets counters cleanly
        val nextDay = TypingReceipt.Tracker(t.serialize(), "2026-12-28").snapshot("2026-12-28")
        assertEquals(0, nextDay.charsTyped)
        assertEquals("", nextDay.topWord)
    }

    @Test
    fun assignStamp_coversAllPersonalityBadges() {
        val d = "2026-12-27"
        assertEquals("蓄力待发星", TypingReceipt.assignStamp(TypingReceipt.Snapshot(d, 0, 0, 0, 0, ""), 14))
        assertEquals("反复横跳改字侠", TypingReceipt.assignStamp(TypingReceipt.Snapshot(d, 20, 12, 40, 2, "嗯"), 14))
        assertEquals("深夜话痨王", TypingReceipt.assignStamp(TypingReceipt.Snapshot(d, 80, 5, 50, 8, "晚安"), 2))
        assertEquals("手速狂飙王者", TypingReceipt.assignStamp(TypingReceipt.Snapshot(d, 100, 4, 96, 10, "好"), 15))
        assertEquals("一发入魂手", TypingReceipt.assignStamp(TypingReceipt.Snapshot(d, 100, 2, 60, 10, "收到"), 15))
        assertEquals("摸鱼氛围大师", TypingReceipt.assignStamp(TypingReceipt.Snapshot(d, 30, 6, 40, 3, "摸鱼"), 15))
    }

    @Test
    fun formatShareText_producesRetroReceiptBox() {
        val s = TypingReceipt.Snapshot("2026-12-27", 1428, 37, 86, 142, "哈哈哈哈")
        val text = TypingReceipt.formatShareText(s, "深夜话痨王")
        assertTrue(text.contains("山快热敏小票"))
        assertTrue(text.contains("1428 字"))
        assertTrue(text.contains("深夜话痨王"))
        assertTrue(text.contains("╔") && text.contains("╝"))
    }
}
