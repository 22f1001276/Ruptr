package com.ruptr.app.ui.settings

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import com.ruptr.app.data.RecoveryPreferences
import com.ruptr.app.services.ProtectionPreferences
import com.ruptr.app.ui.theme.RuptrTheme

/**
 * Opened by the accessibility detector in place of Android's uninstall prompt for RUPTR, from the
 * launcher, Settings or the Play Store. It runs the same reflection as the in-app route.
 */
class UninstallGuardActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // The screen shows the user's own goal and reminder.
        window.setFlags(WindowManager.LayoutParams.FLAG_SECURE, WindowManager.LayoutParams.FLAG_SECURE)
        setContent {
            RuptrTheme {
                UninstallReflectionScreen(
                    plan = RecoveryPreferences.supportPlan(applicationContext),
                    onUninstall = {
                        RuptrUninstall.start(this)
                        finishAndRemoveTask()
                    },
                    onBack = ::finishAndRemoveTask,
                )
            }
        }
    }

    companion object {
        fun intent(context: Context): Intent = Intent(context, UninstallGuardActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
    }
}

/** Opens Android's own uninstall prompt once the reflection is finished. */
internal object RuptrUninstall {
    fun start(context: Context) {
        // The reflection is the deliberate way out, so the guards stand aside briefly and the
        // prompt this opens is not intercepted again.
        ProtectionPreferences.grantTamperPass(context)
        val packageUri = Uri.parse("package:${context.packageName}")
        runCatching {
            context.startActivity(Intent(Intent.ACTION_DELETE, packageUri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        }.onFailure {
            context.startActivity(
                Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, packageUri)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
            )
        }
    }
}
