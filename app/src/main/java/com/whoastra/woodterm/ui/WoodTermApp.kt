package com.whoastra.woodterm.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ScrollableTabRow
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.whoastra.woodterm.config.ConfigStore
import com.whoastra.woodterm.model.Session
import com.whoastra.woodterm.model.SessionManager
import com.whoastra.woodterm.ui.theme.Wt

@Composable
fun WoodTermApp() {
    val sm = SessionManager
    var showHelp by remember { mutableStateOf(false) }
    var showAbout by remember { mutableStateOf(false) }
    var showSave by remember { mutableStateOf(false) }
    var showLoad by remember { mutableStateOf(false) }

    Column(
        Modifier
            .fillMaxSize()
            .background(Wt.BG)
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        if (showHelp) {
            HelpScreen(onClose = { showHelp = false })
        } else {
            TopBar(
                onHelp = { showHelp = true },
                onAbout = { showAbout = true },
                onSaveConfig = { showSave = true },
                onLoadConfig = { showLoad = true },
            )
            SessionTabs()
            val session = sm.sessions.getOrNull(sm.currentIndex.coerceIn(0, sm.sessions.size - 1))
            if (session != null) {
                key(session.id) {
                    SessionScreen(session, Modifier.weight(1f).fillMaxWidth())
                }
            }
        }
    }

    if (showAbout) AboutDialog(onDismiss = { showAbout = false })
    if (showSave) SaveConfigDialog(onDismiss = { showSave = false })
    if (showLoad) LoadConfigDialog(onDismiss = { showLoad = false })
}

// --- top bar -----------------------------------------------------------------

@Composable
private fun TopBar(
    onHelp: () -> Unit,
    onAbout: () -> Unit,
    onSaveConfig: () -> Unit,
    onLoadConfig: () -> Unit,
) {
    val sm = SessionManager
    var menuOpen by remember { mutableStateOf(false) }
    Row(
        Modifier
            .fillMaxWidth()
            .background(Wt.PANEL)
            .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("Wood Term", color = Wt.TEXT, fontSize = 17.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.weight(1f))
        Text(
            "A−",
            color = Wt.TEXT_DIM, fontSize = 15.sp,
            modifier = Modifier
                .clickable { sm.adjustFont(-1) }
                .padding(horizontal = 8.dp, vertical = 4.dp),
        )
        Text(
            "A+",
            color = Wt.TEXT, fontSize = 15.sp,
            modifier = Modifier
                .clickable { sm.adjustFont(+1) }
                .padding(horizontal = 8.dp, vertical = 4.dp),
        )
        Box {
            Text(
                "⋮",
                color = Wt.TEXT, fontSize = 22.sp,
                modifier = Modifier
                    .clickable { menuOpen = true }
                    .padding(horizontal = 10.dp, vertical = 2.dp),
            )
            DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                MenuItem("New Session") { menuOpen = false; sm.newSession() }
                MenuItem("Close Session") { menuOpen = false; sm.closeSession(sm.currentIndex) }
                HorizontalDivider(color = Wt.ACCENT)
                MenuItem("Save Config…") { menuOpen = false; onSaveConfig() }
                MenuItem("Open Config…") { menuOpen = false; onLoadConfig() }
                HorizontalDivider(color = Wt.ACCENT)
                MenuItem("Reset font size") { menuOpen = false; sm.resetFont() }
                HorizontalDivider(color = Wt.ACCENT)
                MenuItem("How To / User Guide") { menuOpen = false; onHelp() }
                MenuItem("About") { menuOpen = false; onAbout() }
            }
        }
    }
}

@Composable
private fun MenuItem(label: String, onClick: () -> Unit) {
    DropdownMenuItem(
        text = { Text(label, color = Wt.TEXT, fontSize = 14.sp) },
        onClick = onClick,
    )
}

// --- session tabs ----------------------------------------------------------------

@Composable
private fun SessionTabs() {
    val sm = SessionManager
    val selected = sm.currentIndex.coerceIn(0, sm.sessions.size - 1)
    ScrollableTabRow(
        selectedTabIndex = selected,
        containerColor = Wt.PANEL,
        contentColor = Wt.TEXT,
        edgePadding = 0.dp,
    ) {
        sm.sessions.forEachIndexed { i, s ->
            Tab(selected = i == selected, onClick = { sm.currentIndex = i }) {
                Row(
                    Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        s.title,
                        color = if (i == selected) Wt.TEXT else Wt.TEXT_DIM,
                        fontSize = 12.sp,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.widthIn(max = 150.dp),
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "✕",
                        color = Wt.TEXT_DIM,
                        fontSize = 12.sp,
                        modifier = Modifier
                            .clickable { sm.closeSession(i) }
                            .padding(2.dp),
                    )
                }
            }
        }
        Tab(selected = false, onClick = { sm.newSession() }) {
            Text(
                "+",
                color = Wt.TEXT,
                fontSize = 18.sp,
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
            )
        }
    }
}

// --- one session screen --------------------------------------------------------------

