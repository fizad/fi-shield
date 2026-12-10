package com.example.dns

import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.util.Locale

data class ParsedDnsUdpPacket(
    val ipVersion: Int,
    val srcIp: ByteArray,
    val dstIp: ByteArray,
    val srcPort: Int,
    val dstPort: Int,
    val dnsPayload: ByteArray
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is ParsedDnsUdpPacket) return false
        return ipVersion == other.ipVersion &&
            srcIp.contentEquals(other.srcIp) &&
            dstIp.contentEquals(other.dstIp) &&
            srcPort == other.srcPort &&
            dstPort == other.dstPort &&
            dnsPayload.contentEquals(other.dnsPayload)
    }

    override fun hashCode(): Int {
        var result = ipVersion
        result = 31 * result + srcIp.contentHashCode()
        result = 31 * result + dstIp.contentHashCode()
        result = 31 * result + srcPort
        result = 31 * result + dstPort
        result = 31 * result + dnsPayload.contentHashCode()
        return result
    }
}

data class DnsQuestion(
    val transactionId: Int,
    val domain: String,
    val qType: Int,
    val qClass: Int,
    val questionEndOffset: Int
) {
    val qTypeName: String
        get() = when (qType) {
            1 -> "A"
            28 -> "AAAA"
            5 -> "CNAME"
            16 -> "TXT"
            15 -> "MX"
            12 -> "PTR"
            33 -> "SRV"
            64 -> "SVCB"
            65 -> "HTTPS"
            else -> "TYPE$qType"
        }
}

object DnsPacketCodec {

    private const val PROTOCOL_UDP = 17
    private const val DNS_HEADER_SIZE = 12
    private const val TYPE_A = 1
    private const val TYPE_AAAA = 28

    fun parseIpUdpPacket(packet: ByteArray, length: Int): ParsedDnsUdpPacket? {
        if (length < 28) return null
        return when ((packet[0].toInt() ushr 4) and 0x0F) {
            4 -> parseIpv4Udp(packet, length)
            6 -> parseIpv6Udp(packet, length)
            else -> null
        }
    }

    private fun parseIpv4Udp(packet: ByteArray, length: Int): ParsedDnsUdpPacket? {
        val ihl = (packet[0].toInt() and 0x0F) * 4
        if (ihl < 20 || length < ihl + 8) return null
        if ((packet[9].toInt() and 0xFF) != PROTOCOL_UDP) return null

        val totalLen = ((packet[2].toInt() and 0xFF) shl 8) or (packet[3].toInt() and 0xFF)
        val effectiveLen = minOf(length, totalLen)
        if (effectiveLen < ihl + 8) return null

        val udpLen = ((packet[ihl + 4].toInt() and 0xFF) shl 8) or (packet[ihl + 5].toInt() and 0xFF)
        if (udpLen < 8 + DNS_HEADER_SIZE || ihl + udpLen > effectiveLen) return null

        return ParsedDnsUdpPacket(
            ipVersion = 4,
            srcIp = packet.copyOfRange(12, 16),
            dstIp = packet.copyOfRange(16, 20),
            srcPort = ((packet[ihl].toInt() and 0xFF) shl 8) or (packet[ihl + 1].toInt() and 0xFF),
            dstPort = ((packet[ihl + 2].toInt() and 0xFF) shl 8) or (packet[ihl + 3].toInt() and 0xFF),
            dnsPayload = packet.copyOfRange(ihl + 8, ihl + udpLen)
        )
    }

    private fun parseIpv6Udp(packet: ByteArray, length: Int): ParsedDnsUdpPacket? {
        if (length < 48) return null
        if ((packet[6].toInt() and 0xFF) != PROTOCOL_UDP) return null

        val payloadLen = ((packet[4].toInt() and 0xFF) shl 8) or (packet[5].toInt() and 0xFF)
        if (40 + payloadLen > length || payloadLen < 8 + DNS_HEADER_SIZE) return null

        val udpOffset = 40
        val udpLen = ((packet[udpOffset + 4].toInt() and 0xFF) shl 8) or (packet[udpOffset + 5].toInt() and 0xFF)
        if (udpLen < 8 + DNS_HEADER_SIZE || udpOffset + udpLen > length) return null

        return ParsedDnsUdpPacket(
            ipVersion = 6,
            srcIp = packet.copyOfRange(8, 24),
            dstIp = packet.copyOfRange(24, 40),
            srcPort = ((packet[udpOffset].toInt() and 0xFF) shl 8) or (packet[udpOffset + 1].toInt() and 0xFF),
            dstPort = ((packet[udpOffset + 2].toInt() and 0xFF) shl 8) or (packet[udpOffset + 3].toInt() and 0xFF),
            dnsPayload = packet.copyOfRange(udpOffset + 8, udpOffset + udpLen)
        )
    }

