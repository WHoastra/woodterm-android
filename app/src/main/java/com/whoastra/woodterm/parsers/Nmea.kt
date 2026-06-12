package com.whoastra.woodterm.parsers

/**
 * NMEA-0183 sentence detection and checksum validation.
 *
 * Sentences begin with `$` (conventional) or `!` (encapsulation, e.g. AIS) and
 * are optionally terminated by a `*XX` checksum: the two-hex-digit XOR of every
 * character between the leading delimiter and the `*`.
 *
 * Direct port of the desktop app's parsers/nmea.py — dependency-free.
 */
data class NmeaResult(
    val isNmea: Boolean,
    val hasChecksum: Boolean,
    val checksumValid: Boolean?,   // null when there is no checksum to validate
    val talker: String = "",
    val sentenceType: String = "",
    val expected: Int? = null,
    val received: Int? = null,
)

object Nmea {

    private fun strip(line: String): String = line.trim().trimEnd('\r', '\n').trim()

    fun isNmeaSentence(line: String): Boolean {
        val s = strip(line)
        return s.isNotEmpty() && (s[0] == '$' || s[0] == '!')
    }

    fun computeChecksum(payload: String): Int {
        var cs = 0
        for (ch in payload) cs = cs xor ch.code
        return cs and 0xFF
    }

    /** Inspect [line]; never throws — malformed input yields isNmea=false etc. */
    fun parse(line: String): NmeaResult {
        val s = strip(line)
        if (s.isEmpty() || (s[0] != '$' && s[0] != '!')) {
            return NmeaResult(isNmea = false, hasChecksum = false, checksumValid = null)
        }

        val body = s.substring(1)

        var talker = ""
        var sentenceType = ""
        var addr = body.split(",", limit = 2)[0]
        addr = addr.split("*", limit = 2)[0]
        when {
            addr.length >= 5 -> { talker = addr.substring(0, 2); sentenceType = addr.substring(2, 5) }
            addr.length >= 3 -> { talker = addr.substring(0, 1); sentenceType = addr.substring(1) }
            else -> sentenceType = addr
        }

        if (!body.contains("*")) {
            return NmeaResult(
                isNmea = true, hasChecksum = false, checksumValid = null,
                talker = talker, sentenceType = sentenceType,
            )
        }

        val starIdx = body.indexOf('*')
        val payload = body.substring(0, starIdx)
        val csText = body.substring(starIdx + 1).trim().take(2)
        val expected = computeChecksum(payload)
        val received = csText.toIntOrNull(16)
        val valid = received != null && received == expected
        return NmeaResult(
            isNmea = true, hasChecksum = true, checksumValid = valid,
            talker = talker, sentenceType = sentenceType,
            expected = expected, received = received,
        )
    }
}
