package io.github.manayab.friday.core.tools

/** Platform boundary for handing a timer request to the device Clock app. */
interface TimerScheduler {
    /** Returns false when no handler can accept the timer request. */
    fun start(durationSeconds: Long): Boolean
}

class TimerTool(
    private val scheduler: TimerScheduler
) : Tool {
    override val spec = ToolSpec(
        name = "timer_start",
        description = "Send a countdown timer request to the Clock app.",
        params = listOf(
            ParamSpec(
                name = "duration_seconds",
                type = ParamType.DURATION_SECONDS,
                description = "Timer duration in seconds (1 to 86400)."
            )
        )
    )

    override fun execute(call: ToolCall): ToolResult {
        val durationSeconds = call.arguments["duration_seconds"] as? Long
            ?: return ToolResult.Error("A timer duration in seconds is required.")
        if (durationSeconds !in 1L..MAX_TIMER_SECONDS) {
            return ToolResult.Error("Timer duration must be between 1 second and 24 hours.")
        }

        val sent = try {
            scheduler.start(durationSeconds)
        } catch (exception: Exception) {
            false
        }
        if (!sent) {
            return ToolResult.Error("No Clock app is available to handle the timer request.")
        }

        return ToolResult.Success(
            "Timer request sent to the Clock app for $durationSeconds seconds."
        )
    }

    companion object {
        const val MAX_TIMER_SECONDS = 86_400L
    }
}
