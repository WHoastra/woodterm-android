package com.whoastra.woodterm.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.whoastra.woodterm.model.Session
import com.whoastra.woodterm.ui.theme.Wt

/** Bottom send bar: input + Send, then mode / ending / history / repeat controls. */
@Composable
fun SendBar(session: Session) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            WtTextField(
                value = session.send.text,
                onValueChange = { session.send.text = it },
                placeholder = "Type data to send…",
                modifier = Modifier.weight(1f),
            )
            WtButton(
                "Send",
                onClick = { session.sendFromBar(recordHistory = true) },
                enabled = session.connected,
            )
        }
        Row(
            Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            WtDropdown(
                label = null,
                options = listOf("ASCII", "HEX"),
                selected = session.send.mode,
                onSelect = { session.send.mode = it },
            )
            Text("End:", color = Wt.TEXT_DIM, fontSize = 12.sp)
            WtDropdown(
                label = null,
                options = listOf("None", "CR", "LF", "CRLF"),
                selected = session.send.ending,
                onSelect = { session.send.ending = it },
            )
            HistoryButton(session)
            WtToggleChip(
                text = if (session.repeating) "Stop" else "Repeat",
                checked = session.repeating,
                onCheckedChange = { session.setRepeat(it) },
                enabled = session.connected,
            )
            WtTextField(
                value = session.send.interval,
                onValueChange = { session.send.interval = it },
                modifier = Modifier.width(80.dp),
                numeric = true,
            )
            Text("ms", color = Wt.TEXT_DIM, fontSize = 12.sp)
        }
    }
}

@Composable
private fun HistoryButton(session: Session) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        WtButton("History ▴", onClick = {
            if (session.history.isEmpty()) session.setError("no send history yet")
            else expanded = true
        })
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            // Most recent first, like pressing Up repeatedly on the desktop.
            for (entry in session.history.reversed()) {
                DropdownMenuItem(
                    text = {
                        Text(
                            entry, color = Wt.TEXT, fontSize = 13.sp,
                            maxLines = 1, overflow = TextOverflow.Ellipsis,
                        )
                    },
                    onClick = {
                        expanded = false
                        session.send.text = entry
                    },
                )
            }
        }
    }
}

/** Compact status strip: state dot + text, then RX/TX/FWD/rate/elapsed. */
@Composable
fun StatusBar(session: Session, onToggleConnect: (() -> Unit)? = null) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(5.dp))
            .background(Wt.PANEL)
            .padding(horizontal = 8.dp, vertical = 5.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("●", color = session.statusColor, fontSize = 12.sp)
            Text(
                "  " + session.statusText,
                color = Wt.TEXT,
                fontSize = 12.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f),
            )
            if (onToggleConnect != null) {
                WtButton(
                    text = if (session.connected) "Disconnect" else "Connect",
                    onClick = onToggleConnect,
                    accent = !session.connected,
                    enabled = !session.connecting,
                )
            }
        }
        Row(
            Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text("RX ${session.fmtBytes(session.rxBytes)}", color = Wt.TEXT_DIM, fontSize = 12.sp)
            Text("TX ${session.fmtBytes(session.txBytes)}", color = Wt.TEXT_DIM, fontSize = 12.sp)
            Text("FWD ${session.fmtBytes(session.fwdBytes)}", color = Wt.HEX, fontSize = 12.sp)
            Text(session.rateText, color = Wt.TIMESTAMP, fontSize = 12.sp)
            Text(session.elapsedText, color = Wt.TEXT_DIM, fontSize = 12.sp)
        }
    }
}
