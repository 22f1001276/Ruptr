package com.ruptr.app.services

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.ruptr.app.R
import java.util.Locale

/**
 * For the few banking and UPI apps that refuse to open while any accessibility service is on.
 *
 * Android gives no app a way to hide its accessibility service from that check, and RUPTR does
 * not ask for the system-level permissions that would let it switch itself on and off at will:
 * they would let any bug in RUPTR change protected settings. Instead, for apps the user marks,
 * the detector uses Android's ordinary disableSelf() when the app opens and leaves a reminder to
 * switch it back on. Only the user can do that, in Android's own settings. DNS Shield keeps
 * filtering throughout.
 */
object DetectorStepAside {
    private const val PREFERENCES_NAME = "ruptr_protection"
    private const val KEY_PACKAGES = "detector_step_aside_packages"
    private const val KEY_SWITCHED_OFF_FOR = "detector_switched_off_for"
    private const val CHANNEL_ID = "ruptr_safe_apps"
    private const val REMINDER_ID = 204

    /** Safe apps the user marked as refusing accessibility services. */
    fun packages(context: Context): Set<String> =
        preferences(context).getStringSet(KEY_PACKAGES, null).orEmpty()

    /**
     * Only safe apps qualify, so a browser or chat app can never switch the detector off. And the
     * detector is never switched off without a reminder the user can see: with notifications
     * off, it simply stays on.
     */
    fun appliesTo(context: Context, packageName: String): Boolean =
        isMarked(packages(context), packageName) &&
            SafeApps.isSafe(context, packageName) &&
            canRemind(context)

    /** Whether the switch-back-on reminder can actually be shown. */
    fun canRemind(context: Context): Boolean =
        ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) ==
            PackageManager.PERMISSION_GRANTED &&
            NotificationManagerCompat.from(context).areNotificationsEnabled()

    /** Android's notification settings for RUPTR, to allow the reminder. */
    fun notificationSettingsIntent(context: Context): Intent =
        Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
            .putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    fun setMarked(context: Context, packageName: String, marked: Boolean) {
        val current = packages(context).filterNot { it.equals(packageName, ignoreCase = true) }.toSet()
        preferences(context).edit()
            .putStringSet(KEY_PACKAGES, if (marked) current + packageName else current)
            .apply()
    }

    /** Records why the detector is about to switch itself off and posts the reminder at once. */
    fun onSwitchingOff(context: Context, packageName: String) {
        preferences(context).edit().putString(KEY_SWITCHED_OFF_FOR, packageName).commit()
        postReminder(context)
    }

    /** The detector is running again: nothing to remind about. */
    fun onDetectorConnected(context: Context) {
        preferences(context).edit().remove(KEY_SWITCHED_OFF_FOR).apply()
        context.getSystemService(NotificationManager::class.java)?.cancel(REMINDER_ID)
    }

    /** After a restart the reminder is gone but the detector may still be off; show it again. */
    fun remindIfStillOff(context: Context) {
        if (preferences(context).getString(KEY_SWITCHED_OFF_FOR, null) != null) postReminder(context)
    }

    /**
     * Android's Accessibility settings. The page for one service is system-only, so apps can only
     * open the list, where the user taps RUPTR's detector.
     */
    fun accessibilitySettingsIntent(): Intent =
        Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

    internal fun isMarked(marked: Set<String>, packageName: String): Boolean =
        marked.any { it.equals(packageName, ignoreCase = true) }

    private fun postReminder(context: Context) {
        if (ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) return
        val manager = context.getSystemService(NotificationManager::class.java) ?: return
        manager.createNotificationChannel(
            NotificationChannel(CHANNEL_ID, "Safe apps", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Reminds you to switch RUPTR's detector back on after a banking or UPI app."
            },
        )
        val appName = preferences(context).getString(KEY_SWITCHED_OFF_FOR, null)?.let { pkg ->
            runCatching {
                val pm = context.packageManager
                pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString()
            }.getOrNull()
        } ?: "a safe app"
        val openSettings = PendingIntent.getActivity(
            context,
            REMINDER_ID,
            accessibilitySettingsIntent(),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_ruptr_notification)
            .setContentTitle("RUPTR's detector is off for $appName")
            .setContentText("When you're done, tap to switch it back on.")
            .setStyle(
                NotificationCompat.BigTextStyle().bigText(
                    "It switched off so $appName could open. DNS Shield is still filtering, but " +
                        "browsers aren't watched until you switch it back on. When you're done, " +
                        "tap here and turn on RUPTR browser detector.",
                ),
            )
            .setContentIntent(openSettings)
            // It clears itself once the detector is back; until then it should stay.
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build()
        manager.notify(REMINDER_ID, notification)
    }

    private fun preferences(context: Context) = context.applicationContext
        .getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)

    @Suppress("unused")
    private fun lower(value: String) = value.lowercase(Locale.ROOT)
}
