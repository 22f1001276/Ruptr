package com.ruptr.app.services

import java.util.Locale

/**
 * Recognises the system screens that switch RUPTR's protection off: the detector's own
 * accessibility page, RUPTR's App info page (Force stop, Uninstall), the device admin
 * deactivation page and the uninstall confirmation.
 *
 * A screen counts only when it names RUPTR as its subject *and* offers one of those actions.
 * Lists that merely include RUPTR among other apps or services (Settings > Apps, the
 * accessibility service list) stay usable, so the rest of the phone's settings are never locked.
 */
internal object TamperGuardPolicy {
    /** System apps that host those pages on stock Android and the common OEM skins. */
    val GUARDED_PACKAGES = setOf(
        "com.android.settings",
        "com.android.packageinstaller",
        "com.google.android.packageinstaller",
        "com.samsung.android.packageinstaller",
        "com.miui.securitycenter",
        "com.coloros.safecenter",
        "com.oplus.safecenter",
        "com.iqoo.secure",
        "com.vivo.permissionmanager",
        "com.huawei.systemmanager",
    )

    /**
     * @param screenTexts the visible text and content descriptions of the window, one entry per node
     * @param appLabel RUPTR's launcher name, the title of its App info and uninstall screens
     * @param serviceLabel the accessibility service's name, the title of its settings page
     * @param serviceDescription the description Android shows on that page
     */
    fun isTamperScreen(
        packageName: String,
        screenTexts: List<String>,
        appLabel: String,
        serviceLabel: String,
        serviceDescription: String,
    ): Boolean {
        if (packageName.lowercase(Locale.ROOT) !in GUARDED_PACKAGES) return false
        val texts = screenTexts.asSequence()
            .map { it.trim().lowercase(Locale.ROOT) }
            .filter(String::isNotEmpty)
            .toList()
        if (texts.isEmpty()) return false
        if (isDetectorPage(packageName, texts, serviceLabel, serviceDescription)) return true

        val service = serviceLabel.trim().lowercase(Locale.ROOT)
        val app = appLabel.trim().lowercase(Locale.ROOT)
        val namesRuptrAsSubject = texts.any { it == app || it == service }
        if (!namesRuptrAsSubject) return false
        return texts.any { text -> TAMPER_ACTIONS.any(text::contains) }
    }

    /**
     * The detector's own accessibility page, where its switch turns it off (and with it every
     * guard): "Use RUPTR browser detector" (Pixel/AOSP) or its description under the switch
     * (Samsung, Xiaomi, Vivo). The list of services shows neither, so it stays usable.
     */
    fun isDetectorPage(
        packageName: String,
        screenTexts: List<String>,
        serviceLabel: String,
        serviceDescription: String,
    ): Boolean {
        if (packageName.lowercase(Locale.ROOT) !in GUARDED_PACKAGES) return false
        val service = serviceLabel.trim().lowercase(Locale.ROOT)
        val descriptionOpening = serviceDescription.trim().lowercase(Locale.ROOT).take(DESCRIPTION_PREFIX_LENGTH)
        return screenTexts.any { raw ->
            val text = raw.trim().lowercase(Locale.ROOT)
            (service.isNotEmpty() && text.startsWith("use $service")) ||
                (descriptionOpening.length == DESCRIPTION_PREFIX_LENGTH && text.startsWith(descriptionOpening))
        }
    }

    /** Apps that show Android's or a store's uninstall confirmation. */
    val UNINSTALL_PROMPT_PACKAGES = setOf(
        "com.android.packageinstaller",
        "com.google.android.packageinstaller",
        "com.samsung.android.packageinstaller",
        "com.android.vending",
    )

