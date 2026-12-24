package com.shankuai.ime.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class InputTypePolicyTest {

    @Test
    fun passwordFields_areDetectedAndPreferEnglish() {
        val textPwd = InputTypePolicy.analyze(
            InputTypePolicy.TYPE_CLASS_TEXT or InputTypePolicy.TYPE_TEXT_VARIATION_PASSWORD,
            InputTypePolicy.IME_ACTION_DONE
        )
        assertTrue(textPwd.isPassword)
        assertTrue(textPwd.preferEnglish)
        assertEquals("完成", textPwd.enterLabel)

        val visiblePwd = InputTypePolicy.analyze(
            InputTypePolicy.TYPE_CLASS_TEXT or InputTypePolicy.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD,
            0
        )
        assertTrue(visiblePwd.isPassword)
        assertTrue(visiblePwd.preferEnglish)

        val webPwd = InputTypePolicy.analyze(
            InputTypePolicy.TYPE_CLASS_TEXT or InputTypePolicy.TYPE_TEXT_VARIATION_WEB_PASSWORD,
            0
        )
        assertTrue(webPwd.isPassword)

        val numPwd = InputTypePolicy.analyze(
            InputTypePolicy.TYPE_CLASS_NUMBER or InputTypePolicy.TYPE_NUMBER_VARIATION_PASSWORD,
            0
        )
        assertTrue(numPwd.isPassword)
        assertTrue(numPwd.preferEnglish)
    }

    @Test
    fun emailAndUri_preferEnglishButNotPassword() {
        val email = InputTypePolicy.analyze(
            InputTypePolicy.TYPE_CLASS_TEXT or InputTypePolicy.TYPE_TEXT_VARIATION_EMAIL_ADDRESS,
            InputTypePolicy.IME_ACTION_NEXT
        )
        assertFalse(email.isPassword)
        assertTrue(email.preferEnglish)
        assertEquals("下项", email.enterLabel)

        val uri = InputTypePolicy.analyze(
            InputTypePolicy.TYPE_CLASS_TEXT or InputTypePolicy.TYPE_TEXT_VARIATION_URI,
            InputTypePolicy.IME_ACTION_GO
        )
        assertFalse(uri.isPassword)
        assertTrue(uri.preferEnglish)
        assertEquals("前往", uri.enterLabel)
    }

    @Test
    fun numberAndPhone_preferSymbolsPanel() {
        val num = InputTypePolicy.analyze(InputTypePolicy.TYPE_CLASS_NUMBER, 0)
        assertTrue(num.preferSymbols)
        assertFalse(num.isPassword)

        val phone = InputTypePolicy.analyze(InputTypePolicy.TYPE_CLASS_PHONE, 0)
        assertTrue(phone.preferSymbols)
    }

    @Test
    fun noEnterActionFlag_forcesNewlineLabel() {
        val spec = InputTypePolicy.analyze(
            InputTypePolicy.TYPE_CLASS_TEXT,
            InputTypePolicy.IME_ACTION_SEND or InputTypePolicy.IME_FLAG_NO_ENTER_ACTION
        )
        assertFalse(spec.hasEnterAction)
        assertEquals("换行", spec.enterLabel)
    }
}
