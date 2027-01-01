package io.github.manayab.friday.core.tools

/**
 * A small, platform-independent command that Friday can dispatch.
 *
 * Implementations should validate their arguments and return a [ToolResult]
 * instead of performing work during registration.
 */
interface FridayTool {
    /** Stable, lowercase identifier such as "device.flashlight.toggle". */
    val id: String

    /** Short human-readable description of the tool. */
    val description: String

    /** Executes this tool with string-valued arguments. */
    fun execute(arguments: Map<String, String>): ToolResult
}

/** Outcome returned by a tool execution. */
sealed interface ToolResult {
    data class Success(val message: String) : ToolResult
    data class Failure(val message: String) : ToolResult
}
