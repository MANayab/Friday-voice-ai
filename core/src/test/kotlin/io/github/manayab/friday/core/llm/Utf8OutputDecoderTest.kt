package io.github.manayab.friday.core.llm

import org.junit.Assert.assertEquals
import org.junit.Test

class Utf8OutputDecoderTest {
    @Test
    fun decodesHindiAndEmoji() {
        val expected = "नमस्ते 👋🙂"
        assertEquals(expected, Utf8OutputDecoder.decode(expected.toByteArray(Charsets.UTF_8)))
    }

    @Test
    fun dropsIncompleteFinalHindiCodePoint() {
        val complete = "नमस्ते".toByteArray(Charsets.UTF_8)
        assertEquals("नमस्त", Utf8OutputDecoder.decode(complete.copyOf(complete.size - 1)))
    }

    @Test
    fun dropsIncompleteFinalEmoji() {
        val complete = "Hello 🙂".toByteArray(Charsets.UTF_8)
        assertEquals("Hello ", Utf8OutputDecoder.decode(complete.copyOf(complete.size - 2)))
    }

    @Test
    fun leavesCompleteAsciiUntouched() {
        assertEquals("Friday", Utf8OutputDecoder.decode("Friday".toByteArray()))
    }
}
