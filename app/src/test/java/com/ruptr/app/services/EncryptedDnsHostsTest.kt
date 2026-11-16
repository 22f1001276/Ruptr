package com.ruptr.app.services

import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class EncryptedDnsHostsTest {
    @Test
    fun `refuses known public encrypted resolvers and their subdomains`() {
        listOf(
            "dns.google",
            "cloudflare-dns.com",
            "mozilla.cloudflare-dns.com",
            "chrome.cloudflare-dns.com",
            "dns.quad9.net",
            "abc123.dns.nextdns.io",
            "DNS.Google.",
        ).forEach { host -> assertTrue(host, EncryptedDnsHosts.isEncryptedDnsHost(host)) }
    }

    @Test
    fun `leaves ordinary names alone`() {
        listOf("google.com", "www.cloudflare.com", "quad9.net", "nextdns.io", "example.org")
            .forEach { host -> assertFalse(host, EncryptedDnsHosts.isEncryptedDnsHost(host)) }
    }

    @Test
    fun `refuses the device's own Private DNS provider even when it is not a known one`() {
        assertFalse(EncryptedDnsHosts.isEncryptedDnsHost("dns.example-home.net"))
        assertTrue(EncryptedDnsHosts.isEncryptedDnsHost("dns.example-home.net", "dns.example-home.net"))
    }

    @Test
    fun `warns about Private DNS only while the shield is up`() {
        val active = DnsShieldStatus(DnsShieldConnectionState.ACTIVE, privateDnsHost = "dns.google")
        assertNotNull(active.privateDnsWarning)
        assertTrue(active.detail.contains("dns.google"))
        assertNull(DnsShieldStatus(DnsShieldConnectionState.OFF, privateDnsHost = "dns.google").privateDnsWarning)
        assertNull(DnsShieldStatus(DnsShieldConnectionState.ACTIVE).privateDnsWarning)
    }
}
