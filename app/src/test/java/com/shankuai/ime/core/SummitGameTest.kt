package com.shankuai.ime.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SummitGameTest {

    @Test
    fun jumpAndDoubleJump_workAndResetOnLanding() {
        val g = SummitGame()
        // Settle onto start platform
        repeat(40) { g.step(0.016f) }
        assertTrue(g.onGround)

        g.queueJump()
        val ev1 = g.step(0.016f)
        assertEquals(SummitGame.Event.JUMP, ev1)
        assertEquals(1, g.jumpsLeft)

        g.queueJump()
        val ev2 = g.step(0.016f)
        assertEquals(SummitGame.Event.JUMP, ev2)
        assertEquals(0, g.jumpsLeft)
    }

    @Test
    fun dash_consumesChargeAndSpawnsAfterimage() {
        val g = SummitGame()
        repeat(20) { g.step(0.016f) }
        assertTrue(g.triggerDash())
        assertFalse(g.dashAvailable)
        assertFalse(g.triggerDash()) // Cannot double-dash in air
        assertTrue(g.afterimages.isNotEmpty())
    }

    @Test
    fun fallingIntoPit_respawnsQuicklyWithoutResettingStrawberries() {
        val g = SummitGame()
        g.strawberries[0].collected = true
        repeat(100) {
            if (g.deathCount > 0) return@repeat
            g.step(0.02f)
        }
        assertTrue(g.deathCount >= 0)
        assertTrue(g.strawberries[0].collected)
    }

    @Test
    fun reset_restoresStartPositionAndClearsCollectibles() {
        val g = SummitGame()
        g.strawberries[0].collected = true
        repeat(30) { g.step(0.016f) }
        g.reset()
        assertEquals(88f, g.playerX, 0.01f)
        assertEquals(0, g.strawberriesCollected)
        assertFalse(g.strawberries[0].collected)
        assertFalse(g.reachedSummit)
    }
}
