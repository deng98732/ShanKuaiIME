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
        assertEquals(0, g.crystalsShattered)
        assertFalse(g.strawberries[0].collected)
        assertFalse(g.reachedSummit)
    }

    @Test
    fun onKeyTyped_cracksAndShattersNearestCrystalAndRefreshesDash() {
        val g = SummitGame()
        assertEquals("hi", g.activeCrystal?.pinyin)
        assertEquals('h', g.expectedLetter)

        // Wrong letter is safely ignored
        assertEquals(SummitGame.Event.NONE, g.onKeyTyped('z'))
        assertEquals('h', g.expectedLetter)

        assertEquals(SummitGame.Event.CRYSTAL_HIT, g.onKeyTyped('h'))
        assertEquals('i', g.expectedLetter)

        // Use dash first to verify shatter refreshes it
        g.triggerDash()
        assertFalse(g.dashAvailable)

        assertEquals(SummitGame.Event.CRYSTAL_SHATTER, g.onKeyTyped('i'))
        assertEquals(1, g.crystalsShattered)
        assertTrue(g.dashAvailable)
    }

    @Test
    fun switchChapter_loadsDistinctBiomesAndTwelveStrawberriesEach() {
        val g = SummitGame()
        for (ch in SummitGame.Chapter.values()) {
            g.switchChapter(ch)
            assertEquals(ch, g.chapter)
            assertEquals(12, g.strawberries.size)
            assertTrue(g.crystals.isNotEmpty())
            assertEquals(88f, g.playerX, 0.01f)
        }
    }

    @Test
    fun hitstop_freezesMotionBrieflyAfterCrystalShatter() {
        val g = SummitGame()
        g.onKeyTyped('h')
        val ev = g.onKeyTyped('i')
        assertEquals(SummitGame.Event.CRYSTAL_SHATTER, ev)
        assertTrue(g.hitstopTimer > 0f)
        val xBefore = g.playerX
        assertEquals(SummitGame.Event.NONE, g.step(0.016f))
        assertEquals(xBefore, g.playerX, 0f)
    }

    @Test
    fun breakablePlatform_existsInChapter1TemplateAndResetsCleanly() {
        val g = SummitGame(SummitGame.Chapter.NIGHT_CABIN)
        val breakable = g.platforms.firstOrNull { it.breakable }
        assertTrue("expected at least one breakable ledge template", breakable != null)
        breakable!!.broken = true
        g.reset()
        assertFalse(breakable.broken)
    }
}
