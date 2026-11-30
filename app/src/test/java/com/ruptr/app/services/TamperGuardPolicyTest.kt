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

    private fun isDetectorPage(vararg texts: String) = TamperGuardPolicy.isDetectorPage(
        packageName = "com.android.settings",
        screenTexts = texts.toList(),
        serviceLabel = "RUPTR browser detector",
        serviceDescription = description,
    )

    @Test
    fun `recognises the detector's switch page but not App info or the service list`() {
        assertTrue(isDetectorPage("RUPTR browser detector", "Use RUPTR browser detector", "Off"))
        assertTrue(isDetectorPage("RUPTR browser detector", "On", description))
        // App info keeps working for storage and cache; its removal buttons are guarded elsewhere.
        assertFalse(isDetectorPage("App info", "RUPTR", "Open", "Uninstall", "Force stop"))
        assertFalse(isDetectorPage("Accessibility", "Downloaded apps", "RUPTR browser detector", "On", "TalkBack"))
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

    private val launchers = setOf("com.android.launcher3")

    private fun isUninstall(packageName: String, vararg texts: String) =
        TamperGuardPolicy.isUninstallPrompt(packageName, texts.toList(), "RUPTR", launchers)

    @Test
    fun `catches RUPTR's uninstall prompt from installers, store and launcher dialogs`() {
        assertTrue(isUninstall("com.google.android.packageinstaller", "RUPTR", "Do you want to uninstall this app?", "Cancel", "OK"))
        assertTrue(isUninstall("com.android.packageinstaller", "Uninstall RUPTR?", "Cancel", "Uninstall"))
        assertTrue(isUninstall("com.android.vending", "Do you want to uninstall RUPTR?", "Cancel", "Uninstall"))
        assertTrue(isUninstall("com.android.launcher3", "Uninstall \"RUPTR\"?", "Cancel", "Uninstall"))
    }

    @Test
    fun `leaves other apps' uninstalls and the home screen alone`() {
        assertFalse(isUninstall("com.google.android.packageinstaller", "Chrome", "Do you want to uninstall this app?"))
        // Long-pressing another icon shows "Uninstall" while RUPTR's own icon label is on screen.
        assertFalse(isUninstall("com.android.launcher3", "RUPTR", "YouTube", "App info", "Uninstall"))
        assertFalse(isUninstall("com.android.launcher3", "Uninstall Chrome?", "RUPTR"))
        // RUPTR inside another word is not RUPTR.
        assertFalse(isUninstall("com.android.launcher3", "Uninstall RUPTRX?"))
        assertFalse(isUninstall("com.whatsapp", "Uninstall RUPTR?"))
    }

    private fun isRemoval(packageName: String, vararg texts: String) =
        TamperGuardPolicy.isRemovalScreen(packageName, texts.toList(), "RUPTR")

    @Test
    fun `RUPTR's App info and Storage pages stay usable`() {
        // Opening the page, storage or cache is fine; only removal actions are guarded.
        assertFalse(isRemoval("com.android.settings", "RUPTR", "Uninstall", "Force stop", "Storage"))
        assertFalse(isRemoval("com.android.settings", "RUPTR", "Clear data", "Clear cache"))
    }

    @Test
    fun `RUPTR's device admin deactivation is a removal screen`() {
        assertTrue(isRemoval("com.android.settings", "RUPTR", "Deactivate this device admin app"))
        assertFalse(isRemoval("com.android.settings", "Find My Device", "Deactivate this device admin app"))
        assertFalse(isRemoval("com.whatsapp", "RUPTR", "Deactivate"))
    }

    private fun isConfirmation(vararg texts: String) =
        TamperGuardPolicy.isRemovalConfirmation("com.android.settings", texts.toList())

    @Test
    fun `force stop and clear data confirmations are recognised`() {
        // As Vivo's Settings shows them.
        assertTrue(isConfirmation("Force stop?", "If you force stop an app, it may misbehave.", "OK", "Cancel"))
        assertTrue(isConfirmation("Delete app data?", "All this app's data will be deleted permanently."))
        assertTrue(isConfirmation("Clear storage?"))
        // Vivo's exact wording, read from the phone.
        assertTrue(
            isConfirmation(
                "Clear data",
                "After the cleanup, all the files, settings, accounts, databases and other " +
                    "information contained in this app will be deleted and cannot be retrieved.",
                "Delete",
                "Cancel",
            ),
        )
        // The Storage page's own "Clear data" button is not a confirmation.
        assertFalse(isConfirmation("RUPTR", "Clear data", "Clear cache", "74.43 MB"))
    }

    @Test
    fun `clear cache and ordinary dialogs are left alone`() {
        assertFalse(isConfirmation("Clear cache?", "OK", "Cancel"))
        assertFalse(isConfirmation("Storage", "Clear cache"))
        assertFalse(isConfirmation("Turn off notifications?"))
        assertFalse(TamperGuardPolicy.isRemovalConfirmation("com.whatsapp", listOf("Force stop?")))
    }

    @Test
    fun `RUPTR's page is recognised by its exact title`() {
        assertTrue(TamperGuardPolicy.isRuptrPage(listOf("RUPTR", "Version 0.1.0"), "RUPTR"))
        assertFalse(TamperGuardPolicy.isRuptrPage(listOf("Chrome", "Storage"), "RUPTR"))
        assertFalse(TamperGuardPolicy.isRuptrPage(listOf("Apps like RUPTR"), "RUPTR"))
    }

    @Test
    fun `only watches system settings and installers`() {
        assertFalse(isTamper("com.android.chrome", "RUPTR", "Uninstall", "Use RUPTR browser detector"))
    }
}
