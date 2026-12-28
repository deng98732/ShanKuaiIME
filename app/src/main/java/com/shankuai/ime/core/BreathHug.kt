package com.shankuai.ime.core

/**
 * Pure Kotlin 30-second breathing guide & comfort quotes ("30 秒呼吸抱抱").
 * 3 cycles × (4s inhale + 2s hold + 4s exhale) = 30s gentle calm-down rhythm.
 */
object BreathHug {

    const val INHALE_MS = 4_000L
    const val HOLD_MS = 2_000L
    const val EXHALE_MS = 4_000L
    const val CYCLE_MS = INHALE_MS + HOLD_MS + EXHALE_MS
    const val TOTAL_ROUNDS = 3
    const val TOTAL_MS = CYCLE_MS * TOTAL_ROUNDS

    private const val MIN_SCALE = 0.78f
    private const val MAX_SCALE = 1.18f

    enum class Phase(val label: String) {
        INHALE("吸气…"),
        HOLD("停一下"),
        EXHALE("慢慢呼出")
    }

    data class State(
        val phase: Phase,
        val label: String,
        val scale: Float,
        val round: Int,
        val isComplete: Boolean
    )

    val COMFORT_QUOTES: List<String> = listOf(
        "今天已经很努力了，先别急着责怪自己，把肩膀放下来好吗？",
        "慢一点真的没关系，就算只是稳稳熬过今天，你也很棒了。",
        "难过的时候不用强行乐观，我安静陪你呼吸三次。",
        "深呼吸一下，你担心的很多事，明天再看会轻一半。",
        "喝口温水，眨眨眼，屏幕外的你比任何待办都重要。",
        "不用把所有事情都扛在今天，你已经做得足够好了。",
        "如果今天有点糟，那就早点休息，把明天留给更好的你。",
        "不管别人怎么看，你一直在认真生活，这本身就很酷。"
    )

    fun pickQuote(seed: Int): String {
        val idx = ((seed % COMFORT_QUOTES.size) + COMFORT_QUOTES.size) % COMFORT_QUOTES.size
        return COMFORT_QUOTES[idx]
    }

    fun sample(elapsedMs: Long): State {
        val clamped = elapsedMs.coerceIn(0L, TOTAL_MS)
        if (clamped >= TOTAL_MS) {
            return State(
                phase = Phase.EXHALE,
                label = "抱抱完成 🤍",
                scale = 1f,
                round = TOTAL_ROUNDS,
                isComplete = true
            )
        }
        val round = (clamped / CYCLE_MS).toInt() + 1
        val inCycle = clamped % CYCLE_MS
        return when {
            inCycle < INHALE_MS -> {
                val u = inCycle.toFloat() / INHALE_MS.toFloat()
                val eased = u * u * (3f - 2f * u)
                State(
                    phase = Phase.INHALE,
                    label = Phase.INHALE.label,
                    scale = MIN_SCALE + (MAX_SCALE - MIN_SCALE) * eased,
                    round = round,
                    isComplete = false
                )
            }
            inCycle < INHALE_MS + HOLD_MS -> {
                State(
                    phase = Phase.HOLD,
                    label = Phase.HOLD.label,
                    scale = MAX_SCALE,
                    round = round,
                    isComplete = false
                )
            }
            else -> {
                val u = (inCycle - INHALE_MS - HOLD_MS).toFloat() / EXHALE_MS.toFloat()
                val eased = u * u * (3f - 2f * u)
                State(
                    phase = Phase.EXHALE,
                    label = Phase.EXHALE.label,
                    scale = MAX_SCALE - (MAX_SCALE - MIN_SCALE) * eased,
                    round = round,
                    isComplete = false
                )
            }
        }
    }
}
