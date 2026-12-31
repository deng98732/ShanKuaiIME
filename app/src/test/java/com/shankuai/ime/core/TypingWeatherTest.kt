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
        assertTrue(TypingWeather.keyAlphaForIntensity(TypingWeather.Intensity.SOFT) in 205..225)
        assertTrue(TypingWeather.keyAlphaForIntensity(TypingWeather.Intensity.VIVID) in 175..195)
        assertEquals(255, TypingWeather.barAlphaForIntensity(TypingWeather.Intensity.OFF))
        assertTrue(TypingWeather.barAlphaForIntensity(TypingWeather.Intensity.VIVID) < TypingWeather.keyAlphaForIntensity(TypingWeather.Intensity.VIVID))
        assertTrue(TypingWeather.barAlphaForIntensity(TypingWeather.Intensity.VIVID) < TypingWeather.barAlphaForIntensity(TypingWeather.Intensity.SOFT))
    }

    @Test
    fun seasonFromMonthMapsAllFourSeasons() {
        assertEquals(TypingWeather.Season.WINTER, TypingWeather.Season.fromMonth(12))
        assertEquals(TypingWeather.Season.WINTER, TypingWeather.Season.fromMonth(1))
        assertEquals(TypingWeather.Season.WINTER, TypingWeather.Season.fromMonth(2))
        assertEquals(TypingWeather.Season.SPRING, TypingWeather.Season.fromMonth(3))
        assertEquals(TypingWeather.Season.SPRING, TypingWeather.Season.fromMonth(5))
        assertEquals(TypingWeather.Season.SUMMER, TypingWeather.Season.fromMonth(6))
        assertEquals(TypingWeather.Season.SUMMER, TypingWeather.Season.fromMonth(8))
        assertEquals(TypingWeather.Season.AUTUMN, TypingWeather.Season.fromMonth(9))
        assertEquals(TypingWeather.Season.AUTUMN, TypingWeather.Season.fromMonth(11))
    }

    @Test
    fun glassSimulation_rainLeavesTrailsAndMergesDropsUnderGravity() {
        val sim = TypingWeather.GlassSimulation(Random(7))
        sim.clear()
        // Place one gentle moving drop just above a static smaller bead so they coalesce
        sim.addManualDrop(xNorm = 0.50f, yNorm = 0.20f, radiusDp = 2.5f, moving = true)
        sim.addManualDrop(xNorm = 0.50f, yNorm = 0.212f, radiusDp = 1.6f, moving = false)

        var sawTrails = false
        var sawClearMarks = false
        var maxMergedRadius = 0f
        repeat(100) {
            val out = sim.step(TypingWeather.Mode.CLOUD, TypingWeather.Season.WINTER, TypingWeather.Intensity.VIVID, 0.04f)
            if (out.trails.isNotEmpty()) sawTrails = true
            if (out.clearMarks.isNotEmpty()) sawClearMarks = true
            out.droplets.forEach { if (it.radiusDp > maxMergedRadius) maxMergedRadius = it.radiusDp }
            assertTrue("All droplet coordinates finite", out.droplets.all { it.x.isFinite() && it.y.isFinite() && it.radiusDp > 0f })
            assertTrue("Droplet radius capped at gentle 3.45dp", out.droplets.all { it.radiusDp <= 3.46f })
            assertTrue("Trail count bounded", out.trails.size <= 160)
        }
        assertTrue("Expected sliding raindrop to leave wet trail segments", sawTrails)
        assertTrue("Expected sliding raindrop to emit fog clear marks", sawClearMarks)
        assertTrue("Expected colliding drops to merge into larger radius (> 2.5dp), got $maxMergedRadius", maxMergedRadius > 2.5f)
    }

    @Test
    fun glassSimulation_gustDecaysAndDriftsBeadsInFlowAndStaysBounded() {
        val sim = TypingWeather.GlassSimulation(Random(123))
        sim.seed(TypingWeather.Mode.FLOW, TypingWeather.Season.AUTUMN, TypingWeather.Intensity.SOFT)
        val initialX = sim.currentDroplets().first().x
        sim.pulseGust(1.0f)
        assertTrue(sim.windGust > 0.9f)

        repeat(40) {
            val out = sim.step(TypingWeather.Mode.FLOW, TypingWeather.Season.AUTUMN, TypingWeather.Intensity.SOFT, 0.04f)
            assertTrue(out.droplets.size <= 22)
        }
        assertTrue("Wind gust should decay smoothly", sim.windGust < 0.2f)
        assertTrue("Beads should drift gently sideways under wind gust", sim.currentDroplets().first().x != initialX)
    }

    @Test
    fun bokehSkylineAndWindRibbons_areValidAndBounded() {
        val bokeh = TypingWeather.generateBokehLights(12, seed = 42)
        val skyline = TypingWeather.generateCitySkyline(seed = 2026)
        val ribbons = TypingWeather.generateWindRibbons(10, seed = 7)
        assertEquals(12, bokeh.size)
        assertEquals(10, ribbons.size)
        assertTrue("Expected both far & near skyline buildings", skyline.any { it.farLayer } && skyline.any { !it.farLayer })
        assertTrue("Expected lit apartment windows", skyline.sumOf { it.windows.size } > 10)
        assertTrue(bokeh.all { it.x in 0f..1f && it.y in 0f..1f && it.radiusDp > 0f && it.alpha > 0f })
        assertTrue(ribbons.all { it.lengthNorm > 0f && it.ampDp > 0f && it.speed > 0f })
    }
}
