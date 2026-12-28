package com.shankuai.ime.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExcerptPocketTest {

    @Test
    fun addFilterRemoveAndRoundTrip_workCleanly() {
        var list = emptyList<ExcerptPocket.Item>()
        list = ExcerptPocket.add(list, "serendipity — 不期而遇的美好", "英语", 1000L, id = "e1")
        list = ExcerptPocket.add(list, "凡是过往，皆为序章 ✨", "好句", 2000L, id = "e2")
        // Duplicate text moves to top instead of duplicating
        list = ExcerptPocket.add(list, "serendipity — 不期而遇的美好", "英语", 3000L, id = "e3")
        assertEquals(2, list.size)
        assertEquals("e3", list.first().id)

        val restored = ExcerptPocket.parse(ExcerptPocket.serialize(list))
        assertEquals(list, restored)
        assertEquals(1, ExcerptPocket.filterByTag(restored, "英语").size)
        assertEquals(2, ExcerptPocket.filterByTag(restored, ExcerptPocket.TAG_ALL).size)

        val afterDel = ExcerptPocket.remove(restored, "e3")
        assertEquals(1, afterDel.size)
        assertEquals("e2", afterDel.first().id)

        // Same-timestamp additions never collide on id, and control delimiters are stripped
        var sameMs = ExcerptPocket.add(emptyList(), "第一条\u001E脏数据\u001F", "好句", 5000L)
        sameMs = ExcerptPocket.add(sameMs, "第二条", "灵感", 5000L)
        assertEquals(2, sameMs.map { it.id }.toSet().size)
        val roundTripDirty = ExcerptPocket.parse(ExcerptPocket.serialize(sameMs))
        assertEquals(2, roundTripDirty.size)
        assertEquals("第一条脏数据", roundTripDirty.last().text)
    }

    @Test
    fun add_ignoresBlankAndCapsMaxItems() {
        assertTrue(ExcerptPocket.add(emptyList(), "   ", "好句", 1L).isEmpty())
        var list = emptyList<ExcerptPocket.Item>()
        repeat(ExcerptPocket.MAX_ITEMS + 10) { i ->
            list = ExcerptPocket.add(list, "摘抄条目 #$i", "灵感", i.toLong(), id = "id_$i")
        }
        assertEquals(ExcerptPocket.MAX_ITEMS, list.size)
    }

    @Test
    fun pickReview_rotatesSafely() {
        assertNull(ExcerptPocket.pickReview(emptyList(), 0))
        val items = ExcerptPocket.DEFAULT_SAMPLES
        assertEquals(items[0], ExcerptPocket.pickReview(items, 0))
        assertEquals(items[1], ExcerptPocket.pickReview(items, 1))
        assertEquals(items[0], ExcerptPocket.pickReview(items, 2))
    }
}
