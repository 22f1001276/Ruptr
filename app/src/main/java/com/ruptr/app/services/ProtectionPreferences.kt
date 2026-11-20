package com.ruptr.app.services

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import com.ruptr.app.data.BlocklistManager
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged

/** Single source of truth for the user-managed accessibility detection rules. */
object ProtectionPreferences {
    private const val PREFERENCES_NAME = "ruptr_protection"
    private const val KEY_MONITORED_PACKAGES = "monitored_packages"
    private const val KEY_BLOCKED_KEYWORDS = "blocked_keywords"
    private const val KEY_BLOCKED_DOMAINS = "blocked_domains"
    private const val KEY_SAFE_SEARCH_ENABLED = "safe_search_enabled"
    private const val KEY_DNS_SHIELD_ENABLED = "dns_shield_enabled"
    private const val KEY_REMOVED_BROWSERS = "removed_browsers"
    private const val KEY_SCREEN_GUARD_ENABLED = "screen_guard_enabled"
    private const val KEY_STRICT_DNS_ENABLED = "strict_dns_enabled"
    private const val KEY_TAMPER_GUARD_ENABLED = "tamper_guard_enabled"
    private const val KEY_TAMPER_PASS_UNTIL = "tamper_pass_until"
    private const val KEY_IMAGE_SEARCH_BLOCK_ENABLED = "image_search_block_enabled"
    private const val KEY_YOUTUBE_RESTRICTED_MODE = "youtube_restricted_mode"
    private const val TAMPER_PASS_MS = 3L * 60 * 1_000
    private const val MONITORED_CACHE_MS = 2L * 60 * 1_000

    val defaultMonitoredPackages = setOf(
        "com.android.chrome",
        "org.mozilla.firefox",
        "com.brave.browser",
        "com.duckduckgo.mobile.android",
        "org.mozilla.focus",
        "com.microsoft.emmx",
        // Preinstalled and popular alternatives. Listing a package that is not installed costs
        // nothing, while a missing one is an unprotected browser.
        "com.sec.android.app.sbrowser",
        "com.sec.android.app.sbrowser.beta",
        "com.chrome.beta",
        "com.chrome.dev",
        "com.chrome.canary",
        "org.mozilla.firefox_beta",
        "org.mozilla.fenix",
        "org.mozilla.klar",
        "com.brave.browser_beta",
        "com.opera.browser",
        "com.opera.mini.native",
        "com.opera.gx",
        "com.vivaldi.browser",
        "com.kiwibrowser.browser",
        "com.mi.globalbrowser",
        "com.android.browser",
        "com.heytap.browser",
        "com.vivo.browser",
        "com.huawei.browser",
        "com.yandex.browser",
        "com.uc.browser.en",
        "com.UCMobile.intl",
        "mark.via.gp",
        "org.torproject.torbrowser",
        "com.google.android.googlequicksearchbox",
    )
    val defaultBlockedKeywords = setOf(
        "pornhub",
        "xvideos",
        "xnxx",
        "redtube",
        "xxx",
        "porn",
        "nudes",
        "onlyfans",
        "hentai",
        "adult videos",
        "adult content",
        "porn videos",
        "live cams",
        "cam girls",
        "erotic videos",
        "sex stories",
        "nsfw",
        "sex videos",
        "escort",
    )

    /**
     * The chosen apps plus every installed browser the user has not removed. A browser installed
     * tomorrow is protected without a trip to Settings, so installing a new one is not a way
     * around the detector. This runs on every accessibility event, so the result is cached.
     */
    fun monitoredPackages(context: Context): Set<String> {
        val now = System.currentTimeMillis()
        monitoredCache?.takeIf { now - monitoredCacheAt in 0 until MONITORED_CACHE_MS }?.let { return it }
        val prefs = preferences(context)
        val chosen = BrowserContentMatcher.normalizedSet(
            prefs.getStringSet(KEY_MONITORED_PACKAGES, null),
            defaultMonitoredPackages,
        )
        val removed = prefs.getStringSet(KEY_REMOVED_BROWSERS, null).orEmpty()
        val effective = chosen + (installedBrowsers(context) - removed)
        monitoredCache = effective
        monitoredCacheAt = now
        return effective
    }

