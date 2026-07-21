package com.ruptr.app.services

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import java.time.LocalDateTime
import java.time.ZoneId

/** Schedules one inexact, local reminder inside the user's 8–10 PM reflection window. */
object EveningReflectionScheduler {
    private const val REQUEST_CODE = 408
    private const val WINDOW_MILLIS = 90 * 60 * 1_000L

    fun scheduleNext(context: Context) {
        val zone = ZoneId.systemDefault()
        val now = LocalDateTime.now(zone)
        var target = now.toLocalDate().atTime(20, 15)
        if (!target.isAfter(now)) target = target.plusDays(1)
        val triggerAtMillis = target.atZone(zone).toInstant().toEpochMilli()
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            Intent(context, EveningReflectionReceiver::class.java)
                .setAction(EveningReflectionReceiver.ACTION_REMIND),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        context.getSystemService(AlarmManager::class.java).setWindow(
            AlarmManager.RTC_WAKEUP,
            triggerAtMillis,
            WINDOW_MILLIS,
            pendingIntent,
        )
    }
}
