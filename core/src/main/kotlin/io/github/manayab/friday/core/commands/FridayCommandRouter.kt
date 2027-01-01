package io.github.manayab.friday.core.commands

import io.github.manayab.friday.core.tools.ToolCall

sealed interface CommandRouteResult {
    data class Routed(val call: ToolCall) : CommandRouteResult
    data object Unknown : CommandRouteResult
    data class Ambiguous(val reason: String) : CommandRouteResult
}

/** Deterministic text parser. It only creates ToolCalls; it never executes tools. */
class FridayCommandRouter {
    private val durationPattern = Regex(
        """(-?\d+)\s*(seconds?|secs?|s|minutes?|mins?|m|hours?|hrs?|h|सेकंड|सेकेंड|मिनट|घंटे|घंटा)"""
    )

    fun route(input: String): CommandRouteResult {
        val text = normalize(input)
        if (text.isBlank()) return CommandRouteResult.Unknown

        val flashlightOn = containsAny(
            text,
            "turn on flashlight", "turn on the flashlight", "turn flashlight on",
            "turn the flashlight on", "switch on flashlight", "switch on the flashlight",
            "switch flashlight on", "turn on torch", "turn on the torch", "turn torch on",
            "turn the torch on", "switch on torch", "torch on", "flashlight on",
            "flashlight on karo", "torch on karo", "torch chalu karo",
            "flashlight chalu karo", "torch jalao", "torch jala do",
            "टॉर्च चालू करो", "टॉर्च जलाओ", "फ्लैशलाइट चालू करो"
        )
        val flashlightOff = containsAny(
            text,
            "turn off flashlight", "turn off the flashlight", "turn flashlight off",
            "turn the flashlight off", "switch off flashlight", "switch off the flashlight",
            "switch flashlight off", "turn off torch", "turn off the torch", "turn torch off",
            "turn the torch off", "switch off torch", "torch off", "flashlight off",
            "flashlight off karo", "torch off karo", "torch band karo",
            "flashlight band karo", "torch bujhao", "टॉर्च बंद करो", "टॉर्च बुझाओ",
            "फ्लैशलाइट बंद करो"
        )
        val timerIntent = text.contains("timer") || text.contains("टाइमर")

        if (flashlightOn && flashlightOff) {
            return CommandRouteResult.Ambiguous("The flashlight command asks for both on and off.")
        }
        if (timerIntent && (flashlightOn || flashlightOff)) {
            return CommandRouteResult.Ambiguous("The input contains more than one command.")
        }
        if (flashlightOn) return CommandRouteResult.Routed(ToolCall("flashlight_on"))
        if (flashlightOff) return CommandRouteResult.Routed(ToolCall("flashlight_off"))
        if (!timerIntent) return CommandRouteResult.Unknown

        val matches = durationPattern.findAll(text).toList()
        if (matches.size != 1) {
            return CommandRouteResult.Ambiguous(
                "Specify exactly one timer duration, for example: timer for 5 minutes."
            )
        }

        val amount = matches.single().groupValues[1].toLongOrNull()
            ?: return CommandRouteResult.Ambiguous("The timer duration is not a valid number.")
        val unit = matches.single().groupValues[2]
        val multiplier = when {
            unit.startsWith("s") || unit.startsWith("सेक") -> 1L
            unit.startsWith("m") || unit == "मिनट" -> 60L
            else -> 3_600L
        }
        val seconds = try {
            Math.multiplyExact(amount, multiplier)
        } catch (_: ArithmeticException) {
            return CommandRouteResult.Ambiguous("The timer duration is too large.")
        }

        return CommandRouteResult.Routed(
            ToolCall("timer_start", mapOf("duration_seconds" to seconds))
        )
    }

    private fun containsAny(text: String, vararg phrases: String): Boolean =
        phrases.any(text::contains)

    private fun normalize(input: String): String = buildString {
        input.lowercase().forEach { character ->
            append(
                if (character in '०'..'९') {
                    ('0'.code + character.code - '०'.code).toChar()
                } else character
            )
        }
    }.replace(Regex("""[,.!?]"""), " ")
        .replace(Regex("""\s+"""), " ")
        .trim()
}