    fun parseDnsQuery(dnsPayload: ByteArray): DnsQuestion? {
        if (dnsPayload.size < DNS_HEADER_SIZE) return null
        val flags = ((dnsPayload[2].toInt() and 0xFF) shl 8) or (dnsPayload[3].toInt() and 0xFF)
        if ((flags and 0x8000) != 0) return null

        val qdCount = ((dnsPayload[4].toInt() and 0xFF) shl 8) or (dnsPayload[5].toInt() and 0xFF)
        if (qdCount < 1) return null

        val transactionId = ((dnsPayload[0].toInt() and 0xFF) shl 8) or (dnsPayload[1].toInt() and 0xFF)

        val sb = StringBuilder(48)
        var offset = DNS_HEADER_SIZE
        var safety = 0
        while (offset < dnsPayload.size && safety < 128) {
            safety++
            val labelLen = dnsPayload[offset].toInt() and 0xFF
            if (labelLen == 0) {
                offset += 1
                break
            }
            if ((labelLen and 0xC0) == 0xC0) return null
            offset += 1
            if (offset + labelLen > dnsPayload.size) return null
            if (sb.isNotEmpty()) sb.append('.')
            for (i in 0 until labelLen) {
                val c = (dnsPayload[offset + i].toInt() and 0xFF).toChar()
                sb.append(if (c in 'A'..'Z') (c.code + 32).toChar() else c)
            }
            offset += labelLen
        }

        if (sb.isEmpty() || offset + 4 > dnsPayload.size) return null
        val qType = ((dnsPayload[offset].toInt() and 0xFF) shl 8) or (dnsPayload[offset + 1].toInt() and 0xFF)
        val qClass = ((dnsPayload[offset + 2].toInt() and 0xFF) shl 8) or (dnsPayload[offset + 3].toInt() and 0xFF)

        return DnsQuestion(
            transactionId = transactionId,
            domain = sb.toString(),
            qType = qType,
            qClass = qClass,
            questionEndOffset = offset + 4
        )
    }

    fun buildDnsQueryBytes(domain: String, qType: Int = TYPE_A, transactionId: Int = 0x4E53): ByteArray {
        val clean = domain.trim().trimEnd('.').lowercase(Locale.US)
        val out = ByteArrayOutputStream(DNS_HEADER_SIZE + clean.length + 6)
        out.write((transactionId ushr 8) and 0xFF)
        out.write(transactionId and 0xFF)
        out.write(0x01) // RD=1
        out.write(0x00)
        out.write(0x00); out.write(0x01) // QDCOUNT = 1
        out.write(0x00); out.write(0x00)
        out.write(0x00); out.write(0x00)
        out.write(0x00); out.write(0x00)

        var start = 0
        while (start < clean.length) {
            val dot = clean.indexOf('.', start).let { if (it == -1) clean.length else it }
            val len = dot - start
            if (len > 0) {
                out.write(len and 0x3F)
                for (i in start until dot) out.write(clean[i].code)
            }
            start = dot + 1
        }
        out.write(0x00)
        out.write((qType ushr 8) and 0xFF)
        out.write(qType and 0xFF)
        out.write(0x00)
        out.write(0x01)
        return out.toByteArray()
    }

