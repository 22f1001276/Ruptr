package com.ruptr.app.data

import java.time.LocalDateTime
import java.time.ZoneId
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DailyCheckInPolicyTest {
    private val zone = ZoneId.of("Asia/Kolkata")

    @Test
    fun `opens at eight pm and only once per local day`() {
        val beforeEight = LocalDateTime.of(2026, 7, 20, 19, 59).atZone(zone).toInstant().toEpochMilli()
        val eightPm = LocalDateTime.of(2026, 7, 20, 20, 0).atZone(zone).toInstant().toEpochMilli()
        val todayStart = LocalDateTime.of(2026, 7, 20, 0, 0).atZone(zone).toInstant().toEpochMilli()

        assertFalse(DailyCheckInPolicy.canLogCleanDay(0, beforeEight, zone))
        assertTrue(DailyCheckInPolicy.canLogCleanDay(0, eightPm, zone))
        assertFalse(DailyCheckInPolicy.canLogCleanDay(todayStart, eightPm, zone))
    }
}
