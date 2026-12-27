package com.shankuai.ime.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class TypingWeatherTest {

    @Test
    fun resolveMode_transitionsAcrossIdleNightFlowAndCloud() {
        val ctrl = TypingWeather.Controller()
        assertEquals(TypingWeather.Mode.SNOW, ctrl.resolveMode(1000L, hourOfDay = 14))
        assertEquals(TypingWeather.Mode.NIGHT_LAMP, ctrl.resolveMode(1000L, hourOfDay = 2))

        // Rapid typing triggers FLOW
        repeat(10) { i -> ctrl.recordType(2000L + i * 200L) }
        assertEquals(TypingWeather.Mode.FLOW, ctrl.resolveMode(4000L, hourOfDay = 14))

        // 3 quick backspaces switch to CLOUD
        ctrl.recordBackspace(4100L)
        ctrl.recordBackspace(4200L)
        ctrl.recordBackspace(4300L)
        assertEquals(TypingWeather.Mode.CLOUD, ctrl.resolveMode(4400L, hourOfDay = 14))

        // Decay back to idle after window passes
        assertEquals(TypingWeather.Mode.SNOW, ctrl.resolveMode(20_000L, hourOfDay = 14))
    }

    @Test
    fun simulation_500TicksStayBoundedAndFinite() {
        val rng = Random(99)
        var list = emptyList<TypingWeather.Particle>()
        val modes = TypingWeather.Mode.values()
        repeat(500) {
            val m = modes[rng.nextInt(modes.size)]
            list = list + TypingWeather.spawnParticle(m, rng.nextFloat())
            list = TypingWeather.stepParticles(list, dtSec = 0.033f, maxParticles = 24)
            assertTrue("Particle count exceeded cap", list.size <= 24)
            assertTrue(list.all { it.x.isFinite() && it.y.isFinite() && it.life in 0f..1f })
        }
    }
}
