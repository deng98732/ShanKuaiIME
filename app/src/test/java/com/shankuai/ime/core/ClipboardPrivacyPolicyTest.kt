package com.shankuai.ime.core

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ClipboardPrivacyPolicyTest {

    @Test
    fun skipsPasswordFieldAndSensitiveClips() {
        assertFalse(ClipboardPrivacyPolicy.shouldRecord(isPasswordField = true, isSensitiveClip = false, text = "abc"))
        assertFalse(ClipboardPrivacyPolicy.shouldRecord(isPasswordField = false, isSensitiveClip = true, text = "s3cr3t!"))
        assertFalse(ClipboardPrivacyPolicy.shouldRecord(isPasswordField = false, isSensitiveClip = false, text = null))
        assertFalse(ClipboardPrivacyPolicy.shouldRecord(isPasswordField = false, isSensitiveClip = false, text = "   "))
    }

    @Test
    fun allowsNormalNonBlankText() {
        assertTrue(ClipboardPrivacyPolicy.shouldRecord(isPasswordField = false, isSensitiveClip = false, text = "hello world"))
        assertTrue(ClipboardPrivacyPolicy.shouldRecord(isPasswordField = false, isSensitiveClip = false, text = "验证码 482913"))
    }
}
