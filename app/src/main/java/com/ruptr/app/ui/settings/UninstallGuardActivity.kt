package com.ruptr.app.ui.settings

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.withFrameNanos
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
        // Back never closes the reflection: a stray Back (including the one RUPTR uses to close
        // Android's uninstall prompt) must not skip it. "Keep RUPTR" is the way out.
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() = Unit
        })
        setContent {
            // Two frames after the first composition the screen is drawn; the detector then lifts
            // its instant cover.
            LaunchedEffect(Unit) {
                withFrameNanos { }
                withFrameNanos { }
                onShown?.invoke()
            }
            RuptrTheme {
                UninstallReflectionScreen(
                    plan = RecoveryPreferences.supportPlan(applicationContext),
                    onUninstall = {
                        RuptrUninstall.start(this)
                        finishAndRemoveTask()
                    },
                    onBack = {
                        // Keep RUPTR leaves Settings altogether: going back to the page that was
                        // open would leave its Clear data, Force stop or Uninstall one tap away.
                        runCatching {
                            startActivity(
                                Intent(Intent.ACTION_MAIN)
                                    .addCategory(Intent.CATEGORY_HOME)
                                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                            )
                        }
                        finishAndRemoveTask()
                    },
                )
            }
        }
    }

    companion object {
        /** Called once the reflection is on screen; set by the detector while it runs. */
        @Volatile
        var onShown: (() -> Unit)? = null

        fun intent(context: Context): Intent = Intent(context, UninstallGuardActivity::class.java)
            // No slide-in: it should be on screen the instant the uninstall prompt is gone.
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_NO_ANIMATION)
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
