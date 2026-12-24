package com.shankuai.ime.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class QuickPhrasesTest {

    @Test
    fun parse_fallsBackToDefaultsWhenEmpty() {
        assertEquals(QuickPhrases.DEFAULTS, QuickPhrases.parse(null))
        assertEquals(QuickPhrases.DEFAULTS, QuickPhrases.parse(""))
        assertEquals(QuickPhrases.DEFAULTS, QuickPhrases.parse("  \n  \n"))
    }

    @Test
    fun parse_trimsDeduplicatesAndPreservesOrder() {
        val raw = "  hello@example.com \n好的\n\nhello@example.com\n北京市朝阳区  "
        assertEquals(
            listOf("hello@example.com", "好的", "北京市朝阳区"),
            QuickPhrases.parse(raw)
        )
    }

    @Test
    fun serialize_roundTripsWithParse() {
        val list = listOf("短语一", "短语二", "user@test.com")
        val serialized = QuickPhrases.serialize(list)
        assertTrue(serialized.contains("\n"))
        assertEquals(list, QuickPhrases.parse(serialized))
    }

    @Test
    fun triggerCode_parsesMatchesAndSerializes() {
        val raw = "yx=hello@example.com\ndz=北京市朝阳区\n普通短语\nYX=work@example.com"
        val entries = QuickPhrases.parseEntries(raw)
        assertEquals(4, entries.size)
        assertEquals("yx", entries[0].code)
        assertEquals("hello@example.com", entries[0].text)
        assertEquals(null, entries[2].code)

        val matched = QuickPhrases.matchByCode(raw, "yx")
        assertEquals(listOf("hello@example.com", "work@example.com"), matched)

        val roundTrip = QuickPhrases.serializeEntries(entries)
        assertEquals(matched, QuickPhrases.matchByCode(roundTrip, "yx"))
    }
}
