package com.whoastra.woodterm.model

import android.content.Context
import android.os.Handler
import android.os.Looper
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.buildAnnotatedString
import com.whoastra.woodterm.logging.SessionLogger
import com.whoastra.woodterm.logging.defaultLogFilename
import com.whoastra.woodterm.parsers.HexFormat
import com.whoastra.woodterm.transport.Connection
import com.whoastra.woodterm.transport.ConnectionListener
import com.whoastra.woodterm.transport.UdpForwarder
import com.whoastra.woodterm.ui.theme.Wt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.ArrayDeque
import java.util.Date
import java.util.Locale
import java.util.concurrent.Executors
import kotlin.concurrent.thread

// --- per-panel field state (lives here so it survives tab switches) ---------

class SerialFields {
    var portKey by mutableStateOf("")
    var baud by mutableStateOf("9600")
    var dataBits by mutableStateOf("8")
    var parity by mutableStateOf("None")      // None/Even/Odd/Mark/Space
    var stopBits by mutableStateOf("1")       // 1 / 1.5 / 2
    var flow by mutableStateOf("None")        // None / XON/XOFF / RTS/CTS / DSR/DTR
}

class TcpClientFields {
    var host by mutableStateOf("127.0.0.1")
    var port by mutableStateOf("4001")
    var autoReconnect by mutableStateOf(false)
}

class TcpServerFields {
    var bind by mutableStateOf("0.0.0.0")
    var port by mutableStateOf("4001")
}

class UdpFields {
    var bind by mutableStateOf("0.0.0.0")
    var bindPort by mutableStateOf("11000")
    var remoteHost by mutableStateOf("")
    var remotePort by mutableStateOf("0")
    var mcast by mutableStateOf("")
    var iface by mutableStateOf("")
    var broadcast by mutableStateOf(false)
}

class ViewFields {
    var displayMode by mutableStateOf("ASCII") // ASCII / HEX / Mixed
    var lineMode by mutableStateOf(true)
    var delim by mutableStateOf("CRLF")
    var autoscroll by mutableStateOf(true)
    var paused by mutableStateOf(false)
}

class LogFields {
    var raw by mutableStateOf(true)
    var text by mutableStateOf(true)
    var rotateMb by mutableStateOf("0")
    var explicitBase by mutableStateOf("") // blank = auto-generate from summary
}

class FwdFields {
    var host by mutableStateOf("127.0.0.1")
    var port by mutableStateOf("12000")
    var broadcast by mutableStateOf(false)
    var perLine by mutableStateOf(true)
    var delim by mutableStateOf("CRLF")
}

class SimFields {
    var interval by mutableStateOf("1000")
    var loop by mutableStateOf(true)
    var ending by mutableStateOf("CRLF")     // As-is / CR / LF / CRLF
    var stripTs by mutableStateOf(false)
    var fileName by mutableStateOf("")       // loaded file name (library or imported)
}

class SendFields {
    var text by mutableStateOf("")
    var mode by mutableStateOf("ASCII")      // ASCII / HEX
    var ending by mutableStateOf("CRLF")     // None / CR / LF / CRLF
    var interval by mutableStateOf("1000")
}

// --- session -----------------------------------------------------------------

/** One independent terminal session (== one desktop tab). */
class Session(val id: Int, private val app: Context) : ConnectionListener {

    companion object {
        const val MAX_LINES = 5000
        const val TRIM_CHUNK = 250
        val SEND_ENDINGS = mapOf(
            "None" to ByteArray(0),
            "CR" to byteArrayOf(13),
            "LF" to byteArrayOf(10),
            "CRLF" to byteArrayOf(13, 10),
        )
        val SIM_ENDINGS = mapOf(
            "As-is" to ByteArray(0),
            "CR" to byteArrayOf(13),
            "LF" to byteArrayOf(10),
            "CRLF" to byteArrayOf(13, 10),
        )
    }

    private val main = Handler(Looper.getMainLooper())
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val ioExecutor = Executors.newSingleThreadExecutor { r ->
        Thread(r, "wt-session-$id-io").apply { isDaemon = true }
    }
    private val timeFmt = SimpleDateFormat("HH:mm:ss.SSS", Locale.US)

    // tab + panel expansion state
    var title by mutableStateOf("New Session")
    var customName by mutableStateOf("") // user-chosen name; blank = auto summary
    var configExpanded by mutableStateOf(true)
    var logExpanded by mutableStateOf(false)
    var fwdExpanded by mutableStateOf(false)
    var simExpanded by mutableStateOf(false)

