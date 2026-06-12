package com.whoastra.woodterm.model

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.withStyle
import com.whoastra.woodterm.parsers.HexFormat
import com.whoastra.woodterm.parsers.Nmea
import com.whoastra.woodterm.ui.theme.Wt

/** Byte helpers and colored line rendering for the data view (port of data_view.py). */
object TermRender {

    val DELIMS: Map<String, ByteArray> = mapOf(
        "CR" to byteArrayOf(13),
        "LF" to byteArrayOf(10),
        "CRLF" to byteArrayOf(13, 10),
    )

    private val CTRL_NAMES = mapOf(
        0 to "NUL", 1 to "SOH", 2 to "STX", 3 to "ETX", 4 to "EOT", 5 to "ENQ", 6 to "ACK",
        7 to "BEL", 8 to "BS", 9 to "TAB", 10 to "LF", 11 to "VT", 12 to "FF", 13 to "CR",
        14 to "SO", 15 to "SI", 16 to "DLE", 17 to "DC1", 18 to "DC2", 19 to "DC3", 20 to "DC4",
        21 to "NAK", 22 to "SYN", 23 to "ETB", 24 to "CAN", 25 to "EM", 26 to "SUB", 27 to "ESC",
        28 to "FS", 29 to "GS", 30 to "RS", 31 to "US", 127 to "DEL",
    )

    /** Split like Python bytes.split(): always returns N parts + trailing remainder. */
    fun splitBytes(data: ByteArray, delim: ByteArray): MutableList<ByteArray> {
        val parts = mutableListOf<ByteArray>()
        var start = 0
        var i = 0
        while (i <= data.size - delim.size) {
            var match = true
            for (j in delim.indices) {
                if (data[i + j] != delim[j]) { match = false; break }
            }
            if (match) {
                parts.add(data.copyOfRange(start, i))
                i += delim.size
                start = i
            } else {
                i++
            }
        }
        parts.add(data.copyOfRange(start, data.size))
        return parts
    }

    fun rstripCrLf(data: ByteArray): ByteArray {
        var end = data.size
        while (end > 0 && (data[end - 1] == 13.toByte() || data[end - 1] == 10.toByte())) end--
        return if (end == data.size) data else data.copyOf(end)
    }

    fun timestampSpan(builder: AnnotatedString.Builder, stamp: String) {
        builder.withStyle(SpanStyle(color = Wt.TIMESTAMP)) { append("[$stamp] ") }
    }

    fun appendAscii(builder: AnnotatedString.Builder, data: ByteArray) {
        val run = StringBuilder()
        fun flushRun() {
            if (run.isNotEmpty()) {
                builder.withStyle(SpanStyle(color = Wt.TEXT)) { append(run.toString()) }
                run.clear()
            }
        }
        for (b in data) {
            val v = b.toInt() and 0xFF
            if (v in 0x20..0x7E) {
                run.append(v.toChar())
            } else {
                flushRun()
                val name = CTRL_NAMES[v] ?: String.format("%02X", v)
                builder.withStyle(SpanStyle(color = Wt.TEXT_DIM)) { append("<$name>") }
            }
        }
        flushRun()
    }

    fun appendHex(builder: AnnotatedString.Builder, data: ByteArray) {
        builder.withStyle(SpanStyle(color = Wt.HEX)) {
            append(HexFormat.bytesToHexDisplay(data))
        }
    }

    /** Classic hexdump rows: offset | hex | ascii, 16 bytes wide. */
    fun mixedLines(data: ByteArray, width: Int = 16): List<AnnotatedString> {
        val lines = mutableListOf<AnnotatedString>()
        var i = 0
        while (i < data.size) {
            val chunk = data.copyOfRange(i, minOf(i + width, data.size))
            val hexPart = chunk.joinToString(" ") { String.format("%02X", it.toInt() and 0xFF) }
                .padEnd(width * 3 - 1)
            val asciiPart = chunk.map { b ->
                val v = b.toInt() and 0xFF
                if (v in 0x20..0x7E) v.toChar() else '.'
            }.joinToString("")
            val off = String.format("%08X", i)
            lines.add(buildAnnotatedString {
                withStyle(SpanStyle(color = Wt.TEXT_DIM)) { append(off) }
                append("  ")
                withStyle(SpanStyle(color = Wt.HEX)) { append(hexPart) }
                append("  ")
                withStyle(SpanStyle(color = Wt.TEXT)) { append(asciiPart) }
            })
            i += width
        }
        return lines
    }

    /** Append a NMEA pass/fail flag if [line] is a checksummed sentence. */
    fun appendNmeaFlag(builder: AnnotatedString.Builder, line: ByteArray) {
        // Tolerate a leading "[src:port] " tag (UDP source prefix).
        var candidate = line
        if (candidate.isNotEmpty() && candidate[0] == '['.code.toByte()) {
            val idx = indexOfSubsequence(candidate, "] ".toByteArray(Charsets.US_ASCII))
            if (idx >= 0) candidate = candidate.copyOfRange(idx + 2, candidate.size)
        }
        if (candidate.isEmpty()) return
        val first = candidate[0].toInt().toChar()
        if (first != '$' && first != '!') return
        val text = String(candidate, Charsets.US_ASCII)
        val result = Nmea.parse(text)
        if (!result.isNmea || !result.hasChecksum) return
        if (result.checksumValid == true) {
            builder.withStyle(SpanStyle(color = Wt.NMEA_OK)) { append(" ✓") }
        } else {
            builder.withStyle(SpanStyle(color = Wt.NMEA_FAIL)) { append(" ✗") }
        }
    }

    private fun indexOfSubsequence(data: ByteArray, needle: ByteArray): Int {
        outer@ for (i in 0..data.size - needle.size) {
            for (j in needle.indices) {
                if (data[i + j] != needle[j]) continue@outer
            }
            return i
        }
        return -1
    }
}
