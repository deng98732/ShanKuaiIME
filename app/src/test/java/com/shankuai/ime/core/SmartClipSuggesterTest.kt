package com.shankuai.ime.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class SmartClipSuggesterTest {

    @Test
    fun detectsOtpCalcPhoneMaskAndWordBomb() {
        val otp = SmartClipSuggester.suggest("【山快】您的验证码是 482913，5 分钟内有效", 1000L, 5000L)
        assertNotNull(otp)
        assertEquals(SmartClipSuggester.Kind.OTP, otp!!.kind)
        assertEquals("482913", otp.payload)

        val calc = SmartClipSuggester.suggest("199*0.85+12", 1000L, 5000L)
        assertNotNull(calc)
        assertEquals(SmartClipSuggester.Kind.CALC, calc!!.kind)
        assertEquals("181.15", calc.payload)

        val phone = SmartClipSuggester.suggest("13855661234", 1000L, 5000L)
        assertNotNull(phone)
        assertEquals(SmartClipSuggester.Kind.PHONE_MASK, phone!!.kind)
        assertEquals("138****1234", phone.payload)

        val addr = SmartClipSuggester.suggest("北京市朝阳区三里屯18号楼2单元601张三", 1000L, 5000L)
        assertNotNull(addr)
        assertEquals(SmartClipSuggester.Kind.WORD_BOMB, addr!!.kind)

        val parcel = SmartClipSuggester.suggest("sf1409827361", 1000L, 5000L)
        assertNotNull(parcel)
        assertEquals(SmartClipSuggester.Kind.PARCEL, parcel!!.kind)
        assertEquals("SF1409827361", parcel.payload)

        val date = SmartClipSuggester.suggest("2026-12-30", 1000L, 5000L)
        assertNotNull(date)
        assertEquals(SmartClipSuggester.Kind.DATE, date!!.kind)
        assertEquals("12月30日（周三）", date.payload)

        // Invalid calendar date must safely return null
        assertNull(SmartClipSuggester.suggest("2026-02-31", 1000L, 5000L))
    }

    @Test
    fun respectsPrivacyExpiryAndDismissal() {
        assertNull(
            SmartClipSuggester.suggest(
                "验证码 482913",
                capturedAtMs = 1000L,
                nowMs = 5000L,
                isPasswordField = true
            )
        )
        assertNull(
            SmartClipSuggester.suggest(
                "验证码 482913",
                capturedAtMs = 1000L,
                nowMs = 5000L,
                isSensitiveClip = true
            )
        )
        assertNull(
            SmartClipSuggester.suggest(
                "验证码 482913",
                capturedAtMs = 1000L,
                nowMs = 1000L + SmartClipSuggester.MAX_AGE_MS + 1L
            )
        )
        assertNull(
            SmartClipSuggester.suggest(
                "验证码 482913",
                capturedAtMs = 1000L,
                nowMs = 5000L,
                dismissedText = "验证码 482913"
            )
        )
    }
}
