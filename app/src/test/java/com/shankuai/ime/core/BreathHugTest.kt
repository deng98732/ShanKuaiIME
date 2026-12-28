package com.shankuai.ime.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BreathHugTest {

    @Test
    fun sample_transitionsThroughInhaleHoldExhaleAndCompletes() {
        val s1 = BreathHug.sample(1_000L)
        assertEquals(BreathHug.Phase.INHALE, s1.phase)
        assertEquals(1, s1.round)
        assertFalse(s1.isComplete)

        val s2 = BreathHug.sample(4_500L)
        assertEquals(BreathHug.Phase.HOLD, s2.phase)
        assertEquals(1, s2.round)

        val s3 = BreathHug.sample(7_500L)
        assertEquals(BreathHug.Phase.EXHALE, s3.phase)
        assertTrue(s3.scale < s2.scale)

        val r2 = BreathHug.sample(11_000L)
        assertEquals(2, r2.round)

        val done = BreathHug.sample(BreathHug.TOTAL_MS)
        assertTrue(done.isComplete)
        assertEquals(3, done.round)
        assertEquals(1f, done.scale, 0.001f)
    }

    @Test
    fun pickQuote_rotatesSafelyWithoutBlankLines() {
        assertTrue(BreathHug.COMFORT_QUOTES.all { it.isNotBlank() })
        assertEquals(BreathHug.COMFORT_QUOTES[0], BreathHug.pickQuote(0))
        assertEquals(BreathHug.COMFORT_QUOTES[1], BreathHug.pickQuote(1))
        assertEquals(BreathHug.COMFORT_QUOTES[0], BreathHug.pickQuote(BreathHug.COMFORT_QUOTES.size))
    }
}
