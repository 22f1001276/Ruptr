package com.ruptr.app.services

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZonedDateTime

class EveningReflectionSchedulerTest {
    private val india = ZoneId.of("Asia/Kolkata")

    private fun next(now: String, zone: ZoneId = india): ZonedDateTime {
        val millis = EveningReflectionScheduler.nextTriggerMillis(LocalDateTime.parse(now), zone)
        return java.time.Instant.ofEpochMilli(millis).atZone(zone)
    }

    @Test
    fun `fires at exactly 8 PM today when it is still earlier`() {
        assertEquals(ZonedDateTime.of(2026, 11, 19, 20, 0, 0, 0, india), next("2026-11-19T09:30:00"))
        assertEquals(ZonedDateTime.of(2026, 11, 19, 20, 0, 0, 0, india), next("2026-11-19T19:59:59"))
    }

    @Test
    fun `moves to tomorrow once 8 PM has passed`() {
        assertEquals(ZonedDateTime.of(2026, 11, 20, 20, 0, 0, 0, india), next("2026-11-19T20:00:00"))
        assertEquals(ZonedDateTime.of(2026, 11, 20, 20, 0, 0, 0, india), next("2026-11-19T23:10:00"))
    }

    @Test
    fun `follows the phone's own time zone, across a daylight-saving change`() {
        val newYork = ZoneId.of("America/New_York")
        // 1 Nov 2026 is the day New York leaves daylight saving; 8 PM is still 8 PM local.
        assertEquals(ZonedDateTime.of(2026, 11, 1, 20, 0, 0, 0, newYork), next("2026-11-01T08:00:00", newYork))
    }
}
