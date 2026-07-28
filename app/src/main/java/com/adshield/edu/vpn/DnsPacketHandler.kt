package com.adshield.edu.vpn

import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.nio.ByteBuffer

/**
 * Handles parsing and creating DNS packets.
 *
 * EDUCATIONAL NOTE:
 * DNS packets have this structure:
 * +--+--+--+--+--+--+--+--+--+--+--+--+--+--+--+--+
 * |                    Header (12 bytes)              |
 * +--+--+--+--+--+--+--+--+--+--+--+--+--+--+--+--+
 * |                   Question Section                |
 * +--+--+--+--+--+--+--+--+--+--+--+--+--+--+--+--+
 * |                   Answer Section                  |
 * +--+--+--+--+--+--+--+--+--+--+--+--+--+--+--+--+
 *
 * Header format (12 bytes):
 *   - Transaction ID (2 bytes)
 *   - Flags (2 bytes) 
 *   - Question Count (2 bytes)
 *   - Answer Count (2 bytes)
 *   - Authority Count (2 bytes)
 *   - Additional Count (2 bytes)
 *
 * Question format:
 *   - QNAME: sequence of labels (length + chars, terminated by 0)
 *   - QTYPE: 2 bytes (1=A, 28=AAAA, etc.)
 *   - QCLASS: 2 bytes (1=IN)
 */
class DnsPacketHandler {

    companion object {
        private const val DNS_HEADER_SIZE = 12
        private const val TYPE_A: Short = 1        // IPv4 address
        private const val TYPE_AAAA: Short = 28     // IPv6 address
        private const val CLASS_IN: Short = 1       // Internet class

        // DNS response flags
        private const val FLAGS_RESPONSE: Short = (0x8180).toShort()  // Standard response, no error
        private const val FLAGS_NXDOMAIN: Short = (0x8183).toShort()  // Response, NXDOMAIN
    }

    /**
     * Parse a DNS query packet and extract the queried domain name.
     * Returns null if the packet is malformed or not a standard query.
     */
    fun parseDnsQuery(packet: ByteArray, length: Int): DnsQuery? {
        if (length < DNS_HEADER_SIZE + 5) return null // Too short

        try {
            val buffer = ByteBuffer.wrap(packet, 0, length)

            // Read header
            val transactionId = buffer.short
            val flags = buffer.short
            val questionCount = buffer.short
            val answerCount = buffer.short
            val authorityCount = buffer.short
            val additionalCount = buffer.short

            // Only handle standard queries (QR=0, OPCODE=0)
            if (flags.toInt() and 0x8000 != 0) return null  // It's a response, not a query

            if (questionCount.toInt() < 1) return null

            // Parse QNAME (domain name)
            val domainParts = mutableListOf<String>()
            var position = DNS_HEADER_SIZE

            while (position < length) {
                val labelLength = packet[position].toInt() and 0xFF
                if (labelLength == 0) {
                    position++
                    break
                }
                if (position + 1 + labelLength > length) return null

                val label = String(packet, position + 1, labelLength)
                domainParts.add(label)
                position += 1 + labelLength
            }

            if (domainParts.isEmpty()) return null

            // Read QTYPE and QCLASS
            if (position + 4 > length) return null
            val qtype = ((packet[position].toInt() and 0xFF shl 8) or
                    (packet[position + 1].toInt() and 0xFF)).toShort()
            val qclass = ((packet[position + 2].toInt() and 0xFF shl 8) or
                    (packet[position + 3].toInt() and 0xFF)).toShort()

            val domain = domainParts.joinToString(".")

            return DnsQuery(
                transactionId = transactionId,
                domain = domain,
                queryType = qtype,
                queryClass = qclass,
                originalPacket = packet.copyOfRange(0, length)
            )
        } catch (e: Exception) {
            return null
        }
    }

    /**
     * Create a DNS response that "sinkhole" blocks the domain.
     * Returns 0.0.0.0 for A records (IPv4).
     *
     * This is how DNS-based ad blockers work — they return a
     * null IP address so the browser/app can't connect to the ad server.
     */
    fun createBlockedResponse(query: DnsQuery): ByteArray {
        try {
            val baos = ByteArrayOutputStream()
            val dos = DataOutputStream(baos)

            // Header
            dos.writeShort(query.transactionId.toInt()) // Transaction ID
            dos.writeShort(FLAGS_RESPONSE.toInt())       // Flags: standard response
            dos.writeShort(1)                            // Question count
            dos.writeShort(1)                            // Answer count
            dos.writeShort(0)                            // Authority count
            dos.writeShort(0)                            // Additional count

            // Question section (echo back the original question)
            writeDomainName(dos, query.domain)
            dos.writeShort(query.queryType.toInt())
            dos.writeShort(query.queryClass.toInt())

            // Answer section
            writeDomainName(dos, query.domain)
            dos.writeShort(query.queryType.toInt())     // TYPE
            dos.writeShort(CLASS_IN.toInt())             // CLASS
            dos.writeInt(300)                            // TTL (5 minutes)

            if (query.queryType == TYPE_AAAA) {
                // AAAA record: return :: (all zeros IPv6)
                dos.writeShort(16)                       // RDLENGTH
                dos.write(ByteArray(16))                 // :: (16 zero bytes)
            } else {
                // A record: return 0.0.0.0
                dos.writeShort(4)                        // RDLENGTH
                dos.write(byteArrayOf(0, 0, 0, 0))      // 0.0.0.0
            }

            dos.flush()
            return baos.toByteArray()
        } catch (e: Exception) {
            // Fallback: return NXDOMAIN
            return createNxdomainResponse(query)
        }
    }

    private fun createNxdomainResponse(query: DnsQuery): ByteArray {
        val response = query.originalPacket.copyOf()
        // Set QR bit (response) and RCODE=3 (NXDOMAIN)
        response[2] = (response[2].toInt() or 0x80).toByte()
        response[3] = (response[3].toInt() or 0x03).toByte()
        return response
    }

    private fun writeDomainName(dos: DataOutputStream, domain: String) {
        for (part in domain.split('.')) {
            dos.writeByte(part.length)
            dos.writeBytes(part)
        }
        dos.writeByte(0) // Terminator
    }
}

/**
 * Represents a parsed DNS query.
 */
data class DnsQuery(
    val transactionId: Short,
    val domain: String,
    val queryType: Short,
    val queryClass: Short,
    val originalPacket: ByteArray
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is DnsQuery) return false
        return transactionId == other.transactionId && domain == other.domain
    }

    override fun hashCode(): Int {
        return 31 * transactionId.hashCode() + domain.hashCode()
    }
}
