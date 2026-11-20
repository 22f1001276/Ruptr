package com.ruptr.app.services

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Telephony
import android.telecom.TelecomManager

/** Local state for the optional allow-list-only focus barrier. */
object BlockModePreferences {
    private const val PREFERENCES_NAME = "ruptr_block_mode"
    private const val KEY_ENABLED = "block_mode_enabled"
    private const val KEY_WHITELIST = "block_mode_whitelist"

    private val recommendedPackages = setOf(
        "com.google.android.youtube",
        "com.google.android.gm",
        "com.android.dialer",
        "com.google.android.dialer",
        "com.android.contacts",
        "com.android.messaging",
        "com.google.android.apps.messaging",
        "com.android.calculator2",
        "com.google.android.calculator",
        "com.google.android.apps.docs",
        "com.google.android.apps.pdfviewer",
        "com.google.android.apps.nbu.files",
        "com.adobe.reader",
        "com.google.android.calendar",
        "com.google.android.keep",
        "com.google.android.apps.tasks",
        "com.google.android.apps.docs.editors.docs",
        "com.google.android.apps.docs.editors.sheets",
        "com.google.android.apps.docs.editors.slides",
        "com.microsoft.office.officehubrow",
        "com.microsoft.office.outlook",
    )

    private val systemPackages = setOf(
        "android",
        "com.android.systemui",
        "com.android.settings",
        // Permanent escape hatches. The Vivo launcher declares its activity under
        // com.bbk.launcher2 even though the installed package is com.android.launcher3.
        "com.android.launcher3",
        "com.bbk.launcher2",
        "com.google.android.permissioncontroller",
        "com.android.permissioncontroller",
    )

    @Volatile
    private var recommendedWhitelistCache: Set<String>? = null

    @Volatile
    private var essentialSystemPackagesCache: Set<String>? = null

    fun isEnabled(context: Context): Boolean = preferences(context).getBoolean(KEY_ENABLED, false)

    fun setEnabled(context: Context, enabled: Boolean) {
        preferences(context).edit().putBoolean(KEY_ENABLED, enabled).apply()
    }

    fun whitelistedPackages(context: Context): Set<String> = preferences(context)
        .getStringSet(KEY_WHITELIST, null)
        ?.map(String::lowercase)
        ?.toSet()
        ?: recommendedInstalledPackages(context)

    fun saveWhitelistedPackages(context: Context, packages: Set<String>) {
        preferences(context).edit()
            .putStringSet(KEY_WHITELIST, packages.map(String::lowercase).toSet())
            .apply()
    }

    /**
     * Keeps RUPTR, the Home surface, and basic system UI reachable at all times. This is a focus
     * barrier for non-whitelisted apps, never a device lockout mechanism.
     */
    fun isAllowedPackage(context: Context, packageName: String): Boolean {
        val normalized = packageName.lowercase()
        return normalized == context.packageName ||
            normalized in systemPackages ||
            isHomePackage(context, normalized) ||
            normalized in whitelistedPackages(context) ||
            normalized in essentialSystemPackages(context) ||
            // Payments and essentials stay reachable during Block Mode.
            SafeApps.isSafe(context, normalized)
    }

    private fun recommendedInstalledPackages(context: Context): Set<String> {
        recommendedWhitelistCache?.let { return it }
        return synchronized(this) {
            recommendedWhitelistCache ?: buildRecommendedWhitelist(context).also {
                recommendedWhitelistCache = it
            }
        }
    }

    private fun buildRecommendedWhitelist(context: Context): Set<String> {
        val packageManager = context.packageManager
        return recommendedPackages.filterTo(linkedSetOf()) { packageName ->
            runCatching {
                packageManager.getApplicationInfo(packageName, 0)
                true
            }.getOrDefault(false)
        }.apply { addAll(essentialSystemPackages(context)) }
    }

    private fun essentialSystemPackages(context: Context): Set<String> {
        essentialSystemPackagesCache?.let { return it }
        return synchronized(this) {
            essentialSystemPackagesCache ?: buildSet {
                resolvePackage(context, Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME))?.let(::add)
                context.getSystemService(TelecomManager::class.java)?.defaultDialerPackage?.let(::add)
                Telephony.Sms.getDefaultSmsPackage(context)?.let(::add)
            }.also { essentialSystemPackagesCache = it }
        }
    }

    /**
     * The Home surface is a permanent safety exit from Block Mode. Resolve it live instead of
     * relying solely on the startup cache: some Android skins finish choosing their launcher
     * after AccessibilityService connects, which previously allowed a stale empty cache to trap
     * the Home screen behind the barrier.
     */
    private fun isHomePackage(context: Context, packageName: String): Boolean {
        val packageManager = context.packageManager
        val homeIntent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        return runCatching {
            packageManager.queryIntentActivities(homeIntent, PackageManager.MATCH_DEFAULT_ONLY)
                .any { it.activityInfo.packageName.equals(packageName, ignoreCase = true) } ||
                packageManager.resolveActivity(homeIntent, PackageManager.MATCH_DEFAULT_ONLY)
                    ?.activityInfo
                    ?.packageName
                    ?.equals(packageName, ignoreCase = true) == true
        }.getOrDefault(false)
    }

    private fun resolvePackage(context: Context, intent: Intent): String? = runCatching {
        context.packageManager.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)
            ?.activityInfo
            ?.packageName
    }.getOrNull()

    private fun preferences(context: Context) = context.applicationContext
        .getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)
}
