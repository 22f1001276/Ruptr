package com.ruptr.app.services

import java.nio.charset.StandardCharsets
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class DnsOverloadResponderTest {
    @Test
    fun `returns a local SERVFAIL when an IPv4 DNS request cannot enter the worker queue`() {
        val query = dnsQuery("example.com")
        val response = requireNotNull(DnsOverloadResponder.busyResponse(incomingIpv4Request(query)))
        val packet = requireNotNull(DnsPackets.parseIpv4Udp(response, response.size))

        assertArrayEquals(VIRTUAL_IPV4, packet.sourceAddress)
        assertArrayEquals(CLIENT_IPV4, packet.destinationAddress)
        assertEquals(53, packet.sourcePort)
        assertEquals(CLIENT_PORT, packet.destinationPort)
        assertEquals(2, packet.payload[3].toInt() and 0x0F)
        assertEquals("example.com", DnsPackets.parseQuestion(packet.payload)?.domain)
    }

    @Test
    fun `does not reply to packets addressed outside RUPTR virtual DNS`() {
        val query = dnsQuery("example.com")
        assertNull(DnsOverloadResponder.busyResponse(incomingIpv4Request(query, byteArrayOf(8, 8, 8, 8))))
    }

    @Test
    fun `returns a local SERVFAIL for IPv6 DNS overload too`() {
        val query = dnsQuery("example.com")
        val response = requireNotNull(DnsOverloadResponder.busyResponse(incomingIpv6Request(query)))
        val packet = requireNotNull(DnsPackets.parseIpv6Udp(response, response.size))

        assertArrayEquals(VIRTUAL_IPV6, packet.sourceAddress)
        assertArrayEquals(CLIENT_IPV6, packet.destinationAddress)
        assertEquals(53, packet.sourcePort)
        assertEquals(CLIENT_PORT, packet.destinationPort)
        assertEquals(2, packet.payload[3].toInt() and 0x0F)
    }

    private fun incomingIpv4Request(query: ByteArray, virtualAddress: ByteArray = VIRTUAL_IPV4): ByteArray {
        // Reuse the response builder in reverse to create a valid client-to-virtual-DNS packet.
        val reverseRequest = DnsPackets.Ipv4UdpPacket(
            sourceAddress = virtualAddress,
            destinationAddress = CLIENT_IPV4,
            sourcePort = 53,
            destinationPort = CLIENT_PORT,
            payload = query,
        )
        return DnsPackets.buildIpv4UdpResponse(reverseRequest, query)
    }

    private fun incomingIpv6Request(query: ByteArray): ByteArray {
        val reverseRequest = DnsPackets.Ipv6UdpPacket(
            sourceAddress = VIRTUAL_IPV6,
            destinationAddress = CLIENT_IPV6,
            sourcePort = 53,
            destinationPort = CLIENT_PORT,
            payload = query,
        )
        return DnsPackets.buildIpv6UdpResponse(reverseRequest, query)
    }

    private fun dnsQuery(domain: String): ByteArray {
        val question = ArrayList<Byte>()
        domain.split('.').forEach { label ->
            val bytes = label.toByteArray(StandardCharsets.US_ASCII)
            question += bytes.size.toByte()
            question += bytes.toList()
        }
        question += 0
        question += 0
        question += 1
        question += 0
        question += 1
        return byteArrayOf(
            0x12,
            0x34,
            0x01,
            0x00,
            0x00,
            0x01,
            0x00,
            0x00,
            0x00,
            0x00,
            0x00,
            0x00,
        ) + question.toByteArray()
    }

    private companion object {
        val VIRTUAL_IPV4 = byteArrayOf(10, 42, 0, 1)
        val CLIENT_IPV4 = byteArrayOf(10, 42, 0, 2)
        val VIRTUAL_IPV6 = byteArrayOf(
            0xFD.toByte(), 0x42, 0x72, 0x75, 0x70, 0x74, 0, 0,
            0, 0, 0, 0, 0, 0, 0, 1,
        )
        val CLIENT_IPV6 = byteArrayOf(
            0xFD.toByte(), 0x42, 0x72, 0x75, 0x70, 0x74, 0, 0,
            0, 0, 0, 0, 0, 0, 0, 2,
        )
        const val CLIENT_PORT = 49_000
    }
}
