package com.ruptr.app.services

import java.nio.charset.StandardCharsets
import java.util.Locale

/** Small, bounded parser/writer for the IPv4 UDP DNS packets used by the DNS-only VPN. */
internal object DnsPackets {
    private const val IPV4_HEADER_BYTES = 20
    private const val IPV6_HEADER_BYTES = 40
    private const val UDP_HEADER_BYTES = 8
    private const val DNS_HEADER_BYTES = 12
    private const val UDP_PROTOCOL = 17

    data class Ipv4UdpPacket(
        val sourceAddress: ByteArray,
        val destinationAddress: ByteArray,
        val sourcePort: Int,
        val destinationPort: Int,
        val payload: ByteArray,
    )

    data class Ipv6UdpPacket(
        val sourceAddress: ByteArray,
        val destinationAddress: ByteArray,
        val sourcePort: Int,
        val destinationPort: Int,
        val payload: ByteArray,
    )

    data class Question(
        val domain: String,
        val encodedQuestion: ByteArray,
    )

    fun parseIpv4Udp(packet: ByteArray, length: Int): Ipv4UdpPacket? {
        if (length < IPV4_HEADER_BYTES || unsigned(packet[0]) ushr 4 != 4) return null

        val headerBytes = (unsigned(packet[0]) and 0x0F) * 4
        val totalBytes = readU16(packet, 2)
        if (headerBytes < IPV4_HEADER_BYTES || totalBytes > length || totalBytes < headerBytes + UDP_HEADER_BYTES) {
            return null
        }
        if (unsigned(packet[9]) != UDP_PROTOCOL || readU16(packet, 6) and 0x1FFF != 0) return null

        val udpOffset = headerBytes
        val udpBytes = readU16(packet, udpOffset + 4)
        if (udpBytes < UDP_HEADER_BYTES || udpOffset + udpBytes > totalBytes) return null

        return Ipv4UdpPacket(
            sourceAddress = packet.copyOfRange(12, 16),
            destinationAddress = packet.copyOfRange(16, 20),
            sourcePort = readU16(packet, udpOffset),
            destinationPort = readU16(packet, udpOffset + 2),
            payload = packet.copyOfRange(udpOffset + UDP_HEADER_BYTES, udpOffset + udpBytes),
        )
    }

    /** Parses the normal fixed-header IPv6 UDP form used by Android DNS clients. */
    fun parseIpv6Udp(packet: ByteArray, length: Int): Ipv6UdpPacket? {
        if (length < IPV6_HEADER_BYTES || unsigned(packet[0]) ushr 4 != 6) return null
        if (unsigned(packet[6]) != UDP_PROTOCOL) return null

        val payloadBytes = readU16(packet, 4)
        val totalBytes = IPV6_HEADER_BYTES + payloadBytes
        if (totalBytes > length || payloadBytes < UDP_HEADER_BYTES) return null

        val udpOffset = IPV6_HEADER_BYTES
        val udpBytes = readU16(packet, udpOffset + 4)
        if (udpBytes < UDP_HEADER_BYTES || udpOffset + udpBytes > totalBytes) return null

        return Ipv6UdpPacket(
            sourceAddress = packet.copyOfRange(8, 24),
            destinationAddress = packet.copyOfRange(24, 40),
            sourcePort = readU16(packet, udpOffset),
            destinationPort = readU16(packet, udpOffset + 2),
            payload = packet.copyOfRange(udpOffset + UDP_HEADER_BYTES, udpOffset + udpBytes),
        )
    }

    fun parseQuestion(message: ByteArray): Question? {
        if (message.size < DNS_HEADER_BYTES || readU16(message, 4) == 0) return null

        val labels = mutableListOf<String>()
        var cursor = DNS_HEADER_BYTES
        var questionNameEnd = -1
        var jumps = 0

        while (cursor < message.size && jumps++ < 16) {
            val labelLength = unsigned(message[cursor])
            when {
                labelLength == 0 -> {
                    if (questionNameEnd == -1) questionNameEnd = cursor + 1
                    break
                }
                labelLength and 0xC0 == 0xC0 -> {
                    if (cursor + 1 >= message.size) return null
                    if (questionNameEnd == -1) questionNameEnd = cursor + 2
                    cursor = ((labelLength and 0x3F) shl 8) or unsigned(message[cursor + 1])
                    if (cursor >= message.size) return null
                }
                labelLength > 63 || cursor + labelLength >= message.size -> return null
                else -> {
                    labels += String(message, cursor + 1, labelLength, StandardCharsets.US_ASCII)
                    cursor += labelLength + 1
                }
            }
        }

        if (questionNameEnd == -1 || questionNameEnd + 4 > message.size) return null
        val domain = labels.joinToString(".").lowercase(Locale.ROOT).trimEnd('.')
        if (domain.isEmpty()) return null

        return Question(
            domain = domain,
            encodedQuestion = message.copyOfRange(DNS_HEADER_BYTES, questionNameEnd + 4),
        )
    }