    // connection
    var transport by mutableStateOf("Serial")
    val serial = SerialFields()
    val tcpClient = TcpClientFields()
    val tcpServer = TcpServerFields()
    val udp = UdpFields()
    var connection: Connection? = null
        private set
    var connected by mutableStateOf(false)
    var connecting by mutableStateOf(false)
    var statusText by mutableStateOf("disconnected")
    var statusColor by mutableStateOf<Color>(Wt.STATUS_DISCONNECTED)

    // data view
    val view = ViewFields()
    val lines = mutableStateListOf<AnnotatedString>()
    private var partial: ByteArray = ByteArray(0)
    private val pending = mutableListOf<Pair<ByteArray, Date>>()

    // stats
    var rxBytes by mutableLongStateOf(0L)
    var txBytes by mutableLongStateOf(0L)
    var fwdBytes by mutableLongStateOf(0L)
    var rateText by mutableStateOf("0.0 Hz")
    var elapsedText by mutableStateOf("00:00:00")
    private val msgTimes = ArrayDeque<Long>()
    private var connectNanos: Long? = null
    private var statsJob: Job? = null

    // logging
    val log = LogFields()
    var logging by mutableStateOf(false)
    private var logger: SessionLogger? = null

    // forward RX -> UDP
    val fwd = FwdFields()
    var forwarding by mutableStateOf(false)
    private var forwarder: UdpForwarder? = null
    private var fwdPartial: ByteArray = ByteArray(0)

    // simulator
    val sim = SimFields()
    var simPlaying by mutableStateOf(false)
    var simFileLabel by mutableStateOf("no file loaded")
    var simProgress by mutableStateOf("")
    var simLines: List<String> = emptyList()
        private set
    private var simIdx = 0
    private var simJob: Job? = null

    // send bar
    val send = SendFields()
    val history = mutableStateListOf<String>()
    var repeating by mutableStateOf(false)
    private var repeatJob: Job? = null

    /** Tab label: the custom name when set, otherwise the connection summary. */
    fun displayTitle(): String = customName.trim().ifBlank { title }

    // --- directories --------------------------------------------------------
    fun logDir(): File = File(app.getExternalFilesDir(null), "logs")
    fun protocolDir(): File = File(app.getExternalFilesDir(null), "protocols")

    // --- listener marshalling (reader thread -> main) -------------------------
    override fun onData(data: ByteArray, tsNanos: Long) {
        main.post { handleData(data, tsNanos) }
    }

    override fun onStatus(status: String) {
        main.post { handleStatus(status) }
    }

    override fun onError(message: String) {
        main.post { setError(message) }
    }

    // --- connection lifecycle ------------------------------------------------
    fun connect(conn: Connection) {
        if (connected || connecting) return
        connection = conn
        conn.listener = this
        rxBytes = 0
        txBytes = 0
        msgTimes.clear()
        connecting = true
        setState("connecting…", Wt.TIMESTAMP)
        scope.launch {
            try {
                withContext(Dispatchers.IO) { conn.open() }
            } catch (e: Exception) {
                connecting = false
                connection = null
                setError("open failed: ${e.message}")
                return@launch
            }
            connecting = false
            connected = true
            connectNanos = System.nanoTime()
            title = conn.configSummary()
            configExpanded = false // auto-collapse config on connect
            startStatsTicker()
        }
    }

    fun disconnect() {
        val conn = connection
        connection = null
        connected = false
        connecting = false
        setRepeat(false)
        if (simPlaying) toggleSimPlaying(false)
        statsJob?.cancel()
        statsJob = null
        connectNanos = null
        setState("disconnected", Wt.STATUS_DISCONNECTED)
        configExpanded = true
        if (conn != null) {
            thread(isDaemon = true, name = "wt-close-$id") {
                try { conn.close() } catch (_: Exception) {}
            }
        }
    }

    private fun handleStatus(status: String) {
        val lowered = status.lowercase(Locale.US)
        when {
            lowered.startsWith("error") -> setState(status, Wt.STATUS_ERROR)
            lowered.contains("connected") && !lowered.contains("disconnected") ->
                setState(status, Wt.STATUS_CONNECTED)
            lowered.contains("listening") -> setState(status, Wt.STATUS_CONNECTED)
            lowered.contains("disconnected") -> setState(status, Wt.STATUS_DISCONNECTED)
            else -> setState(status, Wt.TIMESTAMP)
        }
    }

