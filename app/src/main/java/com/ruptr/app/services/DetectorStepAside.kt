package com.ruptr.app.services

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.ruptr.app.R
import java.util.Locale

/**
 * For banking, UPI and brokerage apps, which refuse to run (or warn) while any accessibility
 * service is on.
 *
 * Android gives no app a way to hide its accessibility service from that check, and RUPTR does
 * not ask for the system-level permissions that would let it switch itself back on: they would
 * let any bug in RUPTR change protected settings. So, by default for every finance app (and for
 * any other safe app the user picks), the detector uses Android's ordinary disableSelf() the
 * moment the app's icon is tapped or its window opens, and leaves a reminder that goes straight
 * to the detector's own switch. DNS Shield keeps filtering throughout.
 */
object DetectorStepAside {
    private const val PREFERENCES_NAME = "ruptr_protection"
    private const val KEY_PACKAGES = "detector_step_aside_packages"
    private const val KEY_UNMARKED = "detector_step_aside_unmarked"
    private const val KEY_SWITCHED_OFF_FOR = "detector_switched_off_for"
    private const val LABEL_CACHE_MS = 2L * 60 * 1_000

    /** Settings' page for one service; public in Settings, not in the SDK. */
    private const val ACTION_ACCESSIBILITY_DETAILS = "android.settings.ACCESSIBILITY_DETAILS_SETTINGS"

    @Volatile
    private var labelCache: Pair<Long, Map<String, String>>? = null
    private const val CHANNEL_ID = "ruptr_safe_apps"
    private const val REMINDER_ID = 204

    /** Every finance app unless the user turned it off, plus other safe apps the user marked. */
    fun packages(context: Context): Set<String> {
        val prefs = preferences(context)
        return resolve(
            defaults = SafeApps.FINANCE_PACKAGES,
            marked = prefs.getStringSet(KEY_PACKAGES, null).orEmpty(),
            unmarked = prefs.getStringSet(KEY_UNMARKED, null).orEmpty(),
        )
    }

    internal fun resolve(defaults: Set<String>, marked: Set<String>, unmarked: Set<String>): Set<String> =
        defaults.filterNot { isMarked(unmarked, it) }.toSet() + marked.filterNot { isMarked(unmarked, it) }

    /** Only safe apps qualify, so a browser or chat app can never switch the detector off. */
    fun appliesTo(context: Context, packageName: String): Boolean =
        isMarked(packages(context), packageName) && SafeApps.isSafe(context, packageName)

    /**
     * The step-aside app whose launcher icon reads [label], so the detector can step aside on
     * the tap itself, before the app has started and had a chance to look for it.
     */
    fun packageForLabel(context: Context, label: String): String? {
        val key = label.trim().lowercase(Locale.ROOT)
        if (key.isEmpty()) return null
        val now = System.currentTimeMillis()
        val cached = labelCache?.takeIf { now - it.first < LABEL_CACHE_MS }?.second
        val labels = cached ?: run {
            val pm = context.packageManager
            packages(context).mapNotNull { pkg ->
                runCatching { pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString() }
                    .getOrNull()?.let { it.trim().lowercase(Locale.ROOT) to pkg }
            }.toMap().also { labelCache = now to it }
        }
        return labels[key]
    }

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
        val prefs = preferences(context)
        val on = prefs.getStringSet(KEY_PACKAGES, null).orEmpty()
            .filterNot { it.equals(packageName, ignoreCase = true) }.toSet()
        val off = prefs.getStringSet(KEY_UNMARKED, null).orEmpty()
            .filterNot { it.equals(packageName, ignoreCase = true) }.toSet()
        prefs.edit()
            .putStringSet(KEY_PACKAGES, if (marked) on + packageName else on)
            .putStringSet(KEY_UNMARKED, if (marked) off else off + packageName)
            .apply()
        labelCache = null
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
     * The detector's own switch in Android's settings, so turning it back on is one switch and a
     * confirmation. Android 11+ opens a service's page for the app that owns it; older versions,
     * or a skin without that page, get the list of services.
     */
    fun detectorSwitchIntent(context: Context): Intent {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val details = Intent(ACTION_ACCESSIBILITY_DETAILS)
                .putExtra(
                    Intent.EXTRA_COMPONENT_NAME,
                    ComponentName(context, RuptrAccessibilityService::class.java).flattenToString(),
                )
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            if (details.resolveActivity(context.packageManager) != null) return details
        }
        return accessibilitySettingsIntent()
    }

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
            detectorSwitchIntent(context),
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
                        "tap here and switch it on.",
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
}
