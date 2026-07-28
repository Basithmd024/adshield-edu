package com.adshield.edu.vpn

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.VpnService
import android.os.Build
import android.os.ParcelFileDescriptor
import android.util.Log
import com.adshield.edu.AdShieldApp
import com.adshield.edu.MainActivity
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.InetAddress
import java.nio.ByteBuffer

/**
 * VPN-based DNS ad blocker service.
 *
 * EDUCATIONAL NOTE - How this works:
 * 1. We create a local VPN tunnel using Android's VpnService API
 * 2. ONLY DNS traffic is routed through the tunnel (not all traffic!)
 * 3. We intercept DNS queries going to our fake DNS server (10.0.0.1)
 * 4. If the queried domain is in our blocklist → return 0.0.0.0 (sinkhole)
 * 5. If the domain is allowed → forward to a real DNS server (8.8.8.8)
 *
 * KEY FIX: We do NOT route all traffic (0.0.0.0/0) through the VPN.
 * Instead, we only route DNS queries to our fake DNS IP (10.0.0.1/32).
 * This way, HTTP/HTTPS/video streaming traffic goes through the normal
 * network path without any interference — only DNS lookups are filtered.
 *
 * This is the same technique used by apps like DNS66 and personalDNSfilter.
 * No root access required — Android's VpnService provides this capability.
 */
class AdBlockVpnService : VpnService() {

    companion object {
        private const val TAG = "AdBlockVpnService"
        private const val CHANNEL_ID = "adshield_vpn_channel"
        private const val NOTIFICATION_ID = 1

        // VPN interface configuration
        private const val VPN_ADDRESS = "10.0.0.2"       // Our VPN interface IP
        private const val FAKE_DNS = "10.0.0.1"          // Fake DNS that routes through VPN
        private const val UPSTREAM_DNS = "8.8.8.8"        // Real DNS for allowed queries
        private const val UPSTREAM_DNS_2 = "8.8.4.4"      // Backup DNS
        private const val DNS_PORT = 53
        private const val MTU = 1500

        const val ACTION_START = "com.adshield.edu.VPN_START"
        const val ACTION_STOP = "com.adshield.edu.VPN_STOP"
    }

    private var vpnInterface: ParcelFileDescriptor? = null
    private var isRunning = false
    private lateinit var blocklist: DomainBlocklist
    private val dnsHandler = DnsPacketHandler()
    @Volatile
    private var workerThread: Thread? = null