    fun setError(message: String) = setState("error: $message", Wt.STATUS_ERROR)

    private fun setState(text: String, color: Color) {
        statusText = text
        statusColor = color
    }

    // --- data flow (main thread) ----------------------------------------------
    private fun handleData(data: ByteArray, tsNanos: Long) {
        val wall = Date()
        rxBytes += data.size
        msgTimes.addLast(tsNanos)
        if (msgTimes.size > 20000) msgTimes.removeFirst()
        if (view.paused) {
            pending.add(data to wall)
            if (pending.size > 5000) pending.removeAt(0)
        } else {
            render(data, wall)
        }
        val lg = logger
        if (logging && lg != null) {
            ioExecutor.execute {
                lg.logRaw(data)
                lg.logText(data, wall)
            }
        }
        if (forwarding) forward(data)
    }

    fun sendBytes(payload: ByteArray) {
        val conn = connection
        if (conn == null || !conn.isOpen()) {
            setError("not connected")
            return
        }
        ioExecutor.execute {
            try {
                conn.send(payload)
                main.post { txBytes += payload.size }
            } catch (e: Exception) {
                main.post { setError("send failed: ${e.message}") }
            }
        }
    }

    // --- rendering -------------------------------------------------------------
    private fun render(data: ByteArray, wall: Date) {
        if (!view.lineMode) {
            emitLine(data, wall, raw = true)
            return
        }
        val delim = TermRender.DELIMS[view.delim] ?: byteArrayOf(13, 10)
        partial += data
        val parts = TermRender.splitBytes(partial, delim)
        partial = parts.removeAt(parts.size - 1)
        for (line in parts) emitLine(line, wall)
        // Safety: don't let a delimiter-less stream grow the partial unbounded.
        if (partial.size > 65536) {
            emitLine(partial, wall, raw = true)
            partial = ByteArray(0)
        }
    }

    private fun emitLine(line: ByteArray, wall: Date, raw: Boolean = false) {
        val clean = if (raw) line else TermRender.rstripCrLf(line)
        val stamp = timeFmt.format(wall)

        when (view.displayMode) {
            "Mixed" -> {
                val mixed = TermRender.mixedLines(clean)
                if (mixed.isEmpty()) {
                    appendLines(listOf(buildAnnotatedString {
                        TermRender.timestampSpan(this, stamp)
                        if (view.lineMode) TermRender.appendNmeaFlag(this, clean)
                    }))
                    return
                }
                val out = mutableListOf<AnnotatedString>()
                out.add(buildAnnotatedString {
                    TermRender.timestampSpan(this, stamp)
                    append(mixed[0])
                    if (view.lineMode) TermRender.appendNmeaFlag(this, clean)
                })
                for (k in 1 until mixed.size) {
                    out.add(buildAnnotatedString {
                        append("      ")
                        append(mixed[k])
                    })
                }
                appendLines(out)
            }
            "HEX" -> appendLines(listOf(buildAnnotatedString {
                TermRender.timestampSpan(this, stamp)
                TermRender.appendHex(this, clean)
                if (view.lineMode) TermRender.appendNmeaFlag(this, clean)
            }))
            else -> appendLines(listOf(buildAnnotatedString {
                TermRender.timestampSpan(this, stamp)
                TermRender.appendAscii(this, clean)
                if (view.lineMode) TermRender.appendNmeaFlag(this, clean)
            }))
        }
    }

    private fun appendLines(newLines: List<AnnotatedString>) {
        lines.addAll(newLines)
        if (lines.size > MAX_LINES) {
            lines.removeRange(0, (lines.size - MAX_LINES) + TRIM_CHUNK)
        }
    }

    fun clearView() {
        lines.clear()
        partial = ByteArray(0)
    }

    fun setPaused(paused: Boolean) {
        view.paused = paused
        if (!paused && pending.isNotEmpty()) {
            val drain = pending.toList()
            pending.clear()
            for ((data, wall) in drain) render(data, wall)
        }
    }

    fun toggleLineMode(lineMode: Boolean) {
        view.lineMode = lineMode
        // Flush any partial line so buffered bytes aren't lost on switch.
        if (partial.isNotEmpty()) {
            emitLine(partial, Date())
            partial = ByteArray(0)
        }
    }