    /** Apps that offer to open any web link, which is what makes an app a browser. */
    internal fun installedBrowsers(context: Context): Set<String> = runCatching {
        val anyWebLink = Intent(Intent.ACTION_VIEW, Uri.parse("https://example.com"))
            .addCategory(Intent.CATEGORY_BROWSABLE)
        @Suppress("DEPRECATION")
        context.packageManager.queryIntentActivities(anyWebLink, PackageManager.MATCH_ALL)
            .mapNotNull { it.activityInfo?.packageName?.lowercase() }
            .filterNot { it == context.packageName }
            .toSet()
    }.getOrDefault(emptySet())

    fun blockedKeywords(context: Context): Set<String> = BrowserContentMatcher.normalizedSet(
        preferences(context).getStringSet(KEY_BLOCKED_KEYWORDS, null),
        defaultBlockedKeywords,
    )

    fun blockedDomains(context: Context): Set<String> {
        val domains = preferences(context).getStringSet(KEY_BLOCKED_DOMAINS, null)
            .orEmpty()
            .asSequence()
            .mapNotNull(BlocklistManager::normalizeDomainInput)
            .toSet()
        userBlockedDomainCache = domains
        return domains
    }

    /** Tiny user list, cached after the first lookup so the DNS hot path stays allocation-free. */
    fun isUserBlockedDomain(context: Context, domain: String): Boolean {
        val customDomains = userBlockedDomainCache ?: blockedDomains(context)
        return BlocklistManager.isBlocked(domain, customDomains)
    }

    /** On by default: explicit search terms are stopped as they are entered in a selected app. */
    fun safeSearchEnabled(context: Context): Boolean = preferences(context)
        .getBoolean(KEY_SAFE_SEARCH_ENABLED, true)

    fun setSafeSearchEnabled(context: Context, enabled: Boolean) {
        preferences(context).edit().putBoolean(KEY_SAFE_SEARCH_ENABLED, enabled).apply()
    }

    /**
     * Off by default. Screen Guard takes screenshots, so it only runs after the user has read
     * what it does and turned it on.
     */
    fun screenGuardEnabled(context: Context): Boolean = preferences(context)
        .getBoolean(KEY_SCREEN_GUARD_ENABLED, false)

    fun setScreenGuardEnabled(context: Context, enabled: Boolean) {
        preferences(context).edit().putBoolean(KEY_SCREEN_GUARD_ENABLED, enabled).apply()
    }

    /**
     * Off by default. In strict mode the shield refuses to resolve secure-DNS providers, which
     * closes that way around the blocklist but takes the connection down on a phone whose
     * Private DNS or browser is set to one of them. That trade is the user's to make.
     */
    fun strictDnsEnabled(context: Context): Boolean = preferences(context)
        .getBoolean(KEY_STRICT_DNS_ENABLED, false)

    fun setStrictDnsEnabled(context: Context, enabled: Boolean) {
        preferences(context).edit().putBoolean(KEY_STRICT_DNS_ENABLED, enabled).apply()
    }

    /**
     * Off by default. Tamper Guard sends the user back from the system screens that turn RUPTR's
     * protection off, so it is something a person chooses for themselves while calm.
     */
    fun tamperGuardEnabled(context: Context): Boolean = preferences(context)
        .getBoolean(KEY_TAMPER_GUARD_ENABLED, false)

    fun setTamperGuardEnabled(context: Context, enabled: Boolean) {
        preferences(context).edit()
            .putBoolean(KEY_TAMPER_GUARD_ENABLED, enabled)
            .remove(KEY_TAMPER_PASS_UNTIL)
            .apply()
    }

    /**
     * Opens a short window in which Tamper Guard stands aside. Granted only after the in-app
     * uninstall reflection, so the deliberate way out always works.
     */
    fun grantTamperPass(context: Context) {
        preferences(context).edit()
            .putLong(KEY_TAMPER_PASS_UNTIL, System.currentTimeMillis() + TAMPER_PASS_MS)
            .apply()
    }

    fun hasTamperPass(context: Context): Boolean {
        val until = preferences(context).getLong(KEY_TAMPER_PASS_UNTIL, 0L)
        val now = System.currentTimeMillis()
        // A clock moved backwards must not stretch the pass beyond its intended length.
        return until > now && until - now <= TAMPER_PASS_MS
    }

    /** Off by default: search engines' image and video tabs are blocked in monitored browsers. */
    fun imageSearchBlockEnabled(context: Context): Boolean = preferences(context)
        .getBoolean(KEY_IMAGE_SEARCH_BLOCK_ENABLED, false)

