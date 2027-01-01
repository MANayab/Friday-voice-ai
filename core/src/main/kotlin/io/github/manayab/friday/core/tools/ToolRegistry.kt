package io.github.manayab.friday.core.tools

/** Validates, authorizes, then dispatches tool calls in that exact order. */
class ToolRegistry(
    private val authGate: AuthGate = AuthGate.DenyPinByDefault
) {
    private val lock = Any()
    private val tools = linkedMapOf<String, Tool>()

    fun register(tool: Tool) {
        val name = tool.spec.name
        synchronized(lock) {
            check(name !in tools) { "Tool already registered: $name" }
            tools[name] = tool
        }
    }

    fun find(name: String): Tool? = synchronized(lock) { tools[name] }
    fun all(): List<Tool> = synchronized(lock) { tools.values.toList() }

    /** Converts authorization/tool exceptions into Error results; it does not throw. */
    fun execute(call: ToolCall): ToolResult {
        val tool = find(call.toolName)
            ?: return ToolResult.Error("Unknown tool: ${call.toolName}")
        val spec = tool.spec

        validate(call, spec)?.let { return ToolResult.Error(it) }

        val authorized = try {
            authGate.mayRun(call, spec)
        } catch (exception: Throwable) {
            return ToolResult.Error(
                "Authorization check failed: ${exception.message ?: exception::class.simpleName}"
            )
        }

        if (!authorized) {
            return ToolResult.Denied(
                if (spec.requiresPin) "A verified PIN session is required."
                else "The action is not authorized."
            )
        }

        return try {
            tool.execute(call)
        } catch (exception: Throwable) {
            ToolResult.Error("Tool execution failed: ${exception.message ?: exception::class.simpleName}")
        }
    }

    private fun validate(call: ToolCall, spec: ToolSpec): String? {
        val params = spec.params.associateBy { it.name }
        val unexpected = call.arguments.keys - params.keys
        if (unexpected.isNotEmpty()) {
            return "Unexpected parameter(s): ${unexpected.sorted().joinToString(", ")}"
        }

        for (param in spec.params) {
            val value = call.arguments[param.name]
            if (value == null) {
                if (param.required) return "Missing required parameter: ${param.name}"
                continue
            }
            if (!param.type.accepts(value)) {
                return "Parameter '${param.name}' must be ${param.type}."
            }
            val allowed = param.allowedValues
            if (allowed != null && value !in allowed) {
                return "Parameter '${param.name}' has a disallowed value."
            }
        }
        return null
    }
}
