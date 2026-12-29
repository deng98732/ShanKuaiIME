package com.shankuai.ime.core

/**
 * Pure Kotlin offline tone-warming sticker suggestions.
 * When the user commits an ultra-short, potentially blunt reply ("好的", "收到", "不行"),
 * offers a single gentle alternative chip at the end of the top bar without interrupting
 * or altering what the user typed unless explicitly tapped.
 */
object ToneSticker {

    data class Suggestion(
        val trigger: String,
        val warmText: String,
        val badgeText: String
    )

    private val WARM_REPLIES: Map<String, String> = linkedMapOf(
        "收到" to "收到啦，辛苦你～",
        "好的" to "好的呀～",
        "好" to "好哒～",
        "不行" to "这次可能不太方便呢",
        "不可以" to "这次可能不太方便呢",
        "随便" to "我都听你的呀～",
        "算了" to "没关系，那先放一放吧",
        "没空" to "我现在手头有点忙，晚点回复你～",
        "快点" to "方便的话辛苦帮忙加快一下呀",
        "不知道" to "这个我暂时不太确定，晚点查好告诉你",
        "行吧" to "好哒，那就这么定啦～",
        "行" to "行呀～",
        "谢谢" to "太感谢你啦～",
        "没事" to "没事的，别放在心上～",
        "不用" to "不用客气啦，我自己来就好～"
    )

    fun suggestFor(lastCommittedWord: String?, isPasswordField: Boolean = false): Suggestion? {
        if (isPasswordField) return null
        val key = lastCommittedWord?.trim().orEmpty()
        if (key.isEmpty()) return null
        val warm = WARM_REPLIES[key] ?: return null
        return Suggestion(
            trigger = key,
            warmText = warm,
            badgeText = "✨ $warm"
        )
    }
}
