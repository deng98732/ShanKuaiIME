package com.shankuai.ime.core

/**
 * Pure Kotlin local Excerpt & Study Pocket ("摘抄 & 复习口袋").
 * Saves good sentences, English words, study notes, and ideas with tags.
 * Zero network calls; safely truncates on Unicode code-point boundaries.
 */
object ExcerptPocket {

    const val MAX_ITEMS = 60
    const val MAX_TEXT_LEN = 240
    const val TAG_ALL = "全部"
    val SAVE_TAGS: List<String> = listOf("好句", "英语", "考点", "灵感")
    val FILTER_TAGS: List<String> = listOf(TAG_ALL) + SAVE_TAGS

    private const val FIELD_SEP = "\u001F"
    private const val RECORD_SEP = "\u001E"

    data class Item(
        val id: String,
        val tag: String,
        val text: String,
        val savedMs: Long
    )

    val DEFAULT_SAMPLES: List<Item> = listOf(
        Item("sample_1", "英语", "serendipity — 不期而遇的美好", 0L),
        Item("sample_2", "好句", "慢一点也没关系，重要的是你一直在往前走。", 0L)
    )

    fun add(
        existing: List<Item>,
        rawText: String?,
        tag: String,
        nowMs: Long,
        id: String = "ex_$nowMs"
    ): List<Item> {
        val cleanText = DraftPad.safeTake(
            rawText.orEmpty().replace(FIELD_SEP, "").replace(RECORD_SEP, "").trim(),
            MAX_TEXT_LEN
        )
        if (cleanText.isEmpty()) return existing
        val safeTag = if (tag in SAVE_TAGS) tag else SAVE_TAGS.first()
        val deduped = existing.filterNot { it.text == cleanText }
        var uniqueId = id
        var suffix = 1
        val usedIds = deduped.map { it.id }.toSet()
        while (uniqueId in usedIds) {
            uniqueId = "${id}_${suffix++}"
        }
        return (listOf(Item(uniqueId, safeTag, cleanText, nowMs)) + deduped).take(MAX_ITEMS)
    }

    fun remove(existing: List<Item>, id: String): List<Item> =
        existing.filterNot { it.id == id }

    fun filterByTag(items: List<Item>, tag: String): List<Item> =
        if (tag == TAG_ALL || tag.isBlank()) items else items.filter { it.tag == tag }

    fun pickReview(items: List<Item>, seed: Int): Item? {
        if (items.isEmpty()) return null
        val idx = (seed.coerceAtLeast(0)) % items.size
        return items[idx]
    }

    fun serialize(items: List<Item>): String =
        items.take(MAX_ITEMS).joinToString(RECORD_SEP) { item ->
            listOf(
                item.id.replace(FIELD_SEP, ""),
                if (item.tag in SAVE_TAGS) item.tag else SAVE_TAGS.first(),
                DraftPad.safeTake(item.text.replace(FIELD_SEP, "").replace(RECORD_SEP, ""), MAX_TEXT_LEN),
                item.savedMs.toString()
            ).joinToString(FIELD_SEP)
        }

    fun parse(raw: String?): List<Item> {
        if (raw.isNullOrBlank()) return emptyList()
        val out = ArrayList<Item>()
        for (rec in raw.split(RECORD_SEP)) {
            if (rec.isBlank()) continue
            val parts = rec.split(FIELD_SEP)
            if (parts.size < 4) continue
            val text = DraftPad.safeTake(parts[2], MAX_TEXT_LEN)
            if (text.isEmpty()) continue
            val savedMs = parts[3].toLongOrNull() ?: 0L
            val tag = if (parts[1] in SAVE_TAGS) parts[1] else SAVE_TAGS.first()
            out.add(Item(parts[0], tag, text, savedMs))
            if (out.size >= MAX_ITEMS) break
        }
        return out
    }
}
