package com.whoastra.woodterm.logging

import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.OutputStreamWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Per-session file logging: raw bytes (.raw) and timestamped text (.log).
 * Optional size-based rotation with an incrementing .NNN sequence suffix.
 * Port of the desktop session_logger.py; methods are synchronized because
 * writes happen on the session's IO executor while start/stop come from main.
 */

fun sanitizeForFilename(text: String): String {
    val keep = StringBuilder()
    for (ch in text) {
        when {
            ch.isLetterOrDigit() || ch == '-' || ch == '_' || ch == '.' -> keep.append(ch)
            ch == ' ' || ch == ':' || ch == '@' || ch == '/' || ch == '\\' ||
                ch == '>' || ch == '→' -> keep.append('_')
        }
    }
    val out = keep.toString().trim('_')
    return out.ifEmpty { "session" }
}

fun defaultLogFilename(connectionSummary: String, whenDate: Date = Date()): String {
    val stamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(whenDate)
    return "${sanitizeForFilename(connectionSummary)}_$stamp"
}

class SessionLogger(
    private val logDir: File,
    private val baseName: String = "session",
    private val writeRaw: Boolean = true,
    private val writeText: Boolean = true,
    private val maxBytes: Long = 0, // 0 disables rotation
) {
    private var rawFile: FileOutputStream? = null
    private var textFile: OutputStreamWriter? = null
    private var rawSeq = 0
    private var textSeq = 0
    private var rawBytes = 0L
    private var textBytes = 0L
    @Volatile var active = false
        private set

    private val stampFmt = SimpleDateFormat("yyyy-MM-dd HH:mm:ss.SSS", Locale.US)

    val rawPath: File? get() = if (writeRaw) rawPathFile() else null
    val textPath: File? get() = if (writeText) textPathFile() else null

    @Synchronized
    @Throws(IOException::class)
    fun start() {
        if (active) return
        logDir.mkdirs()
        if (!logDir.isDirectory) throw IOException("cannot create log dir $logDir")
        if (writeRaw) {
            val f = rawPathFile()
            rawFile = FileOutputStream(f, true)
            rawBytes = f.length()
        }
        if (writeText) {
            val f = textPathFile()
            textFile = OutputStreamWriter(FileOutputStream(f, true), Charsets.UTF_8)
            textBytes = f.length()
        }
        active = true
    }

    @Synchronized
    fun stop() {
        active = false
        try { rawFile?.flush(); rawFile?.close() } catch (_: IOException) {}
        try { textFile?.flush(); textFile?.close() } catch (_: IOException) {}
        rawFile = null
        textFile = null
    }

    @Synchronized
    fun logRaw(data: ByteArray) {
        val f = rawFile
        if (!active || f == null) return
        try {
            f.write(data)
            rawBytes += data.size
            f.flush() // keep the file live (tail-able)
            maybeRotateRaw()
        } catch (_: IOException) {}
    }

    @Synchronized
    fun logText(data: ByteArray, whenDate: Date = Date()) {
        val f = textFile
        if (!active || f == null) return
        val stamp = stampFmt.format(whenDate)
        val decoded = String(data, Charsets.UTF_8).trimEnd('\r', '\n')
        val line = "[$stamp] $decoded\n"
        try {
            f.write(line)
            textBytes += line.toByteArray(Charsets.UTF_8).size
            f.flush()
            maybeRotateText()
        } catch (_: IOException) {}
    }

    private fun rawPathFile(): File =
        if (maxBytes > 0 && rawSeq > 0) File(logDir, "$baseName.${"%03d".format(rawSeq)}.raw")
        else File(logDir, "$baseName.raw")

    private fun textPathFile(): File =
        if (maxBytes > 0 && textSeq > 0) File(logDir, "$baseName.${"%03d".format(textSeq)}.log")
        else File(logDir, "$baseName.log")

    private fun maybeRotateRaw() {
        if (maxBytes <= 0 || rawBytes < maxBytes) return
        try { rawFile?.flush(); rawFile?.close() } catch (_: IOException) {}
        rawSeq += 1
        rawBytes = 0
        rawFile = FileOutputStream(rawPathFile(), true)
    }

    private fun maybeRotateText() {
        if (maxBytes <= 0 || textBytes < maxBytes) return
        try { textFile?.flush(); textFile?.close() } catch (_: IOException) {}
        textSeq += 1
        textBytes = 0
        textFile = OutputStreamWriter(FileOutputStream(textPathFile(), true), Charsets.UTF_8)
    }
}
