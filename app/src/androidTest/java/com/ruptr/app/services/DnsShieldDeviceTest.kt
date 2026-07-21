package com.ruptr.app.services

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import java.net.InetAddress
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Runs on a real device after the user has enabled RUPTR DNS Shield. It uses Android's resolver,
 * the same DNS path used by selected browser apps, rather than a raw socket that bypasses a
 * DNS-only partial-route VPN.
 */
@RunWith(AndroidJUnit4::class)
class DnsShieldDeviceTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun shieldFiltersAndForwardsOnRequestedTransport() {
        val connectivity = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val expectedTransport = InstrumentationRegistry.getArguments().getString("network_case")
        val underlying = findUnderlyingNetwork(connectivity, expectedTransport)
        val linkProperties = connectivity.getLinkProperties(underlying)
        assertNotNull("The selected transport has no link properties.", linkProperties)
        assertTrue(
            "The selected transport needs a DNS resolver.",
            requireNotNull(linkProperties).dnsServers.isNotEmpty(),
        )

        // Verifies a direct adult-domain navigation without depending on a keyword search.
        val blocked = runCatching { InetAddress.getAllByName("xhamster.com") }
        assertTrue(
            "The blocked domain resolved through Android's active DNS path.",
            blocked.exceptionOrNull() is java.net.UnknownHostException,
        )
        val allowed = InetAddress.getAllByName("example.com")
        assertTrue("A safe domain should resolve through Android's active DNS path.", allowed.isNotEmpty())
    }

    @Suppress("DEPRECATION")
    private fun findUnderlyingNetwork(
        connectivity: ConnectivityManager,
        expectedTransport: String?,
    ): Network {
        val expected = expectedTransport?.trim()?.lowercase()?.takeIf { it.isNotEmpty() }
        val network = connectivity.allNetworks.firstOrNull { network ->
            val capabilities = connectivity.getNetworkCapabilities(network) ?: return@firstOrNull false
            !capabilities.hasTransport(NetworkCapabilities.TRANSPORT_VPN) &&
                capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) &&
                when (expected) {
                    null, "any" -> true
                    "wifi" -> capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
                    "mobile" -> capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)
                    else -> false
                }
        }
        assertNotNull(
            "No validated ${expected ?: "underlying"} network is available. Switch the device first.",
            network,
        )
        return requireNotNull(network)
    }

}