    fun setImageSearchBlockEnabled(context: Context, enabled: Boolean) {
        preferences(context).edit().putBoolean(KEY_IMAGE_SEARCH_BLOCK_ENABLED, enabled).apply()
    }

    /**
     * Off by default. YouTube's Restricted Mode, at either level, hides live streams from
     * search, so DNS Shield only forces it when the user picks a level.
     */
    internal fun youTubeRestrictedMode(context: Context): SafeSearchHosts.YouTubeMode {
        val stored = preferences(context).getString(KEY_YOUTUBE_RESTRICTED_MODE, null)
        return SafeSearchHosts.YouTubeMode.entries.firstOrNull { it.name == stored }
            ?: SafeSearchHosts.YouTubeMode.OFF
    }

    internal fun setYouTubeRestrictedMode(context: Context, mode: SafeSearchHosts.YouTubeMode) {
        preferences(context).edit().putString(KEY_YOUTUBE_RESTRICTED_MODE, mode.name).apply()
    }

    /** The user's one-time choice to keep the approved VPN shield running. */
    fun dnsShieldEnabled(context: Context): Boolean = preferences(context)
        .getBoolean(KEY_DNS_SHIELD_ENABLED, false)

    fun hasDnsShieldPreference(context: Context): Boolean = preferences(context)
        .contains(KEY_DNS_SHIELD_ENABLED)

    fun setDnsShieldEnabled(context: Context, enabled: Boolean) {
        preferences(context).edit().putBoolean(KEY_DNS_SHIELD_ENABLED, enabled).apply()
    }

    fun observeSafeSearchEnabled(context: Context): Flow<Boolean> = callbackFlow {
        val prefs = preferences(context)
        val listener = android.content.SharedPreferences.OnSharedPreferenceChangeListener { _, key ->
            if (key == KEY_SAFE_SEARCH_ENABLED) trySend(safeSearchEnabled(context))
        }
        trySend(safeSearchEnabled(context))
        prefs.registerOnSharedPreferenceChangeListener(listener)
        awaitClose { prefs.unregisterOnSharedPreferenceChangeListener(listener) }
    }.distinctUntilChanged()

    fun saveMonitoredPackages(context: Context, packages: Set<String>) {
        val chosen = BrowserContentMatcher.normalizedSet(packages, defaultMonitoredPackages)
        preferences(context).edit()
            .putStringSet(KEY_MONITORED_PACKAGES, chosen)
            // Remember a browser the user took out, so auto-protection does not add it back.
            .putStringSet(KEY_REMOVED_BROWSERS, installedBrowsers(context) - chosen)
            .apply()
        monitoredCache = null
        // A newly monitored app may have been on the safe list; it can no longer be.
        SafeApps.changed(context)
    }

    fun saveBlockedKeywords(context: Context, keywords: Set<String>) {
        preferences(context).edit()
            .putStringSet(
                KEY_BLOCKED_KEYWORDS,
                BrowserContentMatcher.normalizedSet(keywords, defaultBlockedKeywords),
            )
            .apply()
    }

    fun saveBlockedDomains(context: Context, domains: Set<String>) {
        val normalized = domains.asSequence()
            .mapNotNull(BlocklistManager::normalizeDomainInput)
            .toSet()
        preferences(context).edit()
            .putStringSet(KEY_BLOCKED_DOMAINS, normalized)
            .apply()
        userBlockedDomainCache = normalized
    }

    fun restoreDefaults(context: Context) {
        preferences(context).edit()
            .remove(KEY_MONITORED_PACKAGES)
            .remove(KEY_BLOCKED_KEYWORDS)
            .remove(KEY_BLOCKED_DOMAINS)
            .remove(KEY_SAFE_SEARCH_ENABLED)
            .remove(KEY_REMOVED_BROWSERS)
            .apply()
        userBlockedDomainCache = emptySet()
        monitoredCache = null
        // A newly monitored app may have been on the safe list; it can no longer be.
        SafeApps.changed(context)
    }

    @Volatile
    private var monitoredCache: Set<String>? = null

    @Volatile
    private var monitoredCacheAt = 0L

    @Volatile
    private var userBlockedDomainCache: Set<String>? = null

    private fun preferences(context: Context) = context.applicationContext
        .getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)
}
