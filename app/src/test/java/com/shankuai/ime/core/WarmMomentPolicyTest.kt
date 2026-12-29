package com.shankuai.ime.core

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WarmMomentPolicyTest {

    @Test
    fun offersTeaOnLateNightRapidBackspacesWithCooldown() {
        assertTrue(
            WarmMomentPolicy.shouldOfferTeaForBackspaces(
                hourOfDay = 23,
                consecutiveBackspaces = 6,
                nowMs = 10_000L,
                lastOfferedAtMs = 0L
            )
        )
        // Cooldown blocks repeat nag
        assertFalse(
            WarmMomentPolicy.shouldOfferTeaForBackspaces(
                hourOfDay = 23,
                consecutiveBackspaces = 8,
                nowMs = 10_000L + 60_000L,
                lastOfferedAtMs = 10_000L
            )
        )
        // Allowed again after cooldown
        assertTrue(
            WarmMomentPolicy.shouldOfferTeaForBackspaces(
                hourOfDay = 2,
                consecutiveBackspaces = 7,
                nowMs = 10_000L + WarmMomentPolicy.COOLDOWN_MS,
                lastOfferedAtMs = 10_000L
            )
        )
        // Never in password field or daytime
        assertFalse(
            WarmMomentPolicy.shouldOfferTeaForBackspaces(
                hourOfDay = 23,
                consecutiveBackspaces = 8,
                nowMs = 10_000L,
                lastOfferedAtMs = 0L,
                isPasswordField = true
            )
        )
        assertFalse(
            WarmMomentPolicy.shouldOfferTeaForBackspaces(
                hourOfDay = 14,
                consecutiveBackspaces = 8,
                nowMs = 10_000L,
                lastOfferedAtMs = 0L
            )
        )
    }

    @Test
    fun offersTeaForHeatedPhraseOnlyOutsidePasswordFields() {
        assertTrue(
            WarmMomentPolicy.shouldOfferTeaForPhrase("烦死了", nowMs = 5_000L, lastOfferedAtMs = 0L)
        )
        assertFalse(
            WarmMomentPolicy.shouldOfferTeaForPhrase("烦死了", nowMs = 5_000L, lastOfferedAtMs = 0L, isPasswordField = true)
        )
        assertFalse(
            WarmMomentPolicy.shouldOfferTeaForPhrase("明天见", nowMs = 5_000L, lastOfferedAtMs = 0L)
        )
    }
}
