package io.github.manayab.friday.core.llm

import java.nio.charset.StandardCharsets

/**
 * Decodes native model bytes as UTF-8. If generation stops in the middle of the
 * final multi-byte code point, discard only that incomplete trailing sequence.
 * Other malformed bytes are handled by the JVM decoder's replacement behavior.
 */
object Utf8OutputDecoder {
    fun decode(bytes: ByteArray): String {
        var safeLength = bytes.size
        if (safeLength == 0) return ""

        var leadIndex = safeLength - 1
        while (leadIndex >= 0 && (bytes[leadIndex].toInt() and 0xC0) == 0x80) {
            leadIndex--
        }

        if (leadIndex >= 0) {
            val lead = bytes[leadIndex].toInt() and 0xFF
            val expectedLength = when {
                lead in 0xC2..0xDF -> 2
                lead in 0xE0..0xEF -> 3
                lead in 0xF0..0xF4 -> 4
                else -> 1
            }
            val availableLength = safeLength - leadIndex
            if (expectedLength > availableLength) safeLength = leadIndex
        } else {
            safeLength = 0
        }

        return String(bytes, 0, safeLength, StandardCharsets.UTF_8)
    }
}
