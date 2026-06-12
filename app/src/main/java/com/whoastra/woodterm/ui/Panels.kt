package com.whoastra.woodterm.ui

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import com.whoastra.woodterm.model.Session
import com.whoastra.woodterm.ui.theme.Wt
import java.io.File

// --- Logging ---------------------------------------------------------------

@Composable
fun LoggingPanelContent(session: Session) {
    val ctx = LocalContext.current
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            WtToggleChip(
                text = if (session.logging) "Stop Logging" else "Start Logging",
                checked = session.logging,
                onCheckedChange = { session.toggleLogging(it) },
            )
            WtButton("Share latest", onClick = { shareLatestLog(ctx, session) })
        }
        Row(
            Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            WtCheckbox(
                "Raw (.raw)", session.log.raw,
                { session.log.raw = it }, enabled = !session.logging,
            )
            WtCheckbox(
                "Timestamped (.log)", session.log.text,
                { session.log.text = it }, enabled = !session.logging,
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            WtTextField(
                value = session.log.explicitBase,
                onValueChange = { session.log.explicitBase = it },
                label = "File name (blank = auto)",
                placeholder = "auto from connection",
                modifier = Modifier.weight(2f),
                enabled = !session.logging,
            )
            WtTextField(
                value = session.log.rotateMb,
                onValueChange = { session.log.rotateMb = it },
                label = "Rotate at (MB)",
                modifier = Modifier.weight(1f),
                enabled = !session.logging,
                numeric = true,
            )
        }
        Text(
            "Folder: Android/data/com.whoastra.woodterm/files/logs (0 MB = no rotation)",
            color = Wt.TEXT_DIM, fontSize = 11.sp,
        )
    }
}

private fun shareLatestLog(ctx: Context, session: Session) {
    val f = session.latestLogFile()
    if (f == null) {
        session.setError("no log files yet")
        return
    }
    try {
        val uri = FileProvider.getUriForFile(ctx, "com.whoastra.woodterm.fileprovider", f)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        ctx.startActivity(Intent.createChooser(intent, "Share log: ${f.name}"))
    } catch (e: Exception) {
        session.setError("share failed: ${e.message}")
    }
}

// --- Forward RX -> UDP ---------------------------------------------------------

@Composable
fun ForwardPanelContent(session: Session) {
    val editable = !session.forwarding
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        WtToggleChip(
            text = if (session.forwarding) "Stop Forwarding" else "Start Forwarding",
            checked = session.forwarding,
            onCheckedChange = { session.toggleForwarding(it) },
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            WtTextField(
                value = session.fwd.host,
                onValueChange = { session.fwd.host = it },
                label = "Dest host",
                modifier = Modifier.weight(2f),
                enabled = editable,
            )
            WtTextField(
                value = session.fwd.port,
                onValueChange = { session.fwd.port = it },
                label = "Port",
                modifier = Modifier.weight(1f),
                enabled = editable,
                numeric = true,
            )
        }
        Row(
            Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            WtCheckbox(
                "Broadcast", session.fwd.broadcast,
                { session.fwd.broadcast = it }, enabled = editable,
            )
            WtCheckbox(
                "Per line", session.fwd.perLine,
                { session.fwd.perLine = it }, enabled = editable,
            )
            WtDropdown(
                label = null,
                options = listOf("CR", "LF", "CRLF"),
                selected = session.fwd.delim,
                onSelect = { session.fwd.delim = it },
                enabled = editable && session.fwd.perLine,
            )
        }
        Text(
            "Unicast IP, broadcast (e.g. 192.168.1.255), or multicast group (224–239.x.x.x). " +
                "Per line sends one UDP datagram per delimited line (recommended for NMEA).",
            color = Wt.TEXT_DIM, fontSize = 11.sp,
        )
    }
}

// --- Simulator (file playback) ---------------------------------------------------

private const val SIM_PLACEHOLDER = "— select saved protocol —"

private fun listProtocolLibrary(session: Session): List<String> {
    val exts = setOf("txt", "log", "nmea")
    return session.protocolDir().listFiles { f -> f.extension.lowercase() in exts }
        ?.map { it.name }
        ?.sortedBy { it.lowercase() }
        ?: emptyList()
}

