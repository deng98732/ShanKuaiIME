package com.shankuai.ime.core

/**
 * Pure Kotlin analyzer for the proactive Smart Clipboard Bubble ("剪贴板秒懂气泡").
 * Detects OTP codes, arithmetic expressions, mobile numbers (for safe masking),
 * and long address/message texts (one-tap jump into Word-Tile Bomb).
 */
object SmartClipSuggester {

    const val MAX_AGE_MS = 60_000L

    enum class Kind(val actionLabel: String) {
        OTP("填入"),
        CALC("填入结果"),
        PHONE_MASK("脱敏填入"),
        PARCEL("仅提单号"),
        DATE("转星期"),
        WORD_BOMB("去拆词")
    }

    data class Suggestion(
        val kind: Kind,
        val badgeText: String,
        val payload: String,
        val sourceText: String
    )

    private val OTP_KEYWORD_RE = Regex("(验证码|校验码|动态码|确认码|提取码|取件码|otp|code)", RegexOption.IGNORE_CASE)
    private val OTP_DIGITS_RE = Regex("(?<!\\d)(\\d{4,8})(?!\\d)")
    private val PHONE_EXACT_RE = Regex("^1[3-9]\\d{9}$")
    private val PARCEL_RE = Regex("^(SF|YT|JD|ZTO|YD|ST|EMS|JT)[0-9A-Z]{9,16}$", RegexOption.IGNORE_CASE)
    private val DATE_ISO_RE = Regex("^(\\d{4})[-/](\\d{1,2})[-/](\\d{1,2})$")
    private val ARITH_SAFE_RE = Regex("^[\\d\\s+\\-*/×÷().%]+$")
    private val HAS_OPERATOR_RE = Regex("[+\\-*/×÷%]")
    private val ADDRESS_HINT_RE = Regex("(省|市|区|县|镇|路|街|号楼|单元|室|快递|收货|地址)")

    fun suggest(
        rawText: String?,
        capturedAtMs: Long,
        nowMs: Long,
        isPasswordField: Boolean = false,
        isSensitiveClip: Boolean = false,
        dismissedText: String? = null
    ): Suggestion? {
        if (!ClipboardPrivacyPolicy.shouldRecord(isPasswordField, isSensitiveClip, rawText)) return null
        val text = rawText!!.trim()
        if (text == dismissedText) return null
        if (capturedAtMs <= 0L || nowMs < capturedAtMs || nowMs - capturedAtMs > MAX_AGE_MS) return null

        // 1. Verification / OTP code near keyword
        if (text.length <= 160 && OTP_KEYWORD_RE.containsMatchIn(text)) {
            val codeMatch = OTP_DIGITS_RE.find(text)
            if (codeMatch != null) {
                val code = codeMatch.groupValues[1]
                return Suggestion(
                    kind = Kind.OTP,
                    badgeText = "验证码 $code",
                    payload = code,
                    sourceText = text
                )
            }
        }

        // 2. Exact China mobile number -> offer safe masked version
        val compact = text.replace(Regex("[\\s-]"), "")
        if (PHONE_EXACT_RE.matches(compact)) {
            val masked = compact.take(3) + "****" + compact.takeLast(4)
            return Suggestion(
                kind = Kind.PHONE_MASK,
                badgeText = "脱敏 $masked",
                payload = masked,
                sourceText = text
            )
        }

        // 2b. Express tracking number -> extract clean tracking code
        val compactUpper = compact.uppercase()
        if (PARCEL_RE.matches(compactUpper)) {
            return Suggestion(
                kind = Kind.PARCEL,
                badgeText = "快递 $compactUpper",
                payload = compactUpper,
                sourceText = text
            )
        }

        // 2c. ISO date (YYYY-MM-DD / YYYY/MM/DD) -> friendly Chinese date with weekday
        val dateMatch = DATE_ISO_RE.matchEntire(text)
        if (dateMatch != null) {
            val formatted = formatFriendlyDate(
                dateMatch.groupValues[1].toIntOrNull() ?: 0,
                dateMatch.groupValues[2].toIntOrNull() ?: 0,
                dateMatch.groupValues[3].toIntOrNull() ?: 0
            )
            return if (formatted != null) {
                Suggestion(
                    kind = Kind.DATE,
                    badgeText = formatted,
                    payload = formatted,
                    sourceText = text
                )
            } else {
                // Never fall through to arithmetic subtraction for an invalid calendar date
                null
            }
        }

        // 3. Pure arithmetic expression -> instant result
        if (text.length in 3..48 && ARITH_SAFE_RE.matches(text) && HAS_OPERATOR_RE.containsMatchIn(text)) {
            val value = CommandEngine.evalArithmetic(text)
            if (value != null && value.isFinite()) {
                val formatted = formatNumber(value)
                if (formatted != text.trim()) {
                    return Suggestion(
                        kind = Kind.CALC,
                        badgeText = "= $formatted",
                        payload = formatted,
                        sourceText = text
                    )
                }
            }
        }

        // 4. Long address / multi-clause text -> jump straight into Word-Tile Bomb
        if (text.length in 16..400 && (ADDRESS_HINT_RE.containsMatchIn(text) || text.count { it == ' ' || it == '，' || it == ',' } >= 2)) {
            return Suggestion(
                kind = Kind.WORD_BOMB,
                badgeText = "检测到长文本/地址",
                payload = text,
                sourceText = text
            )
        }

        return null
    }

    private fun formatFriendlyDate(year: Int, month: Int, day: Int): String? {
        if (year !in 1900..2200 || month !in 1..12 || day !in 1..31) return null
        val cal = java.util.Calendar.getInstance().apply {
            isLenient = false
            set(year, month - 1, day, 12, 0, 0)
        }
        return try {
            val dow = cal.get(java.util.Calendar.DAY_OF_WEEK)
            val weekName = when (dow) {
                java.util.Calendar.MONDAY -> "周一"
                java.util.Calendar.TUESDAY -> "周二"
                java.util.Calendar.WEDNESDAY -> "周三"
                java.util.Calendar.THURSDAY -> "周四"
                java.util.Calendar.FRIDAY -> "周五"
                java.util.Calendar.SATURDAY -> "周六"
                java.util.Calendar.SUNDAY -> "周日"
                else -> ""
            }
            "${month}月${day}日（${weekName}）"
        } catch (_: IllegalArgumentException) {
            null
        }
    }

    private fun formatNumber(value: Double): String {
        val clean = if (kotlin.math.abs(value) < 1e-12) 0.0 else value
        val asLong = clean.toLong()
        return if (clean == asLong.toDouble() && kotlin.math.abs(clean) < 1e15) {
            asLong.toString()
        } else {
            val s = "%.4f".format(java.util.Locale.US, clean).trimEnd('0').trimEnd('.')
            s.ifEmpty { "0" }
        }
    }
}
