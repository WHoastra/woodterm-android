package com.whoastra.woodterm.transport

import java.io.IOException
import java.net.DatagramPacket
import java.net.InetAddress
import java.net.MulticastSocket
import java.net.NetworkInterface

/**
 * Send-only UDP forwarder for repeating received data out over the network
 * (e.g. USB serial NMEA in → UDP out). Supports unicast, broadcast, and
 * multicast with configurable TTL.
 */
class UdpForwarder(
    private val host: String,
    private val port: Int,
    private val broadcast: Boolean = false,
    private val ttl: Int = 1,
    private val interfaceIp: String = "",
) {
    private var sock: MulticastSocket? = null
    private var target: InetAddress? = null
    private val lock = Any()

    companion object {
        /** True if [host] is an IPv4 multicast address (224.0.0.0–239.255.255.255). */
        fun isMulticast(host: String): Boolean {
            val first = host.split(".").firstOrNull()?.toIntOrNull() ?: return false
            return first in 224..239
        }
    }

    fun open() {
        if (host.isBlank() || port == 0) {
            throw IllegalArgumentException("forward destination host/port required")
        }
        val s = MulticastSocket()
        if (broadcast) s.broadcast = true
        if (isMulticast(host)) {
            s.timeToLive = maxOf(1, ttl)
            if (interfaceIp.isNotBlank()) {
                val nif = NetworkInterface.getByInetAddress(InetAddress.getByName(interfaceIp))
                if (nif != null) s.networkInterface = nif
            }
        }
        target = InetAddress.getByName(host.trim())
        sock = s
    }

    /** Forward [data] to the destination. Returns the number of bytes sent. */
    fun send(data: ByteArray): Int {
        val s = sock ?: throw IOException("forwarder not open")
        val t = target ?: throw IOException("forwarder not open")
        synchronized(lock) {
            s.send(DatagramPacket(data, data.size, t, port))
        }
        return data.size
    }

    fun close() {
        try { sock?.close() } catch (_: Exception) {}
        sock = null
        target = null
    }

    fun summary(): String {
        val kind = if (isMulticast(host)) "mcast" else if (broadcast) "bcast" else ""
        val tag = if (kind.isNotEmpty()) " $kind" else ""
        return "$host:$port$tag"
    }
}
