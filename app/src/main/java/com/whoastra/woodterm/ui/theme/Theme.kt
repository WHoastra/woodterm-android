package com.whoastra.woodterm.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/**
 * Wood Term palette — identical hex values to the desktop app's theme.py.
 * Deep-navy dark UI used across every screen and tab.
 */
object Wt {
    val BG = Color(0xFF1A1A2E)             // deep navy background
    val PANEL = Color(0xFF16213E)          // panel / card background
    val ACCENT = Color(0xFF0F3460)         // borders, buttons, selected tab
    val ACCENT_PRESSED = Color(0xFF155080)
    val HIGHLIGHT = Color(0xFFE94560)      // connect button, active indicators
    val TEXT = Color(0xFFE0E0E0)           // primary text
    val TEXT_DIM = Color(0xFFA0A0A0)       // secondary text
    val TIMESTAMP = Color(0xFF4FC3F7)      // light cyan
    val NMEA_OK = Color(0xFF66BB6A)        // checksum pass (green)
    val NMEA_FAIL = Color(0xFFEF5350)      // checksum fail (red)
    val HEX = Color(0xFFCE93D8)            // hex values (light purple)

    val STATUS_CONNECTED = Color(0xFF66BB6A)
    val STATUS_DISCONNECTED = Color(0xFF777777)
    val STATUS_ERROR = Color(0xFFEF5350)
}

private val WoodTermColorScheme = darkColorScheme(
    primary = Wt.HIGHLIGHT,
    onPrimary = Color.White,
    secondary = Wt.TIMESTAMP,
    onSecondary = Color.Black,
    background = Wt.BG,
    onBackground = Wt.TEXT,
    surface = Wt.PANEL,
    onSurface = Wt.TEXT,
    surfaceVariant = Wt.ACCENT,
    onSurfaceVariant = Wt.TEXT,
    outline = Wt.ACCENT,
    error = Wt.STATUS_ERROR,
)

@Composable
fun WoodTermTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = WoodTermColorScheme,
        content = content,
    )
}
