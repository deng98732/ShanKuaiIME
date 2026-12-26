package com.shankuai.ime.core

import org.junit.Assert.assertEquals
import org.junit.Test

class MascotQuotesTest {

    @Test
    fun parseLines_trimsDeduplicatesAndFallsBackWhenBlank() {
        assertEquals(listOf("a", "b"), MascotQuotes.parseLines("  a \n\nb\na\n", listOf("fallback")))
        assertEquals(listOf("fallback"), MascotQuotes.parseLines("   \n\t ", listOf("fallback")))
    }

    @Test
    fun normalizeInterval_allowsConfiguredStepsOnly() {
        assertEquals(5, MascotQuotes.normalizeInterval(5))
        assertEquals(10, MascotQuotes.normalizeInterval(10))
        assertEquals(20, MascotQuotes.normalizeInterval(20))
        assertEquals(0, MascotQuotes.normalizeInterval(0))
        assertEquals(10, MascotQuotes.normalizeInterval(99))
    }

    @Test
    fun pick_cyclesSafelyAcrossMoodLists() {
        val cfg = MascotQuotes.Config(
            joy = listOf("yay1", "yay2"),
            angry = listOf("grr"),
            sad = listOf("sob"),
            funLines = listOf("whee")
        )
        assertEquals("yay1", MascotQuotes.pick(cfg, MascotQuotes.Mood.JOY, 0))
        assertEquals("yay2", MascotQuotes.pick(cfg, MascotQuotes.Mood.JOY, 1))
        assertEquals("yay1", MascotQuotes.pick(cfg, MascotQuotes.Mood.JOY, 2))
        assertEquals("grr", MascotQuotes.pick(cfg, MascotQuotes.Mood.ANGRY, 5))
    }
}
