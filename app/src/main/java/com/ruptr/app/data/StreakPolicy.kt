package com.ruptr.app.data

/** Pure streak rules shared by persistence code and focused unit tests. */
internal object StreakPolicy {
    /**
     * The result of settling finished days that nobody logged. [countedThrough] is the last
     * settled day (an epoch day); [quietDays] are the days counted automatically.
     */
    data class Settlement(val streak: Int, val countedThrough: Long, val quietDays: List<Long>)

    /**
     * Settles every finished day after [countedThrough] up to yesterday. A day RUPTR never stepped
     * in counts on its own, so a missed reminder or turned-off notifications cannot cost a streak.
     * A day it did step in needs the evening reflection (or a completed reset) to count; left
     * unanswered, it ends the streak. Today is never settled early.
     *
     * With no history yet ([countedThrough] null), counting starts today, with no backdated days.
     */
    fun settleUnloggedDays(
        streak: Int,
        countedThrough: Long?,
        today: Long,
        triggerDays: Set<Long>,
    ): Settlement {
        val yesterday = today - 1
        if (countedThrough == null) return Settlement(streak, yesterday, emptyList())
        if (countedThrough >= yesterday) return Settlement(streak, countedThrough, emptyList())
        var settled = streak
        val quiet = mutableListOf<Long>()
        for (day in (countedThrough + 1)..yesterday) {
            if (day in triggerDays) {
                settled = 0
            } else {
                settled += 1
                quiet += day
            }
        }
        return Settlement(settled, yesterday, quiet)
    }

    fun updatedStreak(
        result: SessionResult,
        previousStreak: Int,
        previousDay: Long,
        today: Long,
        yesterday: Long,
        hasFailureToday: Boolean,
    ): Int = when {
        result == SessionResult.FAIL -> 0
        // A later completed reset is valuable progress, but it cannot rewrite an honest relapse
        // into a clean day or revive the streak before tomorrow.
        hasFailureToday -> 0
        previousDay == today && previousStreak > 0 -> previousStreak
        previousDay == yesterday -> previousStreak + 1
        else -> 1
    }
}
