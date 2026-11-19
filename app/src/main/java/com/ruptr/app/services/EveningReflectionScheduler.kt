package com.ruptr.app.services

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

/**
 * Schedules the daily reflection reminder for 8:00 PM phone time.
 *
 * An exact alarm is used when Android allows it, so the reminder arrives on the minute even in
 * Doze. Android 14 and later leave exact alarms off for new installs until the user allows
 * "Alarms & reminders" for RUPTR; until then a short window starting at 8:00 is used instead.
 */
object EveningReflectionScheduler {
    private const val REQUEST_CODE = 408

    /** The fallback window. Android does not allow a shorter one for inexact alarms. */
    private const val FALLBACK_WINDOW_MILLIS = 10 * 60 * 1_000L

    val REMINDER_TIME: LocalTime = LocalTime.of(20, 0)

    fun scheduleNext(context: Context) {
        val triggerAtMillis = nextTriggerMillis(LocalDateTime.now(), ZoneId.systemDefault())
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            REQUEST_CODE,
            Intent(context, EveningReflectionReceiver::class.java)
                .setAction(EveningReflectionReceiver.ACTION_REMIND),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val alarms = context.getSystemService(AlarmManager::class.java)
        val scheduledExactly = canScheduleExact(context) && runCatching {
            alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pendingIntent)
        }.isSuccess
        if (!scheduledExactly) {
            alarms.setWindow(AlarmManager.RTC_WAKEUP, triggerAtMillis, FALLBACK_WINDOW_MILLIS, pendingIntent)
        }
    }

    /** The next 8:00 PM in the phone's own time zone, today if it has not passed yet. */
    internal fun nextTriggerMillis(now: LocalDateTime, zone: ZoneId): Long {
        var target = now.toLocalDate().atTime(REMINDER_TIME)
        if (!target.isAfter(now)) target = target.plusDays(1)
        return target.atZone(zone).toInstant().toEpochMilli()
    }

    fun canScheduleExact(context: Context): Boolean =
        Build.VERSION.SDK_INT < Build.VERSION_CODES.S ||
            context.getSystemService(AlarmManager::class.java).canScheduleExactAlarms()

    /** Android's "Alarms & reminders" page for RUPTR, where exact alarms are allowed. */
    fun exactAlarmSettingsIntent(context: Context): Intent? {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) return null
        return Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:${context.packageName}"))
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
}
