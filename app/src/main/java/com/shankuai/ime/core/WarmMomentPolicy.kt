package com.shankuai.ime.core

/**
 * Pure Kotlin policy for the non-blocking late-night / heated-moment "cup of tea" nudge.
 * Never blocks sending, never lectures, and enforces a calm cooldown so it feels like
 * a thoughtful friend rather than a nag.
 */
object WarmMomentPolicy {

    const val COOLDOWN_MS = 30 * 60_000L

    private val HEATED_TRIGGERS = setOf("滚", "闭嘴", "烦死了", "气死我了", "讨厌死了", "受够了")

    fun shouldOfferTeaForBackspaces(
        hourOfDay: Int,
        consecutiveBackspaces: Int,
        nowMs: Long,
        lastOfferedAtMs: Long,
        isPasswordField: Boolean = false
    ): Boolean {
        if (isPasswordField) return false
        val isLateNight = hourOfDay >= 23 || hourOfDay < 5
        if (!isLateNight || consecutiveBackspaces < 6) return false
        return cooldownReady(nowMs, lastOfferedAtMs)
    }

    fun shouldOfferTeaForPhrase(
        phrase: String?,
        nowMs: Long,
        lastOfferedAtMs: Long,
        isPasswordField: Boolean = false
    ): Boolean {
        if (isPasswordField) return false
        val text = phrase?.trim().orEmpty()
        if (text.isEmpty() || text !in HEATED_TRIGGERS) return false
        return cooldownReady(nowMs, lastOfferedAtMs)
    }

    fun teaMessage(isLateNight: Boolean): String = if (isLateNight) {
        "🍵 夜深了，喝口温水缓两秒再发也不迟"
    } else {
        "🍵 先深呼吸一下，缓两秒再发吗？"
    }

    private fun cooldownReady(nowMs: Long, lastOfferedAtMs: Long): Boolean {
        if (lastOfferedAtMs <= 0L) return true
        return nowMs >= lastOfferedAtMs && (nowMs - lastOfferedAtMs) >= COOLDOWN_MS
    }
}
