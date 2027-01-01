package io.github.manayab.friday.core.tools

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class ToolRegistryTest {
    @Test
    fun registersAndFindsToolById() {
        val registry = ToolRegistry()
        val tool = FakeTool("device.flashlight.toggle")

        registry.register(tool)

        assertSame(tool, registry.find(tool.id))
    }

    @Test
    fun findReturnsNullForUnknownId() {
        assertEquals(null, ToolRegistry().find("device.flashlight.toggle"))
    }

    @Test
    fun allReturnsToolsInRegistrationOrder() {
        val registry = ToolRegistry()
        val first = FakeTool("device.flashlight.toggle")
        val second = FakeTool("timer.start")

        registry.register(first)
        registry.register(second)

        assertEquals(listOf(first, second), registry.all())
    }

    @Test
    fun allReturnsAnIndependentSnapshot() {
        val registry = ToolRegistry()
        val first = FakeTool("device.flashlight.toggle")
        registry.register(first)

        val snapshot = registry.all()
        registry.register(FakeTool("timer.start"))

        assertEquals(listOf(first), snapshot)
        assertEquals(2, registry.all().size)
    }

    @Test(expected = IllegalStateException::class)
    fun rejectsDuplicateIds() {
        val registry = ToolRegistry()
        registry.register(FakeTool("timer.start"))
        registry.register(FakeTool("timer.start"))
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsInvalidIds() {
        ToolRegistry().register(FakeTool("Timer Start"))
    }

    @Test(expected = IllegalArgumentException::class)
    fun rejectsBlankDescriptions() {
        ToolRegistry().register(FakeTool("timer.start", description = "  "))
    }

    @Test
    fun executeForwardsArgumentsAndReturnsToolResult() {
        val registry = ToolRegistry()
        val expected = ToolResult.Success("Flashlight turned on")
        val tool = FakeTool(
            id = "device.flashlight.toggle",
            result = expected
        )
        registry.register(tool)

        val result = registry.execute(
            id = tool.id,
            arguments = mapOf("enabled" to "true")
        )

        assertEquals(expected, result)
        assertEquals(mapOf("enabled" to "true"), tool.receivedArguments)
    }

    @Test
    fun executeReturnsFailureForUnknownTool() {
        val result = ToolRegistry().execute("timer.start")

        assertTrue(result is ToolResult.Failure)
        assertEquals("Unknown tool: timer.start", (result as ToolResult.Failure).message)
    }

    @Test
    fun registrationDoesNotExecuteTool() {
        val registry = ToolRegistry()
        val tool = FakeTool("timer.start")

        registry.register(tool)

        assertFalse(tool.wasExecuted)
    }

    private class FakeTool(
        override val id: String,
        override val description: String = "Test tool",
        private val result: ToolResult = ToolResult.Success("OK")
    ) : FridayTool {
        var wasExecuted: Boolean = false
            private set
        var receivedArguments: Map<String, String>? = null
            private set

        override fun execute(arguments: Map<String, String>): ToolResult {
            wasExecuted = true
            receivedArguments = arguments
            return result
        }
    }
}
