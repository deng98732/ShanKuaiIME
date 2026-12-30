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
            list = TypingWeather.stepParticles(list, dtSec = 0.033f, maxParticles = 36)
            assertTrue("Particle count exceeded cap", list.size <= 36)
            assertTrue(list.all { it.x.isFinite() && it.y.isFinite() && it.life in 0f..1f && it.depth > 0f })
        }
    }

    @Test
    fun rainSpansFullWidthAndIntensityMapsKeyAlpha() {
        val samples = (0..10).map { TypingWeather.spawnParticle(TypingWeather.Mode.CLOUD, it / 10f).x }
        assertTrue("Expected rain across left & right sides", samples.minOrNull()!! < 0.1f && samples.maxOrNull()!! > 0.9f)
        assertEquals(255, TypingWeather.keyAlphaForIntensity(TypingWeather.Intensity.OFF))
        assertTrue(TypingWeather.keyAlphaForIntensity(TypingWeather.Intensity.SOFT) in 200..235)
        assertTrue(TypingWeather.keyAlphaForIntensity(TypingWeather.Intensity.VIVID) in 180..210)
    }
}
