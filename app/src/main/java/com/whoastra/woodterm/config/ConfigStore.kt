package com.whoastra.woodterm.config

import android.content.Context
import com.whoastra.woodterm.model.Session
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Named config presets stored as JSON in app-private storage.
 * The JSON schema mirrors the desktop app's session/workspace files, so a file
 * copied over from the PC loads here too.
 */
object ConfigStore {

    fun configsDir(ctx: Context): File =
        File(ctx.filesDir, "configs").apply { mkdirs() }

    fun listNames(ctx: Context): List<String> =
        configsDir(ctx).listFiles { f -> f.extension == "json" }
            ?.map { it.nameWithoutExtension }
            ?.sortedBy { it.lowercase() }
            ?: emptyList()

    fun delete(ctx: Context, name: String) {
        File(configsDir(ctx), "$name.json").delete()
    }

    fun load(ctx: Context, name: String): JSONObject? = try {
        JSONObject(File(configsDir(ctx), "$name.json").readText(Charsets.UTF_8))
    } catch (e: Exception) {
        null
    }

    fun saveSession(ctx: Context, name: String, session: Session) {
        File(configsDir(ctx), "${sanitize(name)}.json")
            .writeText(sessionToJson(session).toString(2), Charsets.UTF_8)
    }

    fun saveWorkspace(ctx: Context, name: String, sessions: List<Session>) {
        val obj = JSONObject()
        obj.put("type", "woodterm.workspace")
        obj.put("version", 1)
        val arr = JSONArray()
        for (s in sessions) arr.put(sessionToJson(s))
        obj.put("sessions", arr)
        File(configsDir(ctx), "${sanitize(name)}.json")
            .writeText(obj.toString(2), Charsets.UTF_8)
    }

    private fun sanitize(name: String): String =
        name.replace(Regex("[^A-Za-z0-9 _.-]"), "_").trim().ifEmpty { "config" }

    // --- session <-> json -----------------------------------------------------

    fun sessionToJson(s: Session): JSONObject {
        val obj = JSONObject()
        obj.put("type", "woodterm.session")
        obj.put("version", 1)
        obj.put("name", s.customName)

        val conn = JSONObject()
        conn.put("transport", s.transport)
        conn.put("serial", JSONObject().apply {
            put("port", s.serial.portKey)
            put("baud", s.serial.baud)
            put("bytesize", s.serial.dataBits)
            put("parity", s.serial.parity)
            put("stopbits", s.serial.stopBits)
            put("flow", s.serial.flow)
        })
        conn.put("tcp_client", JSONObject().apply {
            put("host", s.tcpClient.host)
            put("port", s.tcpClient.port.toIntOrNull() ?: 4001)
            put("reconnect", s.tcpClient.autoReconnect)
        })
        conn.put("tcp_server", JSONObject().apply {
            put("bind", s.tcpServer.bind)
            put("port", s.tcpServer.port.toIntOrNull() ?: 4001)
        })
        conn.put("udp", JSONObject().apply {
            put("bind", s.udp.bind)
            put("bind_port", s.udp.bindPort.toIntOrNull() ?: 11000)
            put("remote_host", s.udp.remoteHost)
            put("remote_port", s.udp.remotePort.toIntOrNull() ?: 0)
            put("mcast", s.udp.mcast)
            put("iface", s.udp.iface)
            put("broadcast", s.udp.broadcast)
        })
        obj.put("connection", conn)

        obj.put("logging", JSONObject().apply {
            put("raw", s.log.raw)
            put("text", s.log.text)
            put("rotate_mb", s.log.rotateMb.toIntOrNull() ?: 0)
            put("base", s.log.explicitBase)
        })
        obj.put("forward", JSONObject().apply {
            put("host", s.fwd.host)
            put("port", s.fwd.port.toIntOrNull() ?: 12000)
            put("broadcast", s.fwd.broadcast)
            put("per_line", s.fwd.perLine)
            put("delim", s.fwd.delim)
        })
        obj.put("simulator", JSONObject().apply {
            put("file", s.sim.fileName)
            put("interval", s.sim.interval.toIntOrNull() ?: 1000)
            put("loop", s.sim.loop)
            put("ending", s.sim.ending)
            put("strip_ts", s.sim.stripTs)
        })
        obj.put("view", JSONObject().apply {
            put("display", s.view.displayMode)
            put("line_mode", s.view.lineMode)
            put("delim", s.view.delim)
            put("autoscroll", s.view.autoscroll)
        })
        return obj
    }

    private val PARITY_LABELS = listOf("None", "Even", "Odd", "Mark", "Space")
    private val FLOW_LABELS = listOf("None", "XON/XOFF", "RTS/CTS", "DSR/DTR")

