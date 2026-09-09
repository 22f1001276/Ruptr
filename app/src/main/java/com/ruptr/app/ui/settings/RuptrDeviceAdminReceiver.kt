package com.ruptr.app.ui.settings

import android.app.admin.DeviceAdminReceiver
import android.content.Context
import android.content.Intent

/**
 * A DeviceAdminReceiver that attempts to intercept the disabling of Device Admin privileges.
 * While we cannot completely prevent uninstallation, registering as a device admin adds an
 * extra hurdle. When the user attempts to deactivate it, we can launch our Friction Flow.
 */
class RuptrDeviceAdminReceiver : DeviceAdminReceiver() {

    override fun onDisableRequested(context: Context, intent: Intent): CharSequence {
        // We cannot reliably launch a full activity from here on modern Android,
        // but we can return a warning message that Android displays to the user.
        return "Disabling this will remove your protection. Please use the RUPTR app settings to safely disable."
    }

    override fun onDisabled(context: Context, intent: Intent) {
        super.onDisabled(context, intent)
        // User successfully bypassed or completed disable.
    }
}
