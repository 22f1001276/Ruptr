package com.ruptr.app.services

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SafeAppsTest {
    private val bhim = "in.org.npci.upiapp"
    private val canara = "com.canarabank.mobility"
    private val amazon = "in.amazon.mShop.android.shopping"
    private val chrome = "com.android.chrome"
    private val telegram = "org.telegram.messenger"

    private fun compute(
        added: Set<String> = emptySet(),
        removed: Set<String> = emptySet(),
        installed: Set<String> = setOf(bhim, canara, amazon, chrome, telegram),
        neverSafe: Set<String> = setOf(chrome) + SafeApps.RISKY_CONTENT_PACKAGES,
    ) = SafeApps.compute(SafeApps.DEFAULT_SAFE_PACKAGES, added, removed, installed, neverSafe)

    @Test
    fun `installed finance, UPI and shopping apps are safe out of the box`() {
        assertEquals(setOf(bhim, canara, amazon), compute())
    }

    @Test
    fun `names come back exactly as installed, so Android can exclude them from the VPN`() {
        assertTrue(amazon in compute())
        assertFalse(amazon.lowercase() in compute())
    }

    @Test
    fun `apps that are not installed are left out`() {
        assertEquals(setOf(bhim), compute(installed = setOf(bhim)))
    }

    @Test
    fun `a browser is never safe, even when added or later made a default`() {
        assertFalse(chrome in compute(added = setOf(chrome)))
        val chromeAsDefault = SafeApps.compute(setOf(chrome), emptySet(), emptySet(), setOf(chrome), setOf(chrome))
        assertTrue(chromeAsDefault.isEmpty())
    }

    @Test
    fun `apps that can show any content are never safe`() {
        assertFalse(telegram in compute(added = setOf(telegram)))
        assertEquals(SafeApps.Refusal.CONTENT, SafeApps.refusalByName(telegram))
        assertEquals(SafeApps.Refusal.CONTENT, SafeApps.refusalByName("com.instagram.android"))
    }

    @Test
    fun `VPN, proxy, Tor and browser-named apps are refused by name`() {
        assertEquals(SafeApps.Refusal.CONTENT, SafeApps.refusalByName("com.example.freevpn"))
        assertEquals(SafeApps.Refusal.CONTENT, SafeApps.refusalByName("org.torproject.tor"))
        assertEquals(SafeApps.Refusal.CONTENT, SafeApps.refusalByName("com.example.socks_proxy"))
        assertEquals(SafeApps.Refusal.BROWSER, SafeApps.refusalByName("com.example.privatebrowser"))
        assertTrue(SafeApps.compute(emptySet(), setOf("com.example.freevpn"), emptySet(), setOf("com.example.freevpn"), emptySet()).isEmpty())
    }

    @Test
    fun `ordinary app names are not mistaken for risky ones`() {
        listOf(bhim, canara, "in.upstox.app", "com.investor.portfolio", "com.monitor.health", "com.zerodha.kite3")
            .forEach { assertNull(it, SafeApps.refusalByName(it)) }
    }

    @Test
    fun `the user can remove a built-in app and add their own`() {
        val myBank = "com.example.mybank"
        // Stored names may differ in case from the installed one; removal must still apply.
        val result = compute(added = setOf(myBank), removed = setOf(amazon.lowercase()), installed = setOf(bhim, amazon, myBank))
        assertEquals(setOf(bhim, myBank), result)
    }

    @Test
    fun `the built-in list never contains a browser or a risky app`() {
        SafeApps.DEFAULT_SAFE_PACKAGES.forEach { pkg ->
            assertNull(pkg, SafeApps.refusalByName(pkg))
            assertFalse(pkg, pkg in ProtectionPreferences.defaultMonitoredPackages)
        }
    }
}
