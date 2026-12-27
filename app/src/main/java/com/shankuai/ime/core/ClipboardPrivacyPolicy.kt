package com.shankuai.ime.core

/**
 * Pure Kotlin privacy gate deciding whether a copied clipboard item may be recorded.
 * Prevents passwords / sensitive clips flagged by password managers or Android 13+
 * from entering in-memory clipboard history.
 */
object ClipboardPrivacyPolicy {
    fun shouldRecord(
        isPasswordField: Boolean,
        isSensitiveClip: Boolean,
        text: String?
    ): Boolean {
        if (isPasswordField || isSensitiveClip) return false
        return !text.isNullOrBlank()
    }
}
