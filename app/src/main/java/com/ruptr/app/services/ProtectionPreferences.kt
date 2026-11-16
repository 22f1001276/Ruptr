package com.ruptr.app.services

import android.content.Context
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

    fun monitoredPackages(context: Context): Set<String> = BrowserContentMatcher.normalizedSet(
        preferences(context).getStringSet(KEY_MONITORED_PACKAGES, null),
        defaultMonitoredPackages,
    )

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
        preferences(context).edit()
            .putStringSet(
                KEY_MONITORED_PACKAGES,
                BrowserContentMatcher.normalizedSet(packages, defaultMonitoredPackages),
            )
            .apply()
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
            .apply()
        userBlockedDomainCache = emptySet()
    }

    @Volatile
    private var userBlockedDomainCache: Set<String>? = null

    private fun preferences(context: Context) = context.applicationContext
        .getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)
}
