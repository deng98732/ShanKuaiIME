package com.shankuai.ime.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RpgTextArtTest {

    @Test
    fun visualWidth_distinguishesAsciiAndCjk() {
        assertEquals(4, RpgTextArt.visualWidth("abcd"))
        assertEquals(8, RpgTextArt.visualWidth("今天开心"))
        assertEquals(10, RpgTextArt.visualWidth("hi今天开心"))
    }

    @Test
    fun formatBox_producesAlignedFramesAcrossAllStyles() {
        val doubleBox = RpgTextArt.formatBox("今天开心", RpgTextArt.BoxStyle.DOUBLE)
        val lines = doubleBox.lines()
        assertEquals(3, lines.size)
        assertTrue(lines[0].startsWith("╔") && lines[0].endsWith("╗"))
        assertTrue(lines[1].startsWith("║ 今天开心 ║"))
        assertTrue(lines[2].startsWith("╚") && lines[2].endsWith("╝"))

        assertEquals("【 测试 】", RpgTextArt.formatBox("测试", RpgTextArt.BoxStyle.BRACKET))
        assertEquals(4, RpgTextArt.allBoxes("你好").size)
    }

    @Test
    fun formatBar_clampsPercentAndBuildsAllStyles() {
        assertEquals("下班 [████████░░] 80%", RpgTextArt.formatBar("下班", 80, RpgTextArt.BarStyle.BLOCK))
        assertEquals("电量 [░░░░░░░░░░] 0%", RpgTextArt.formatBar("电量", -20, RpgTextArt.BarStyle.BLOCK))
        assertEquals("满血 [●●●●●●●●●●] 100%", RpgTextArt.formatBar("满血", 180, RpgTextArt.BarStyle.DOT))
        assertTrue(RpgTextArt.formatBar("咖啡", 12, RpgTextArt.BarStyle.BATTERY).contains("🔋"))
    }

    @Test
    fun injectMoodExtra_placesSceneAtSecondSlotWithoutHijackingFirst() {
        val base = listOf(
            Candidate("摸鱼", 4, 1010.0),
            Candidate("墨鱼", 4, 990.0)
        )
        val out = RpgTextArt.injectMoodExtra(base)
        assertEquals("摸鱼", out[0].text)
        assertTrue("Expected mood scene at slot #2", out[1].text.contains("摸鱼中"))
        assertEquals("墨鱼", out[2].text)
    }

    @Test
    fun commandEngine_supportsBoxBarAndEmoSlashCommands() {
        val boxCands = CommandEngine.evaluateCommand("/box")
        assertTrue(boxCands.any { it.text.startsWith("╔") })

        val barCands = CommandEngine.evaluateCommand("/bar80")
        assertTrue(barCands.any { it.text.contains("80%") && it.text.contains("█") })

        val emoCands = CommandEngine.evaluateCommand("/emo")
        assertTrue(emoCands.size >= 6)
    }
}