    /**
     * Builds a one-question query for [domain] that reuses the transaction ID of [template], so
     * the upstream reply can be matched to the lookup that caused it.
     */
    fun buildQuery(template: ByteArray, domain: String, type: Int): ByteArray? {
        val labels = domain.trimEnd('.').split('.')
        if (template.size < 2 || labels.any { it.isEmpty() || it.length > 63 }) return null
        val query = ByteArray(DNS_HEADER_BYTES + labels.sumOf { it.length + 1 } + 1 + 4)
        query[0] = template[0]
        query[1] = template[1]
        writeU16(query, 2, 0x0100)
        writeU16(query, 4, 1)
        var offset = DNS_HEADER_BYTES
        labels.forEach { label ->
            query[offset++] = label.length.toByte()
            label.toByteArray(StandardCharsets.US_ASCII).copyInto(query, offset)
            offset += label.length
        }
        query[offset++] = 0
        writeU16(query, offset, type)
        writeU16(query, offset + 2, 1)
        return query
    }

    /** The address records of [type] (1 = A, 28 = AAAA) in a successful reply, in order. */
    fun parseAddressAnswers(message: ByteArray, type: Int): List<ByteArray> {
        if (message.size < DNS_HEADER_BYTES || readU16(message, 2) and 0x000F != 0) return emptyList()
        val addressBytes = if (type == 28) 16 else 4
        var cursor = DNS_HEADER_BYTES
        repeat(readU16(message, 4)) {
            cursor = (skipName(message, cursor) ?: return emptyList()) + 4
        }
        val addresses = mutableListOf<ByteArray>()
        repeat(readU16(message, 6)) {
            cursor = skipName(message, cursor) ?: return addresses
            if (cursor + 10 > message.size) return addresses
            val recordType = readU16(message, cursor)
            val dataBytes = readU16(message, cursor + 8)
            cursor += 10
            if (cursor + dataBytes > message.size) return addresses
            if (recordType == type && dataBytes == addressBytes) {
                addresses += message.copyOfRange(cursor, cursor + dataBytes)
            }
            cursor += dataBytes
        }
        return addresses
    }

    /** Returns the offset just past a possibly compressed name, or null if it is malformed. */
    private fun skipName(message: ByteArray, start: Int): Int? {
        var cursor = start
        while (cursor < message.size) {
            val length = unsigned(message[cursor])
            when {
                length == 0 -> return cursor + 1
                length and 0xC0 == 0xC0 -> return (cursor + 2).takeIf { it <= message.size }
                length > 63 -> return null
                else -> cursor += length + 1
            }
        }
        return null
    }

    fun nxdomainResponse(query: ByteArray, question: Question): ByteArray = response(query, question, rCode = 3)

    fun servfailResponse(query: ByteArray, question: Question): ByteArray = response(query, question, rCode = 2)

    fun ipv4AddressResponse(query: ByteArray, question: Question, ipAddress: ByteArray): ByteArray {
        val response = ByteArray(DNS_HEADER_BYTES + question.encodedQuestion.size + 16)
        response[0] = query[0]
        response[1] = query[1]
        val queryFlags = readU16(query, 2)
        val responseFlags = 0x8000 or (queryFlags and 0x0100) or 0x0080
        writeU16(response, 2, responseFlags)
        writeU16(response, 4, 1)
        writeU16(response, 6, 1) // 1 answer
        question.encodedQuestion.copyInto(response, destinationOffset = DNS_HEADER_BYTES)
        var offset = DNS_HEADER_BYTES + question.encodedQuestion.size
        writeU16(response, offset, 0xC00C) // pointer to question name
        writeU16(response, offset + 2, 1) // Type A
        writeU16(response, offset + 4, 1) // Class IN
        writeU16(response, offset + 6, 0)
        writeU16(response, offset + 8, 300) // TTL 300
        writeU16(response, offset + 10, 4) // Data length 4
        ipAddress.copyInto(response, destinationOffset = offset + 12)
        return response
    }

    fun ipv6AddressResponse(query: ByteArray, question: Question, ipAddress: ByteArray): ByteArray {
        val response = ByteArray(DNS_HEADER_BYTES + question.encodedQuestion.size + 28)
        response[0] = query[0]
        response[1] = query[1]
        val queryFlags = readU16(query, 2)
        val responseFlags = 0x8000 or (queryFlags and 0x0100) or 0x0080
        writeU16(response, 2, responseFlags)
        writeU16(response, 4, 1)
        writeU16(response, 6, 1) // 1 answer
        question.encodedQuestion.copyInto(response, destinationOffset = DNS_HEADER_BYTES)
        var offset = DNS_HEADER_BYTES + question.encodedQuestion.size
        writeU16(response, offset, 0xC00C) // pointer
        writeU16(response, offset + 2, 28) // Type AAAA
        writeU16(response, offset + 4, 1) // Class IN
        writeU16(response, offset + 6, 0)
        writeU16(response, offset + 8, 300) // TTL 300
        writeU16(response, offset + 10, 16) // Data length 16
        ipAddress.copyInto(response, destinationOffset = offset + 12)
        return response
    }

