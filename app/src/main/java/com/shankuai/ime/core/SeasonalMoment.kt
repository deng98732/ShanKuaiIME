package com.shankuai.ime.core

/**
 * Pure Kotlin offline calendar moments ("一年只有几天" gentle seasonal & birthday surprises).
 * Zero network calls, zero Android dependencies.
 */
object SeasonalMoment {

    data class Moment(
        val key: String,
        val badge: String,
        val greeting: String
    )

    private val FIXED_DAYS: Map<String, Pair<String, String>> = mapOf(
        "01-01" to ("✨ 元旦" to "✨ 新年好，愿你新的一年轻松又明亮"),
        "02-04" to ("🌱 立春" to "🌱 立春啦，风慢慢变暖了"),
        "03-20" to ("🌸 春分" to "🌸 春分，昼夜刚刚好"),
        "05-01" to ("☀️ 劳动节" to "☀️ 辛苦啦，今天记得好好歇一歇"),
        "06-21" to ("🌻 夏至" to "🌻 夏至，天最长的日子记得补水"),
        "09-22" to ("🍂 秋分" to "🍂 秋分，早晚凉了添件薄外套"),
        "10-01" to ("🏮 国庆" to "🏮 假期愉快，慢慢享受好天气"),
        "12-21" to ("🥟 冬至" to "🥟 冬至快乐，记得吃点热乎的"),
        "12-22" to ("🥟 冬至" to "🥟 冬至快乐，记得吃点热乎的")
    )

    /** Returns at most one quiet seasonal/birthday moment for the given date, or null. */
    fun momentFor(month: Int, day: Int, birthdayMmDd: String = ""): Moment? {
        if (month !in 1..12 || day !in 1..31) return null
        val mmDd = "%02d-%02d".format(month, day)
        val normBday = CareReminder.normalizeBirthday(birthdayMmDd)
        if (normBday.isNotEmpty() && normBday == mmDd) {
            return Moment(
                key = "birthday-$mmDd",
                badge = "🎂 生日快乐",
                greeting = "🎂 生日快乐！愿你今天一直被温柔包围"
            )
        }
        val fixed = FIXED_DAYS[mmDd] ?: return null
        return Moment(
            key = "solar-$mmDd",
            badge = fixed.first,
            greeting = fixed.second
        )
    }
}
