package com.shankuai.ime.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BouncePolicyTest {

    @Test
    fun sample_alwaysLocksScaleXAndAlphaToOneToPreventWhiteBars() {
        for (amp in listOf(0, 25, 60, 100)) {
            for (step in 0..20) {
                val t = step / 20f
                val f = BouncePolicy.sample(t, amp)
                assertEquals("scaleX must remain 1.0f at amp=$amp t=$t", 1f, f.scaleX, 0f)
                assertEquals("alpha must remain 1.0f at amp=$amp t=$t", 1f, f.alpha, 0f)
            }
        }
    }

    @Test
    fun sample_zeroAmplitudeDisablesMotion() {
        val f = BouncePolicy.sample(0.2f, 0)
        assertEquals(0f, f.translationYDp, 0f)
        assertEquals(1f, f.scaleY, 0f)
    }

    @Test
    fun sample_hasVerticalMotionAndEndsAtRest() {
        val start = BouncePolicy.sample(0f, 60)
        val peak = BouncePolicy.sample(0.36f, 60)
        val end = BouncePolicy.sample(1f, 60)

        assertTrue("expected positive start offset", start.translationYDp > 20f)
        assertTrue("expected upward overshoot peak", peak.translationYDp < 0f)
        assertEquals(0f, end.translationYDp, 0.001f)
        assertEquals(1f, end.scaleY, 0.001f)
    }

    @Test
    fun clampHelpers_boundOutOfRangeValues() {
        assertEquals(0, BouncePolicy.clampAmplitude(-10))
        assertEquals(100, BouncePolicy.clampAmplitude(180))
        assertEquals(BouncePolicy.MIN_DURATION_MS, BouncePolicy.clampDurationMs(50))
        assertEquals(BouncePolicy.MAX_DURATION_MS, BouncePolicy.clampDurationMs(2000))
    }
}