    fun bufferAsText(): String = lines.joinToString("\n") { it.text }

    // --- send bar ----------------------------------------------------------------
    private fun encodeSendPayload(): ByteArray? {
        val text = send.text
        val payload: ByteArray = if (send.mode == "HEX") {
            try {
                HexFormat.hexStringToBytes(text)
            } catch (e: IllegalArgumentException) {
                setError(e.message ?: "invalid hex input")
                return null
            }
        } else {
            text.toByteArray(Charsets.UTF_8)
        }
        val ending = SEND_ENDINGS[send.ending] ?: ByteArray(0)
        return payload + ending
    }

    /** Returns false when hex parsing failed (so repeat can stop). */
    fun sendFromBar(recordHistory: Boolean): Boolean {
        val payload = encodeSendPayload() ?: return false
        if (recordHistory) {
            val text = send.text
            if (text.isNotEmpty() && (history.isEmpty() || history.last() != text)) {
                history.add(text)
                if (history.size > 200) history.removeAt(0)
            }
        }
        sendBytes(payload)
        return true
    }

    fun setRepeat(on: Boolean) {
        if (on) {
            if (!connected) { setError("not connected"); return }
            if (!sendFromBar(recordHistory = true)) return
            repeating = true
            repeatJob = scope.launch {
                while (isActive) {
                    delay((send.interval.toLongOrNull() ?: 1000L).coerceIn(10, 600000))
                    if (!repeating) break
                    if (!sendFromBar(recordHistory = false)) break
                }
                repeating = false
            }
        } else {
            repeating = false
            repeatJob?.cancel()
            repeatJob = null
        }
    }

    // --- logging -------------------------------------------------------------------
    fun toggleLogging(on: Boolean) {
        if (on) {
            val summary = customName.trim()
                .ifBlank { connection?.configSummary() ?: "session" }
            val base = log.explicitBase.trim().ifEmpty { defaultLogFilename(summary) }
            val rotate = (log.rotateMb.toLongOrNull() ?: 0L) * 1024L * 1024L
            val lg = SessionLogger(
                logDir = logDir(),
                baseName = base,
                writeRaw = log.raw,
                writeText = log.text,
                maxBytes = rotate,
            )
            try {
                lg.start()
            } catch (e: Exception) {
                setError("log start failed: ${e.message}")
                return
            }
            logger = lg
            logging = true
            setState("logging → ${(lg.textPath ?: lg.rawPath)?.name}", Wt.STATUS_CONNECTED)
        } else {
            logger?.stop()
            logger = null
            logging = false
        }
    }

    fun latestLogFile(): File? =
        logDir().listFiles()?.maxByOrNull { it.lastModified() }

    // --- forwarding (any RX -> UDP repeater) -------------------------------------------
    fun toggleForwarding(on: Boolean) {
        if (on) {
            val port = fwd.port.toIntOrNull()
            if (port == null || port !in 1..65535) {
                setError("forward port must be 1–65535")
                return
            }
            val f = UdpForwarder(
                host = fwd.host.trim(),
                port = port,
                broadcast = fwd.broadcast,
                ttl = 8, // cross-switch reach on a rig LAN
            )
            scope.launch {
                try {
                    withContext(Dispatchers.IO) { f.open() }
                } catch (e: Exception) {
                    setError("forward start failed: ${e.message}")
                    return@launch
                }
                forwarder = f
                fwdPartial = ByteArray(0)
                fwdBytes = 0
                forwarding = true
                setState("forwarding → ${f.summary()}", Wt.STATUS_CONNECTED)
            }
        } else {
            forwarding = false
            val f = forwarder
            forwarder = null
            fwdPartial = ByteArray(0)
            if (f != null) ioExecutor.execute { f.close() }
        }
    }

    private fun forward(data: ByteArray) {
        val f = forwarder ?: return
        if (fwd.perLine) {
            val delim = TermRender.DELIMS[fwd.delim] ?: byteArrayOf(13, 10)
            fwdPartial += data
            val parts = TermRender.splitBytes(fwdPartial, delim)
            fwdPartial = parts.removeAt(parts.size - 1)
            for (line in parts) {
                if (line.isEmpty()) continue // skip empties from back-to-back delimiters
                val payload = line + delim
                ioExecutor.execute { forwardSend(f, payload) }
            }
        } else {
            ioExecutor.execute { forwardSend(f, data) }
        }
    }

