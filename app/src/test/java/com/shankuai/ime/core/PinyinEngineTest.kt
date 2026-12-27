package com.shankuai.ime.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.io.File

class InMemoryWordFreqStore : WordFreqStore {
    private val map = HashMap<String, Int>()
    override fun boostWord(word: String) {
        if (word.isEmpty() || word.length > 8) return
        map[word] = ((map[word] ?: 0) + 1).coerceAtMost(500)
    }
    override fun getUserBoost(word: String): Int = map[word] ?: 0
    override fun removeWord(word: String) {
        map.remove(word)
    }
    override fun clearUserFreq() = map.clear()
    override fun userWordCount(): Int = map.size
}

class PinyinEngineTest {
    private lateinit var store: InMemoryWordFreqStore
    private lateinit var engine: PinyinEngine

    private fun openAsset(name: String): File {
        val candidates = listOf(
            File("src/main/assets/$name"),
            File("app/src/main/assets/$name")
        )
        return candidates.firstOrNull { it.exists() }
            ?: error("Cannot locate asset $name from cwd=${File(".").absolutePath}")
    }

    @Before
    fun setUp() {
        store = InMemoryWordFreqStore()
        engine = PinyinEngine(store)
        val ok = openAsset("syllables.txt").inputStream().use { syl ->
            openAsset("pinyin_dict.tsv").inputStream().use { dict ->
                engine.loadFromStreams(syl, dict)
            }
        }
        assertTrue("Dictionary should load successfully", ok)
        assertTrue(engine.isReady)
        assertTrue("Expected 200k entries, got ${engine.entryCount}", engine.entryCount >= 190000)
    }

    @Test
    fun expandedDict_containsNewIdiomsAndLongPhrases() {
        assertTrue(engine.query("yijuliangde").candidates.any { it.text == "一举两得" })
        assertTrue(engine.query("xiaoyoumingqi").candidates.any { it.text == "小有名气" })
        assertTrue(engine.query("renzhongdaoyuan").candidates.any { it.text == "任重道远" })
        assertTrue(engine.query("zhonghuarenmingongheguo").candidates.any { it.text == "中华人民共和国" })
    }

    @Test
    fun segment_splitsCommonAndIncompletePinyin() {
        assertEquals(listOf("ni", "hao"), engine.segment("nihao"))
        assertEquals(listOf("shan", "kuai"), engine.segment("shankuai"))
        assertEquals(listOf("zhong", "guo"), engine.segment("zhongguo"))
        assertEquals(listOf("dian", "hua"), engine.segment("dianhua"))
        assertEquals(listOf("shang", "hai"), engine.segment("shanghai"))
        assertEquals(listOf("xie", "xie"), engine.segment("xiexie"))
        assertEquals(listOf("bei", "jing"), engine.segment("beijing"))
        assertEquals(listOf("ni", "h"), engine.segment("nih"))
        assertEquals(listOf("zh"), engine.segment("zh"))
        assertEquals(listOf("ni", "hao"), engine.segment("ni'hao"))
        assertTrue(engine.segment("").isEmpty())
    }

    @Test
    fun query_exactMatchComesFirst() {
        val qr = engine.query("nihao")
        assertEquals("ni'hao", qr.preedit)
        assertTrue(qr.candidates.isNotEmpty())
        assertEquals("你好", qr.candidates.first().text)
        assertEquals(5, qr.candidates.first().consumedLen)
    }

    @Test
    fun query_jianpinFindsCommonPhrases() {
        val qr = engine.query("nh")
        assertTrue("Expected 你好 in jianpin candidates for 'nh'", qr.candidates.any { it.text == "你好" })
    }

    @Test
    fun query_incompletePrefixReturnsSingleChars() {
        val qr = engine.query("zh")
        assertTrue(qr.candidates.size >= 5)
        assertTrue(qr.candidates.any { it.text == "这" || it.text == "中" || it.text == "主" })
    }

    @Test
    fun query_userBoostPromotesWord() {
        // Use a syllable with multiple exact-match single characters ("shi" -> 是/时/十/...)
        val before = engine.query("shi").candidates
        val target = before.firstOrNull { it.text != before.first().text && it.consumedLen == 3 } ?: return
        repeat(20) { store.boostWord(target.text) }
        val after = engine.query("shi").candidates
        assertEquals(target.text, after.first().text)
    }

    @Test
    fun query_alwaysIncludesRawFallback() {
        val qr = engine.query("qzxzq")
        assertTrue(qr.candidates.any { it.text == "qzxzq" })
    }

    @Test
    fun getNextWordSuggestions_returnsBigrams() {
        val next = engine.getNextWordSuggestions("你")
        assertTrue(next.contains("好"))
        assertTrue(engine.getNextWordSuggestions("山快").contains("输入法"))
        assertTrue(engine.getNextWordSuggestions("").isEmpty())
    }

    @Test
    fun query_matchesGetCandidates() {
        val qr = engine.query("zhongguo")
        val list = engine.getCandidates("zhongguo", limit = 48)
        assertEquals(list.map { it.text }, qr.candidates.map { it.text })
    }

    @Test
    fun query_recoversPreviouslyTruncatedSingleSyllableCharacters() {
        val yiAll = engine.query("yi", limit = 200).candidates.map { it.text }.toSet()
        assertTrue("yi should contain 毅", "毅" in yiAll)
        assertTrue("yi should contain 译", "译" in yiAll)
        assertTrue("yi should contain 疫", "疫" in yiAll)
        assertTrue("yi should contain 乙", "乙" in yiAll)

        val jiAll = engine.query("ji", limit = 200).candidates.map { it.text }.toSet()
        assertTrue("ji should contain 积", "积" in jiAll)
        assertTrue("ji should contain 绩", "绩" in jiAll)

        val yuAll = engine.query("yu", limit = 200).candidates.map { it.text }.toSet()
        assertTrue("yu should contain 俞", "俞" in yuAll)
        assertTrue("yu should contain 禹", "禹" in yuAll)

        val zhiAll = engine.query("zhi", limit = 200).candidates.map { it.text }.toSet()
        assertTrue("zhi should contain 址", "址" in zhiAll)

        val fuAll = engine.query("fu", limit = 200).candidates.map { it.text }.toSet()
        assertTrue("fu should contain 赋", "赋" in fuAll)
    }

    @Test
    fun query_maxUserBoostNeverHijacksExactMatchOverPrefix() {
        // Even with max boost (500), prefix char "你" must never beat exact word "你好"
        repeat(500) { store.boostWord("你") }
        val qr = engine.query("nihao")
        assertEquals("你好", qr.candidates.first().text)
    }

    @Test
    fun removeWord_restoresDefaultRanking() {
        val before = engine.query("shi").candidates
        val target = before.firstOrNull { it.text != before.first().text && it.consumedLen == 3 } ?: return
        repeat(30) { store.boostWord(target.text) }
        assertEquals(target.text, engine.query("shi").candidates.first().text)

        store.removeWord(target.text)
        assertEquals(before.first().text, engine.query("shi").candidates.first().text)
    }
}
