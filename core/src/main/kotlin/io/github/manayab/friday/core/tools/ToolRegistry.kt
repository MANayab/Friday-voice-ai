package io.github.manayab.friday.core.tools

/**
 * Stores and dispatches Friday tools without depending on Android APIs.
 *
 * Registration is explicit: adding a tool never executes it. The registry
 * preserves registration order and rejects invalid or duplicate identifiers.
 */
class ToolRegistry {
    private val lock = Any()
    private val tools = linkedMapOf<String, FridayTool>()

    /** Registers a tool, failing fast if its metadata is invalid or duplicated. */
    fun register(tool: FridayTool) {
        require(VALID_ID.matches(tool.id)) {
            "Tool id must be lowercase dot-separated words: ${tool.id}"
        }
        require(tool.description.isNotBlank()) {
            "Tool description must not be blank: ${tool.id}"
        }

        synchronized(lock) {
            check(tool.id !in tools) { "Tool already registered: ${tool.id}" }
            tools[tool.id] = tool
        }
    }

    /** Returns the registered tool for [id], or null when it is not registered. */
    fun find(id: String): FridayTool? = synchronized(lock) {
        tools[id]
    }

    /** Returns a snapshot of registered tools in registration order. */
    fun all(): List<FridayTool> = synchronized(lock) {
        tools.values.toList()
    }

    /**
     * Dispatches to a registered tool. Unknown identifiers return a failure;
     * tool execution itself happens outside the registry lock.
     */
    fun execute(
        id: String,
        arguments: Map<String, String> = emptyMap()
    ): ToolResult {
        val tool = find(id)
            ?: return ToolResult.Failure("Unknown tool: $id")
        return tool.execute(arguments)
    }

    private companion object {
        val VALID_ID = Regex("[a-z][a-z0-9]*(?:\\.[a-z][a-z0-9]*)*")
    }
}
