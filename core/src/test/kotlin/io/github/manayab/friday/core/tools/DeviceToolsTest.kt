package io.github.manayab.friday.core.tools

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DeviceToolsTest {
    @Test fun flashlightOnToolCallsControllerOn() {
        val controller = FakeFlashlightController()
        val registry = ToolRegistry().apply { register(FlashlightOnTool(controller)) }
        assertEquals(ToolResult.Success("Flashlight turned on."), registry.execute(ToolCall("flashlight_on")))
        assertEquals(listOf(true), controller.states)
    }

    @Test fun flashlightOffToolCallsControllerOff() {
        val controller = FakeFlashlightController()
        val registry = ToolRegistry().apply { register(FlashlightOffTool(controller)) }
        assertEquals(ToolResult.Success("Flashlight turned off."), registry.execute(ToolCall("flashlight_off")))
        assertEquals(listOf(false), controller.states)
    }

    @Test fun timerToolReportsRequestSentToClockApp() {
        val scheduler = FakeTimerScheduler(available = true)
        val registry = ToolRegistry().apply { register(TimerTool(scheduler)) }
        assertEquals(
            ToolResult.Success("Timer request sent to the Clock app for 45 seconds."),
            registry.execute(ToolCall("timer_start", mapOf("duration_seconds" to 45L)))
        )
        assertEquals(45L, scheduler.durationSeconds)
    }

    @Test fun timerToolReturnsErrorWhenClockHandlerIsUnavailable() {
        val scheduler = FakeTimerScheduler(available = false)
        val result = ToolRegistry().apply { register(TimerTool(scheduler)) }
            .execute(ToolCall("timer_start", mapOf("duration_seconds" to 45L)))
        assertTrue(result is ToolResult.Error)
        assertFalse(scheduler.wasStarted)
    }

    @Test fun zeroSecondTimerIsRejectedWithoutSending() {
        val scheduler = FakeTimerScheduler()
        val result = ToolRegistry().apply { register(TimerTool(scheduler)) }
            .execute(ToolCall("timer_start", mapOf("duration_seconds" to 0L)))
        assertTrue(result is ToolResult.Error)
        assertFalse(scheduler.wasStarted)
    }

    @Test fun negativeTimerIsRejectedWithoutSending() {
        val scheduler = FakeTimerScheduler()
        val result = ToolRegistry().apply { register(TimerTool(scheduler)) }
            .execute(ToolCall("timer_start", mapOf("duration_seconds" to -1L)))
        assertTrue(result is ToolResult.Error)
        assertFalse(scheduler.wasStarted)
    }

    @Test fun absurdlyLongTimerIsRejectedWithoutSending() {
        val scheduler = FakeTimerScheduler()
        val result = ToolRegistry().apply { register(TimerTool(scheduler)) }
            .execute(ToolCall("timer_start", mapOf("duration_seconds" to 86_401L)))
        assertTrue(result is ToolResult.Error)
        assertFalse(scheduler.wasStarted)
    }

    private class FakeFlashlightController : FlashlightController {
        val states = mutableListOf<Boolean>()
        override fun setEnabled(enabled: Boolean) { states += enabled }
    }

    private class FakeTimerScheduler(
        private val available: Boolean = true
    ) : TimerScheduler {
        var wasStarted = false
        var durationSeconds: Long? = null

        override fun start(durationSeconds: Long): Boolean {
            wasStarted = available
            this.durationSeconds = durationSeconds
            return available
        }
    }
}
