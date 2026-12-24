package com.shankuai.ime.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SpaceCursorPolicyTest {

    @Test
    fun onMove_ignoresSmallTapJitterBelowThreshold() {
        val p = SpaceCursorPolicy(dragThresholdDp = 12f, stepDp = 14f)
        val steps = p.onMove(totalDeltaX = 10f, incrementalDeltaX = 10f, density = 3f)
        assertEquals(0, steps)
        assertFalse(p.isDragging)
    }

    @Test
    fun onMove_emitsSmoothLeftAndRightSteps() {
        val p = SpaceCursorPolicy(dragThresholdDp = 12f, stepDp = 14f)
        // density = 2 -> threshold = 24px, step = 28px
        val s1 = p.onMove(totalDeltaX = 30f, incrementalDeltaX = 30f, density = 2f)
        assertTrue(p.isDragging)
        assertEquals(1, s1) // 2px remainder

        val s2 = p.onMove(totalDeltaX = 58f, incrementalDeltaX = 28f, density = 2f)
        assertEquals(1, s2) // 2px remainder

        val s3 = p.onMove(totalDeltaX = 2f, incrementalDeltaX = -56f, density = 2f)
        assertEquals(-1, s3) // (2 - 56) / 28 = -1, remainder -26

        p.reset()
        assertFalse(p.isDragging)
    }
}
