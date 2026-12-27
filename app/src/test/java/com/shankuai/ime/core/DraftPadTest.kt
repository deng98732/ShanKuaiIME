package com.shankuai.ime.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class DraftPadTest {

    @Test
    fun serializeAndParse_roundTripMultilineAndEmojiAcrossAllSlots() {
        val s = DraftPad.Session()
        s.selectSlot(0); s.append("第一行\n第二行 😊")
        s.selectSlot(1); s.append("朋友圈草稿 100%")
        s.selectSlot(2); s.append("购物清单：牛奶、咖啡")

        val restored = DraftPad.Session(s.serialize())
        assertEquals("第一行\n第二行 😊", restored.textOf(0))
        assertEquals("朋友圈草稿 100%", restored.textOf(1))
        assertEquals("购物清单：牛奶、咖啡", restored.textOf(2))
    }

    @Test
    fun backspace_deletesEmojiAsSingleCodePoint() {
        val s = DraftPad.Session()
        s.append("hi😊")
        s.backspace()
        assertEquals("hi", s.textOf())
        s.backspace()
        assertEquals("h", s.textOf())
        s.backspace()
        s.backspace()
        assertEquals("", s.textOf())

        s.append("明天 吃火锅")
        s.deleteWordBackward()
        assertEquals("明天 ", s.textOf())
    }

    @Test
    fun consumeForLaunch_clearsSlotAndOptionallyWrapsInRpgBox() {
        val s = DraftPad.Session()
        s.setCapturing(true)
        s.append("今天下班早")
        val boxed = s.consumeForLaunch(wrapInBox = true)
        assertTrue(boxed.startsWith("╔") && boxed.contains("今天下班早"))
        assertEquals("", s.textOf())
        assertFalse(s.isCapturing)
    }

    @Test
    fun statsAndLengthClamp_areAccurate() {
        val s = DraftPad.Session()
        s.append("a".repeat(DraftPad.MAX_DRAFT_LEN + 50))
        assertEquals(DraftPad.MAX_DRAFT_LEN, s.textOf().length)

        // Emoji sitting right across the MAX_DRAFT_LEN boundary must not be sliced
        val emojiEdge = "a".repeat(DraftPad.MAX_DRAFT_LEN - 1) + "🎉"
        val safe = DraftPad.safeTake(emojiEdge, DraftPad.MAX_DRAFT_LEN)
        assertEquals(DraftPad.MAX_DRAFT_LEN - 1, safe.length)
        assertTrue(safe.none { Character.isHighSurrogate(it) })

        val st = DraftPad.statsFor("你好呀 今天开心")
        assertEquals(8, st.charCount)
        assertEquals(7, st.nonSpaceCount)
        assertTrue(st.readSeconds >= 1)
    }

    @Test
    fun simulation_100RandomSlotEditsAlwaysRoundTripSafely() {
        val rng = Random(7)
        val s = DraftPad.Session()
        repeat(100) {
            when (rng.nextInt(5)) {
                0 -> s.selectSlot(rng.nextInt(DraftPad.SLOT_COUNT))
                1 -> s.append("字${rng.nextInt(10)}")
                2 -> s.backspace()
                3 -> s.newline()
                4 -> s.clearActive()
            }
            val copy = DraftPad.Session(s.serialize())
            for (slot in 0 until DraftPad.SLOT_COUNT) {
                assertEquals(s.textOf(slot), copy.textOf(slot))
                assertTrue(s.textOf(slot).length <= DraftPad.MAX_DRAFT_LEN)
            }
        }
    }
}
