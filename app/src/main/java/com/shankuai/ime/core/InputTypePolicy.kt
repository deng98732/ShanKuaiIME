package com.shankuai.ime.core

/**
 * Pure Kotlin policy helper for classifying Android EditorInfo flags
 * (inputType and imeOptions) without importing android.view.inputmethod.EditorInfo.
 * Constants match Android SDK EditorInfo values verbatim.
 */
object InputTypePolicy {
    // EditorInfo constants
    const val TYPE_MASK_CLASS = 0x0000000f
    const val TYPE_MASK_VARIATION = 0x00000ff0

    const val TYPE_CLASS_TEXT = 0x00000001
    const val TYPE_CLASS_NUMBER = 0x00000002
    const val TYPE_CLASS_PHONE = 0x00000003
    const val TYPE_CLASS_DATETIME = 0x00000004

    const val TYPE_TEXT_VARIATION_URI = 0x00000010
    const val TYPE_TEXT_VARIATION_EMAIL_ADDRESS = 0x00000020
    const val TYPE_TEXT_VARIATION_PASSWORD = 0x00000080
    const val TYPE_TEXT_VARIATION_VISIBLE_PASSWORD = 0x00000090
    const val TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS = 0x000000d0
    const val TYPE_TEXT_VARIATION_WEB_PASSWORD = 0x000000e0
    const val TYPE_NUMBER_VARIATION_PASSWORD = 0x00000010

    const val IME_MASK_ACTION = 0x000000ff
    const val IME_ACTION_NONE = 0x00000001
    const val IME_ACTION_GO = 0x00000002
    const val IME_ACTION_SEARCH = 0x00000003
    const val IME_ACTION_SEND = 0x00000004
    const val IME_ACTION_NEXT = 0x00000005
    const val IME_ACTION_DONE = 0x00000006
    const val IME_ACTION_UNSPECIFIED = 0x00000000
    const val IME_FLAG_NO_ENTER_ACTION = 0x40000000

    data class Spec(
        val isPassword: Boolean,
        val preferEnglish: Boolean,
        val preferSymbols: Boolean,
        val enterLabel: String,
        val imeAction: Int,
        val hasEnterAction: Boolean
    )

    fun analyze(inputType: Int, imeOptions: Int): Spec {
        val klass = inputType and TYPE_MASK_CLASS
        val variation = inputType and TYPE_MASK_VARIATION

        val isPassword = when (klass) {
            TYPE_CLASS_TEXT -> variation == TYPE_TEXT_VARIATION_PASSWORD ||
                variation == TYPE_TEXT_VARIATION_VISIBLE_PASSWORD ||
                variation == TYPE_TEXT_VARIATION_WEB_PASSWORD
            TYPE_CLASS_NUMBER -> variation == TYPE_NUMBER_VARIATION_PASSWORD
            else -> false
        }

        val preferEnglish = isPassword || (klass == TYPE_CLASS_TEXT && (
            variation == TYPE_TEXT_VARIATION_URI ||
                variation == TYPE_TEXT_VARIATION_EMAIL_ADDRESS ||
                variation == TYPE_TEXT_VARIATION_WEB_EMAIL_ADDRESS
            ))

        val preferSymbols = klass == TYPE_CLASS_NUMBER || klass == TYPE_CLASS_PHONE || klass == TYPE_CLASS_DATETIME

        val action = imeOptions and IME_MASK_ACTION
        val noEnterAction = (imeOptions and IME_FLAG_NO_ENTER_ACTION) != 0
        val hasEnterAction = !noEnterAction && action != IME_ACTION_NONE && action != IME_ACTION_UNSPECIFIED

        val enterLabel = if (!hasEnterAction) {
            "换行"
        } else {
            when (action) {
                IME_ACTION_SEARCH -> "搜索"
                IME_ACTION_SEND -> "发送"
                IME_ACTION_GO -> "前往"
                IME_ACTION_NEXT -> "下项"
                IME_ACTION_DONE -> "完成"
                else -> "换行"
            }
        }

        return Spec(
            isPassword = isPassword,
            preferEnglish = preferEnglish,
            preferSymbols = preferSymbols,
            enterLabel = enterLabel,
            imeAction = action,
            hasEnterAction = hasEnterAction
        )
    }
}
