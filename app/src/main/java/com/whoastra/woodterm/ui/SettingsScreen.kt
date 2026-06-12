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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.whoastra.woodterm.model.Session
import com.whoastra.woodterm.ui.theme.Wt

/**
 * Full-screen session settings, opened from the hamburger (☰) button.
 * Keeps the main screen clear for live data. Auto-closes when a connection
 * made from in here succeeds, dropping straight onto the terminal.
 */
@Composable
fun SettingsScreen(session: Session, onClose: () -> Unit) {
    var wasConnected by remember { mutableStateOf(session.connected) }
    LaunchedEffect(session.connected) {
        if (session.connected && !wasConnected) onClose()
        wasConnected = session.connected
    }

    Column(Modifier.fillMaxSize()) {
        Row(
            Modifier
                .fillMaxWidth()
                .background(Wt.PANEL)
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            WtButton("← Done", onClick = onClose)
            Spacer(Modifier.weight(1f))
            Text(
                session.displayTitle(),
                color = Wt.TEXT,
                fontSize = 15.sp,
                fontWeight = FontWeight.Bold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        // Status pinned under the header so connect errors are always visible.
        Column(Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
            StatusBar(session)
        }

        Column(
            Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(start = 10.dp, end = 10.dp, bottom = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            WtTextField(
                value = session.customName,
                onValueChange = { session.customName = it },
                label = "Session name (shown on the tab)",
                placeholder = "auto: connection summary",
            )
            ExpandableCard(
                "Connection config",
                session.configExpanded,
                { session.configExpanded = !session.configExpanded },
            ) { ConnectionPanelContent(session) }
            ExpandableCard(
                "Logging",
                session.logExpanded,
                { session.logExpanded = !session.logExpanded },
            ) { LoggingPanelContent(session) }
            ExpandableCard(
                "Forward RX → UDP",
                session.fwdExpanded,
                { session.fwdExpanded = !session.fwdExpanded },
            ) { ForwardPanelContent(session) }
            ExpandableCard(
                "Simulator (file playback)",
                session.simExpanded,
                { session.simExpanded = !session.simExpanded },
            ) { SimulatorPanelContent(session) }
        }
    }
}
