package com.shankuai.ime.core

/**
 * Pure Kotlin catalog & unlock rules for the cozy Mountain Cabin Camp ("暖夜山屋营地").
 * Items are unlocked using Ink Drops ("墨滴") earned from daily typing and summit runs.
 */
object CampDecor {

    enum class Item(val id: String, val label: String, val desc: String, val costInk: Int) {
        CAMPFIRE("campfire", "营地篝火", "点亮跳跃暖火与火星", 20),
        LANTERN("lantern", "暖光路灯", "雪夜光晕照亮木屋前路", 40),
        MAILBOX("mailbox", "红漆邮箱", "木屋旁可爱的像素信箱", 60),
        LIGHTS("lights", "木屋彩灯", "屋檐垂挂暖金小串灯", 90)
    }

    fun parseUnlocked(csv: String?): Set<String> {
        if (csv.isNullOrBlank()) return emptySet()
        val validIds = Item.values().map { it.id }.toSet()
        return csv.split(',')
            .map { it.trim() }
            .filter { it in validIds }
            .toSet()
    }

    fun serializeUnlocked(ids: Set<String>): String =
        Item.values().map { it.id }.filter { it in ids }.joinToString(",")

    fun canUnlock(item: Item, inkDrops: Int, unlocked: Set<String>): Boolean =
        item.id !in unlocked && inkDrops >= item.costInk

    data class UnlockResult(
        val success: Boolean,
        val remainingInk: Int,
        val unlocked: Set<String>
    )

    fun tryUnlock(item: Item, inkDrops: Int, unlocked: Set<String>): UnlockResult {
        if (!canUnlock(item, inkDrops, unlocked)) {
            return UnlockResult(success = false, remainingInk = inkDrops, unlocked = unlocked)
        }
        return UnlockResult(
            success = true,
            remainingInk = inkDrops - item.costInk,
            unlocked = unlocked + item.id
        )
    }
}
