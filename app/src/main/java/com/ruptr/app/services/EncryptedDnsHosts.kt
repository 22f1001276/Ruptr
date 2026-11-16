package com.ruptr.app.services

import com.ruptr.app.data.BlocklistManager

/**
 * Hostnames of public encrypted-DNS (DoH/DoT) resolvers.
 *
 * A browser's "Secure DNS" setting and Android's Private DNS both look up one of these names
 * first, then send every later lookup to it over an encrypted channel the shield never sees.
 * Refusing to resolve the name makes that channel unavailable, so lookups either fall back to the
 * filtered path or fail, instead of silently going around the blocklist.
 *
 * This cannot stop a resolver that is configured by IP address or that ships its own bootstrap
 * address; those never ask the system resolver for a name.
 */
internal object EncryptedDnsHosts {
    /** True for a known public resolver, or for the device's own configured Private DNS host. */
    fun isEncryptedDnsHost(domain: String, privateDnsHost: String? = null): Boolean {
        val host = domain.lowercase().trimEnd('.')
        if (privateDnsHost != null && host == privateDnsHost) return true
        return BlocklistManager.isBlocked(host, RESOLVER_HOSTS)
    }

    /** Each entry also covers its subdomains, such as `family.cloudflare-dns.com`. */
    private val RESOLVER_HOSTS = setOf(
        "dns.google",
        "dns.google.com",
        "cloudflare-dns.com",
        "one.one.one.one",
        "dns.quad9.net",
        "dns9.quad9.net",
        "dns10.quad9.net",
        "dns11.quad9.net",
        "doh.opendns.com",
        "doh.familyshield.opendns.com",
        "dns.adguard.com",
        "dns-family.adguard.com",
        "dns-unfiltered.adguard.com",
        "dns.adguard-dns.com",
        "family.adguard-dns.com",
        "unfiltered.adguard-dns.com",
        "d.adguard-dns.com",
        "dns.nextdns.io",
        "doh.cleanbrowsing.org",
        "doh.dns.sb",
        "dns.mullvad.net",
        "doh.mullvad.net",
        "dns.controld.com",
        "freedns.controld.com",
        "doh.libredns.gr",
        "dns.switch.ch",
        "doh.xfinity.com",
        "public.dns.iij.jp",
        "doh.applied-privacy.net",
        "dns.alidns.com",
        "doh.pub",
        "doh.360.cn",
    )
}
