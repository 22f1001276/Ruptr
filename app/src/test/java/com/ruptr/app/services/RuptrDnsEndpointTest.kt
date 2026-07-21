package com.ruptr.app.services

import java.net.InetAddress
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RuptrDnsEndpointTest {
    @Test
    fun `accepts both virtual DNS endpoints on port 53`() {
        assertTrue(RuptrDnsEndpoint.accepts(byteArrayOf(10, 42, 0, 1), 53))
        assertTrue(
            RuptrDnsEndpoint.accepts(
                byteArrayOf(
                    0xFD.toByte(), 0x42, 0x72, 0x75, 0x70, 0x74, 0, 0,
                    0, 0, 0, 0, 0, 0, 0, 1,
                ),
                53,
            ),
        )
    }

    @Test
    fun `does not accept the network resolver or encrypted DNS ports`() {
        assertFalse(RuptrDnsEndpoint.accepts(byteArrayOf(8, 8, 8, 8), 53))
        assertFalse(RuptrDnsEndpoint.accepts(byteArrayOf(10, 42, 0, 1), 853))
    }

    @Test
    fun `does not allow a virtual endpoint to become an upstream resolver`() {
        assertTrue(RuptrDnsEndpoint.isEndpoint(InetAddress.getByName("10.42.0.1")))
        assertTrue(RuptrDnsEndpoint.isEndpoint(InetAddress.getByName("fd42:7275:7074::1")))
        assertFalse(RuptrDnsEndpoint.isEndpoint(InetAddress.getByName("1.1.1.1")))
    }
}
