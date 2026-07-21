package com.ruptr.app.services

import java.net.InetAddress
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class DnsShieldNetworkSelectorTest {
    private val tunnelDns = byteArrayOf(10, 42, 0, 1)

    @Test
    fun `reports no network when Android has no usable route`() {
        val selection = DnsShieldNetworkSelector.select<String>(
            network = null,
            dnsServers = listOf(InetAddress.getByName("1.1.1.1")),
            tunnelDnsAddress = tunnelDns,
        )

        assertEquals(DnsShieldNetworkSelector.Selection.NoNetwork, selection)
    }

    @Test
    fun `selects IPv6 DNS when it is the network resolver`() {
        val selection = DnsShieldNetworkSelector.select(
            network = "wifi",
            dnsServers = listOf(InetAddress.getByName("2606:4700:4700::1111")),
            tunnelDnsAddress = tunnelDns,
        )

        assertTrue(selection is DnsShieldNetworkSelector.Selection.Ready)
        selection as DnsShieldNetworkSelector.Selection.Ready<String>
        assertEquals("2606:4700:4700:0:0:0:0:1111", selection.resolver.hostAddress)
    }

    @Test
    fun `ignores the virtual tunnel resolver and selects the physical resolver`() {
        val selection = DnsShieldNetworkSelector.select(
            network = "wifi",
            dnsServers = listOf(
                InetAddress.getByName("10.42.0.1"),
                InetAddress.getByName("192.168.1.1"),
            ),
            tunnelDnsAddress = tunnelDns,
        )

        assertTrue(selection is DnsShieldNetworkSelector.Selection.Ready)
        selection as DnsShieldNetworkSelector.Selection.Ready<String>
        assertEquals("wifi", selection.network)
        assertEquals("192.168.1.1", selection.resolver.hostAddress)
    }

    @Test
    fun `a recovered mobile network receives its own resolver after a wifi loss`() {
        val wifi = DnsShieldNetworkSelector.select(
            network = "wifi",
            dnsServers = listOf(InetAddress.getByName("192.168.1.1")),
            tunnelDnsAddress = tunnelDns,
        )
        val mobile = DnsShieldNetworkSelector.select(
            network = "mobile",
            dnsServers = listOf(InetAddress.getByName("10.0.0.1")),
            tunnelDnsAddress = tunnelDns,
        )

        assertEquals("wifi", (wifi as DnsShieldNetworkSelector.Selection.Ready<String>).network)
        assertEquals("mobile", (mobile as DnsShieldNetworkSelector.Selection.Ready<String>).network)
        assertEquals("10.0.0.1", mobile.resolver.hostAddress)
    }
}
