package com.ruptr.app

import org.junit.Assert.assertEquals
import org.junit.Test

class DailyActivityPolicyTest {
    @Test
    fun `a failure takes precedence over a later win in day history`() {
        assertEquals(ActivityState.FAIL, DailyActivityPolicy.stateFor(listOf("win", "fail")))
        assertEquals(ActivityState.FAIL, DailyActivityPolicy.stateFor(listOf("fail", "win")))
    }

    @Test
    fun `a day without failure still shows a win`() {
        assertEquals(ActivityState.WIN, DailyActivityPolicy.stateFor(listOf("win")))
        assertEquals(ActivityState.EMPTY, DailyActivityPolicy.stateFor(emptyList()))
    }
}
