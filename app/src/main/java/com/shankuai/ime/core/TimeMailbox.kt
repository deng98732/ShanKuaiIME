package com.shankuai.ime.core

/**
 * Pure Kotlin local Time Mailbox ("红漆邮箱 · 时光信箱") and daily pixel fortune slips.
 * Zero network calls; letters stay safely in local storage and surface when due.
 */
object TimeMailbox {

    const val MAX_LETTERS = 12
    const val MAX_BODY_LEN = 240
    private const val FIELD_SEP = "\u001F"
    private const val RECORD_SEP = "\u001E"
    private const val DAY_MS = 24L * 60L * 60L * 1000L

    data class Letter(
        val id: String,
        val body: String,
        val createdMs: Long,
        val deliverAtMs: Long,
        val opened: Boolean = false
    )

    data class Fortune(
        val title: String,
        val message: String
    )

    val FORTUNES: List<Fortune> = listOf(
        Fortune("大吉 · 灵感爆棚", "今天发出的每一句话都刚好说进别人心里。"),
        Fortune("中吉 · 稳稳发光", "先把最重要的一件小事做完，剩下的顺其自然。"),
        Fortune("小吉 · 宜摸鱼", "允许自己喘一口气，热茶和晚风都在等你。"),
        Fortune("上上签 · 惊喜掉落", "你一直坚持打磨的小东西，正在悄悄变酷。"),
        Fortune("大吉 · 好运连连", "别犹豫，今天适合主动发一句“最近还好吗”。"),
        Fortune("中吉 · 温柔有光", "慢一点也没关系，每一步都在靠近山顶。"),
        Fortune("小吉 · 咖啡续命", "遇到卡壳的事，喝口水伸个懒腰就会通。"),
        Fortune("上上签 · 顺遂安康", "今晚早点放下手机，睡个踏实的懒觉。")
    )

    fun createLetter(
        id: String,
        rawBody: String,
        nowMs: Long,
        delayDays: Int
    ): Letter? {
        val cleaned = DraftPad.safeTake(
            rawBody.replace(FIELD_SEP, "").replace(RECORD_SEP, "").trim(),
            MAX_BODY_LEN
        )
        if (cleaned.isEmpty()) return null
        val safeDays = delayDays.coerceIn(0, 365)
        return Letter(
            id = id,
            body = cleaned,
            createdMs = nowMs,
            deliverAtMs = nowMs + safeDays * DAY_MS,
            opened = false
        )
    }

    fun addLetter(existing: List<Letter>, letter: Letter): List<Letter> {
        val next = listOf(letter) + existing.filterNot { it.id == letter.id }
        return next.take(MAX_LETTERS)
    }

    fun dueLetters(letters: List<Letter>, nowMs: Long): List<Letter> =
        letters.filter { !it.opened && nowMs >= it.deliverAtMs }

    fun markOpened(letters: List<Letter>, id: String): List<Letter> =
        letters.map { if (it.id == id) it.copy(opened = true) else it }

    fun pendingCount(letters: List<Letter>, nowMs: Long): Int =
        letters.count { !it.opened && nowMs < it.deliverAtMs }

    fun drawDailyFortune(dayKey: String, offset: Int = 0): Fortune {
        val hash = dayKey.fold(0) { acc, c -> (acc * 31 + c.code) and 0x7FFFFFFF }
        val idx = (hash + offset.coerceAtLeast(0)) % FORTUNES.size
        return FORTUNES[idx]
    }

    fun serialize(letters: List<Letter>): String =
        letters.take(MAX_LETTERS).joinToString(RECORD_SEP) { l ->
            listOf(
                l.id.replace(FIELD_SEP, ""),
                DraftPad.safeTake(l.body.replace(FIELD_SEP, "").replace(RECORD_SEP, ""), MAX_BODY_LEN),
                l.createdMs.toString(),
                l.deliverAtMs.toString(),
                if (l.opened) "1" else "0"
            ).joinToString(FIELD_SEP)
        }

    fun parse(raw: String?): List<Letter> {
        if (raw.isNullOrBlank()) return emptyList()
        val out = ArrayList<Letter>()
        for (rec in raw.split(RECORD_SEP)) {
            if (rec.isBlank()) continue
            val parts = rec.split(FIELD_SEP)
            if (parts.size < 5) continue
            val created = parts[2].toLongOrNull() ?: continue
            val deliver = parts[3].toLongOrNull() ?: continue
            val body = DraftPad.safeTake(parts[1], MAX_BODY_LEN)
            if (body.isEmpty()) continue
            out.add(
                Letter(
                    id = parts[0],
                    body = body,
                    createdMs = created,
                    deliverAtMs = deliver,
                    opened = parts[4] == "1"
                )
            )
            if (out.size >= MAX_LETTERS) break
        }
        return out
    }
}
