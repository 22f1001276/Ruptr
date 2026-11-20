package com.ruptr.app.services

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.VpnService
import com.ruptr.app.data.BlocklistRefreshScheduler

/** Restores a user-approved shield after reboot or an app upgrade without asking again. */
class ProtectionBootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action !in RESTORE_ACTIONS) return
        // If the detector was switched off for a safe app, keep reminding after a restart.
        DetectorStepAside.remindIfStillOff(context)
        EveningReflectionScheduler.scheduleNext(context)
        BlocklistRefreshScheduler.schedule(context)
        if (!ProtectionPreferences.dnsShieldEnabled(context)) return
        if (VpnService.prepare(context) != null) return

        runCatching { RuptrVpnService.start(context) }
    }

    private companion object {
        val RESTORE_ACTIONS = setOf(
            Intent.ACTION_BOOT_COMPLETED,
            Intent.ACTION_MY_PACKAGE_REPLACED,
        )
    }
}