    override fun onCreate() {
        super.onCreate()
        blocklist = DomainBlocklist(this)
        blocklist.load()
        Log.d(TAG, "Blocklist loaded: ${blocklist.size()} domains")
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopVpn()
                return START_NOT_STICKY
            }
            else -> {
                startVpn()
                return START_STICKY
            }
        }
    }

    private fun startVpn() {
        if (isRunning) return

        createNotificationChannel()
        startForeground(NOTIFICATION_ID, createNotification())

        try {
            /**
             * KEY ARCHITECTURE DECISION:
             *
             * We use addRoute("10.0.0.1", 32) instead of addRoute("0.0.0.0", 0)
             *
             * - addRoute("0.0.0.0", 0) = Route ALL traffic through VPN → breaks loading!
             * - addRoute("10.0.0.1", 32) = Route ONLY DNS to our fake IP → clean filtering!
             *
             * We set our fake DNS (10.0.0.1) as the device's DNS server.
             * Android sends all DNS queries to 10.0.0.1, which gets routed
             * through our VPN tunnel. We intercept, filter, and respond.
             * All other traffic (HTTP, HTTPS, video) goes through normally.
             */
            val builder = Builder()
                .setSession("AdShield EDU")
                .addAddress(VPN_ADDRESS, 32)           // VPN interface address
                .addRoute(FAKE_DNS, 32)                // ONLY route DNS server IP through VPN
                .addDnsServer(FAKE_DNS)                 // Tell Android to use our fake DNS
                .setMtu(MTU)
                .setBlocking(false)                     // Non-blocking for responsive reads

            // Exclude our own app from the VPN to prevent loops
            try {
                builder.addDisallowedApplication(packageName)
            } catch (e: Exception) {
                Log.w(TAG, "Could not exclude own package", e)
            }

            vpnInterface = builder.establish()

            if (vpnInterface == null) {
                Log.e(TAG, "Failed to establish VPN interface")
                stopSelf()
                return
            }

            isRunning = true
            AdShieldApp.instance.blockRepository.setVpnActive(true)
            Log.d(TAG, "VPN started successfully (DNS-only mode)")

            // Start packet processing in background thread
            workerThread = Thread(::processPackets, "VPN-DnsFilter").apply {
                isDaemon = true
                start()
            }

        } catch (e: Exception) {
            Log.e(TAG, "Error starting VPN", e)
            stopVpn()
        }
    }

    private fun stopVpn() {
        isRunning = false
        AdShieldApp.instance.blockRepository.setVpnActive(false)

        workerThread?.interrupt()
        workerThread = null

        try {
            vpnInterface?.close()
            vpnInterface = null
        } catch (e: Exception) {
            Log.e(TAG, "Error closing VPN interface", e)
        }

        stopForeground(STOP_FOREGROUND_REMOVE)
        stopSelf()
        Log.d(TAG, "VPN stopped")
    }

    /**
     * Main packet processing loop.
     *
     * Since we only route DNS traffic (10.0.0.1/32) through the VPN,
     * ALL packets arriving here are DNS queries. No need to filter
     * by protocol/port — everything is DNS.
     *
     * For each DNS query:
     * 1. Parse the domain name from the packet
     * 2. Check against our blocklist
     * 3. If blocked → craft a response with 0.0.0.0 and write it back
     * 4. If allowed → forward to real DNS (8.8.8.8), get response, write back
     */
    private fun processPackets() {
        val pfd = vpnInterface ?: return
        val inputStream = FileInputStream(pfd.fileDescriptor)
        val outputStream = FileOutputStream(pfd.fileDescriptor)

        val buffer = ByteArray(MTU)

        Log.d(TAG, "DNS packet processing started")

        while (isRunning && !Thread.currentThread().isInterrupted) {
            try {
                // Read a packet from the TUN interface (non-blocking)
                val length = inputStream.read(buffer)
                if (length <= 0) {
                    // No data available, brief sleep to avoid busy-waiting
                    Thread.sleep(5)
                    continue
                }

                // Minimum size check: IP header (20) + UDP header (8) + DNS header (12)
                if (length < 40) continue

                val packet = buffer.copyOfRange(0, length)

                // Parse IP header
                val ipVersion = (packet[0].toInt() shr 4) and 0xF
                if (ipVersion != 4) continue // Only handle IPv4

                val protocol = packet[9].toInt() and 0xFF
                if (protocol != 17) continue // Only handle UDP

                val ipHeaderLength = (packet[0].toInt() and 0x0F) * 4

                // Parse UDP header
                val dstPort = ((packet[ipHeaderLength + 2].toInt() and 0xFF) shl 8) or
                        (packet[ipHeaderLength + 3].toInt() and 0xFF)

                if (dstPort != DNS_PORT) continue // Only handle DNS (port 53)

                // Extract DNS payload
                val udpHeaderLength = 8
                val dnsOffset = ipHeaderLength + udpHeaderLength
                val dnsLength = length - dnsOffset

                if (dnsLength < 12) continue

                val dnsPayload = packet.copyOfRange(dnsOffset, length)

                // Parse the DNS query
                val query = dnsHandler.parseDnsQuery(dnsPayload, dnsLength)
                if (query == null) continue

                if (blocklist.isBlocked(query.domain)) {
                    // ======== BLOCKED ========
                    Log.d(TAG, "🛡️ BLOCKED: ${query.domain}")
                    AdShieldApp.instance.blockRepository.logDnsBlocked(query.domain)

                    val dnsResponse = dnsHandler.createBlockedResponse(query)
                    val responsePacket = buildResponsePacket(packet, ipHeaderLength, dnsResponse)
                    outputStream.write(responsePacket)
                    outputStream.flush()
                } else {
                    // ======== ALLOWED: Forward to real DNS ========
                    forwardAndRespond(packet, ipHeaderLength, dnsPayload, dnsLength, outputStream)
                }

            } catch (e: InterruptedException) {
                break
            } catch (e: Exception) {
                if (isRunning) {
                    Log.e(TAG, "Packet processing error", e)
                    // Brief pause on error to avoid tight error loops
                    try { Thread.sleep(50) } catch (_: InterruptedException) { break }
                }
            }
        }

        try {
            inputStream.close()
            outputStream.close()
        } catch (e: Exception) { /* ignore */ }

        Log.d(TAG, "DNS packet processing stopped")
    }

    /**
     * Forward a DNS query to the real upstream DNS server (8.8.8.8)
     * and write the response back to the TUN interface.
     *
     * Uses protect(socket) to ensure the forwarding socket bypasses
     * our own VPN — otherwise we'd create an infinite loop!
     */
    private fun forwardAndRespond(
        originalPacket: ByteArray,
        ipHeaderLength: Int,
        dnsPayload: ByteArray,
        dnsLength: Int,
        tunOutput: FileOutputStream
    ) {
        var socket: DatagramSocket? = null
        try {
            socket = DatagramSocket()
            protect(socket) // CRITICAL: bypass our own VPN for this socket!

            val serverAddress = InetAddress.getByName(UPSTREAM_DNS)
            val requestPacket = DatagramPacket(dnsPayload, dnsLength, serverAddress, DNS_PORT)
            socket.soTimeout = 3000 // 3 second timeout
            socket.send(requestPacket)

            val responseBuffer = ByteArray(1024)
            val responsePacket = DatagramPacket(responseBuffer, responseBuffer.size)
            socket.receive(responsePacket)

            // Build response IP/UDP packet and write to TUN
            val dnsResponse = responseBuffer.copyOfRange(0, responsePacket.length)
            val fullPacket = buildResponsePacket(originalPacket, ipHeaderLength, dnsResponse)
            synchronized(tunOutput) {
                tunOutput.write(fullPacket)
                tunOutput.flush()
            }

        } catch (e: Exception) {
            Log.w(TAG, "DNS forward failed for query, trying backup DNS", e)
            // Try backup DNS
            tryBackupDns(originalPacket, ipHeaderLength, dnsPayload, dnsLength, tunOutput)
        } finally {
            socket?.close()
        }
    }

    /**
     * Fallback to backup DNS server (8.8.4.4) if primary fails.
     */
    private fun tryBackupDns(
        originalPacket: ByteArray,
        ipHeaderLength: Int,
        dnsPayload: ByteArray,
        dnsLength: Int,
        tunOutput: FileOutputStream
    ) {
        var socket: DatagramSocket? = null
        try {
            socket = DatagramSocket()
            protect(socket)

            val serverAddress = InetAddress.getByName(UPSTREAM_DNS_2)
            val requestPacket = DatagramPacket(dnsPayload, dnsLength, serverAddress, DNS_PORT)
            socket.soTimeout = 3000
            socket.send(requestPacket)

            val responseBuffer = ByteArray(1024)
            val responsePacket = DatagramPacket(responseBuffer, responseBuffer.size)
            socket.receive(responsePacket)

            val dnsResponse = responseBuffer.copyOfRange(0, responsePacket.length)
            val fullPacket = buildResponsePacket(originalPacket, ipHeaderLength, dnsResponse)
            synchronized(tunOutput) {
                tunOutput.write(fullPacket)
                tunOutput.flush()
            }

        } catch (e: Exception) {
            Log.e(TAG, "Backup DNS also failed", e)
        } finally {
            socket?.close()
        }
    }

    /**
     * Build a complete IP/UDP response packet.
     * Swaps source ↔ destination in both IP and UDP headers.
     */
    private fun buildResponsePacket(
        originalIpPacket: ByteArray,
        ipHeaderLength: Int,
        dnsResponse: ByteArray
    ): ByteArray {
        val udpLength = 8 + dnsResponse.size
        val totalLength = ipHeaderLength + udpLength
        val packet = ByteArray(totalLength)

        // Copy IP header
        System.arraycopy(originalIpPacket, 0, packet, 0, ipHeaderLength)

        // Swap source ↔ destination IP
        System.arraycopy(originalIpPacket, 12, packet, 16, 4) // src → dst
        System.arraycopy(originalIpPacket, 16, packet, 12, 4) // dst → src

        // Update total length in IP header
        packet[2] = ((totalLength shr 8) and 0xFF).toByte()
        packet[3] = (totalLength and 0xFF).toByte()

        // Swap source ↔ destination UDP ports
        packet[ipHeaderLength] = originalIpPacket[ipHeaderLength + 2]
        packet[ipHeaderLength + 1] = originalIpPacket[ipHeaderLength + 3]
        packet[ipHeaderLength + 2] = originalIpPacket[ipHeaderLength]
        packet[ipHeaderLength + 3] = originalIpPacket[ipHeaderLength + 1]

        // UDP length
        packet[ipHeaderLength + 4] = ((udpLength shr 8) and 0xFF).toByte()
        packet[ipHeaderLength + 5] = (udpLength and 0xFF).toByte()

        // UDP checksum = 0 (optional for IPv4)
        packet[ipHeaderLength + 6] = 0
        packet[ipHeaderLength + 7] = 0

        // DNS response payload
        System.arraycopy(dnsResponse, 0, packet, ipHeaderLength + 8, dnsResponse.size)

        // Recalculate IP header checksum
        packet[10] = 0
        packet[11] = 0
        val checksum = calculateIpChecksum(packet, ipHeaderLength)
        packet[10] = ((checksum shr 8) and 0xFF).toByte()
        packet[11] = (checksum and 0xFF).toByte()

        return packet
    }

    private fun calculateIpChecksum(header: ByteArray, length: Int): Int {
        var sum = 0
        var i = 0
        while (i < length) {
            sum += ((header[i].toInt() and 0xFF) shl 8) or
                    (header.getOrElse(i + 1) { 0 }.toInt() and 0xFF)
            i += 2
        }
        while (sum shr 16 != 0) {
            sum = (sum and 0xFFFF) + (sum shr 16)
        }
        return sum.inv() and 0xFFFF
    }

    override fun onDestroy() {
        stopVpn()
        super.onDestroy()
    }

    override fun onRevoke() {
        stopVpn()
        super.onRevoke()
    }

    // ========================================
    // Notification (required for foreground service)
    // ========================================

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "AdShield VPN",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Shows when AdShield DNS filter is active"
                setShowBadge(false)
            }
            val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            manager.createNotificationChannel(channel)
        }
    }

    private fun createNotification(): Notification {
        val intent = Intent(this, MainActivity::class.java)
        val pendingIntent = PendingIntent.getActivity(
            this, 0, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(this, AdBlockVpnService::class.java).apply {
            action = ACTION_STOP
        }
        val stopPendingIntent = PendingIntent.getService(
            this, 1, stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return Notification.Builder(this, CHANNEL_ID)
            .setContentTitle("🛡️ AdShield EDU Active")
            .setContentText("DNS ad blocking is running • ${blocklist.size()} domains filtered")
            .setSmallIcon(android.R.drawable.ic_lock_lock)
            .setContentIntent(pendingIntent)
            .addAction(
                Notification.Action.Builder(
                    null, "Stop",
                    stopPendingIntent
                ).build()
            )
            .setOngoing(true)
            .build()
    }
}
