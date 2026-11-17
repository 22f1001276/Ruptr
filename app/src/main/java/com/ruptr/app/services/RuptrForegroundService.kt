package com.ruptr.app.services

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.content.ContextCompat
import com.ruptr.app.MainActivity
import com.ruptr.app.R
import com.ruptr.app.ui.overlay.OverlayActivity
import java.util.concurrent.atomic.AtomicBoolean
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Owns the protection notification and receives trigger events from detection layers. */
class RuptrForegroundService : Service() {
    private val foregroundTimeoutHandled = AtomicBoolean(false)

    private val triggerReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            if (intent.action == ACTION_TRIGGER) launchInterruption(intent.triggerLayer())
        }
    }

    override fun onCreate() {
        super.onCreate()
        createNotificationChannel()
        val filter = IntentFilter(ACTION_TRIGGER)
        ContextCompat.registerReceiver(this, triggerReceiver, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        foregroundTimeoutHandled.set(false)
        startAsForeground()
        publishCoordinatorActive(true)
        if (intent?.action == ACTION_TRIGGER) launchInterruption(intent.triggerLayer())
        return START_STICKY
    }

    override fun onBind(intent: Intent?): IBinder? = null

    /** Android 14+ invokes this for timed foreground-service types such as dataSync. */
    override fun onTimeout(startId: Int) {
        super.onTimeout(startId)
        stopAfterForegroundTimeout(startId)
    }

    /** Android 15+ provides the foreground-service type that reached its timeout. */
    override fun onTimeout(startId: Int, fgsType: Int) {
        super.onTimeout(startId, fgsType)
        stopAfterForegroundTimeout(startId)
    }

    override fun onDestroy() {
        publishCoordinatorActive(false)
        unregisterReceiver(triggerReceiver)
        super.onDestroy()
    }

    private fun startAsForeground() {
        val notification = notification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            startForeground(NOTIFICATION_ID, notification, ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC)
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }
    }

    private fun launchInterruption(triggerLayer: String) {
        // Some Android versions restrict activity launches from the background. When that happens
        // provide a direct, high-priority notification action instead of silently losing the hit.
        runCatching {
            startActivity(OverlayActivity.intent(this, triggerLayer))
        }.onSuccess {
            getSystemService(NotificationManager::class.java).cancel(INTERRUPTION_NOTIFICATION_ID)
        }.onFailure { error ->
            Log.w(TAG, "Background interruption launch was blocked", error)
            postInterruptionFallback(triggerLayer)
        }
    }

    private fun stopAfterForegroundTimeout(startId: Int) {
        if (!foregroundTimeoutHandled.compareAndSet(false, true)) return
        Log.w(TAG, "Protection coordinator reached its foreground-service timeout")
        postCoordinatorTimeoutFallback()
        publishCoordinatorActive(false)
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf(startId)
    }

    private fun Intent?.triggerLayer(): String = this
        ?.getStringExtra(OverlayActivity.EXTRA_TRIGGER_LAYER)
        .orEmpty()
        .ifBlank { OverlayActivity.TRIGGER_LAYER_MANUAL }

    private fun notification(): Notification {
        val dashboardIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).addFlags(
                Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP,
            ),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_ruptr_notification)
            .setContentTitle("RUPTR is active")
            .setContentText("Loop rupture protection is running")
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setOngoing(true)
            .setContentIntent(dashboardIntent)
            .build()
    }

    private fun postInterruptionFallback(triggerLayer: String) {
        val resetIntent = PendingIntent.getActivity(
            this,
            RESET_REQUEST_CODE,
            OverlayActivity.intent(this, triggerLayer),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(this, ALERT_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_ruptr_notification)
            .setContentTitle("RUPTR is ready when you are")
            .setContentText("Tap to start a two-minute reset.")
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setAutoCancel(true)
            .setContentIntent(resetIntent)
            .addAction(0, "START RESET", resetIntent)
            .build()
        getSystemService(NotificationManager::class.java).notify(INTERRUPTION_NOTIFICATION_ID, notification)
    }

    private fun postCoordinatorTimeoutFallback() {
        val openApp = PendingIntent.getActivity(
            this,
            OPEN_APP_REQUEST_CODE,
            Intent(this, MainActivity::class.java).addFlags(
                Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP,
            ),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = NotificationCompat.Builder(this, ALERT_CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_ruptr_notification)
            .setContentTitle("RUPTR needs a quick restart")
            .setContentText("Android paused the protection coordinator. Tap to reopen RUPTR.")
            .setPriority(NotificationCompat.PRIORITY_DEFAULT)
            .setCategory(NotificationCompat.CATEGORY_SERVICE)
            .setAutoCancel(true)
            .setContentIntent(openApp)
            .addAction(0, "OPEN RUPTR", openApp)
            .build()
        getSystemService(NotificationManager::class.java).notify(COORDINATOR_TIMEOUT_NOTIFICATION_ID, notification)
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val protectionChannel = NotificationChannel(
            CHANNEL_ID,
            "RUPTR protection",
            NotificationManager.IMPORTANCE_MIN,
        ).apply {
            description = "Keeps RUPTR's protection service running"
            setShowBadge(false)
        }
        val alertChannel = NotificationChannel(
            ALERT_CHANNEL_ID,
            "RUPTR reset prompts",
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = "Actionable reset prompts when Android cannot open RUPTR directly"
            setShowBadge(false)
        }
        getSystemService(NotificationManager::class.java).apply {
            createNotificationChannel(protectionChannel)
            createNotificationChannel(alertChannel)
        }
    }

    companion object {
        const val ACTION_TRIGGER = "com.ruptr.app.TRIGGER"
        private const val CHANNEL_ID = "ruptr_protection"
        private const val ALERT_CHANNEL_ID = "ruptr_reset_prompts"
        private const val NOTIFICATION_ID = 101
        private const val INTERRUPTION_NOTIFICATION_ID = 201
        private const val COORDINATOR_TIMEOUT_NOTIFICATION_ID = 202
        private const val OPEN_APP_REQUEST_CODE = 0
        private const val RESET_REQUEST_CODE = 2
        private const val TAG = "RuptrCoordinator"

        private val _coordinatorActive = MutableStateFlow(false)
        val coordinatorActive: StateFlow<Boolean> = _coordinatorActive.asStateFlow()

        private fun publishCoordinatorActive(active: Boolean) {
            _coordinatorActive.value = active
        }

        fun start(context: Context) {
            ContextCompat.startForegroundService(context, Intent(context, RuptrForegroundService::class.java))
        }

        fun sendTrigger(context: Context, triggerLayer: String) {
            val trigger = Intent(context, RuptrForegroundService::class.java)
                .setAction(ACTION_TRIGGER)
                .putExtra(OverlayActivity.EXTRA_TRIGGER_LAYER, triggerLayer)
            // Dynamic broadcast receivers disappear if Android has reclaimed this process.
            // Starting the sticky coordinator directly makes a detector hit self-healing.
            runCatching { ContextCompat.startForegroundService(context, trigger) }
        }
    }
}
