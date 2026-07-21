package com.ruptr.app.ui.overlay

import org.junit.Assert.assertEquals
import org.junit.Test

class ChallengeTimerTest {
    @Test
    fun `timestamp countdown preserves elapsed time across recreation`() {
        val startedAt = 1_000_000L
        val endAt = ChallengeTimer.endAt(startedAt)

        assertEquals(120, ChallengeTimer.remainingSeconds(endAt, startedAt))
        assertEquals(119, ChallengeTimer.remainingSeconds(endAt, startedAt + 1_000L))
        assertEquals(0, ChallengeTimer.remainingSeconds(endAt, endAt))
    }
}
