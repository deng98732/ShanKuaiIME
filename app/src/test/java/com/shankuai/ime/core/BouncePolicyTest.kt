package com.shankuai.ime.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

class BouncePolicyTest {

    @Test
    fun rootContainer_isAlwaysCompletelyStationaryToPreventWhiteSeams() {
        for (amp in listOf(0, 25, 60, 100)) {
            for (step in 0..20) {
                val t = step / 20f
                val legacy = BouncePolicy.sample(t, amp)
                val layered = BouncePolicy.sampleLayered(t, amp).root
                for (f in listOf(legacy, layered)) {
                    assertEquals("root ty must be 0 at amp=$amp t=$t", 0f, f.translationYDp, 0f)
                    assertEquals("root scaleX must be 1 at amp=$amp t=$t", 1f, f.scaleX, 0f)
                    assertEquals("root scaleY must be 1 at amp=$amp t=$t", 1f, f.scaleY, 0f)
                    assertEquals("root alpha must be 1 at amp=$amp t=$t", 1f, f.alpha, 0f)
                }
            }
        }
    }

    @Test
    fun bottomRow_isAlwaysLockedAtRest() {
        for (amp in listOf(0, 40, 80, 100)) {
            for (step in 0..20) {
                val lastRow = BouncePolicy.sampleLayered(step / 20f, amp).rows.last()
                assertEquals(0f, lastRow.translationYDp, 0f)
                assertEquals(1f, lastRow.scaleX, 0f)
                assertEquals(1f, lastRow.scaleY, 0f)
            }
        }
    }

    @Test
    fun upperLayers_haveDecayingJellyMotionAndEndAtRest() {
        val mid = BouncePolicy.sampleLayered(0.16f, 80)
        assertTrue("topBar should bounce vertically", abs(mid.topBar.translationYDp) > 0.5f)
        assertTrue("topBar should keep scaleX=1", mid.topBar.scaleX == 1f)
        assertTrue(
            "row wave should decay from row 0 down to row 2",
            abs(mid.rows[0].translationYDp) > abs(mid.rows[1].translationYDp) &&
                abs(mid.rows[1].translationYDp) > abs(mid.rows[2].translationYDp)
        )

        val end = BouncePolicy.sampleLayered(1f, 80)
        assertEquals(0f, end.topBar.translationYDp, 0.001f)
        assertEquals(1f, end.topBar.scaleY, 0.001f)
        assertEquals(0f, end.mascot.translationYDp, 0.001f)
        assertEquals(1f, end.mascot.scaleX, 0.001f)
        assertEquals(1f, end.mascot.scaleY, 0.001f)
        end.rows.forEach {
            assertEquals(0f, it.translationYDp, 0.001f)
            assertEquals(1f, it.scaleY, 0.001f)
        }
    }

    @Test
    fun zeroAmplitude_disablesAllLayerMotion() {
        val f = BouncePolicy.sampleLayered(0.2f, 0)
        assertEquals(0f, f.topBar.translationYDp, 0f)
        assertEquals(1f, f.topBar.scaleY, 0f)
        assertEquals(0f, f.mascot.translationYDp, 0f)
        assertEquals(1f, f.mascot.scaleY, 0f)
    }

    @Test
    fun clampHelpers_boundOutOfRangeValues() {
        assertEquals(0, BouncePolicy.clampAmplitude(-10))
        assertEquals(100, BouncePolicy.clampAmplitude(180))
        assertEquals(BouncePolicy.MIN_DURATION_MS, BouncePolicy.clampDurationMs(50))
        assertEquals(BouncePolicy.MAX_DURATION_MS, BouncePolicy.clampDurationMs(2000))
    }
}
