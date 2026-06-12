package com.whoastra.woodterm.ui

import android.content.Context
import android.net.wifi.WifiManager
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.whoastra.woodterm.model.Session
import com.whoastra.woodterm.transport.SerialConnection
import com.whoastra.woodterm.transport.TcpClientConnection
import com.whoastra.woodterm.transport.TcpServerConnection
import com.whoastra.woodterm.transport.UdpConnection
import com.whoastra.woodterm.transport.UsbAccess
import com.whoastra.woodterm.ui.theme.Wt

private val TRANSPORTS = listOf("Serial", "TCP Client", "TCP Server", "UDP")
private val STANDARD_BAUDS = listOf(
    "300", "600", "1200", "2400", "4800", "9600", "14400", "19200", "28800",
    "38400", "57600", "115200", "230400", "460800", "921600",
)

@Composable
fun ConnectionPanelContent(session: Session) {
    val ctx = LocalContext.current
    var ports by remember { mutableStateOf(UsbAccess.listPorts(ctx)) }
    val editable = !session.connected && !session.connecting

    // Auto-select the first detected adapter when nothing is chosen yet.
    LaunchedEffect(ports) {
        if (session.serial.portKey.isBlank() && ports.isNotEmpty()) {
            session.serial.portKey = ports.first().key
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        WtDropdown(
            label = "Transport",
            options = TRANSPORTS,
            selected = session.transport,
            onSelect = { session.transport = it },
            enabled = editable,
        )

        when (session.transport) {
            "Serial" -> SerialPage(session, ports, editable, onRefresh = {
                ports = UsbAccess.listPorts(ctx)
            })
            "TCP Client" -> TcpClientPage(session, editable)
            "TCP Server" -> TcpServerPage(session, editable)
            "UDP" -> UdpPage(session, editable)
        }

        WtButton(
            text = when {
                session.connecting -> "Connecting…"
                session.connected -> "Disconnect"
                else -> "Connect"
            },
            onClick = { connectFromFields(ctx, session) },
            accent = !session.connected,
            enabled = !session.connecting,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

// --- transport pages -----------------------------------------------------------

@Composable
private fun SerialPage(
    session: Session,
    ports: List<UsbAccess.PortEntry>,
    editable: Boolean,
    onRefresh: () -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PortDropdown(session, ports, editable, Modifier.weight(1f))
            WtButton("⟳", onClick = onRefresh, enabled = editable)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            WtComboField(
                label = "Baud",
                value = session.serial.baud,
                onValueChange = { session.serial.baud = it },
                options = STANDARD_BAUDS,
                modifier = Modifier.weight(1f),
                enabled = editable,
            )
            WtDropdown(
                label = "Data bits",
                options = listOf("5", "6", "7", "8"),
                selected = session.serial.dataBits,
                onSelect = { session.serial.dataBits = it },
                modifier = Modifier.weight(1f),
                enabled = editable,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            WtDropdown(
                label = "Parity",
                options = listOf("None", "Even", "Odd", "Mark", "Space"),
                selected = session.serial.parity,
                onSelect = { session.serial.parity = it },
                modifier = Modifier.weight(1f),
                enabled = editable,
            )
            WtDropdown(
                label = "Stop bits",
                options = listOf("1", "1.5", "2"),
                selected = session.serial.stopBits,
                onSelect = { session.serial.stopBits = it },
                modifier = Modifier.weight(1f),
                enabled = editable,
            )
        }
        WtDropdown(
            label = "Flow control",
            options = listOf("None", "XON/XOFF", "RTS/CTS", "DSR/DTR"),
            selected = session.serial.flow,
            onSelect = { session.serial.flow = it },
            enabled = editable,
        )
        if (ports.isEmpty()) {
            Text(
                "No USB serial adapter found — plug one into the phone's USB-C/OTG port and tap ⟳",
                color = Wt.TEXT_DIM, fontSize = 11.sp,
            )
        }
    }
}

@Composable
private fun PortDropdown(
    session: Session,
    ports: List<UsbAccess.PortEntry>,
    enabled: Boolean,
    modifier: Modifier = Modifier,
) {
    var expanded by remember { mutableStateOf(false) }
    val selectedLabel = ports.firstOrNull { it.key == session.serial.portKey }?.label
        ?: if (session.serial.portKey.isBlank()) "(no ports found)"
        else "${session.serial.portKey} (saved)"
    Column(modifier) {
        FieldLabel("Port")
        Spacer(Modifier.height(3.dp))
        Box {
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(5.dp))
                    .background(Wt.BG)
                    .border(1.dp, Wt.ACCENT, RoundedCornerShape(5.dp))
                    .clickable(enabled = enabled) { expanded = true }
                    .padding(horizontal = 10.dp, vertical = 9.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    selectedLabel,
                    color = if (enabled) Wt.TEXT else Wt.TEXT_DIM,
                    fontSize = 13.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
                Text("▾", color = Wt.TEXT_DIM, fontSize = 12.sp)
            }
            DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
                if (ports.isEmpty()) {
                    DropdownMenuItem(
                        text = { Text("(no ports found)", color = Wt.TEXT_DIM, fontSize = 13.sp) },
                        onClick = { expanded = false },
                    )
                }
                for (p in ports) {
                    DropdownMenuItem(
                        text = { Text(p.label, color = Wt.TEXT, fontSize = 13.sp) },
                        onClick = {
                            expanded = false
                            session.serial.portKey = p.key
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun TcpClientPage(session: Session, editable: Boolean) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            WtTextField(
                value = session.tcpClient.host,
                onValueChange = { session.tcpClient.host = it },
                label = "Host",
                modifier = Modifier.weight(2f),
                enabled = editable,
            )
            WtTextField(
                value = session.tcpClient.port,
                onValueChange = { session.tcpClient.port = it },
                label = "Port",
                modifier = Modifier.weight(1f),
                enabled = editable,
                numeric = true,
            )
        }
        WtCheckbox(
            label = "Auto-reconnect (with backoff)",
            checked = session.tcpClient.autoReconnect,
            onCheckedChange = { session.tcpClient.autoReconnect = it },
            enabled = editable,
        )
    }
}

@Composable
private fun TcpServerPage(session: Session, editable: Boolean) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        WtTextField(
            value = session.tcpServer.bind,
            onValueChange = { session.tcpServer.bind = it },
            label = "Bind address",
            modifier = Modifier.weight(2f),
            enabled = editable,
        )
        WtTextField(
            value = session.tcpServer.port,
            onValueChange = { session.tcpServer.port = it },
            label = "Port",
            modifier = Modifier.weight(1f),
            enabled = editable,
            numeric = true,
        )
    }
}

@Composable
private fun UdpPage(session: Session, editable: Boolean) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            WtTextField(
                value = session.udp.bind,
                onValueChange = { session.udp.bind = it },
                label = "Bind address",
                modifier = Modifier.weight(2f),
                enabled = editable,
            )
            WtTextField(
                value = session.udp.bindPort,
                onValueChange = { session.udp.bindPort = it },
                label = "Bind port",
                modifier = Modifier.weight(1f),
                enabled = editable,
                numeric = true,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            WtTextField(
                value = session.udp.remoteHost,
                onValueChange = { session.udp.remoteHost = it },
                label = "Remote host (for send)",
                placeholder = "optional",
                modifier = Modifier.weight(2f),
                enabled = editable,
            )
            WtTextField(
                value = session.udp.remotePort,
                onValueChange = { session.udp.remotePort = it },
                label = "Remote port",
                modifier = Modifier.weight(1f),
                enabled = editable,
                numeric = true,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            WtTextField(
                value = session.udp.mcast,
                onValueChange = { session.udp.mcast = it },
                label = "Multicast group",
                placeholder = "e.g. 239.1.1.1",
                modifier = Modifier.weight(1f),
                enabled = editable,
            )
            WtTextField(
                value = session.udp.iface,
                onValueChange = { session.udp.iface = it },
                label = "Interface IP",
                placeholder = "optional",
                modifier = Modifier.weight(1f),
                enabled = editable,
            )
        }
        WtCheckbox(
            label = "Enable broadcast (SO_BROADCAST)",
            checked = session.udp.broadcast,
            onCheckedChange = { session.udp.broadcast = it },
            enabled = editable,
        )
    }
}

// --- connect logic ------------------------------------------------------------

/** Connect (or disconnect) using the session's current field values. */
fun connectFromFields(ctx: Context, session: Session) {
    if (session.connected) {
        session.disconnect()
        return
    }
    when (session.transport) {
        "Serial" -> {
            val ports = UsbAccess.listPorts(ctx)
            val entry = ports.firstOrNull { it.key == session.serial.portKey }
                ?: ports.firstOrNull().takeIf { session.serial.portKey.isBlank() }
            if (entry == null) {
                session.setError("no serial port selected")
                return
            }
            val baud = session.serial.baud.trim().toIntOrNull()
            if (baud == null || baud <= 0) {
                session.setError("baud rate must be a positive integer")
                return
            }
            val parityLetter = when (session.serial.parity) {
                "Even" -> "E"; "Odd" -> "O"; "Mark" -> "M"; "Space" -> "S"; else -> "N"
            }
            val flowKey = when (session.serial.flow) {
                "XON/XOFF" -> "xonxoff"; "RTS/CTS" -> "rtscts"; "DSR/DTR" -> "dsrdtr"; else -> "none"
            }
            val conn = SerialConnection(
                usbManager = UsbAccess.usbManager(ctx),
                driver = entry.driver,
                portIndex = entry.portIndex,
                portLabel = entry.shortName,
                baudRate = baud,
                dataBits = session.serial.dataBits.toIntOrNull() ?: 8,
                parity = parityLetter,
                stopBits = session.serial.stopBits,
                flow = flowKey,
            )
            UsbAccess.ensurePermission(ctx, entry.driver.device) { granted ->
                if (granted) session.connect(conn)
                else session.setError("USB permission denied")
            }
        }
        "TCP Client" -> {
            val port = session.tcpClient.port.trim().toIntOrNull()
            if (port == null || port !in 1..65535) {
                session.setError("port must be 1–65535")
                return
            }
            session.connect(
                TcpClientConnection(
                    host = session.tcpClient.host.trim(),
                    port = port,
                    autoReconnect = session.tcpClient.autoReconnect,
                )
            )
        }
        "TCP Server" -> {
            val port = session.tcpServer.port.trim().toIntOrNull()
            if (port == null || port !in 1..65535) {
                session.setError("port must be 1–65535")
                return
            }
            session.connect(
                TcpServerConnection(
                    bindAddr = session.tcpServer.bind.trim().ifEmpty { "0.0.0.0" },
                    port = port,
                )
            )
        }
        "UDP" -> {
            val bindPort = session.udp.bindPort.trim().toIntOrNull()
            if (bindPort == null || bindPort !in 0..65535) {
                session.setError("bind port must be 0–65535")
                return
            }
            val remotePort = session.udp.remotePort.trim().toIntOrNull() ?: 0
            val wifi = ctx.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
            session.connect(
                UdpConnection(
                    bindAddr = session.udp.bind.trim().ifEmpty { "0.0.0.0" },
                    bindPort = bindPort,
                    remoteHost = session.udp.remoteHost.trim(),
                    remotePort = remotePort,
                    multicastGroup = session.udp.mcast.trim(),
                    interfaceIp = session.udp.iface.trim(),
                    broadcast = session.udp.broadcast,
                    wifiManager = wifi,
                )
            )
        }
    }
}
