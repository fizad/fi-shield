package com.example.vpn

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.VpnService
import android.os.Build
import android.os.ParcelFileDescriptor
import androidx.core.app.NotificationCompat
import com.example.MainActivity
import com.example.NetShieldApp
import com.example.R
import com.example.data.local.DnsQueryEntity
import com.example.dns.DnsPacketCodec
import com.example.dns.DnsUpstreamClient
import com.example.dns.FilterListEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.concurrent.atomic.AtomicLong

class NetShieldVpnService : VpnService() {

    companion object {
        const val ACTION_START = "com.example.vpn.ACTION_START"
        const val ACTION_STOP = "com.example.vpn.ACTION_STOP"
        const val ACTION_TOGGLE_FILTERING = "com.example.vpn.ACTION_TOGGLE_FILTERING"

        private const val CHANNEL_ID = "netshield_vpn_channel"
        private const val NOTIFICATION_ID = 1001
        private const val TUN_IPV4 = "10.111.222.1"
        private const val TUN_DNS_IPV4 = "10.111.222.2"
        private const val TUN_IPV6 = "fd00:1111:2222::1"
        private const val TUN_DNS_IPV6 = "fd00:1111:2222::2"

        fun start(context: Context) {
            val intent = Intent(context, NetShieldVpnService::class.java).apply {
                action = ACTION_START
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stop(context: Context) {
            val intent = Intent(context, NetShieldVpnService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }
    }

    private var vpnInterface: ParcelFileDescriptor? = null
    private var readerThread: Thread? = null
    @Volatile
    private var isRunning = false
    private val writeLock = Any()
    private val lastNotificationUpdateMs = AtomicLong(0L)

    @OptIn(ExperimentalCoroutinesApi::class)
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO.limitedParallelism(8))
    private val upstreamClient = DnsUpstreamClient(vpnServiceProvider = { this })

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopVpn()
                return START_NOT_STICKY
            }
            ACTION_TOGGLE_FILTERING -> {
                val repo = (application as NetShieldApp).repository
                val current = repo.getCurrentPreferences().isAdFilteringEnabled
                serviceScope.launch {
                    repo.setAdFilteringEnabled(!current)
                    updateNotification(force = true)
                }
                return START_STICKY
            }
            else -> {
                startVpn()
                return START_STICKY
            }
        }
    }

    private fun startVpn() {
        if (isRunning) {
            updateNotification(force = true)
            return
        }
        VpnStateHolder.setStarting()
        createNotificationChannel()
        val notification = buildNotification()
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            startForeground(
                NOTIFICATION_ID,
                notification,
                ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
            )
        } else {
            startForeground(NOTIFICATION_ID, notification)
        }

        try {
            val builder = Builder()
                .setSession("FI-Shield DNS")
                .setMtu(1500)
                .addAddress(TUN_IPV4, 30)
                .addRoute(TUN_DNS_IPV4, 32)
                .addDnsServer(TUN_DNS_IPV4)
                .addAddress(TUN_IPV6, 126)
                .addRoute(TUN_DNS_IPV6, 128)
                .addDnsServer(TUN_DNS_IPV6)

            runCatching { builder.addDisallowedApplication(packageName) }

            val pfd = builder.establish()
            if (pfd == null) {
                VpnStateHolder.setError("VPN permission was revoked or unavailable.")
                stopSelf()
                return
            }

            vpnInterface = pfd
            isRunning = true
            VpnStateHolder.setRunning(true)
            updateNotification(force = true)

            readerThread = Thread({ runPacketLoop(pfd) }, "FI-Shield-TUN").apply {
                isDaemon = true
                start()
            }
        } catch (e: Exception) {
            VpnStateHolder.setError(e.message ?: "Failed to start DNS VPN tunnel")
            stopVpn()
        }
    }

    private fun runPacketLoop(pfd: ParcelFileDescriptor) {
        val inputStream = FileInputStream(pfd.fileDescriptor)
        val outputStream = FileOutputStream(pfd.fileDescriptor)
        val buffer = ByteArray(4096)

        while (isRunning) {
            try {
                val length = inputStream.read(buffer)
                if (length <= 0) {
                    if (length < 0) break
                    continue
                }
                val packetCopy = buffer.copyOfRange(0, length)
                serviceScope.launch {
                    handlePacket(packetCopy, outputStream)
                }
            } catch (_: Exception) {
                if (isRunning) {
                    Thread.sleep(20)
                } else {
                    break
                }
            }
        }
    }

    private suspend fun handlePacket(packet: ByteArray, outputStream: FileOutputStream) {
        val parsed = DnsPacketCodec.parseIpUdpPacket(packet, packet.size) ?: return
        val question = DnsPacketCodec.parseDnsQuery(parsed.dnsPayload) ?: return

        val repo = (application as NetShieldApp).repository
        val prefs = repo.getCurrentPreferences()
        val provider = repo.getActiveProviderSnapshot()
        val filteringActive = prefs.isAdFilteringEnabled

        val localMatch = if (filteringActive) {
            repo.filterEngine.evaluate(question.domain)
        } else {
            null
        }

        if (localMatch != null && localMatch.isBlocked) {
            val blockedDns = DnsPacketCodec.buildBlockedDnsResponse(
                queryPayload = parsed.dnsPayload,
                question = question,
                mode = prefs.blockResponseMode
            )
            val responsePacket = DnsPacketCodec.buildIpUdpResponsePacket(parsed, blockedDns)
            writePacket(outputStream, responsePacket)

            val saved = FilterListEngine.estimateBytesSaved(localMatch.category, question.qTypeName)
            VpnStateHolder.recordQuery(blocked = true, bytesSaved = saved, domain = question.domain)
            repo.logQuery(
                DnsQueryEntity(
                    domain = question.domain,
                    queryType = question.qTypeName,
                    decision = "BLOCKED",
                    category = localMatch.category,
                    providerName = "Local Filter",
                    protocol = if (prefs.useDoh) "DoH" else "UDP",
                    latencyMs = 1,
                    bytesSaved = saved
                )
            )
            updateNotification(force = false)
            return
        }

        // Forward to selected Free DNS Blocker upstream (with TTL LRU cache)
        val upstreamResult = upstreamClient.resolveSync(
            dnsQueryBytes = parsed.dnsPayload,
            provider = provider,
            useDoh = prefs.useDoh,
            domain = question.domain,
            qType = question.qType
        )

        val responsePayload = upstreamResult.responseBytes ?: return
        val responsePacket = DnsPacketCodec.buildIpUdpResponsePacket(parsed, responsePayload)
        writePacket(outputStream, responsePacket)

        val upstreamBlocked = filteringActive &&
            DnsPacketCodec.isZeroIpOrNxdomainResponse(responsePayload)
        val saved = if (upstreamBlocked) {
            FilterListEngine.estimateBytesSaved("Ads", question.qTypeName)
        } else {
            0L
        }

        VpnStateHolder.recordQuery(
            blocked = upstreamBlocked,
            bytesSaved = saved,
            domain = question.domain
        )
        repo.logQuery(
            DnsQueryEntity(
                domain = question.domain,
                queryType = question.qTypeName,
                decision = if (upstreamBlocked) "UPSTREAM_BLOCKED" else "ALLOWED",
                category = if (upstreamBlocked) "DNS Blocker" else "Clean",
                providerName = provider.name,
                protocol = upstreamResult.protocolUsed,
                latencyMs = upstreamResult.latencyMs,
                bytesSaved = saved
            )
        )
        updateNotification(force = false)
    }

    private fun writePacket(outputStream: FileOutputStream, packet: ByteArray) {
        synchronized(writeLock) {
            if (!isRunning) return
            try {
                outputStream.write(packet)
            } catch (_: Exception) {
                // Ignore transient write errors while tearing down TUN
            }
        }
    }

    private fun stopVpn() {
        isRunning = false
        readerThread?.interrupt()
        readerThread = null
        try {
            vpnInterface?.close()
        } catch (_: Exception) {
        }
        vpnInterface = null
        VpnStateHolder.setRunning(false)
        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onRevoke() {
        stopVpn()
        super.onRevoke()
    }

    override fun onDestroy() {
        isRunning = false
        try {
            vpnInterface?.close()
        } catch (_: Exception) {
        }
        VpnStateHolder.setRunning(false)
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                getString(R.string.vpn_notification_channel_name),
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = getString(R.string.vpn_notification_channel_desc)
                setShowBadge(false)
            }
            val nm = getSystemService(NotificationManager::class.java)
            nm?.createNotificationChannel(channel)
        }
    }

    private fun updateNotification(force: Boolean) {
        val now = System.currentTimeMillis()
        val prev = lastNotificationUpdateMs.get()
        if (!force && now - prev < 1500L) return
        if (!force && !lastNotificationUpdateMs.compareAndSet(prev, now)) return
        if (force) lastNotificationUpdateMs.set(now)

        val nm = getSystemService(NotificationManager::class.java)
        nm?.notify(NOTIFICATION_ID, buildNotification())
    }

    private fun buildNotification(): Notification {
        val repo = (application as NetShieldApp).repository
        val prefs = repo.getCurrentPreferences()
        val provider = repo.getActiveProviderSnapshot()
        val runtime = VpnStateHolder.state.value

        val openAppIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val toggleIntent = PendingIntent.getService(
            this,
            1,
            Intent(this, NetShieldVpnService::class.java).apply { action = ACTION_TOGGLE_FILTERING },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = PendingIntent.getService(
            this,
            2,
            Intent(this, NetShieldVpnService::class.java).apply { action = ACTION_STOP },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val title = if (prefs.isAdFilteringEnabled) {
            getString(R.string.vpn_notification_title_active)
        } else {
            getString(R.string.vpn_notification_title_paused)
        }
        val toggleLabel = if (prefs.isAdFilteringEnabled) {
            getString(R.string.vpn_action_pause)
        } else {
            getString(R.string.vpn_action_resume)
        }
        val contentText = "${provider.name} • ${runtime.sessionBlockedCount} blocked • ${formatBytesCompact(runtime.sessionBytesSaved)} saved"

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(title)
            .setContentText(contentText)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(openAppIntent)
            .addAction(0, toggleLabel, toggleIntent)
            .addAction(0, getString(R.string.vpn_action_disconnect), stopIntent)
            .build()
    }

    private fun formatBytesCompact(bytes: Long): String {
        return when {
            bytes >= 1_000_000_000L -> String.format("%.2f GB", bytes / 1_000_000_000.0)
            bytes >= 1_000_000L -> String.format("%.1f MB", bytes / 1_000_000.0)
            bytes >= 1_000L -> String.format("%.0f KB", bytes / 1_000.0)
            else -> "$bytes B"
        }
    }
}