    private fun forwardSend(f: UdpForwarder, payload: ByteArray) {
        try {
            val n = f.send(payload)
            main.post { fwdBytes += n }
        } catch (e: Exception) {
            main.post {
                setError("forward failed: ${e.message}")
                if (forwarding) toggleForwarding(false)
            }
        }
    }

    // --- simulator (file playback) ------------------------------------------------------
    fun simLoadText(name: String, text: String) {
        simLines = text.lines()
        sim.fileName = name
        simIdx = 0
        val nonBlank = simLines.count { it.isNotBlank() }
        simFileLabel = "$name  —  $nonBlank lines"
        simProgress = ""
    }

    fun simLoadFile(file: File) {
        val text = try {
            file.readText(Charsets.UTF_8)
        } catch (e: Exception) {
            setError("load failed: ${e.message}")
            return
        }
        simLoadText(file.name, text)
    }

    fun toggleSimPlaying(on: Boolean) {
        if (on) {
            if (!connected) { setError("connect the session before playing"); return }
            if (simLines.isEmpty()) { setError("no protocol file loaded"); return }
            simPlaying = true
            simJob = scope.launch {
                simTick() // emit the first line immediately
                while (isActive && simPlaying) {
                    delay((sim.interval.toLongOrNull() ?: 1000L).coerceIn(1, 600000))
                    if (!simPlaying) break
                    simTick()
                }
            }
        } else {
            simPlaying = false
            simJob?.cancel()
            simJob = null
        }
    }

    private fun simPayloadFor(rawLine: String): ByteArray {
        var line = rawLine
        if (sim.stripTs && line.startsWith("[") && line.contains("] ")) {
            line = line.split("] ", limit = 2)[1]
        }
        val ending = SIM_ENDINGS[sim.ending] ?: byteArrayOf(13, 10)
        return line.toByteArray(Charsets.UTF_8) + ending
    }

    private fun simTick() {
        val n = simLines.size
        if (n == 0) { toggleSimPlaying(false); return }
        var scanned = 0
        while (scanned <= n) {
            if (simIdx >= n) {
                if (sim.loop) {
                    simIdx = 0
                } else {
                    toggleSimPlaying(false)
                    simProgress = "done"
                    return
                }
            }
            val line = simLines[simIdx]
            simIdx++
            scanned++
            if (line.isBlank()) continue
            sendBytes(simPayloadFor(line))
            simProgress = "line $simIdx/$n"
            return
        }
        toggleSimPlaying(false) // entire file is blank
    }

    // --- stats -------------------------------------------------------------------------
    private fun startStatsTicker() {
        statsJob?.cancel()
        statsJob = scope.launch {
            while (isActive) {
                updateStats()
                delay(1000)
            }
        }
    }

    private fun updateStats() {
        val now = System.nanoTime()
        while (msgTimes.isNotEmpty() && now - msgTimes.peekFirst() > 1_000_000_000L) {
            msgTimes.removeFirst()
        }
        rateText = String.format(Locale.US, "%.1f Hz", msgTimes.size.toFloat())
        val start = connectNanos
        if (start != null && connection != null) {
            val elapsed = ((now - start) / 1_000_000_000L).toInt()
            val h = elapsed / 3600
            val m = (elapsed % 3600) / 60
            val s = elapsed % 60
            elapsedText = String.format(Locale.US, "%02d:%02d:%02d", h, m, s)
        }
    }

    fun fmtBytes(n: Long): String {
        var v = n.toDouble()
        for (unit in listOf("B", "KB", "MB", "GB")) {
            if (v < 1024 || unit == "GB") {
                return if (unit == "B") "${n} B" else String.format(Locale.US, "%.1f %s", v, unit)
            }
            v /= 1024
        }
        return "$n B"
    }

    // --- shutdown -------------------------------------------------------------------------
    fun shutdown() {
        statsJob?.cancel()
        simJob?.cancel()
        repeatJob?.cancel()
        logger?.stop()
        logger = null
        val f = forwarder
        forwarder = null
        val conn = connection
        connection = null
        connected = false
        thread(isDaemon = true, name = "wt-shutdown-$id") {
            try { f?.close() } catch (_: Exception) {}
            try { conn?.close() } catch (_: Exception) {}
        }
        scope.cancel()
        ioExecutor.shutdown()
    }
}
