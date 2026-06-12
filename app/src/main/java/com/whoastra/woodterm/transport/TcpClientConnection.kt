package com.whoastra.woodterm.transport

import java.io.IOException
import java.net.InetSocketAddress
import java.net.Socket
import java.net.SocketTimeoutException
import kotlin.math.min

/** TCP client transport with optional auto-reconnect and exponential backoff. */
class TcpClientConnection(
    private val host: String,
    private val port: Int,
    private val autoReconnect: Boolean = false,
    private val backoffInitial: Double = 1.0,
    private val backoffMax: Double = 30.0,
) : Connection() {

    @Volatile private var stopping = false
    @Volatile private var socket: Socket? = null
    private var reader: Thread? = null
    private val sendLock = Any()

    override fun open() {
        if (openFlag) return
        openFlag = true
        stopping = false
        reader = Thread({ runLoop() }, "wt-tcp-client").apply {
            isDaemon = true
            start()
        }
    }

    private fun connectOnce(): Boolean {
        return try {
            val s = Socket()
            s.connect(InetSocketAddress(host, port), 5000)
            s.soTimeout = 200
            socket = s
            emitStatus("connected to $host:$port")
            true
        } catch (e: Exception) {
            if (!stopping) emitError("connect failed: ${e.message}")
            false
        }
    }

    private fun runLoop() {
        var backoff = backoffInitial
        while (!stopping) {
            if (!connectOnce()) {
                if (!autoReconnect || stopping) break
                sleepBackoff(backoff)
                backoff = min(backoff * 2, backoffMax)
                continue
            }
            backoff = backoffInitial
            readLoop()
            closeSock()
            if (!autoReconnect || stopping) break
            emitStatus("reconnecting...")
            sleepBackoff(backoff)
            backoff = min(backoff * 2, backoffMax)
        }
        emitStatus("disconnected")
    }

    private fun readLoop() {
        val s = socket ?: return
        val input = try { s.getInputStream() } catch (e: IOException) { return }
        val buf = ByteArray(4096)
        while (!stopping) {
            val n = try {
                input.read(buf)
            } catch (e: SocketTimeoutException) {
                continue
            } catch (e: Exception) {
                if (!stopping) emitError("read error: ${e.message}")
                return
            }
            if (n < 0) {
                if (!stopping) emitStatus("peer closed connection")
                return
            }
            if (n > 0) emitData(buf.copyOf(n), System.nanoTime())
        }
    }

    private fun sleepBackoff(seconds: Double) {
        var elapsed = 0.0
        while (elapsed < seconds && !stopping) {
            try { Thread.sleep(100) } catch (_: InterruptedException) { return }
            elapsed += 0.1
        }
    }

    private fun closeSock() {
        val s = socket
        socket = null
        if (s != null) {
            try { s.close() } catch (_: Exception) {}
        }
    }

    override fun close() {
        if (!openFlag) return
        openFlag = false
        stopping = true
        closeSock() // unblocks the reader
        try { reader?.join(2000) } catch (_: InterruptedException) {}
        reader = null
    }

    override fun send(data: ByteArray) {
        val s = socket
        if (s == null || !openFlag) throw IOException("not connected")
        synchronized(sendLock) {
            val out = s.getOutputStream()
            out.write(data)
            out.flush()
        }
    }

    override fun configSummary(): String = "TCP → $host:$port"
}
