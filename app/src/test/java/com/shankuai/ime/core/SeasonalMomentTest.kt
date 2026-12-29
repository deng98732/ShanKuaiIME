package com.shankuai.ime.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SeasonalMomentTest {

    @Test
    fun birthdayTakesPriorityOverFixedSeasonalDay() {
        val m = SeasonalMoment.momentFor(month = 12, day = 21, birthdayMmDd = "12-21")
        assertNotNull(m)
        assertTrue(m!!.key.startsWith("birthday-"))
        assertTrue(m.greeting.contains("生日快乐"))
    }

    @Test
    fun returnsKnownSolarTermAndNullOnOrdinaryDay() {
        val winter = SeasonalMoment.momentFor(month = 12, day = 22)
        assertNotNull(winter)
        assertEquals("solar-12-22", winter!!.key)
        assertTrue(winter.greeting.contains("冬至"))

        assertNull(SeasonalMoment.momentFor(month = 4, day = 17))
        assertNull(SeasonalMoment.momentFor(month = 13, day = 1))
    }
}
