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
import com.ruptr.app.data.DailyReflectionPreferences
import com.ruptr.app.data.OnboardingPreferences
import com.ruptr.app.ui.reflection.EveningReflectionActivity
import java.time.LocalTime

/** Emits one gentle local prompt when no explicit-content intervention was seen that day. */
class EveningReflectionReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        EveningReflectionScheduler.scheduleNext(context)
        if (intent.action != ACTION_REMIND || !OnboardingPreferences.isComplete(context)) return
        val now = LocalTime.now()
        if (now.hour !in 20..21 || !DailyReflectionPreferences.shouldSendReminder(context)) return
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) return

        createChannel(context)
        val openReflection = PendingIntent.getActivity(
            context,
            0,
            EveningReflectionActivity.intent(context),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_ruptr_notification)
            .setContentTitle("How was today?")
            .setContentText("A private two-second reflection can close the day with intention.")
            .setStyle(NotificationCompat.BigTextStyle().bigText("No judgement, no detail required. Share how the day felt and RUPTR will update your local progress."))
            .setContentIntent(openReflection)
            .setAutoCancel(true)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .build()
        context.getSystemService(NotificationManager::class.java).notify(NOTIFICATION_ID, notification)
    }

    private fun createChannel(context: Context) {
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(
            NotificationChannel(
                CHANNEL_ID,
                "Evening reflection",
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                description = "One optional local reflection between 8 and 10 PM."
            },
        )
    }

    companion object {
        const val ACTION_REMIND = "com.ruptr.app.EVENING_REFLECTION_REMINDER"
        private const val CHANNEL_ID = "ruptr_evening_reflection"
        private const val NOTIFICATION_ID = 203
    }
}
