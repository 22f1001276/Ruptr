package com.ruptr.app.services

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TamperGuardPolicyTest {
    private val description = "Checks the address bar in browsers against your on-device blocklist, " +
        "and checks search boxes in other apps for explicit terms."

    private fun isTamper(packageName: String, vararg texts: String) = TamperGuardPolicy.isTamperScreen(
        packageName = packageName,
        screenTexts = texts.toList(),
        appLabel = "RUPTR",
        serviceLabel = "RUPTR browser detector",
        serviceDescription = description,
    )

    @Test
    fun `stops the detector's own accessibility page`() {
        assertTrue(isTamper("com.android.settings", "RUPTR browser detector", "Use RUPTR browser detector", "Off"))
        // Samsung and other skins show the description under a plain switch.
        assertTrue(isTamper("com.android.settings", "RUPTR browser detector", "On", description))
    }

    @Test
    fun `leaves the accessibility service list usable`() {
        assertFalse(
            isTamper("com.android.settings", "Accessibility", "Downloaded apps", "RUPTR browser detector", "On", "TalkBack"),
        )
    }

    @Test
    fun `stops RUPTR's App info and uninstall prompt`() {
        assertTrue(isTamper("com.android.settings", "App info", "RUPTR", "Open", "Uninstall", "Force stop"))
        assertTrue(isTamper("com.google.android.packageinstaller", "RUPTR", "Do you want to uninstall this app?", "Cancel", "OK"))
        assertTrue(isTamper("com.android.settings", "RUPTR Protection Coordinator", "RUPTR", "Deactivate this device admin app"))
    }

    @Test
    fun `leaves other apps' info pages and the app list alone`() {
        assertFalse(isTamper("com.android.settings", "App info", "Chrome", "Uninstall", "Force stop"))
        assertFalse(isTamper("com.android.settings", "All apps", "Chrome", "RUPTR", "YouTube"))
        // A RUPTR mention inside a longer sentence does not make RUPTR the page's subject.
        assertFalse(isTamper("com.android.settings", "Uninstall apps like RUPTR from here", "Force stop"))
    }

    @Test
    fun `only watches system settings and installers`() {
        assertFalse(isTamper("com.android.chrome", "RUPTR", "Uninstall", "Use RUPTR browser detector"))
    }
}