    fun buildBlockedDnsResponse(queryPayload: ByteArray, question: DnsQuestion, mode: BlockResponseMode): ByteArray {
        val questionSectionLen = question.questionEndOffset - DNS_HEADER_SIZE
        val useZeroIpAnswer = mode == BlockResponseMode.ZERO_IP &&
            (question.qType == TYPE_A || question.qType == TYPE_AAAA)
        val answerSize = if (useZeroIpAnswer) (if (question.qType == TYPE_A) 16 else 28) else 0
        val packet = ByteArray(DNS_HEADER_SIZE + questionSectionLen + answerSize)

        packet[0] = queryPayload[0]
        packet[1] = queryPayload[1]
        val rdBit = queryPayload[2].toInt() and 0x01
        packet[2] = (0x80 or rdBit).toByte()
        packet[3] = (0x80 or if (useZeroIpAnswer) 0x00 else 0x03).toByte()
        packet[5] = 0x01 // QDCOUNT = 1
        if (useZeroIpAnswer) packet[7] = 0x01 // ANCOUNT = 1

        System.arraycopy(queryPayload, DNS_HEADER_SIZE, packet, DNS_HEADER_SIZE, questionSectionLen)

        if (useZeroIpAnswer) {
            var pos = DNS_HEADER_SIZE + questionSectionLen
            packet[pos++] = 0xC0.toByte(); packet[pos++] = 0x0C.toByte()
            packet[pos++] = ((question.qType ushr 8) and 0xFF).toByte()
            packet[pos++] = (question.qType and 0xFF).toByte()
            packet[pos++] = 0x00; packet[pos++] = 0x01 // CLASS IN
            packet[pos++] = 0x00; packet[pos++] = 0x00; packet[pos++] = 0x00; packet[pos++] = 0x3C // TTL 60s
            if (question.qType == TYPE_A) {
                packet[pos++] = 0x00; packet[pos] = 0x04 // 4 zero bytes already initialized
            } else {
                packet[pos++] = 0x00; packet[pos] = 0x10 // 16 zero bytes already initialized
            }
        }
        return packet
    }

    fun isZeroIpOrNxdomainResponse(dnsResponse: ByteArray): Boolean {
        if (dnsResponse.size < DNS_HEADER_SIZE) return false
        val rcode = dnsResponse[3].toInt() and 0x0F
        if (rcode == 3) return true
        val anCount = ((dnsResponse[6].toInt() and 0xFF) shl 8) or (dnsResponse[7].toInt() and 0xFF)
        if (anCount == 0) return false
        // Check trailing 4 bytes (A = 0.0.0.0) or 16 bytes (AAAA = ::)
        if (dnsResponse.size >= DNS_HEADER_SIZE + 16) {
            val len = dnsResponse.size
            val rdLen4 = ((dnsResponse[len - 6].toInt() and 0xFF) shl 8) or (dnsResponse[len - 5].toInt() and 0xFF)
            if (rdLen4 == 4 && dnsResponse[len - 4].toInt() == 0 && dnsResponse[len - 3].toInt() == 0 &&
                dnsResponse[len - 2].toInt() == 0 && dnsResponse[len - 1].toInt() == 0
            ) {
                return true
            }
            if (len >= DNS_HEADER_SIZE + 28) {
                val rdLen16 = ((dnsResponse[len - 18].toInt() and 0xFF) shl 8) or (dnsResponse[len - 17].toInt() and 0xFF)
                if (rdLen16 == 16) {
                    var allZero = true
                    for (i in (len - 16) until len) {
                        if (dnsResponse[i].toInt() != 0) {
                            allZero = false
                            break
                        }
                    }
                    if (allZero) return true
                }
            }
        }
        return false
    }

    fun rewriteTransactionId(cachedResponse: ByteArray, queryPayload: ByteArray): ByteArray {
        val copy = cachedResponse.copyOf()
        if (copy.size >= 2 && queryPayload.size >= 2) {
            copy[0] = queryPayload[0]
            copy[1] = queryPayload[1]
        }
        return copy
    }

    fun buildIpUdpResponsePacket(request: ParsedDnsUdpPacket, dnsResponse: ByteArray): ByteArray {
        return if (request.ipVersion == 4) {
            buildIpv4UdpResponse(request.dstIp, request.srcIp, request.dstPort, request.srcPort, dnsResponse)
        } else {
            buildIpv6UdpResponse(request.dstIp, request.srcIp, request.dstPort, request.srcPort, dnsResponse)
        }
    }

    private fun buildIpv4UdpResponse(
        srcIp: ByteArray,
        dstIp: ByteArray,
        srcPort: Int,
        dstPort: Int,
        payload: ByteArray
    ): ByteArray {
        val udpLen = 8 + payload.size
        val totalLen = 20 + udpLen
        val packet = ByteArray(totalLen)
        val buf = ByteBuffer.wrap(packet)

        buf.put(0x45.toByte())
        buf.put(0x00.toByte())
        buf.putShort(totalLen.toShort())
        buf.putShort(0x0000)
        buf.putShort(0x4000.toShort())
        buf.put(64.toByte())
        buf.put(PROTOCOL_UDP.toByte())
        buf.putShort(0x0000)
        buf.put(srcIp)
        buf.put(dstIp)

        buf.putShort(srcPort.toShort())
        buf.putShort(dstPort.toShort())
        buf.putShort(udpLen.toShort())
        buf.putShort(0x0000)
        buf.put(payload)

        val ipChecksum = onesComplementChecksum(packet, 0, 20)
        packet[10] = ((ipChecksum ushr 8) and 0xFF).toByte()
        packet[11] = (ipChecksum and 0xFF).toByte()

        val udpChecksum = computeIpv4UdpChecksum(srcIp, dstIp, packet, 20, udpLen)
        packet[26] = ((udpChecksum ushr 8) and 0xFF).toByte()
        packet[27] = (udpChecksum and 0xFF).toByte()

        return packet
    }

