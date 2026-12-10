package com.example.dns

import android.net.VpnService
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.ConnectionPool
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.net.Socket
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import javax.net.SocketFactory

data class DnsResolveResult(
    val responseBytes: ByteArray?,
    val latencyMs: Int,
    val protocolUsed: String,
    val cacheHit: Boolean = false
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is DnsResolveResult) return false
        return latencyMs == other.latencyMs &&
            protocolUsed == other.protocolUsed &&
            cacheHit == other.cacheHit &&
            (responseBytes contentEquals other.responseBytes)
    }

    override fun hashCode(): Int {
        var result = responseBytes?.contentHashCode() ?: 0
        result = 31 * result + latencyMs
        result = 31 * result + protocolUsed.hashCode()
        result = 31 * result + cacheHit.hashCode()
        return result
    }
}

class DnsUpstreamClient(
    private val vpnServiceProvider: () -> VpnService? = { null }
) {
    private class CachedEntry(
        val responseBytes: ByteArray,
        val expiresAtMs: Long,
        val protocol: String
    )

    private val dnsMessageMediaType = "application/dns-message".toMediaType()
    private val dnsCache = LruCache<String, CachedEntry>(512)
    private val addressCache = ConcurrentHashMap<String, InetAddress>()

    private val protectedSocketFactory = object : SocketFactory() {
        private val defaultFactory = getDefault()

        override fun createSocket(): Socket =
            defaultFactory.createSocket().also { vpnServiceProvider()?.protect(it) }

        override fun createSocket(host: String?, port: Int): Socket =
            defaultFactory.createSocket(host, port).also { vpnServiceProvider()?.protect(it) }

        override fun createSocket(host: String?, port: Int, localHost: InetAddress?, localPort: Int): Socket =
            defaultFactory.createSocket(host, port, localHost, localPort).also { vpnServiceProvider()?.protect(it) }

        override fun createSocket(host: InetAddress?, port: Int): Socket =
            defaultFactory.createSocket(host, port).also { vpnServiceProvider()?.protect(it) }

        override fun createSocket(address: InetAddress?, port: Int, localAddress: InetAddress?, localPort: Int): Socket =
            defaultFactory.createSocket(address, port, localAddress, localPort).also { vpnServiceProvider()?.protect(it) }
    }

    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .socketFactory(protectedSocketFactory)
        .connectionPool(ConnectionPool(4, 2, TimeUnit.MINUTES))
        .connectTimeout(4, TimeUnit.SECONDS)
        .readTimeout(4, TimeUnit.SECONDS)
        .writeTimeout(4, TimeUnit.SECONDS)
        .build()

    fun clearCache() {
        dnsCache.evictAll()
    }

    fun resolveSync(
        dnsQueryBytes: ByteArray,
        provider: DnsProvider,
        useDoh: Boolean,
        domain: String? = null,
        qType: Int = 1
    ): DnsResolveResult {
        val cacheKey = if (domain != null) "${provider.id}|$useDoh|$qType|$domain" else null
        if (cacheKey != null) {
            val cached = synchronized(dnsCache) { dnsCache.get(cacheKey) }
            if (cached != null) {
                if (System.currentTimeMillis() < cached.expiresAtMs) {
                    return DnsResolveResult(
                        responseBytes = DnsPacketCodec.rewriteTransactionId(cached.responseBytes, dnsQueryBytes),
                        latencyMs = 0,
                        protocolUsed = "${cached.protocol} (Cache)",
                        cacheHit = true
                    )
                } else {
                    synchronized(dnsCache) { dnsCache.remove(cacheKey) }
                }
            }
        }

        val startNanos = System.nanoTime()
        if (useDoh && provider.dohUrl.isNotBlank()) {
            val dohBytes = queryOverDoh(dnsQueryBytes, provider.dohUrl)
            if (dohBytes != null) {
                val elapsed = ((System.nanoTime() - startNanos) / 1_000_000L).toInt().coerceAtLeast(1)
                cacheResponse(cacheKey, dohBytes, "DoH")
                return DnsResolveResult(dohBytes, elapsed, "DoH")
            }
        }

        val udpBytes = queryOverUdp(dnsQueryBytes, provider.primaryIp)
            ?: if (provider.secondaryIp.isNotBlank()) queryOverUdp(dnsQueryBytes, provider.secondaryIp) else null
        val elapsed = ((System.nanoTime() - startNanos) / 1_000_000L).toInt().coerceAtLeast(1)
        if (udpBytes != null) {
            cacheResponse(cacheKey, udpBytes, "UDP")
        }
        return DnsResolveResult(udpBytes, elapsed, "UDP")
    }

    private fun cacheResponse(cacheKey: String?, responseBytes: ByteArray, protocol: String) {
        if (cacheKey == null) return
        val rcode = responseBytes[3].toInt() and 0x0F
        if (rcode != 0 && rcode != 3) return // Only cache NOERROR or NXDOMAIN
        val ttlMs = 90_000L
        synchronized(dnsCache) {
            dnsCache.put(
                cacheKey,
                CachedEntry(
                    responseBytes = responseBytes,
                    expiresAtMs = System.currentTimeMillis() + ttlMs,
                    protocol = protocol
                )
            )
        }
    }

    private fun queryOverDoh(dnsQueryBytes: ByteArray, dohUrl: String): ByteArray? {
        return try {
            val request = Request.Builder()
                .url(dohUrl)
                .header("Accept", "application/dns-message")
                .header("Content-Type", "application/dns-message")
                .post(dnsQueryBytes.toRequestBody(dnsMessageMediaType))
                .build()

            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return null
                response.body?.bytes()?.takeIf { it.size >= 12 }
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun queryOverUdp(dnsQueryBytes: ByteArray, serverIp: String): ByteArray? {
        if (serverIp.isBlank()) return null
        var socket: DatagramSocket? = null
        return try {
            socket = DatagramSocket().apply {
                soTimeout = 3000
                vpnServiceProvider()?.protect(this)
            }
            val address = addressCache.getOrPut(serverIp) { InetAddress.getByName(serverIp) }
            val sendPacket = DatagramPacket(dnsQueryBytes, dnsQueryBytes.size, address, 53)
            socket.send(sendPacket)

            val buffer = ByteArray(2048)
            val receivePacket = DatagramPacket(buffer, buffer.size)
            socket.receive(receivePacket)
            buffer.copyOfRange(0, receivePacket.length)
        } catch (_: Exception) {
            null
        } finally {
            socket?.close()
        }
    }

    suspend fun measureLatencyMs(provider: DnsProvider): Int? = withContext(Dispatchers.IO) {
        val probeQuery = DnsPacketCodec.buildDnsQueryBytes("example.com", qType = 1, transactionId = 0x1337)
        val result = resolveSync(probeQuery, provider, useDoh = provider.dohUrl.isNotBlank())
        if (result.responseBytes != null) result.latencyMs else null
    }

    suspend fun downloadHostsFile(url: String): String? = withContext(Dispatchers.IO) {
        try {
            val request = Request.Builder().url(url).get().build()
            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@withContext null
                response.body?.string()
            }
        } catch (_: Exception) {
            null
        }
    }
}
