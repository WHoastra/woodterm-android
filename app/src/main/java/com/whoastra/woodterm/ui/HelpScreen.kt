package com.whoastra.woodterm.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.whoastra.woodterm.ui.theme.Wt

/** Built-in How To / User Guide — mirrors the desktop guide, adapted for Android. */
@Composable
fun HelpScreen(onClose: () -> Unit) {
    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier
                .fillMaxWidth()
                .background(Wt.PANEL)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            WtButton("← Back", onClick = onClose)
            Spacer(Modifier.weight(1f))
            Text(
                "How To / User Guide",
                color = Wt.TEXT, fontSize = 16.sp, fontWeight = FontWeight.Bold,
            )
        }
        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Section("1 · Quick start (60 seconds)")
            Body(
                "Plug a USB-to-serial adapter (FTDI, CP210x, CH340, PL2303, or CDC-ACM) " +
                    "into the phone with a USB-C / OTG adapter. Tap ☰ (top-left) to open " +
                    "the session settings, pick Serial, choose the port, set the baud rate " +
                    "(default 9600), then tap Connect and allow USB access when Android " +
                    "asks. Settings close automatically and live data fills the screen — " +
                    "cyan timestamps, with a green ✓ or red ✗ checksum flag on NMEA " +
                    "sentences. The Connect/Disconnect button in the bottom status bar " +
                    "reconnects without reopening settings."
            )

            Section("2 · Sessions & tabs")
            Body(
                "Each tab is one fully independent session: its own connection, display " +
                    "settings, logging, forwarding, and simulator. Tap + in the tab row for " +
                    "a new session and ✕ on a tab to close it (one session always remains). " +
                    "All of a session's setup lives behind the ☰ button — including a " +
                    "Session name field. Name it and that shows on the tab (and names the " +
                    "auto log files); leave it blank and the tab shows the connection " +
                    "summary, e.g. \"CH340 @ 9600 8N1\"."
            )

            Section("3 · Connection panel")
            Body(
                "Transports: Serial (USB OTG), TCP Client, TCP Server, and UDP.\n\n" +
                    "Serial — port, baud (pick a standard rate or type any custom integer), " +
                    "data bits 5–8, parity None/Even/Odd/Mark/Space, stop bits 1/1.5/2, and " +
                    "flow control None, XON/XOFF, RTS/CTS, DSR/DTR (support depends on the " +
                    "adapter chip; unsupported modes are reported and skipped).\n\n" +
                    "TCP Client — host, port, optional auto-reconnect with exponential backoff.\n\n" +
                    "TCP Server — bind address and port; accepts one client at a time and " +
                    "returns to listening when the client drops.\n\n" +
                    "UDP — bind address/port for receive, optional remote host/port for send, " +
                    "multicast group (224–239.x.x.x) with optional interface IP, and a " +
                    "broadcast enable. Received datagrams are tagged with their source " +
                    "[ip:port]. The panel auto-collapses on connect to give the terminal room."
            )

            Section("4 · Data view")
            Body(
                "Display modes: ASCII (control characters shown dim, like <CR><LF>), HEX " +
                    "(purple byte pairs), and Mixed (classic hexdump: offset · hex · ascii).\n\n" +
                    "Line mode splits input on the chosen delimiter (CR, LF, or CRLF) and " +
                    "stamps each line; Raw renders chunks exactly as they arrive. Auto-scroll " +
                    "follows new data; Pause buffers incoming data and replays it on Resume. " +
                    "Clear empties the screen. Copy all / Copy as hex put the visible buffer " +
                    "on the clipboard; you can also long-press to select text. Font size is " +
                    "the A− / A+ buttons in the top bar."
            )

            Section("5 · Send bar")
            Body(
                "Type data and tap Send. Mode ASCII sends the text as UTF-8; HEX parses " +
                    "byte pairs and accepts \"24 47 50\", \"24,47,50\", \"0x24\", or " +
                    "\"244750\". End appends None, CR, LF, or CRLF (default CRLF). Repeat " +
                    "re-sends the current input at the given interval in ms — tap Stop to " +
                    "end. History ▴ recalls previous sends."
            )

            Section("6 · Simulator — file playback")
            Body(
                "Replay a saved text file of device sentences so Wood Term acts as the " +
                    "device. Load file… imports a .txt/.log/.nmea file from your phone; " +
                    "Save to library… keeps it in the app's protocol library for next time. " +
                    "Set the per-line interval, line ending, optional Loop, and Strip " +
                    "[timestamp] to remove a leading \"[…] \" tag so captured .log files " +
                    "replay cleanly. Playback sends through whatever transport the session " +
                    "is connected to — serial, TCP, or UDP."
            )

            Section("7 · Logging")
            Body(
                "Two streams can run at once: Raw (.raw) is the exact bytes received, and " +
                    "Timestamped (.log) adds a wall-clock stamp per line. Files go to " +
                    "Android/data/com.whoastra.woodterm/files/logs — browse them with a " +
                    "file manager or USB cable, or tap Share latest to send the newest log " +
                    "via email/drive/etc. Leave the file name blank to auto-name from the " +
                    "connection + time. Rotate at N MB closes the file and starts .001, " +
                    ".002… when it grows past the limit (0 = no rotation)."
            )

            Section("8 · Forward RX → UDP repeater")
            Body(
                "Repeats everything this session receives out over UDP — e.g. USB serial " +
                    "NMEA in → UDP out to the rig network. Set a unicast IP, a broadcast " +
                    "address like 192.168.1.255 (tick Broadcast), or a multicast group " +
                    "(224–239.x.x.x). Per line waits for the delimiter and sends one " +
                    "datagram per line (recommended for NMEA); unticked forwards raw chunks " +
                    "as received. The FWD counter in the status bar shows bytes forwarded."
            )

            Section("9 · Status bar & statistics")
            Body(
                "The dot shows the connection state: green connected/listening, grey " +
                    "disconnected, red error (with the message beside it). RX/TX are bytes " +
                    "received/sent, FWD is bytes forwarded, the Hz figure is messages per " +
                    "second over the last second, and the clock is time since connect."
            )

            Section("10 · Save / load configs")
            Body(
                "Menu → Save Config… stores the current tab's full setup (or every tab as " +
                    "a workspace) under a name. Open Config… recreates saved sessions in new " +
                    "tabs. The JSON format matches the desktop Wood Term, so configs copied " +
                    "from the PC load here too."
            )

            Section("11 · USB tips")
            Body(
                "Use a proper USB-OTG (host) adapter or USB-C hub. When Android asks " +
                    "\"Allow Wood Term to access the USB device?\", tick \"Always open\" to " +
                    "skip the prompt next time. If no port shows up, tap ⟳ — some phones " +
                    "need OTG enabled in Settings. Power-hungry adapters may need a powered " +
                    "hub."
            )

            Spacer(Modifier.padding(8.dp))
        }
    }
}

@Composable
private fun Section(title: String) {
    Text(title, color = Wt.HIGHLIGHT, fontSize = 15.sp, fontWeight = FontWeight.Bold)
}

@Composable
private fun Body(text: String) {
    Text(text, color = Wt.TEXT, fontSize = 13.sp, lineHeight = 19.sp)
}
