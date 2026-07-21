package com.ruptr.app.data

import java.time.Instant
import java.time.LocalTime
import java.time.ZoneId

/** Local, testable rules for the voluntary end-of-day reflection. */
object DailyCheckInPolicy {
    const val OPENING_HOUR = 20

    fun isCheckInWindowOpen(
        now: Long = System.currentTimeMillis(),
        zone: ZoneId = ZoneId.systemDefault(),
    ): Boolean = Instant.ofEpochMilli(now)
        .atZone(zone)
        .toLocalTime()
        .isAfter(LocalTime.of(OPENING_HOUR, 0).minusNanos(1))

    fun hasSessionToday(
        lastSessionDate: Long,
        now: Long = System.currentTimeMillis(),
        zone: ZoneId = ZoneId.systemDefault(),
    ): Boolean {
        if (lastSessionDate <= 0L) return false
        val today = Instant.ofEpochMilli(now).atZone(zone).toLocalDate()
        val lastSessionDay = Instant.ofEpochMilli(lastSessionDate).atZone(zone).toLocalDate()
        return lastSessionDay == today
    }

    fun canLogCleanDay(
        lastSessionDate: Long,
        now: Long = System.currentTimeMillis(),
        zone: ZoneId = ZoneId.systemDefault(),
    ): Boolean = isCheckInWindowOpen(now, zone) && !hasSessionToday(lastSessionDate, now, zone)
}