@Composable
fun SimulatorPanelContent(session: Session) {
    val ctx = LocalContext.current
    var libFiles by remember { mutableStateOf(listProtocolLibrary(session)) }
    var showSaveDialog by remember { mutableStateOf(false) }

    val openDoc = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            try {
                val text = ctx.contentResolver.openInputStream(uri)
                    ?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }
                    ?: throw IllegalStateException("cannot open file")
                session.simLoadText(displayName(ctx, uri), text)
            } catch (e: Exception) {
                session.setError("load failed: ${e.message}")
            }
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            WtDropdown(
                label = "Protocol library",
                options = listOf(SIM_PLACEHOLDER) + libFiles,
                selected = session.sim.fileName.ifBlank { SIM_PLACEHOLDER },
                onSelect = { name ->
                    if (name != SIM_PLACEHOLDER) {
                        session.simLoadFile(File(session.protocolDir(), name))
                    }
                },
                modifier = Modifier.weight(1f),
            )
            WtButton("⟳", onClick = { libFiles = listProtocolLibrary(session) })
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            WtButton("Load file…", onClick = {
                openDoc.launch(arrayOf("text/*", "application/octet-stream", "*/*"))
            })
            WtButton("Save to library…", onClick = {
                if (session.simLines.isEmpty()) session.setError("nothing loaded to save")
                else showSaveDialog = true
            })
        }
        Text(session.simFileLabel, color = Wt.TEXT_DIM, fontSize = 12.sp)
        Row(
            Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            WtCheckbox(
                "Strip [timestamp]", session.sim.stripTs,
                { session.sim.stripTs = it },
            )
            WtCheckbox("Loop", session.sim.loop, { session.sim.loop = it })
            WtDropdown(
                label = null,
                options = listOf("As-is", "CR", "LF", "CRLF"),
                selected = session.sim.ending,
                onSelect = { session.sim.ending = it },
            )
            WtTextField(
                value = session.sim.interval,
                onValueChange = { session.sim.interval = it },
                modifier = Modifier.width(90.dp),
                numeric = true,
            )
            Text("ms/line", color = Wt.TEXT_DIM, fontSize = 12.sp)
        }
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            WtToggleChip(
                text = if (session.simPlaying) "Stop" else "Play",
                checked = session.simPlaying,
                onCheckedChange = { session.toggleSimPlaying(it) },
                enabled = session.connected && session.simLines.isNotEmpty(),
            )
            Text(session.simProgress, color = Wt.TIMESTAMP, fontSize = 12.sp)
        }
    }

    if (showSaveDialog) {
        var name by remember {
            mutableStateOf(session.sim.fileName.ifBlank { "protocol.txt" })
        }
        AlertDialog(
            onDismissRequest = { showSaveDialog = false },
            containerColor = Wt.PANEL,
            title = { Text("Save protocol to library", color = Wt.TEXT, fontSize = 16.sp) },
            text = {
                WtTextField(value = name, onValueChange = { name = it }, label = "File name")
            },
            confirmButton = {
                WtButton("Save", accent = true, onClick = {
                    val safe = name.trim().ifEmpty { "protocol.txt" }
                    val fileName = if (safe.contains('.')) safe else "$safe.txt"
                    try {
                        session.protocolDir().mkdirs()
                        File(session.protocolDir(), fileName)
                            .writeText(session.simLines.joinToString("\n") + "\n", Charsets.UTF_8)
                        session.sim.fileName = fileName
                        libFiles = listProtocolLibrary(session)
                    } catch (e: Exception) {
                        session.setError("save failed: ${e.message}")
                    }
                    showSaveDialog = false
                })
            },
            dismissButton = {
                WtButton("Cancel", onClick = { showSaveDialog = false })
            },
        )
    }
}

private fun displayName(ctx: Context, uri: Uri): String {
    try {
        ctx.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            ?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val name = cursor.getString(0)
                    if (!name.isNullOrBlank()) return name
                }
            }
    } catch (_: Exception) {}
    return uri.lastPathSegment ?: "protocol.txt"
}
