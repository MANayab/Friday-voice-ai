package io.github.manayab.friday.core.tools

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class ToolRegistryTest {
    private val spec = ToolSpec(
        name = "set_mode",
        description = "Set Friday's mode",
        params = listOf(
            ParamSpec("mode", ParamType.STRING, allowedValues = setOf("human", "robot")),
            ParamSpec("enabled", ParamType.BOOLEAN, required = false)
        )
    )

    @Test fun unknownToolReturnsError() {
        assertTrue(ToolRegistry().execute(ToolCall("missing_tool")) is ToolResult.Error)
    }

    @Test fun missingParameterReturnsError() {
        val registry = ToolRegistry().apply { register(FakeTool(spec)) }
        assertTrue(registry.execute(ToolCall("set_mode")) is ToolResult.Error)
    }

    @Test fun wrongTypeReturnsError() {
        val registry = ToolRegistry().apply { register(FakeTool(spec)) }
        assertTrue(registry.execute(ToolCall("set_mode", mapOf("mode" to 42))) is ToolResult.Error)
    }

    @Test fun disallowedValueReturnsError() {
        val registry = ToolRegistry().apply { register(FakeTool(spec)) }
        assertTrue(registry.execute(ToolCall("set_mode", mapOf("mode" to "turbo"))) is ToolResult.Error)
    }

    @Test fun unexpectedParameterReturnsError() {
        val registry = ToolRegistry().apply { register(FakeTool(spec)) }
        val call = ToolCall("set_mode", mapOf("mode" to "human", "extra" to true))
        assertTrue(registry.execute(call) is ToolResult.Error)
    }

    @Test fun invalidCallNeverRunsTool() {
        val tool = FakeTool(spec)
        ToolRegistry().apply { register(tool) }
            .execute(ToolCall("set_mode", mapOf("mode" to false)))
        assertFalse(tool.wasExecuted)
    }

    @Test fun nonPinToolRunsWithDefaultGate() {
        val tool = FakeTool(spec)
        val result = ToolRegistry().apply { register(tool) }
            .execute(ToolCall("set_mode", mapOf("mode" to "human")))
        assertEquals(ToolResult.Success("OK"), result)
        assertTrue(tool.wasExecuted)
    }

    @Test fun pinToolIsDeniedByDefault() {
        val tool = FakeTool(spec.copy(name = "delete_data", requiresPin = true))
        val result = ToolRegistry().apply { register(tool) }
            .execute(ToolCall("delete_data", mapOf("mode" to "human")))
        assertTrue(result is ToolResult.Denied)
        assertFalse(tool.wasExecuted)
    }

    @Test fun pinToolRunsWithVerifiedSession() {
        val tool = FakeTool(spec.copy(name = "delete_data", requiresPin = true))
        val registry = ToolRegistry(PinSessionAuthGate { true }).apply { register(tool) }
        assertEquals(
            ToolResult.Success("OK"),
            registry.execute(ToolCall("delete_data", mapOf("mode" to "human")))
        )
        assertTrue(tool.wasExecuted)
    }

    @Test fun throwingToolReturnsError() {
        val tool = FakeTool(spec, failure = IllegalStateException("boom"))
        val result = ToolRegistry().apply { register(tool) }
            .execute(ToolCall("set_mode", mapOf("mode" to "human")))
        assertTrue(result is ToolResult.Error)
        assertTrue((result as ToolResult.Error).reason.contains("boom"))
    }

    @Test fun duplicateToolNameIsRejected() {
        val registry = ToolRegistry()
        registry.register(FakeTool(spec))
        try {
            registry.register(FakeTool(spec))
            throw AssertionError("Expected duplicate registration to fail")
        } catch (_: IllegalStateException) {
            // Expected.
        }
    }

    @Test fun validTypedArgumentsReachToolUnchanged() {
        val tool = FakeTool(spec)
        val call = ToolCall("set_mode", mapOf("mode" to "robot", "enabled" to true))
        val result = ToolRegistry().apply { register(tool) }.execute(call)
        assertEquals(ToolResult.Success("OK"), result)
        assertEquals(call, tool.receivedCall)
    }

    @Test fun lookupAndRegistrationOrderAreStable() {
        val first = FakeTool(spec)
        val second = FakeTool(ToolSpec("start_timer", "Start a timer"))
        val registry = ToolRegistry().apply { register(first); register(second) }
        assertFalse(first.wasExecuted)
        assertSame(first, registry.find("set_mode"))
        assertEquals(listOf(first, second), registry.all())
    }

    @Test fun durationSecondsRequiresNonNegativeLong() {
        val type = ParamType.DURATION_SECONDS
        assertTrue(type.accepts(15L))
        assertFalse(type.accepts(-1L))
        assertFalse(type.accepts(15))
    }

    private class FakeTool(
        override val spec: ToolSpec,
        private val failure: Throwable? = null
    ) : Tool {
        var wasExecuted = false
            private set
        var receivedCall: ToolCall? = null
            private set

        override fun execute(call: ToolCall): ToolResult {
            wasExecuted = true
            receivedCall = call
            failure?.let { throw it }
            return ToolResult.Success("OK")
        }
    }
}
