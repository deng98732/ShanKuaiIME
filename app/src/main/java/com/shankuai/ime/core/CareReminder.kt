package com.shankuai.ime.core

/**
 * Pure Kotlin gentle care & special-day reminder engine ("温柔提醒 & 纪念日").
 * Strictly non-intrusive: whispers at most once per day/stretch inside the idle mascot bubble.
 */
object CareReminder {

    enum class Kind {
        BIRTHDAY,
        LATE_NIGHT,
        WATER_BREAK,
        SEASONAL
    }

    data class Reminder(
        val key: String,
        val kind: Kind,
        val text: String
    )

    private val BIRTHDAY_RE = Regex("^(\\d{1,2})-(\\d{1,2})$")
    private val MAX_DAYS_BY_MONTH = intArrayOf(0, 31, 29, 31, 30, 31, 30, 31, 31, 30, 31, 30, 31)

    fun normalizeBirthday(raw: String?): String {
        val m = BIRTHDAY_RE.matchEntire(raw?.trim().orEmpty()) ?: return ""
        val month = m.groupValues[1].toIntOrNull() ?: return ""
        val day = m.groupValues[2].toIntOrNull() ?: return ""
        if (month !in 1..12 || day !in 1..MAX_DAYS_BY_MONTH[month]) return ""
        return "%02d-%02d".format(month, day)
    }

    fun isBirthdayToday(savedMmDd: String?, month: Int, day: Int): Boolean {
        val norm = normalizeBirthday(savedMmDd)
        if (norm.isEmpty()) return false
        return norm == "%02d-%02d".format(month, day)
    }

    /**
     * Picks at most one gentle reminder if not already shown for its dedup key.
     */
    fun pick(
        dayKey: String,
        hourOfDay: Int,
        month: Int,
        day: Int,
        activeTypingMinutes: Int,
        birthdayMmDd: String?,
        shownKeys: Set<String>
    ): Reminder? {
        if (isBirthdayToday(birthdayMmDd, month, day)) {
            val k = "bday_$dayKey"
            if (k !in shownKeys) {
                return Reminder(k, Kind.BIRTHDAY, "🎂 生日快乐！今天你最大，去吃顿好的吧~")
            }
        }
        if (hourOfDay in 1..4) {
            val k = "night_$dayKey"
            if (k !in shownKeys) {
                return Reminder(k, Kind.LATE_NIGHT, "都 ${hourOfDay} 点多啦，说完这句早点睡好不好？🌙")
            }
        }
        if (activeTypingMinutes >= 45) {
            val bucket = activeTypingMinutes / 45
            val k = "water_${dayKey}_$bucket"
            if (k !in shownKeys) {
                return Reminder(k, Kind.WATER_BREAK, "打字好久啦，喝口温水伸个懒腰吧~ 💧")
            }
        }
        val seasonKey = "season_$dayKey"
        if (hourOfDay in 8..21 && seasonKey !in shownKeys) {
            val msg = when (month) {
                12, 1, 2 -> "天冷啦，记得多穿一点，手凉了搓一搓 ☕"
                3, 4, 5 -> "春风温柔，今天也适合出门透透气 🌿"
                6, 7, 8 -> "天热记得多喝水，别熬太晚呀 🍉"
                else -> "秋高气爽，照顾好自己慢慢来 🍂"
            }
            return Reminder(seasonKey, Kind.SEASONAL, msg)
        }
        return null
    }
}