    private fun buildIpv6UdpResponse(
        srcIp: ByteArray,
        dstIp: ByteArray,
        srcPort: Int,
        dstPort: Int,
        payload: ByteArray
    ): ByteArray {
        val udpLen = 8 + payload.size
        val totalLen = 40 + udpLen
        val packet = ByteArray(totalLen)
        val buf = ByteBuffer.wrap(packet)

        buf.putInt(0x60000000)
        buf.putShort(udpLen.toShort())
        buf.put(PROTOCOL_UDP.toByte())
        buf.put(64.toByte())
        buf.put(srcIp)
        buf.put(dstIp)

        buf.putShort(srcPort.toShort())
        buf.putShort(dstPort.toShort())
        buf.putShort(udpLen.toShort())
        buf.putShort(0x0000)
        buf.put(payload)

        val udpChecksum = computeIpv6UdpChecksum(srcIp, dstIp, packet, 40, udpLen)
        packet[46] = ((udpChecksum ushr 8) and 0xFF).toByte()
        packet[47] = (udpChecksum and 0xFF).toByte()

        return packet
    }

    private fun onesComplementChecksum(data: ByteArray, offset: Int, length: Int): Int {
        var sum = 0L
        var i = offset
        val end = offset + length
        while (i + 1 < end) {
            sum += ((data[i].toInt() and 0xFF) shl 8) or (data[i + 1].toInt() and 0xFF)
            i += 2
        }
        if (i < end) sum += (data[i].toInt() and 0xFF) shl 8
        while ((sum ushr 16) != 0L) sum = (sum and 0xFFFF) + (sum ushr 16)
        return (sum.inv() and 0xFFFF).toInt()
    }

    private fun computeIpv4UdpChecksum(
        srcIp: ByteArray,
        dstIp: ByteArray,
        packet: ByteArray,
        udpOffset: Int,
        udpLen: Int
    ): Int {
        var sum = 0L
        for (i in 0 until 4 step 2) {
            sum += ((srcIp[i].toInt() and 0xFF) shl 8) or (srcIp[i + 1].toInt() and 0xFF)
            sum += ((dstIp[i].toInt() and 0xFF) shl 8) or (dstIp[i + 1].toInt() and 0xFF)
        }
        sum += PROTOCOL_UDP.toLong()
        sum += udpLen.toLong()
        sum += sumWords(packet, udpOffset, udpLen)
        while ((sum ushr 16) != 0L) sum = (sum and 0xFFFF) + (sum ushr 16)
        val result = (sum.inv() and 0xFFFF).toInt()
        return if (result == 0) 0xFFFF else result
    }

    private fun computeIpv6UdpChecksum(
        srcIp: ByteArray,
        dstIp: ByteArray,
        packet: ByteArray,
        udpOffset: Int,
        udpLen: Int
    ): Int {
        var sum = 0L
        for (i in 0 until 16 step 2) {
            sum += ((srcIp[i].toInt() and 0xFF) shl 8) or (srcIp[i + 1].toInt() and 0xFF)
            sum += ((dstIp[i].toInt() and 0xFF) shl 8) or (dstIp[i + 1].toInt() and 0xFF)
        }
        sum += udpLen.toLong()
        sum += PROTOCOL_UDP.toLong()
        sum += sumWords(packet, udpOffset, udpLen)
        while ((sum ushr 16) != 0L) sum = (sum and 0xFFFF) + (sum ushr 16)
        val result = (sum.inv() and 0xFFFF).toInt()
        return if (result == 0) 0xFFFF else result
    }

    private fun sumWords(data: ByteArray, offset: Int, length: Int): Long {
        var sum = 0L
        var i = offset
        val end = offset + length
        while (i + 1 < end) {
            sum += ((data[i].toInt() and 0xFF) shl 8) or (data[i + 1].toInt() and 0xFF)
            i += 2
        }
        if (i < end) sum += (data[i].toInt() and 0xFF) shl 8
        return sum
    }
}
