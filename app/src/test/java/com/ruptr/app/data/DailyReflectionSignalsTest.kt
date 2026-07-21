package com.ruptr.app.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DailyReflectionSignalsTest {
    @Test
    fun `peaceful answer is blocked by contradictory local signals`() {
        assertTrue(DailyReflectionSignals(false, false, null).canReportPeaceful)
        assertFalse(DailyReflectionSignals(true, false, null).canReportPeaceful)
        assertFalse(DailyReflectionSignals(false, true, null).canReportPeaceful)
        assertFalse(DailyReflectionSignals(false, false, DailyReflectionOutcome.RELAPSE).canReportPeaceful)
    }

    @Test
    fun `durable reflection repairs a missing preference but a later relapse wins`() {
        assertEquals(
            DailyReflectionOutcome.OVERCAME,
            DailyReflectionSignals(false, false, null)
                .withRecordedEveningOutcome(DailyReflectionOutcome.OVERCAME)
                .outcome,
        )
        assertEquals(
            DailyReflectionOutcome.RELAPSE,
            DailyReflectionSignals(false, false, DailyReflectionOutcome.RELAPSE)
                .withRecordedEveningOutcome(DailyReflectionOutcome.PEACEFUL)
                .outcome,
        )
    }
}