    /**
     * The confirmation that removes RUPTR, wherever the uninstall started. Always guarded while
     * the detector runs; the in-app reflection is the way through.
     *
     * In an installer the dialog's title is RUPTR's name. A launcher's own dialog is only taken
     * when a single line names both the action and RUPTR ("Uninstall RUPTR?"), because the home
     * screen shows RUPTR's icon label next to another app's long-press "Uninstall" option.
     */
    fun isUninstallPrompt(
        packageName: String,
        screenTexts: List<String>,
        appLabel: String,
        launcherPackages: Set<String>,
    ): Boolean {
        val pkg = packageName.lowercase(Locale.ROOT)
        val app = appLabel.trim().lowercase(Locale.ROOT)
        if (app.isEmpty()) return false
        val texts = screenTexts.map { it.trim().lowercase(Locale.ROOT) }.filter(String::isNotEmpty)
        val appWord = Regex("(?<![\\p{L}\\p{N}])${Regex.escape(app)}(?![\\p{L}\\p{N}])")
        val namesBoth = texts.any { text -> text.contains("uninstall") && appWord.containsMatchIn(text) }
        return when (pkg) {
            in UNINSTALL_PROMPT_PACKAGES -> namesBoth ||
                (texts.any { it == app } && texts.any { it.contains("uninstall") })
            in launcherPackages -> namesBoth
            else -> false
        }
    }

    /**
     * RUPTR's device admin page, where it can be deactivated (a step before uninstalling).
     * RUPTR's App info page itself stays usable: storage, cache, notifications and permissions
     * are there. Only the actions that remove or switch RUPTR off are guarded, through
     * [isUninstallPrompt] and [isRemovalConfirmation].
     */
    fun isRemovalScreen(packageName: String, screenTexts: List<String>, appLabel: String): Boolean {
        if (packageName.lowercase(Locale.ROOT) !in GUARDED_PACKAGES) return false
        val app = appLabel.trim().lowercase(Locale.ROOT)
        if (app.isEmpty()) return false
        val texts = screenTexts.map { it.trim().lowercase(Locale.ROOT) }.filter(String::isNotEmpty)
        return texts.any { it == app } && texts.any { it.contains("deactivate") }
    }

    /**
     * A Settings confirmation that would switch RUPTR off: "Force stop?" (Android also turns off
     * a force-stopped app's accessibility service) or clearing its data. The dialog does not name
     * the app, so the caller also checks that RUPTR's own page is underneath with [isRuptrPage].
     * Clear cache is not matched; it is harmless and stays free.
     */
    fun isRemovalConfirmation(packageName: String, dialogTexts: List<String>): Boolean {
        if (packageName.lowercase(Locale.ROOT) !in GUARDED_PACKAGES) return false
        val texts = dialogTexts.map { it.trim().lowercase(Locale.ROOT) }.filter(String::isNotEmpty)
        if (texts.any { it.contains("cache") && !it.contains("data") && !it.contains("storage") }) return false
        return texts.any { text -> REMOVAL_CONFIRMATIONS.any(text::contains) }
    }

    /** RUPTR's own page (App info or Storage): its name is the page title. */
    fun isRuptrPage(screenTexts: List<String>, appLabel: String): Boolean {
        val app = appLabel.trim().lowercase(Locale.ROOT)
        return app.isNotEmpty() && screenTexts.any { it.trim().lowercase(Locale.ROOT) == app }
    }

    /** What the quick text search asks a Settings window for, beyond RUPTR's own name. */
    val REMOVAL_QUERIES = listOf("uninstall", "deactivate", "force stop", "data", "storage", "deleted")

    /** Titles of the confirmations that force-stop RUPTR or wipe its data. */
    private val REMOVAL_CONFIRMATIONS = listOf(
        "force stop?",
        "delete app data",
        "clear app data",
        "clear data?",
        "clear storage?",
        "delete data?",
        // The message, not the title: Vivo titles it "Clear data", the same words as the
        // Storage page's own button, and explains "...will be deleted and cannot be retrieved."
        "will be deleted",
    )

    /** Button and dialog wording for leaving, stopping or demoting the app. */
    private val TAMPER_ACTIONS = listOf(
        "force stop",
        "uninstall",
        "deactivate",
        "remove device admin",
    )

    private const val DESCRIPTION_PREFIX_LENGTH = 40
}
