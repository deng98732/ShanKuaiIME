package com.shankuai.ime.core

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FuzzyPinyinPolicyTest {

    @Test
    fun generatesAccentFuzzyVariants() {
        val zVariants = FuzzyPinyinPolicy.fuzzyVariants("zongguo")
        assertTrue("Expected z->zh variant for zongguo, got $zVariants", zVariants.contains("zhongguo"))

        val nVariants = FuzzyPinyinPolicy.fuzzyVariants("ni")
        assertTrue("Expected n->l variant for ni, got $nVariants", nVariants.contains("li"))

        val ingVariants = FuzzyPinyinPolicy.fuzzyVariants("jing")
        assertTrue("Expected ing->in variant for jing, got $ingVariants", ingVariants.contains("jin"))
    }

    @Test
    fun rescuesAdjacentKeyTyposIntoValidSyllables() {
        val syllables = setOf("ni", "hao", "wo", "shi", "zhong", "guo")
        val fixes = FuzzyPinyinPolicy.adjacentTypoVariants("nihso", syllables)
        assertTrue("Expected nihso -> nihao rescue, got $fixes", fixes.contains("nihao"))
        assertTrue(FuzzyPinyinPolicy.canSegmentCleanly("nihao", syllables))
        assertFalse(FuzzyPinyinPolicy.canSegmentCleanly("nihso", syllables))
    }

    @Test
    fun avoidsNoisyOrDoubleHVariants() {
        val v = FuzzyPinyinPolicy.fuzzyVariants("zhong")
        assertTrue(v.none { it.contains("zhh") })
        assertTrue(v.none { it == "zhong" })
    }

    @Test
    fun respectsIndividualAccentGroupToggles() {
        val retroOnly = FuzzyPinyinPolicy.GroupConfig(retroflex = true, nasalL = false, backNasal = false)
        assertTrue(FuzzyPinyinPolicy.fuzzyVariants("zongguo", groups = retroOnly).contains("zhongguo"))
        assertTrue(FuzzyPinyinPolicy.fuzzyVariants("ni", groups = retroOnly).isEmpty())
        assertTrue(FuzzyPinyinPolicy.fuzzyVariants("jing", groups = retroOnly).isEmpty())

        val allOff = FuzzyPinyinPolicy.GroupConfig(retroflex = false, nasalL = false, backNasal = false)
        assertTrue(FuzzyPinyinPolicy.fuzzyVariants("zongguo", groups = allOff).isEmpty())
    }
}