@Composable
fun SessionScreen(session: Session, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier) {
        val maxPanelHeight = maxHeight * 0.62f
        Column(
            Modifier
                .fillMaxSize()
                .padding(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            // Collapsible config panels; they scroll internally so the terminal
            // always keeps at least ~40% of the screen.
            Column(
                Modifier
                    .heightIn(max = maxPanelHeight)
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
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
            DataView(session, Modifier.weight(1f).fillMaxWidth())
            SendBar(session)
            StatusBar(session)
        }
    }
}

// --- dialogs --------------------------------------------------------------------------

@Composable
private fun AboutDialog(onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Wt.PANEL,
        title = { Text("About Wood Term", color = Wt.TEXT, fontSize = 17.sp) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("Version 1.5.0 (Android)", color = Wt.TEXT, fontSize = 13.sp)
                Text(
                    "Serial + network terminal for offshore survey device testing.",
                    color = Wt.TEXT, fontSize = 13.sp,
                )
                Text(
                    "USB serial (OTG) · TCP client/server · UDP (unicast/multicast/broadcast)",
                    color = Wt.TEXT_DIM, fontSize = 12.sp,
                )
                Text(
                    "Bridge serial data to the network — repeat any input out over UDP. " +
                        "Replay previously recorded data to simulate a device for testing.",
                    color = Wt.TEXT_DIM, fontSize = 12.sp,
                )
                Text("Woody Straley / Whoastra Labs", color = Wt.TEXT_DIM, fontSize = 12.sp)
            }
        },
        confirmButton = { WtButton("OK", onClick = onDismiss) },
    )
}

@Composable
private fun SaveConfigDialog(onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    val sm = SessionManager
    var name by remember { mutableStateOf("session") }
    var allTabs by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Wt.PANEL,
        title = { Text("Save config", color = Wt.TEXT, fontSize = 17.sp) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                WtTextField(value = name, onValueChange = { name = it }, label = "Name")
                WtCheckbox(
                    "Save all tabs (workspace)", allTabs,
                    { allTabs = it },
                )
            }
        },
        confirmButton = {
            WtButton("Save", accent = true, onClick = {
                val current = sm.sessions.getOrNull(sm.currentIndex)
                try {
                    if (allTabs) {
                        ConfigStore.saveWorkspace(ctx, name, sm.sessions.toList())
                    } else if (current != null) {
                        ConfigStore.saveSession(ctx, name, current)
                    }
                } catch (e: Exception) {
                    current?.setError("save failed: ${e.message}")
                }
                onDismiss()
            })
        },
        dismissButton = { WtButton("Cancel", onClick = onDismiss) },
    )
}

@Composable
private fun LoadConfigDialog(onDismiss: () -> Unit) {
    val ctx = LocalContext.current
    val sm = SessionManager
    var names by remember { mutableStateOf(ConfigStore.listNames(ctx)) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Wt.PANEL,
        title = { Text("Open config", color = Wt.TEXT, fontSize = 17.sp) },
        text = {
            if (names.isEmpty()) {
                Text(
                    "No saved configs yet. Use Save Config… first.",
                    color = Wt.TEXT_DIM, fontSize = 13.sp,
                )
            } else {
                LazyColumn(Modifier.heightIn(max = 320.dp)) {
                    items(count = names.size) { i ->
                        val n = names[i]
                        Row(
                            Modifier
                                .fillMaxWidth()
                                .clickable {
                                    loadConfigIntoNewTabs(n)
                                    onDismiss()
                                }
                                .padding(vertical = 10.dp, horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                n, color = Wt.TEXT, fontSize = 14.sp,
                                maxLines = 1, overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f),
                            )
                            Text(
                                "✕",
                                color = Wt.TEXT_DIM, fontSize = 13.sp,
                                modifier = Modifier
                                    .clickable {
                                        ConfigStore.delete(ctx, n)
                                        names = ConfigStore.listNames(ctx)
                                    }
                                    .padding(6.dp),
                            )
                        }
                    }
                }
            }
        },
        confirmButton = { WtButton("Close", onClick = onDismiss) },
    )
}

private fun loadConfigIntoNewTabs(name: String) {
    val sm = SessionManager
    val current = sm.sessions.getOrNull(sm.currentIndex)
    val ctxSession = current ?: return
    val cfg = ConfigStore.load(
        ctxSessionAppContext(), name
    ) ?: run {
        ctxSession.setError("could not read config '$name'")
        return
    }
    if (cfg.optString("type") == "woodterm.workspace") {
        val arr = cfg.optJSONArray("sessions")
        if (arr == null || arr.length() == 0) {
            ctxSession.setError("no sessions found in workspace")
            return
        }
        for (i in 0 until arr.length()) {
            val s = sm.newSession()
            ConfigStore.applyJsonToSession(arr.getJSONObject(i), s)
        }
    } else {
        val s = sm.newSession()
        ConfigStore.applyJsonToSession(cfg, s)
    }
}

// SessionManager already holds the application context; expose it for config IO.
private fun ctxSessionAppContext() = SessionManager.appContext()
