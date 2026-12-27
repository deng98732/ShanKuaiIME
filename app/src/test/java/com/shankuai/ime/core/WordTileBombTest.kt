package com.shankuai.ime.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class WordTileBombTest {

    @Test
    fun tokenize_splitsAddressesPhonesAndLongCjkCleanly() {
        val addr = WordTileBomb.tokenize("北京市 朝阳区 三里屯，18号楼 张三 13855661234")
        assertTrue(addr.contains("北京市"))
        assertTrue(addr.contains("18"))
        assertTrue(addr.contains("13855661234"))
        assertTrue(addr.all { it.isNotBlank() })

        val longCjk = WordTileBomb.tokenize("明天下午三点钟我们一起去吃火锅")
        assertTrue("Long CJK sentence should explode into multiple tiles", longCjk.size >= 3)
        assertEquals("明天下午三点钟我们一起去吃火锅", longCjk.joinToString(""))

        val withEmoji = WordTileBomb.tokenize("今天好🎉明天一起去玩😊开心啊")
        assertEquals("今天好🎉明天一起去玩😊开心啊", withEmoji.joinToString(""))
        assertTrue(
            "Emoji surrogate pair must never be split across tiles",
            withEmoji.none { tok -> tok.any { Character.isHighSurrogate(it) && tok.indexOf(it) == tok.lastIndex } }
        )
    }

    @Test
    fun session_preservesPickOrderAndSmartJoinsAscii() {
        val s = WordTileBomb.Session("hello world 明天 见面 2026")
        val helloIdx = s.tokens.indexOf("hello")
        val worldIdx = s.tokens.indexOf("world")
        val dateIdx = s.tokens.indexOf("2026")
        val zhIdx = s.tokens.indexOf("明天")

        s.togglePick(helloIdx)
        s.togglePick(worldIdx)
        s.togglePick(zhIdx)
        s.togglePick(dateIdx)
        assertEquals("hello world明天2026", s.assembledText())
        assertEquals(1, s.pickRankOf(helloIdx))
        assertEquals(4, s.pickRankOf(dateIdx))

        s.togglePick(worldIdx)
        assertEquals("hello明天2026", s.assembledText())
    }

    @Test
    fun session_moveTileRemapsPickedIndicesWithoutCorruptingSelection() {
        val s = WordTileBomb.Session("今晚 吃火锅 一起 要不要")
        val pickedWordsBefore = listOf("今晚", "吃火锅")
        s.togglePick(s.tokens.indexOf("今晚"))
        s.togglePick(s.tokens.indexOf("吃火锅"))
        assertEquals(pickedWordsBefore.joinToString(""), s.assembledText())

        s.moveTile(0, 3)
        assertEquals("moveTile must keep the same picked words in order", "今晚吃火锅", s.assembledText())

        // Out-of-bounds operations are safe no-ops
        s.moveTile(-1, 2)
        s.moveTile(0, 99)
        s.togglePick(99)
        assertEquals("今晚吃火锅", s.assembledText())
    }

    @Test
    fun simulation_200RandomPickReorderStepsNeverThrowOrLoseInvariant() {
        val rng = Random(2026)
        val s = WordTileBomb.Session("老板：明天下午三点在西门咖啡厅碰面，带上报表 13855661234")
        repeat(200) {
            when (rng.nextInt(4)) {
                0, 1 -> s.togglePick(rng.nextInt(s.tokens.size))
                2 -> s.moveTile(rng.nextInt(s.tokens.size), rng.nextInt(s.tokens.size))
                3 -> if (rng.nextBoolean()) s.clearPicked()
            }
            val order = s.pickedOrder()
            assertEquals("picked indices must remain unique", order.size, order.toSet().size)
            assertTrue(order.all { it in s.tokens.indices })
        }
    }
}
