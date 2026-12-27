package com.shankuai.ime.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File

class TextMagicWandTest {

    private lateinit var engine: PinyinEngine

    private fun openAsset(name: String): File {
        val candidates = listOf(File("src/main/assets/$name"), File("app/src/main/assets/$name"))
        return candidates.firstOrNull { it.exists() } ?: error("Cannot locate asset $name")
    }

    @Before
    fun setUp() {
        engine = PinyinEngine()
        openAsset("syllables.txt").inputStream().use { syl ->
            openAsset("pinyin_dict.tsv").inputStream().use { dict ->
                engine.loadFromStreams(syl, dict)
            }
        }
    }

    @Test
    fun pinyinAnnotation_usesReal200kDict() {
        val out = TextMagicWand.apply("山快输入法", TextMagicWand.Transform.PINYIN) {
            engine.lookupPinyinForChar(it)
        }
        assertTrue("Expected 山(shan), got: $out", out.contains("山(shan)"))
        assertTrue("Expected 快(kuai), got: $out", out.contains("快(kuai)"))
        assertTrue("Expected 法(fa), got: $out", out.contains("法(fa)"))
    }

    @Test
    fun mask_hidesPhonesEmailsAndAmounts() {
        val masked = TextMagicWand.apply(
            "联系 13855661234 或 bob@example.com，报销2500元",
            TextMagicWand.Transform.MASK
        )
        assertFalse(masked.contains("13855661234"))
        assertTrue(masked.contains("138****1234"))
        assertTrue(masked.contains("b***@example.com"))
        assertFalse(masked.contains("2500"))
        assertTrue(masked.contains("████元"))
    }

    @Test
    fun listSpacedBoxAndVertical_produceExpectedFormats() {
        assertEquals("1. 牛奶\n2. 咖啡\n3. 苹果", TextMagicWand.apply("牛奶，咖啡、苹果", TextMagicWand.Transform.LIST))
        assertEquals("· 今 · 天 · 开 · 心 ·", TextMagicWand.apply("今天开心", TextMagicWand.Transform.SPACED))
        assertEquals("你\n好\n呀", TextMagicWand.apply("你好呀", TextMagicWand.Transform.VERTICAL))
        assertTrue(TextMagicWand.apply("开心", TextMagicWand.Transform.BOX).startsWith("╔"))
        assertEquals(6, TextMagicWand.transformAll("测试").size)
    }
}
