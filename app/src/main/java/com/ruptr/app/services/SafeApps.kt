package com.ruptr.app.services

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import java.util.Locale

/**
 * Apps RUPTR stays completely out of: banking, UPI, brokerage and shopping apps refuse to run
 * while they see a VPN or an enabled accessibility service, and they are not where explicit
 * content is found.
 *
 * Safe apps are left out of DNS Shield, ignored by the detector and Screen Guard, and (when the
 * user has granted it) RUPTR's accessibility switches itself off while one is in front.
 *
 * The one rule that keeps this from becoming a way around protection: an app that can show any
 * content is never safe. That covers every browser, social, chat and content apps, and the
 * system screens that can switch RUPTR off. It is checked every time the list is read, so an app
 * that later learns to open web links drops out by itself.
 */
object SafeApps {
    private const val PREFERENCES_NAME = "ruptr_protection"
    private const val KEY_ADDED = "safe_apps_added"
    private const val KEY_REMOVED_DEFAULTS = "safe_apps_removed_defaults"
    private const val CACHE_MS = 2L * 60 * 1_000

    enum class Refusal { BROWSER, CONTENT, SYSTEM }

    /**
     * UPI, banking and brokerage apps. Many of them refuse to run while any accessibility service
     * is on, so by default the detector steps aside while one is open ([DetectorStepAside]).
     */
    val FINANCE_PACKAGES: Set<String> = setOf(
        // UPI and wallets
        "in.org.npci.upiapp", // BHIM
        "com.google.android.apps.nbu.paisa.user", // Google Pay
        "com.phonepe.app",
        "net.one97.paytm",
        "com.dreamplug.androidapp", // CRED
        "com.mobikwik_new",
        "com.freecharge.android",
        "com.navi.android",
        // Banks
        "com.canarabank.mobility",
        "com.sbi.lotusintouch", // YONO SBI
        "com.sbi.SBIFreedomPlus",
        "com.sbi.upi", // BHIM SBI Pay
        "com.snapwork.hdfc",
        "com.hdfcbank.payzapp",
        "com.csam.icici.bank.imobile",
        "com.axis.mobile",
        "com.msf.kbank.mobile", // Kotak
        "com.bankofbaroda.mconnect",
        "com.pnb.pnbone",
        "com.unionbank.ecommerce.mobile.android",
        "com.idbibank.abhay_card",
        "com.indusind.indie",
        "com.fedbank.fedmobile",
        "com.idfcfirstbank.optimus",
        "com.yesbank.iris",
        "com.jupiter.money",
        "com.epifi.paisa", // Fi
        // Brokerage and investing
        "in.upstox.app",
        "com.zerodha.kite3",
        "com.nextbillion.groww",
        "com.msf.angelmobile",
        "com.paytmmoney",
        "com.dhan.live",
        "com.zerodha.coin",
    )

    /** Finance, UPI, banking, brokerage and shopping apps, safe out of the box when installed. */
    val DEFAULT_SAFE_PACKAGES: Set<String> = FINANCE_PACKAGES + setOf(
        // Shopping and delivery
        "in.amazon.mShop.android.shopping",
        "com.flipkart.android",
        "com.myntra.android",
        "com.meesho.supply",
        "com.snapdeal.main",
        "com.jpl.jiomart",
        "com.ril.ajio",
        "com.nykaa.app",
        "in.swiggy.android",
        "com.application.zomato",
        "com.grofers.customerapp", // Blinkit
        "com.zeptoconsumerapp",
        "com.bigbasket.mobileapp",
        "com.dmart.app",
    )

    /** Apps that can show anyone anything. Never safe, whatever the user picks. */
    val RISKY_CONTENT_PACKAGES: Set<String> = setOf(
        "com.reddit.frontpage",
        "org.telegram.messenger",
        "org.telegram.messenger.web",
        "org.thunderdog.challegram",
        "org.telegram.plus",
        "com.twitter.android",
        "com.instagram.android",
        "com.instagram.barcelona", // Threads
        "com.facebook.katana",
        "com.facebook.lite",
        "com.snapchat.android",
        "com.zhiliaoapp.musically", // TikTok
        "com.ss.android.ugc.trill",
        "com.discord",
        "com.tumblr",
        "com.pinterest",
        "com.google.android.youtube",
        "app.revanced.android.youtube",
        "com.vanced.android.youtube",
        "com.ninegag.android.app",
        "com.imgur.mobile",
        "com.whatsapp", // links and forwarded media from anyone
        "com.bsky.app",
        "org.joinmastodon.android",
        "com.quora.android",
        "com.sharechat.app",
        "in.mohalla.sharechat",
        "com.eterno", // Dailyhunt
        "com.moj.app",
        "in.mohalla.video",
        "com.mxtech.videoplayer.ad",
    )

    /** Name parts of VPN, proxy, Tor and DNS-changer apps and browsers; leaving them out opens a hole. */
    private val RISKY_NAME_SEGMENTS = setOf("vpn", "proxy", "tor", "dns", "browser")
    private val RISKY_NAME_SUFFIXES = listOf("vpn", "proxy", "browser")

    /**
     * The set RUPTR stays out of: defaults the user has not removed, plus additions, limited to
     * installed apps, minus every app that may never be safe.
     *
     * Names are compared ignoring case but returned exactly as installed: Android's VPN exclusion
     * needs the real name ("in.amazon.mShop…"), and a lowercased one silently matches nothing.
     */
    internal fun compute(
        defaults: Set<String>,
        added: Set<String>,
        removedDefaults: Set<String>,
        installed: Set<String>,
        neverSafe: Set<String>,
    ): Set<String> {
        val removed = removedDefaults.mapTo(mutableSetOf(), ::lower)
        val never = neverSafe.mapTo(mutableSetOf(), ::lower)
        val wanted = (defaults.filterNot { lower(it) in removed } + added).mapTo(mutableSetOf(), ::lower)
        return installed.filterTo(mutableSetOf()) { pkg ->
            val name = lower(pkg)
            name in wanted && name !in never && refusalByName(name) == null
        }
    }

