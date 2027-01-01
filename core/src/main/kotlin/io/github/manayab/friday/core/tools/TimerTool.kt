package io.github.manayab.friday.core.tools

/** Platform boundary implemented by Android CountDownTimer and faked in core tests. */
interface TimerScheduler {
    fun start(durationSeconds: Long, onFinished: () -> Unit)
}

class TimerTool(
    private val scheduler: TimerScheduler,
    private val onFinished: () -> Unit = {}
) : Tool {
    override val spec = ToolSpec(
        name = "timer_start",
        description = "Start a countdown timer.",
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
        scheduler.start(durationSeconds, onFinished)
        return ToolResult.Success("Timer started for $durationSeconds seconds.")
    }

    companion object {
        const val MAX_TIMER_SECONDS = 86_400L
    }
}
