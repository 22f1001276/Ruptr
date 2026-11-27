package com.ruptr.app.services

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.ruptr.app.R
import com.ruptr.app.data.DailyQuotes
import com.ruptr.app.data.DailyReflectionPreferences
import com.ruptr.app.data.OnboardingPreferences
import com.ruptr.app.ui.reflection.EveningReflectionActivity
import java.time.LocalTime

/**
 * Emits the 8 PM reflection prompt when today has not been reflected on yet, and reschedules the
 * next one. Clock, time-zone and exact-alarm permission changes also land here, so the reminder
 * keeps following the phone's local 8 PM.
 */
class EveningReflectionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        EveningReflectionScheduler.scheduleNext(context)
        if (intent.action != ACTION_REMIND || !OnboardingPreferences.isComplete(context)) return
        // A reminder Android delivered late is still useful until the day ends; one from a clock
        // change that lands before 8 PM is not.
        if (LocalTime.now().isBefore(EveningReflectionScheduler.REMINDER_TIME)) return
        if (!DailyReflectionPreferences.shouldSendReminder(context)) return
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return

        createChannel(context)
        val openReflection = PendingIntent.getActivity(
            context,
            0,
            EveningReflectionActivity.intent(context),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        // A quiet day counts toward the streak by itself; a day RUPTR stepped in needs an answer.
        val steppedIn = DailyReflectionPreferences.todaySignals(context).explicitIntervention
        val ask = if (steppedIn) {
            "RUPTR stepped in today. Reflect before midnight to keep your streak."
        } else {
            "A quiet day. It already counts toward your streak; reflect if you'd like."
        }
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_ruptr_notification)
            .setContentTitle(if (steppedIn) "How did today go?" else "How was today?")
            .setContentText(ask)
            .setStyle(NotificationCompat.BigTextStyle().bigText(reminderText(ask)))
            .setContentIntent(openReflection)
            .setAutoCancel(true)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()
        context.getSystemService(NotificationManager::class.java).notify(NOTIFICATION_ID, notification)
    }

    /** Tonight's quote, then the ask; the reflection screen shows the same quote. */
    private fun reminderText(ask: String): String {
        val quote = DailyQuotes.today()
        val attribution = quote.author?.let { " — $it" }.orEmpty()
        return "“${quote.text}”$attribution\n\n$ask"
    }

    private fun createChannel(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ID,
                "Evening reflection",
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                description = "One reminder at 8 PM to reflect on your day and keep your streak."
            },
        )
    }

    companion object {
        const val ACTION_REMIND = "com.ruptr.app.EVENING_REFLECTION_REMINDER"
        private const val CHANNEL_ID = "ruptr_evening_reflection"
        private const val NOTIFICATION_ID = 203
    }
}
