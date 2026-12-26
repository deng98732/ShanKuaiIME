package com.shankuai.ime.core

/**
 * Pure Kotlin progression & greeting rules for the ShanKuaiIME pixel mascot.
 * Zero Android dependencies so it can be unit tested directly on the JVM.
 */
object MascotPet {

    data class Stage(
        val level: Int,
        val title: String,
        val minXp: Int
    )

    data class Progress(
        val xp: Int,
        val level: Int,
        val title: String,
        val currentStageXp: Int,
        val nextStageXp: Int?,
        val fraction: Float
    )

    val STAGES: List<Stage> = listOf(
        Stage(level = 1, title = "萌芽像素", minXp = 0),
        Stage(level = 2, title = "嫩芽学徒", minXp = 50),
        Stage(level = 3, title = "皇冠打字员", minXp = 300),
        Stage(level = 4, title = "羽翼速记手", minXp = 1000),
        Stage(level = 5, title = "传说山快兽", minXp = 3000)
    )

    fun stageForXp(xp: Int): Stage {
        val safeXp = xp.coerceAtLeast(0)
        return STAGES.lastOrNull { safeXp >= it.minXp } ?: STAGES.first()
    }

    fun progressForXp(xp: Int): Progress {
        val safeXp = xp.coerceAtLeast(0)
        val idx = STAGES.indexOfLast { safeXp >= it.minXp }.coerceAtLeast(0)
        val stage = STAGES[idx]
        val next = STAGES.getOrNull(idx + 1)
        val fraction = if (next == null) {
            1f
        } else {
            val span = (next.minXp - stage.minXp).coerceAtLeast(1)
            ((safeXp - stage.minXp).toFloat() / span.toFloat()).coerceIn(0f, 1f)
        }
        return Progress(
            xp = safeXp,
            level = stage.level,
            title = stage.title,
            currentStageXp = safeXp - stage.minXp,
            nextStageXp = next?.let { it.minXp - stage.minXp },
            fraction = fraction
        )
    }

    /** Returns true if adding [delta] crosses into a higher evolution level. */
    fun didLevelUp(oldXp: Int, newXp: Int): Boolean {
        return stageForXp(newXp).level > stageForXp(oldXp).level
    }

    /** Friendly greeting tailored to the current hour of day (0..23). */
    fun greetingForHour(hourOfDay: Int): String = when (hourOfDay) {
        in 5..10 -> "早安呀~"
        in 11..13 -> "午安，吃饭了吗"
        in 14..17 -> "下午好，加油！"
        in 18..22 -> "晚上好~"
        else -> "夜深了，早点睡"
    }

    fun levelUpMessage(newLevel: Int): String {
        val stage = STAGES.firstOrNull { it.level == newLevel } ?: STAGES.last()
        return "进化啦！Lv.$newLevel ${stage.title}"
    }
}
