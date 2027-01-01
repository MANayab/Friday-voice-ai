package io.github.manayab.friday.core.tools

/** Typed parameter metadata. DURATION_SECONDS values are non-negative Longs. */
data class ParamSpec(
    val name: String,
    val type: ParamType,
    val required: Boolean = true,
    val description: String = "",
    val allowedValues: Set<Any>? = null
) {
    init {
        require(SNAKE_CASE.matches(name)) { "Parameter name must be snake_case: $name" }
        require(allowedValues == null || allowedValues.all { type.accepts(it) }) {
            "Allowed values must match parameter type $type: $name"
        }
    }
    private companion object { val SNAKE_CASE = Regex("[a-z][a-z0-9]*(?:_[a-z0-9]+)*") }
}

enum class ParamType {
    STRING, INT, BOOLEAN, DURATION_SECONDS;
    internal fun accepts(value: Any): Boolean = when (this) {
        STRING -> value is String
        INT -> value is Int
        BOOLEAN -> value is Boolean
        DURATION_SECONDS -> value is Long && value >= 0L
    }
}

/** Public metadata describing a tool and its security/confirmation needs. */
data class ToolSpec(
    val name: String,
    val description: String,
    val params: List<ParamSpec> = emptyList(),
    val requiresPin: Boolean = false,
    val confirmationSummary: String? = null
) {
    init {
        require(SNAKE_CASE.matches(name)) { "Tool name must be snake_case: $name" }
        require(description.isNotBlank()) { "Tool description must not be blank: $name" }
        require(params.map { it.name }.toSet().size == params.size) {
            "Tool parameter names must be unique: $name"
        }
    }
    private companion object { val SNAKE_CASE = Regex("[a-z][a-z0-9]*(?:_[a-z0-9]+)*") }
}

data class ToolCall(val toolName: String, val arguments: Map<String, Any> = emptyMap())

sealed interface ToolResult {
    data class Success(val message: String) : ToolResult
    data class Error(val reason: String) : ToolResult
    data class Denied(val reason: String) : ToolResult
}

interface Tool {
    val spec: ToolSpec
    fun execute(call: ToolCall): ToolResult
}

/** Authorization is checked after validation and before execution. */
fun interface AuthGate {
    fun mayRun(call: ToolCall, spec: ToolSpec): Boolean

    companion object {
        /** Allows non-PIN tools and denies every PIN-protected tool by default. */
        val DenyPinByDefault: AuthGate = AuthGate { _, spec -> !spec.requiresPin }
    }
}

/** Uses the application's current verified-PIN-session state. */
class PinSessionAuthGate(
    private val hasVerifiedPinSession: () -> Boolean
) : AuthGate {
    override fun mayRun(call: ToolCall, spec: ToolSpec): Boolean =
        !spec.requiresPin || hasVerifiedPinSession()
}
