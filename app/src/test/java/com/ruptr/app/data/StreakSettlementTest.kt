package com.ruptr.app.data

import org.junit.Assert.assertEquals
import org.junit.Test

class StreakSettlementTest {
    private val today = 20_000L

    private fun settle(streak: Int, countedThrough: Long?, vararg triggerDays: Long) =
        StreakPolicy.settleUnloggedDays(streak, countedThrough, today, triggerDays.toSet())

    @Test
    fun `quiet days continue the streak without any reflection`() {
        // Last counted three days ago; the two days since were quiet and unlogged.
        val result = settle(streak = 5, countedThrough = today - 3)
        assertEquals(7, result.streak)
        assertEquals(today - 1, result.countedThrough)
        assertEquals(listOf(today - 2, today - 1), result.quietDays)
    }

    @Test
    fun `a day RUPTR stepped in, left unanswered, ends the streak`() {
        val result = settle(streak = 5, countedThrough = today - 3, today - 2)
        // The trigger day resets it; the quiet day after starts again.
        assertEquals(1, result.streak)
        assertEquals(listOf(today - 1), result.quietDays)
    }

    @Test
    fun `an unanswered trigger yesterday leaves the streak at zero`() {
        assertEquals(0, settle(streak = 9, countedThrough = today - 2, today - 1).streak)
    }

    @Test
    fun `today is never settled early`() {
        val result = settle(streak = 4, countedThrough = today - 1, today)
        assertEquals(4, result.streak)
        assertEquals(today - 1, result.countedThrough)
        assertEquals(emptyList<Long>(), result.quietDays)
    }

    @Test
    fun `a day already logged is not counted twice`() {
        // Logged today (reflection or reset): nothing to settle until tomorrow.
        val result = settle(streak = 3, countedThrough = today)
        assertEquals(3, result.streak)
        assertEquals(today, result.countedThrough)
    }

    @Test
    fun `a new user starts counting today, with no backdated days`() {
        val result = settle(streak = 0, countedThrough = null)
        assertEquals(0, result.streak)
        assertEquals(today - 1, result.countedThrough)
        assertEquals(emptyList<Long>(), result.quietDays)
    }

    @Test
    fun `trigger days before the last counted day do not matter`() {
        assertEquals(6, settle(streak = 5, countedThrough = today - 2, today - 10).streak)
    }
}