    fun applyJsonToSession(cfg: JSONObject, s: Session) {
        s.customName = cfg.optString("name", "")
        val conn = cfg.optJSONObject("connection") ?: JSONObject()
        s.transport = conn.optString("transport", "Serial")
            .takeIf { it in listOf("Serial", "TCP Client", "TCP Server", "UDP") } ?: "Serial"

        conn.optJSONObject("serial")?.let { sj ->
            s.serial.portKey = sj.optString("port", s.serial.portKey)
            s.serial.baud = sj.optString("baud", "9600")
            s.serial.dataBits = sj.optString("bytesize", "8")
            // Desktop stored parity/flow as combo indices; accept both forms.
            s.serial.parity = sj.opt("parity")?.let { v ->
                when (v) {
                    is Int -> PARITY_LABELS.getOrElse(v) { "None" }
                    is String -> if (v in PARITY_LABELS) v else v.toIntOrNull()
                        ?.let { PARITY_LABELS.getOrElse(it) { "None" } } ?: "None"
                    else -> "None"
                }
            } ?: "None"
            s.serial.stopBits = sj.optString("stopbits", "1")
            s.serial.flow = sj.opt("flow")?.let { v ->
                when (v) {
                    is Int -> FLOW_LABELS.getOrElse(v) { "None" }
                    is String -> if (v in FLOW_LABELS) v else v.toIntOrNull()
                        ?.let { FLOW_LABELS.getOrElse(it) { "None" } } ?: "None"
                    else -> "None"
                }
            } ?: "None"
        }
        conn.optJSONObject("tcp_client")?.let { t ->
            s.tcpClient.host = t.optString("host", "127.0.0.1")
            s.tcpClient.port = t.optInt("port", 4001).toString()
            s.tcpClient.autoReconnect = t.optBoolean("reconnect", false)
        }
        conn.optJSONObject("tcp_server")?.let { t ->
            s.tcpServer.bind = t.optString("bind", "0.0.0.0")
            s.tcpServer.port = t.optInt("port", 4001).toString()
        }
        conn.optJSONObject("udp")?.let { u ->
            s.udp.bind = u.optString("bind", "0.0.0.0")
            s.udp.bindPort = u.optInt("bind_port", 11000).toString()
            s.udp.remoteHost = u.optString("remote_host", "")
            s.udp.remotePort = u.optInt("remote_port", 0).toString()
            s.udp.mcast = u.optString("mcast", "")
            s.udp.iface = u.optString("iface", "")
            s.udp.broadcast = u.optBoolean("broadcast", false)
        }

        cfg.optJSONObject("logging")?.let { lg ->
            s.log.raw = lg.optBoolean("raw", true)
            s.log.text = lg.optBoolean("text", true)
            s.log.rotateMb = lg.optInt("rotate_mb", 0).toString()
            s.log.explicitBase = lg.optString("base", "")
        }
        cfg.optJSONObject("forward")?.let { fw ->
            s.fwd.host = fw.optString("host", "127.0.0.1")
            s.fwd.port = fw.optInt("port", 12000).toString()
            s.fwd.broadcast = fw.optBoolean("broadcast", false)
            s.fwd.perLine = fw.optBoolean("per_line", true)
            s.fwd.delim = fw.optString("delim", "CRLF")
        }
        cfg.optJSONObject("simulator")?.let { sim ->
            s.sim.interval = sim.optInt("interval", 1000).toString()
            s.sim.loop = sim.optBoolean("loop", true)
            s.sim.ending = sim.optString("ending", "CRLF")
            s.sim.stripTs = sim.optBoolean("strip_ts", false)
            val fileName = sim.optString("file", "")
            if (fileName.isNotEmpty()) {
                // Re-load from the protocol library if the file is still there.
                val f = java.io.File(s.protocolDir(), java.io.File(fileName).name)
                if (f.isFile) s.simLoadFile(f)
            }
        }
        cfg.optJSONObject("view")?.let { v ->
            s.view.displayMode = v.optString("display", "ASCII")
                .takeIf { it in listOf("ASCII", "HEX", "Mixed") } ?: "ASCII"
            s.view.lineMode = v.optBoolean("line_mode", true)
            s.view.delim = v.optString("delim", "CRLF")
            s.view.autoscroll = v.optBoolean("autoscroll", true)
        }

        // Derive a friendly tab title from the loaded transport config.
        s.title = when (s.transport) {
            "TCP Client" -> "TCP → ${s.tcpClient.host}:${s.tcpClient.port}"
            "TCP Server" -> "TCP server ${s.tcpServer.bind}:${s.tcpServer.port}"
            "UDP" -> if (s.udp.mcast.isNotBlank()) "UDP :${s.udp.bindPort} mcast ${s.udp.mcast}"
                     else "UDP :${s.udp.bindPort}"
            else -> if (s.serial.portKey.isNotBlank()) "Serial @ ${s.serial.baud}" else "New Session"
        }
    }
}