    fun emptyResponse(query: ByteArray, question: Question): ByteArray = response(query, question, rCode = 0)

    fun buildIpv4UdpResponse(request: Ipv4UdpPacket, dnsPayload: ByteArray): ByteArray {
        val totalBytes = IPV4_HEADER_BYTES + UDP_HEADER_BYTES + dnsPayload.size
        val response = ByteArray(totalBytes)

        response[0] = 0x45
        writeU16(response, 2, totalBytes)
        writeU16(response, 6, 0x4000)
        response[8] = 64
        response[9] = UDP_PROTOCOL.toByte()
        request.destinationAddress.copyInto(response, destinationOffset = 12)
        request.sourceAddress.copyInto(response, destinationOffset = 16)
        writeU16(response, 10, ipv4Checksum(response, IPV4_HEADER_BYTES))

        val udpOffset = IPV4_HEADER_BYTES
        writeU16(response, udpOffset, request.destinationPort)
        writeU16(response, udpOffset + 2, request.sourcePort)
        writeU16(response, udpOffset + 4, UDP_HEADER_BYTES + dnsPayload.size)
        dnsPayload.copyInto(response, destinationOffset = udpOffset + UDP_HEADER_BYTES)

        return response
    }

    /** Builds an IPv6 UDP reply and includes the mandatory IPv6 UDP checksum. */
    fun buildIpv6UdpResponse(request: Ipv6UdpPacket, dnsPayload: ByteArray): ByteArray {
        val udpBytes = UDP_HEADER_BYTES + dnsPayload.size
        val totalBytes = IPV6_HEADER_BYTES + udpBytes
        val response = ByteArray(totalBytes)

        response[0] = 0x60
        writeU16(response, 4, udpBytes)
        response[6] = UDP_PROTOCOL.toByte()
        response[7] = 64
        request.destinationAddress.copyInto(response, destinationOffset = 8)
        request.sourceAddress.copyInto(response, destinationOffset = 24)

        val udpOffset = IPV6_HEADER_BYTES
        writeU16(response, udpOffset, request.destinationPort)
        writeU16(response, udpOffset + 2, request.sourcePort)
        writeU16(response, udpOffset + 4, udpBytes)
        dnsPayload.copyInto(response, destinationOffset = udpOffset + UDP_HEADER_BYTES)
        val checksum = ipv6UdpChecksum(response, udpOffset, udpBytes)
        writeU16(response, udpOffset + 6, if (checksum == 0) 0xFFFF else checksum)

        return response
    }

    private fun response(query: ByteArray, question: Question, rCode: Int): ByteArray {
        val response = ByteArray(DNS_HEADER_BYTES + question.encodedQuestion.size)
        response[0] = query[0]
        response[1] = query[1]
        val queryFlags = readU16(query, 2)
        val responseFlags = 0x8000 or (queryFlags and 0x0100) or 0x0080 or rCode
        writeU16(response, 2, responseFlags)
        writeU16(response, 4, 1)
        question.encodedQuestion.copyInto(response, destinationOffset = DNS_HEADER_BYTES)
        return response
    }

    private fun ipv4Checksum(data: ByteArray, bytes: Int): Int {
        var sum = 0
        var offset = 0
        while (offset < bytes) {
            if (offset != 10) sum += readU16(data, offset)
            offset += 2
        }
        while (sum ushr 16 != 0) sum = (sum and 0xFFFF) + (sum ushr 16)
        return sum.inv() and 0xFFFF
    }

    private fun ipv6UdpChecksum(packet: ByteArray, udpOffset: Int, udpBytes: Int): Int {
        var sum = 0

        fun addWord(value: Int) {
            sum += value
            while (sum ushr 16 != 0) sum = (sum and 0xFFFF) + (sum ushr 16)
        }

        for (offset in 8 until 40 step 2) addWord(readU16(packet, offset))
        addWord(udpBytes ushr 16)
        addWord(udpBytes and 0xFFFF)
        addWord(UDP_PROTOCOL)
        for (offset in 0 until udpBytes step 2) {
            val high = unsigned(packet[udpOffset + offset])
            val low = if (offset + 1 < udpBytes) unsigned(packet[udpOffset + offset + 1]) else 0
            addWord((high shl 8) or low)
        }
        return sum.inv() and 0xFFFF
    }

    private fun readU16(data: ByteArray, offset: Int): Int =
        (unsigned(data[offset]) shl 8) or unsigned(data[offset + 1])

    private fun writeU16(data: ByteArray, offset: Int, value: Int) {
        data[offset] = (value ushr 8).toByte()
        data[offset + 1] = value.toByte()
    }

    private fun unsigned(value: Byte): Int = value.toInt() and 0xFF
}