    private fun lower(value: String) = value.lowercase(Locale.ROOT)

    /** Why an app can never be safe, judged from its name alone; null when the name is fine. */
    internal fun refusalByName(packageName: String): Refusal? {
        val pkg = packageName.lowercase(Locale.ROOT)
        if (pkg in RISKY_CONTENT_PACKAGES) return Refusal.CONTENT
        val segments = pkg.split('.', '_')
        if (segments.any { it.endsWith("browser") }) return Refusal.BROWSER
        val risky = segments.any { segment ->
            segment in RISKY_NAME_SEGMENTS || RISKY_NAME_SUFFIXES.any(segment::endsWith)
        }
        return if (risky) Refusal.CONTENT else null
    }

    fun effective(context: Context): Set<String> {
        val now = System.currentTimeMillis()
        cache?.takeIf { now - cachedAt in 0 until CACHE_MS }?.let { return it }
        val prefs = preferences(context)
        val installed = launchablePackages(context)
        val result = compute(
            defaults = DEFAULT_SAFE_PACKAGES,
            added = prefs.getStringSet(KEY_ADDED, null).orEmpty(),
            removedDefaults = prefs.getStringSet(KEY_REMOVED_DEFAULTS, null).orEmpty(),
            installed = installed,
            neverSafe = neverSafe(context),
        )
        cache = result
        cacheLowercase = result.mapTo(mutableSetOf(), ::lower)
        cachedAt = now
        return result
    }

    fun isSafe(context: Context, packageName: String?): Boolean {
        if (packageName.isNullOrBlank()) return false
        effective(context)
        return lower(packageName) in cacheLowercase
    }

    /** Why [packageName] cannot be added, or null when it can. */
    fun refusal(context: Context, packageName: String): Refusal? {
        val pkg = lower(packageName)
        if (browsers(context).any { lower(it) == pkg }) return Refusal.BROWSER
        if (systemPackages(context).any { lower(it) == pkg }) return Refusal.SYSTEM
        return refusalByName(pkg)
    }

    fun isDefault(packageName: String): Boolean =
        DEFAULT_SAFE_PACKAGES.any { it.equals(packageName, ignoreCase = true) }

    fun add(context: Context, packageName: String) {
        val pkg = packageName
        if (refusal(context, pkg) != null) return
        val prefs = preferences(context)
        prefs.edit()
            .putStringSet(KEY_ADDED, prefs.getStringSet(KEY_ADDED, null).orEmpty() + pkg)
            .putStringSet(KEY_REMOVED_DEFAULTS, prefs.getStringSet(KEY_REMOVED_DEFAULTS, null).orEmpty() - pkg)
            .apply()
        changed(context)
    }

    fun remove(context: Context, packageName: String) {
        val pkg = packageName
        val prefs = preferences(context)
        val editor = prefs.edit()
            .putStringSet(
                KEY_ADDED,
                prefs.getStringSet(KEY_ADDED, null).orEmpty().filterNot { it.equals(pkg, ignoreCase = true) }.toSet(),
            )
        if (isDefault(pkg)) {
            editor.putStringSet(KEY_REMOVED_DEFAULTS, prefs.getStringSet(KEY_REMOVED_DEFAULTS, null).orEmpty() + pkg)
        }
        editor.apply()
        changed(context)
    }

    /** Drops the cache and rebuilds DNS Shield so its exclusions match the list. */
    fun changed(context: Context) {
        invalidate()
        RuptrVpnService.reload(context.applicationContext)
    }

    fun invalidate() {
        cache = null
    }

    private fun neverSafe(context: Context): Set<String> =
        browsers(context) + systemPackages(context) + RISKY_CONTENT_PACKAGES

    private fun browsers(context: Context): Set<String> =
        ProtectionPreferences.installedBrowsers(context) +
            ProtectionPreferences.defaultMonitoredPackages +
            ProtectionPreferences.monitoredPackages(context)

    private fun systemPackages(context: Context): Set<String> =
        TamperGuardPolicy.GUARDED_PACKAGES + TamperGuardPolicy.UNINSTALL_PROMPT_PACKAGES +
            homePackages(context) + context.packageName.lowercase(Locale.ROOT) +
            setOf("android", "com.android.systemui")

    private fun homePackages(context: Context): Set<String> = runCatching {
        val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        @Suppress("DEPRECATION")
        context.packageManager.queryIntentActivities(home, PackageManager.MATCH_DEFAULT_ONLY)
            .mapNotNull { it.activityInfo?.packageName?.lowercase(Locale.ROOT) }
            .toSet()
    }.getOrDefault(emptySet())

    private fun launchablePackages(context: Context): Set<String> = runCatching {
        val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        @Suppress("DEPRECATION")
        context.packageManager.queryIntentActivities(launcher, PackageManager.MATCH_ALL)
            .mapNotNull { it.activityInfo?.packageName }
            .toSet()
    }.getOrDefault(emptySet())

    @Volatile
    private var cache: Set<String>? = null

    @Volatile
    private var cacheLowercase: Set<String> = emptySet()

    @Volatile
    private var cachedAt = 0L

    private fun preferences(context: Context) = context.applicationContext
        .getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)
}
