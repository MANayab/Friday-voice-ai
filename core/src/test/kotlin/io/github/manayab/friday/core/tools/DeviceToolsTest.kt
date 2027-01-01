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

    @Test fun timerToolSchedulesLongSecondsAndCompletionCallback() {
        val scheduler = FakeTimerScheduler()
        val registry = ToolRegistry().apply { register(TimerTool(scheduler)) }
        assertEquals(
            ToolResult.Success("Timer started for 45 seconds."),
            registry.execute(ToolCall("timer_start", mapOf("duration_seconds" to 45L)))
        )
        assertEquals(45L, scheduler.durationSeconds)
        assertTrue(scheduler.finishedCallback != null)
    }

    @Test fun zeroSecondTimerIsRejectedWithoutScheduling() {
        val scheduler = FakeTimerScheduler()
        val result = ToolRegistry().apply { register(TimerTool(scheduler)) }
            .execute(ToolCall("timer_start", mapOf("duration_seconds" to 0L)))
        assertTrue(result is ToolResult.Error)
        assertFalse(scheduler.wasStarted)
    }

    @Test fun negativeTimerIsRejectedWithoutScheduling() {
        val scheduler = FakeTimerScheduler()
        val result = ToolRegistry().apply { register(TimerTool(scheduler)) }
            .execute(ToolCall("timer_start", mapOf("duration_seconds" to -1L)))
        assertTrue(result is ToolResult.Error)
        assertFalse(scheduler.wasStarted)
    }

    @Test fun absurdlyLongTimerIsRejectedWithoutScheduling() {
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

    private class FakeTimerScheduler : TimerScheduler {
        var wasStarted = false
        var durationSeconds: Long? = null
        var finishedCallback: (() -> Unit)? = null

        override fun start(durationSeconds: Long, onFinished: () -> Unit) {
            wasStarted = true
            this.durationSeconds = durationSeconds
            finishedCallback = onFinished
        }
    }
}
