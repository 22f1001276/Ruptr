package com.ruptr.app.ui.home

/** Earned from the current streak; no separate tracking or personal data is required. */
data class StreakBadge(
    val title: String,
    val thresholdDays: Int,
    val message: String,
    val growthStage: GrowthStage,
)

enum class GrowthStage { SEED, SPROUT, SAPLING, YOUNG_TREE, STRONG_TREE, CANOPY }

object StreakBadges {
    fun earnedFor(days: Int): StreakBadge? = when {
        days >= 100 -> SUMMIT
        days >= 50 -> VANGUARD
        days >= 30 -> ANCHOR
        days >= 15 -> FORGE
        days >= 7 -> SPARK
        else -> SEED
    }

    val SEED = StreakBadge("SEED", 0, "Every lasting streak begins with one deliberate choice.", GrowthStage.SEED)
    val SPARK = StreakBadge("SPARK", 7, "Your first full week of follow-through.", GrowthStage.SPROUT)
    val FORGE = StreakBadge("FORGE", 15, "Momentum is becoming something you can trust.", GrowthStage.SAPLING)
    val ANCHOR = StreakBadge("ANCHOR", 30, "A month of steady choices.", GrowthStage.YOUNG_TREE)
    val VANGUARD = StreakBadge("VANGUARD", 50, "You are protecting the life you are building.", GrowthStage.STRONG_TREE)
    val SUMMIT = StreakBadge("SUMMIT", 100, "100+ days of showing up for yourself.", GrowthStage.CANOPY)

    private val ladder = listOf(SEED, SPARK, FORGE, ANCHOR, VANGUARD, SUMMIT)

    /** The next badge still ahead of this streak, or null once the last one is earned. */
    fun nextAfter(days: Int): StreakBadge? = ladder.firstOrNull { it.thresholdDays > days }

    /** How far the streak has travelled from its current badge toward the next one, 0..1. */
    fun progressToNext(days: Int): Float {
        val current = earnedFor(days) ?: SEED
        val next = nextAfter(days) ?: return 1f
        val span = (next.thresholdDays - current.thresholdDays).coerceAtLeast(1)
        return ((days - current.thresholdDays).toFloat() / span).coerceIn(0f, 1f)
    }
}
