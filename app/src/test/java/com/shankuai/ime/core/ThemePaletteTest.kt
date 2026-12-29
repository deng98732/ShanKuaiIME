package com.shankuai.ime.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemePaletteTest {

    @Test
    fun allPalettesMeetContrastAndDarkBubbleGlareInvariants() {
        val failures = ThemePalette.ALL.flatMap { ThemePalette.audit(it) }
        assertTrue(
            "Theme palette contrast/glare violations:\n${failures.joinToString("\n")}",
            failures.isEmpty()
        )
    }

    @Test
    fun ambientSlotsMapFull24HourDayCleanly() {
        assertEquals(ThemePalette.AmbientSlot.MORNING, ThemePalette.ambientSlotForHour(7))
        assertEquals(ThemePalette.AmbientSlot.NOON, ThemePalette.ambientSlotForHour(12))
        assertEquals(ThemePalette.AmbientSlot.DUSK, ThemePalette.ambientSlotForHour(18))
        assertEquals(ThemePalette.AmbientSlot.NIGHT, ThemePalette.ambientSlotForHour(23))
        assertEquals(ThemePalette.AmbientSlot.NIGHT, ThemePalette.ambientSlotForHour(2))
        assertEquals(ThemePalette.AMBIENT_NIGHT, ThemePalette.ambientForHour(-1))
        assertEquals(ThemePalette.AMBIENT_MORNING, ThemePalette.ambientForHour(30))
        assertTrue(ThemePalette.AMBIENT_NIGHT.isDark)
        assertTrue(!ThemePalette.AMBIENT_MORNING.isDark)
    }

    @Test
    fun auditCatchesHistoricalV240DarkBubbleAndLowContrastRegressions() {
        val v240Dark = ThemePalette.DARK.copy(
            name = "v240-dark-regression",
            barBg = 0xFF1C202B.toInt(),
            accent = 0xFF3B82F6.toInt(),
            accentText = 0xFFFFFFFF.toInt(),
            accentSoftBg = 0xFF1E3A8A.toInt(),
            bubbleBg = 0xFFFFFDF9.toInt(),
            bubbleText = 0xFF9A3412.toInt()
        )
        val failures = ThemePalette.audit(v240Dark)
        assertTrue("Expected accent/accentSoftBg failure", failures.any { it.contains("accent/accentSoftBg") })
        assertTrue("Expected accentText/accent failure", failures.any { it.contains("accentText/accent") })
        assertTrue("Expected bubble glare failure", failures.any { it.contains("bubbleBg/barBg glare") })
    }
}
