package com.ruptr.app.data

/** Pure streak rules shared by persistence code and focused unit tests. */
internal object StreakPolicy {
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
