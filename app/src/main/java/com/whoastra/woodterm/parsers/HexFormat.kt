package com.whoastra.woodterm.parsers

/** Hex formatting for display and parsing of user send input (port of hex_format.py). */
object HexFormat {

    /** Render bytes as space-separated hex pairs, e.g. `24 47 50 47`. */
    fun bytesToHexDisplay(data: ByteArray): String {
        val sb = StringBuilder(data.size * 3)
        for ((i, b) in data.withIndex()) {
            if (i > 0) sb.append(' ')
            sb.append(String.format("%02X", b.toInt() and 0xFF))
        }
        return sb.toString()
    }

    /**
     * Parse a user-entered hex string into bytes. Accepts "24 47 50", "24,47,50",
     * "0x24 0x47", "244750", colon/dash separated, etc.
     * Throws IllegalArgumentException with a clear message on bad input.
     */
    fun hexStringToBytes(hexStr: String?): ByteArray {
        if (hexStr == null) throw IllegalArgumentException("empty hex input")
        val cleaned = hexStr
            .replace("0x", " ").replace("0X", " ")
            .replace(",", " ").replace("-", " ").replace(":", " ")
            .replace("\t", " ").replace("\n", " ")
        val tokens = cleaned.split(" ").filter { it.isNotEmpty() }

        val normalized = if (tokens.isNotEmpty() && tokens.all { it.length <= 2 }) {
            tokens.joinToString("") { it.padStart(2, '0') }
        } else {
            tokens.joinToString("")
        }

        if (normalized.length % 2 != 0) {
            throw IllegalArgumentException("hex string has odd digit count: $normalized")
        }
        val out = ByteArray(normalized.length / 2)
        for (i in out.indices) {
            val hi = Character.digit(normalized[i * 2], 16)
            val lo = Character.digit(normalized[i * 2 + 1], 16)
            if (hi < 0 || lo < 0) {
                throw IllegalArgumentException("invalid hex input: '$normalized'")
            }
            out[i] = ((hi shl 4) or lo).toByte()
        }
        return out
    }
}
