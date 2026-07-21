package com.ruptr.app.services

import java.nio.charset.StandardCharsets
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class DnsPacketsTest {
    @Test
    fun `parses the first DNS question domain`() {
        val question = DnsPackets.parseQuestion(dnsQuery("sub.pornhub.com"))

        assertNotNull(question)
        assertEquals("sub.pornhub.com", question?.domain)
    }

    @Test
    fun `builds an NXDOMAIN response with the original transaction id`() {
        val query = dnsQuery("pornhub.com")
        val question = requireNotNull(DnsPackets.parseQuestion(query))

        val response = DnsPackets.nxdomainResponse(query, question)

        assertEquals(query[0], response[0])
        assertEquals(query[1], response[1])
        assertEquals(3, response[3].toInt() and 0x0F)
        assertEquals("pornhub.com", DnsPackets.parseQuestion(response)?.domain)
    }

    @Test
    fun `wraps DNS output as a reversed IPv4 UDP packet`() {
        val request = DnsPackets.Ipv4UdpPacket(
            sourceAddress = byteArrayOf(10, 42, 0, 2),
            destinationAddress = byteArrayOf(10, 42, 0, 1),
            sourcePort = 49_000,
            destinationPort = 53,
            payload = dnsQuery("cricbuzz.com"),
        )
        val response = DnsPackets.buildIpv4UdpResponse(request, request.payload)
        val parsed = requireNotNull(DnsPackets.parseIpv4Udp(response, response.size))

        assertArrayEquals(request.destinationAddress, parsed.sourceAddress)
        assertArrayEquals(request.sourceAddress, parsed.destinationAddress)
        assertEquals(53, parsed.sourcePort)
        assertEquals(49_000, parsed.destinationPort)
        assertArrayEquals(request.payload, parsed.payload)
    }

    @Test
    fun `rejects an incomplete packet`() {
        assertNull(DnsPackets.parseIpv4Udp(byteArrayOf(0x45, 0x00), 2))
    }

    @Test
    fun `wraps DNS output as a reversed IPv6 UDP packet`() {
        val request = DnsPackets.Ipv6UdpPacket(
            sourceAddress = byteArrayOf(0xFD.toByte(), 0x42, 0x72, 0x75, 0x70, 0x74, 0, 0, 0, 0, 0, 0, 0, 0, 0, 2),
            destinationAddress = byteArrayOf(0xFD.toByte(), 0x42, 0x72, 0x75, 0x70, 0x74, 0, 0, 0, 0, 0, 0, 0, 0, 0, 1),
            sourcePort = 49_000,
            destinationPort = 53,
            payload = dnsQuery("cricbuzz.com"),
        )
        val response = DnsPackets.buildIpv6UdpResponse(request, request.payload)
        val parsed = requireNotNull(DnsPackets.parseIpv6Udp(response, response.size))

        assertArrayEquals(request.destinationAddress, parsed.sourceAddress)
        assertArrayEquals(request.sourceAddress, parsed.destinationAddress)
        assertEquals(53, parsed.sourcePort)
        assertEquals(49_000, parsed.destinationPort)
        assertArrayEquals(request.payload, parsed.payload)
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
}
