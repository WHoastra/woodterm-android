package com.whoastra.woodterm.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.whoastra.woodterm.model.Session
import com.whoastra.woodterm.model.SessionManager
import com.whoastra.woodterm.parsers.HexFormat
import com.whoastra.woodterm.ui.theme.Wt

/** Main received-data display: mode toolbar + colored scrolling terminal. */
@Composable
fun DataView(session: Session, modifier: Modifier = Modifier) {
    val clipboard = LocalClipboardManager.current

    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            Modifier.horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            for (mode in listOf("ASCII", "HEX", "Mixed")) {
                WtToggleChip(
                    text = mode,
                    checked = session.view.displayMode == mode,
                    onCheckedChange = { session.view.displayMode = mode },
                )
            }
            Spacer(Modifier.width(4.dp))
            WtToggleChip(
                text = if (session.view.lineMode) "Line" else "Raw",
                checked = session.view.lineMode,
                onCheckedChange = { session.toggleLineMode(it) },
            )
            WtDropdown(
                label = null,
                options = listOf("CR", "LF", "CRLF"),
                selected = session.view.delim,
                onSelect = { session.view.delim = it },
                enabled = session.view.lineMode,
            )
            WtCheckbox(
                "Auto-scroll", session.view.autoscroll,
                { session.view.autoscroll = it },
            )
            WtToggleChip(
                text = if (session.view.paused) "Resume" else "Pause",
                checked = session.view.paused,
                onCheckedChange = { session.setPaused(it) },
            )
            WtButton("Clear", onClick = { session.clearView() })
            WtButton("Copy all", onClick = {
                clipboard.setText(AnnotatedString(session.bufferAsText()))
            })
            WtButton("Copy as hex", onClick = {
                clipboard.setText(
                    AnnotatedString(
                        HexFormat.bytesToHexDisplay(
                            session.bufferAsText().toByteArray(Charsets.UTF_8)
                        )
                    )
                )
            })
        }

        val listState = rememberLazyListState()
        LaunchedEffect(session.lines.size, session.view.autoscroll) {
            if (session.view.autoscroll && session.lines.isNotEmpty()) {
                listState.scrollToItem(session.lines.size - 1)
            }
        }
        val fontSize = SessionManager.fontSize
        SelectionContainer(
            Modifier
                .fillMaxWidth()
                .weight(1f)
                .clip(RoundedCornerShape(5.dp))
                .background(Wt.BG)
                .border(1.dp, Wt.ACCENT, RoundedCornerShape(5.dp)),
        ) {
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 6.dp, vertical = 4.dp),
            ) {
                items(count = session.lines.size) { i ->
                    Text(
                        session.lines[i],
                        fontFamily = FontFamily.Monospace,
                        fontSize = fontSize.sp,
                        lineHeight = (fontSize + 4).sp,
                        softWrap = true,
                    )
                }
            }
        }
    }
}
