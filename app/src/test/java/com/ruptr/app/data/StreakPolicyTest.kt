package com.ruptr.app.data

import org.junit.Assert.assertEquals
import org.junit.Test

class StreakPolicyTest {
    private companion object {
        const val YESTERDAY = 10_000L
        const val TODAY = 20_000L
    }

    @Test
    fun `a same day win cannot revive a streak after a failure`() {
        val streak = StreakPolicy.updatedStreak(
            result = SessionResult.WIN,
            previousStreak = 0,
            previousDay = TODAY,
            today = TODAY,
            yesterday = YESTERDAY,
            hasFailureToday = true,
        )

        assertEquals(0, streak)
    }

    @Test
    fun `a clean win after yesterday continues the streak`() {
        val streak = StreakPolicy.updatedStreak(
            result = SessionResult.WIN,
            previousStreak = 6,
            previousDay = YESTERDAY,
            today = TODAY,
            yesterday = YESTERDAY,
            hasFailureToday = false,
        )

        assertEquals(7, streak)
    }
}
