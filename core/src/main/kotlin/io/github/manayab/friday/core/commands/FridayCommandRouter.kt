package io.github.manayab.friday.core.commands

import io.github.manayab.friday.core.tools.ToolCall

sealed interface CommandRouteResult {
    data class Routed(val call: ToolCall) : CommandRouteResult
    data object Unknown : CommandRouteResult
    data class Ambiguous(val reason: String) : CommandRouteResult
}

/**
 * Deterministic parser. A ToolCall is produced only when the complete normalized
 * input matches one supported phrase. This class never executes a tool.
 */
class FridayCommandRouter {
    private val englishTimer = Regex(
        """^(?:set a )?timer(?: for)? (\d+) (seconds?|secs?|s|minutes?|mins?|m|hours?|hrs?|h)$"""
    )
    private val hindiTimer = Regex(
        """^(\d+) (?:सेकंड|सेकेंड|मिनट|मिनिट|घंटे|घंटा) का टाइमर लगाओ$"""
    )
    private val hinglishTimer = Regex(
        """^(\d+) (seconds?|secs?|s|minutes?|mins?|m|hours?|hrs?|h) ka timer lagao$"""
    )

    private val flashlightOn = setOf(
        "turn on flashlight",
        "turn on the flashlight",
        "turn flashlight on",
        "turn the flashlight on",
        "switch on flashlight",
        "switch on the flashlight",
        "switch flashlight on",
        "turn on torch",
        "turn on the torch",
        "turn torch on",
        "turn the torch on",
        "switch on torch",
        "torch on",
        "flashlight on",
        "flashlight on karo",
        "torch on karo",
        "torch chalu karo",
        "flashlight chalu karo",
        "torch jalao",
        "torch jala do",
        "टॉर्च चालू करो",
        "टॉर्च जलाओ",
        "फ्लैशलाइट चालू करो"
    )

    private val flashlightOff = setOf(
        "turn off flashlight",
        "turn off the flashlight",
        "turn flashlight off",
        "turn the flashlight off",
        "switch off flashlight",
        "switch off the flashlight",
        "switch flashlight off",
        "turn off torch",
        "turn off the torch",
        "turn torch off",
        "turn the torch off",
        "switch off torch",
        "torch off",
        "flashlight off",
        "flashlight off karo",
        "torch off karo",
        "torch band karo",
        "flashlight band karo",
        "torch bujhao",
        "टॉर्च बंद करो",
        "टॉर्च बुझाओ",
        "फ्लैशलाइट बंद करो"
    )

    fun route(input: String): CommandRouteResult {
        val normalized = normalize(input)
        if (normalized.isBlank()) return CommandRouteResult.Unknown

        val command = removeAllowedEdgeWords(normalized)
        if (command.isBlank()) return CommandRouteResult.Unknown

        if (command in flashlightOn) {
            return CommandRouteResult.Routed(ToolCall("flashlight_on"))
        }
        if (command in flashlightOff) {
            return CommandRouteResult.Routed(ToolCall("flashlight_off"))
        }

        val timerMatch = englishTimer.matchEntire(command)
            ?: hindiTimer.matchEntire(command)
            ?: hinglishTimer.matchEntire(command)
            ?: return CommandRouteResult.Unknown

        val amount = timerMatch.groupValues[1].toLongOrNull()
            ?: return CommandRouteResult.Unknown
        val unit = timerMatch.groupValues.getOrNull(2).orEmpty().ifEmpty { timerMatch.value }
        val multiplier = when {
            unit.startsWith("s") || unit.contains("सेक") -> 1L
            unit.startsWith("m") || unit.contains("मिन") -> 60L
            else -> 3_600L
        }
        val seconds = try {
            Math.multiplyExact(amount, multiplier)
        } catch (_: ArithmeticException) {
            return CommandRouteResult.Unknown
        }

        return CommandRouteResult.Routed(
            ToolCall("timer_start", mapOf("duration_seconds" to seconds))
        )
    }

    /**
     * Only these explicitly approved address/politeness words may surround a
     * command. No other leading, trailing, or embedded words are ignored.
     */
    private fun removeAllowedEdgeWords(input: String): String {
        val words = input.split(" ").toMutableList()
        val singleWords = setOf("please", "friday", "zara")

        fun removeLeading(): Boolean {
            if (words.size >= 2 && words[0] == "hey" && words[1] == "friday") {
                words.removeAt(0)
                words.removeAt(0)
                return true
            }
            if (words.firstOrNull()?.let { it in singleWords } == true) {
                words.removeAt(0)
                return true
            }
            return false
        }

        fun removeTrailing(): Boolean {
            if (words.size >= 2 &&
                words[words.lastIndex - 1] == "hey" &&
                words.last() == "friday"
            ) {
                words.removeAt(words.lastIndex)
                words.removeAt(words.lastIndex)
                return true
            }
            if (words.lastOrNull()?.let { it in singleWords } == true) {
                words.removeAt(words.lastIndex)
                return true
            }
            return false
        }

        var changed: Boolean
        do {
            changed = removeLeading() or removeTrailing()
        } while (changed && words.isNotEmpty())

        return words.joinToString(" ")
    }

    private fun normalize(input: String): String = buildString {
        input.lowercase().forEach { character ->
            append(
                if (character in '०'..'९') {
                    ('0'.code + character.code - '०'.code).toChar()
                } else character
            )
        }
    }
        .replace(Regex("""[!?;,]"""), " ")
        .replace(Regex("""\s+"""), " ")
        .trim()
        // Exactly one final ASCII full stop or Hindi danda is optional.
        .let { normalized ->
            if (normalized.endsWith(".") || normalized.endsWith("।")) {
                normalized.dropLast(1).trim()
            } else {
                normalized
            }
        }
}
