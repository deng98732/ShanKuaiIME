package com.shankuai.ime.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OfflineStudyKitTest {

    @Test
    fun englishAndIdiomLookups_findExactAndPrefixMatches() {
        val exact = OfflineStudyKit.lookupEnglish("apple")
        assertEquals("apple", exact.first().word)
        assertTrue(exact.first().meaning.contains("苹果"))

        val prefix = OfflineStudyKit.lookupEnglish("ser")
        assertTrue(prefix.any { it.word == "serendipity" })

        val idioms = OfflineStudyKit.lookupIdioms("一举")
        assertTrue(idioms.any { it.idiom == "一举两得" })
    }

    @Test
    fun commandEngine_supportsFyCyGsAndMjSlashCommands() {
        val fy = CommandEngine.evaluateCommand("/fyresilient")
        assertTrue(fy.any { it.text.contains("resilient") && it.text.contains("韧性") })

        val cy = CommandEngine.evaluateCommand("/cy")
        assertTrue(cy.size >= 4)

        val gs = CommandEngine.evaluateCommand("/gs")
        assertTrue(gs.any { it.text.contains("——") })

        val mj = CommandEngine.evaluateCommand("/mj")
        assertTrue(mj.size >= 4)
    }

    @Test
    fun entriesAreNonBlankAndRotationWorks() {
        assertTrue(OfflineStudyKit.EN_DICT.all { it.word.isNotBlank() && it.meaning.isNotBlank() })
        assertTrue(OfflineStudyKit.IDIOMS.all { it.idiom.isNotBlank() && it.meaning.isNotBlank() })
        val p1 = OfflineStudyKit.pickPoems(offset = 0, count = 2)
        val p2 = OfflineStudyKit.pickPoems(offset = 2, count = 2)
        assertEquals(2, p1.size)
        assertTrue(p1.first().text != p2.first().text)
    }
}
