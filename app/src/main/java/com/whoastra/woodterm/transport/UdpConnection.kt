package com.whoastra.woodterm.transport

import android.net.wifi.WifiManager
import java.io.IOException
import java.net.DatagramPacket
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.MulticastSocket
import java.net.NetworkInterface
import java.net.SocketTimeoutException

/**
 * UDP transport with unicast, multicast, and broadcast support.
 *
 * On Android, receiving multicast requires a WifiManager.MulticastLock; one is
 * acquired while a multicast group is joined. Received datagrams are prefixed
 * with `[host:port] ` so multi-source UDP can be told apart (same as desktop).
 */
class UdpConnection(
    private val bindAddr: String = "0.0.0.0",
    private val bindPort: Int = 0,
    private val remoteHost: String = "",
    private val remotePort: Int = 0,
    private val multicastGroup: String = "",
    private val interfaceIp: String = "",
    private val broadcast: Boolean = false,
    private val showSource: Boolean = true,
    private val wifiManager: WifiManager? = null,
) : Connection() {

    @Volatile private var stopping = false
    private var sock: MulticastSocket? = null
    private var reader: Thread? = null
    private var multicastLock: WifiManager.MulticastLock? = null
    private val sendLock = Any()

    override fun open() {
        if (openFlag) return
        val s = MulticastSocket(null) // unbound; configure before bind
        s.reuseAddress = true
        if (broadcast) s.broadcast = true
        val addr = if (bindAddr.isBlank()) "0.0.0.0" else bindAddr
        s.bind(InetSocketAddress(addr, bindPort))

        if (multicastGroup.isNotBlank()) {
            try {
                multicastLock = wifiManager?.createMulticastLock("woodterm")?.apply {
                    setReferenceCounted(false)
                    acquire()
                }
            } catch (_: Exception) {}
            joinMulticast(s)
        }

        s.soTimeout = 200
        sock = s
        openFlag = true
        stopping = false
        reader = Thread({ readLoop(s) }, "wt-udp-reader").apply {
            isDaemon = true
            start()
        }
    }

    private fun joinMulticast(s: MulticastSocket) {
        val group = InetAddress.getByName(multicastGroup)
        if (interfaceIp.isNotBlank()) {
            val nif = NetworkInterface.getByInetAddress(InetAddress.getByName(interfaceIp))
                ?: throw IOException("no network interface with IP $interfaceIp")
            s.joinGroup(InetSocketAddress(group, bindPort), nif)
            s.networkInterface = nif
        } else {
            @Suppress("DEPRECATION")
            s.joinGroup(group)
        }
        try {
            s.timeToLive = 8
            @Suppress("DEPRECATION")
            s.loopbackMode = false // allow observing a sender on the same host
        } catch (_: Exception) {}
    }

    private fun readLoop(s: MulticastSocket) {
        emitStatus("connected")
        val buf = ByteArray(4096)
        val packet = DatagramPacket(buf, buf.size)
        while (!stopping) {
            try {
                packet.setData(buf, 0, buf.size)
                s.receive(packet)
            } catch (e: SocketTimeoutException) {
                continue
            } catch (e: Exception) {
                if (!stopping) emitError("read error: ${e.message}")
                break
            }
            val len = packet.length
            if (len <= 0) continue
            val ts = System.nanoTime()
            val data = buf.copyOf(len)
            if (showSource) {
                val prefix = "[${packet.address?.hostAddress}:${packet.port}] "
                    .toByteArray(Charsets.US_ASCII)
                emitData(prefix + data, ts)
            } else {
                emitData(data, ts)
            }
        }
        emitStatus("disconnected")
    }

    override fun close() {
        if (!openFlag) return
        openFlag = false
        stopping = true
        val s = sock
        sock = null
        if (s != null) {
            if (multicastGroup.isNotBlank()) {
                try {
                    @Suppress("DEPRECATION")
                    s.leaveGroup(InetAddress.getByName(multicastGroup))
                } catch (_: Exception) {}
            }
            try { s.close() } catch (_: Exception) {}
        }
        try { reader?.join(2000) } catch (_: InterruptedException) {}
        reader = null
        try { multicastLock?.release() } catch (_: Exception) {}
        multicastLock = null
    }

    override fun send(data: ByteArray) {
        val s = sock
        if (s == null || !openFlag) throw IOException("socket not open")
        // Multicast send target defaults to the group if no remote host set.
        val host = remoteHost.ifBlank { multicastGroup }
        if (host.isBlank() || remotePort == 0) {
            throw IOException("no remote host/port configured for send")
        }
        synchronized(sendLock) {
            val target = InetAddress.getByName(host)
            s.send(DatagramPacket(data, data.size, target, remotePort))
        }
    }

    override fun configSummary(): String = when {
        multicastGroup.isNotBlank() -> "UDP :$bindPort mcast $multicastGroup"
        broadcast -> "UDP :$bindPort bcast"
        else -> "UDP :$bindPort"
    }
}
