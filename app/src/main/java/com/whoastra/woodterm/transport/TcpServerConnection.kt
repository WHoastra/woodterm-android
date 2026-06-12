package com.whoastra.woodterm.transport

import java.io.IOException
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.net.SocketTimeoutException

/** TCP server transport — accepts one client at a time (mirrors desktop v1). */
class TcpServerConnection(
    private val bindAddr: String = "0.0.0.0",
    private val port: Int,
) : Connection() {

    @Volatile private var stopping = false
    @Volatile private var server: ServerSocket? = null
    @Volatile private var client: Socket? = null
    private var reader: Thread? = null
    private val sendLock = Any()

    override fun open() {
        if (openFlag) return
        openFlag = true
        stopping = false
        reader = Thread({ runLoop() }, "wt-tcp-server").apply {
            isDaemon = true
            start()
        }
    }

    private fun runLoop() {
        val srv = try {
            ServerSocket().apply {
                reuseAddress = true
                bind(InetSocketAddress(bindAddr, port), 1)
                soTimeout = 200
            }
        } catch (e: Exception) {
            emitError("bind/listen failed: ${e.message}")
            emitStatus("disconnected")
            return
        }
        server = srv
        emitStatus("listening on $bindAddr:$port")

        while (!stopping) {
            val c = accept(srv) ?: continue
            client = c
            val peer = try { "${c.inetAddress.hostAddress}:${c.port}" } catch (e: Exception) { "?" }
            emitStatus("client connected $peer")
            serveClient(c)
            client = null
            try { c.close() } catch (_: Exception) {}
            if (!stopping) {
                emitStatus("client disconnected; listening on $bindAddr:$port")
            }
        }
        try { srv.close() } catch (_: Exception) {}
        emitStatus("disconnected")
    }

    private fun accept(srv: ServerSocket): Socket? {
        return try {
            val c = srv.accept()
            c.soTimeout = 200
            c
        } catch (e: SocketTimeoutException) {
            null
        } catch (e: Exception) {
            if (!stopping) emitError("accept error: ${e.message}")
            null
        }
    }

    private fun serveClient(c: Socket) {
        val input = try { c.getInputStream() } catch (e: IOException) { return }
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
            if (n < 0) return // client closed
            if (n > 0) emitData(buf.copyOf(n), System.nanoTime())
        }
    }

    override fun close() {
        if (!openFlag) return
        openFlag = false
        stopping = true
        try { client?.close() } catch (_: Exception) {}
        try { server?.close() } catch (_: Exception) {}
        try { reader?.join(2000) } catch (_: InterruptedException) {}
        reader = null
        client = null
        server = null
    }

    override fun send(data: ByteArray) {
        val c = client
        if (c == null || !openFlag) throw IOException("no client connected")
        synchronized(sendLock) {
            val out = c.getOutputStream()
            out.write(data)
            out.flush()
        }
    }

    override fun configSummary(): String = "TCP server $bindAddr:$port"
}
