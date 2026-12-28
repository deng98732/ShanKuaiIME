package com.shankuai.ime.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CareReminderTest {

    @Test
    fun normalizeAndMatchBirthday_handlesValidAndInvalidInputs() {
        assertEquals("05-20", CareReminder.normalizeBirthday("5-20"))
        assertEquals("02-29", CareReminder.normalizeBirthday("2-29"))
        assertEquals("12-28", CareReminder.normalizeBirthday(" 12-28 "))
        assertEquals("", CareReminder.normalizeBirthday("02-30"))
        assertEquals("", CareReminder.normalizeBirthday("02-31"))
        assertEquals("", CareReminder.normalizeBirthday("04-31"))
        assertEquals("", CareReminder.normalizeBirthday("06-31"))
        assertEquals("", CareReminder.normalizeBirthday("09-31"))
        assertEquals("", CareReminder.normalizeBirthday("11-31"))
        assertEquals("", CareReminder.normalizeBirthday("00-10"))
        assertEquals("", CareReminder.normalizeBirthday("01-00"))
        assertEquals("", CareReminder.normalizeBirthday("13-40"))
        assertEquals("", CareReminder.normalizeBirthday("abc"))
        assertTrue(CareReminder.isBirthdayToday("12-28", 12, 28))
        assertFalse(CareReminder.isBirthdayToday("12-28", 12, 27))
    }

    @Test
    fun pick_respectsPriorityAndDeduplication() {
        val bday = CareReminder.pick(
            dayKey = "2026-12-28",
            hourOfDay = 2,
            month = 12,
            day = 28,
            activeTypingMinutes = 50,
            birthdayMmDd = "12-28",
            shownKeys = emptySet()
        )
        assertNotNull(bday)
        assertEquals(CareReminder.Kind.BIRTHDAY, bday!!.kind)

        // After birthday shown, late-night reminder surfaces next
        val night = CareReminder.pick(
            dayKey = "2026-12-28",
            hourOfDay = 2,
            month = 12,
            day = 28,
            activeTypingMinutes = 50,
            birthdayMmDd = "12-28",
            shownKeys = setOf(bday.key)
        )
        assertNotNull(night)
        assertEquals(CareReminder.Kind.LATE_NIGHT, night!!.kind)

        // After night shown, water break surfaces
        val water = CareReminder.pick(
            dayKey = "2026-12-28",
            hourOfDay = 2,
            month = 12,
            day = 28,
            activeTypingMinutes = 50,
            birthdayMmDd = "12-28",
            shownKeys = setOf(bday.key, night.key)
        )
        assertNotNull(water)
        assertEquals(CareReminder.Kind.WATER_BREAK, water!!.kind)

        // All shown -> null (zero spam)
        val none = CareReminder.pick(
            dayKey = "2026-12-28",
            hourOfDay = 2,
            month = 12,
            day = 28,
            activeTypingMinutes = 50,
            birthdayMmDd = "12-28",
            shownKeys = setOf(bday.key, night.key, water.key)
        )
        assertNull(none)
    }
}
