package io.github.manayab.friday.core.commands

import io.github.manayab.friday.core.tools.ToolCall
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FridayCommandRouterTest {
    private val router = FridayCommandRouter()

    @Test fun englishFlashlightOn() {
        assertEquals(CommandRouteResult.Routed(ToolCall("flashlight_on")), router.route("Turn on the flashlight"))
    }

    @Test fun englishFlashlightOff() {
        assertEquals(CommandRouteResult.Routed(ToolCall("flashlight_off")), router.route("turn the torch off"))
    }

    @Test fun hindiFlashlightOn() {
        assertEquals(CommandRouteResult.Routed(ToolCall("flashlight_on")), router.route("टॉर्च जलाओ"))
    }

    @Test fun hindiFlashlightOff() {
        assertEquals(CommandRouteResult.Routed(ToolCall("flashlight_off")), router.route("टॉर्च बंद करो"))
    }

    @Test fun hinglishFlashlightOn() {
        assertEquals(CommandRouteResult.Routed(ToolCall("flashlight_on")), router.route("torch chalu karo"))
    }

    @Test fun hinglishFlashlightOff() {
        assertEquals(CommandRouteResult.Routed(ToolCall("flashlight_off")), router.route("flashlight band karo"))
    }

    @Test fun englishTimerCreatesLongSecondsArgument() {
        assertEquals(
            CommandRouteResult.Routed(ToolCall("timer_start", mapOf("duration_seconds" to 300L))),
            router.route("Set a timer for 5 minutes")
        )
    }

    @Test fun hindiTimerCreatesLongSecondsArgument() {
        assertEquals(
            CommandRouteResult.Routed(ToolCall("timer_start", mapOf("duration_seconds" to 120L))),
            router.route("२ मिनट का टाइमर लगाओ")
        )
    }

    @Test fun hinglishTimerCreatesLongSecondsArgument() {
        assertEquals(
            CommandRouteResult.Routed(ToolCall("timer_start", mapOf("duration_seconds" to 90L))),
            router.route("90 seconds ka timer lagao")
        )
    }

    @Test fun timerAcceptsHourUnit() {
        assertEquals(
            CommandRouteResult.Routed(ToolCall("timer_start", mapOf("duration_seconds" to 3600L))),
            router.route("timer 1 hour")
        )
    }

    @Test fun unknownInputDoesNotCreateCall() {
        assertEquals(CommandRouteResult.Unknown, router.route("What is the weather today"))
    }

    @Test fun contradictoryFlashlightInputIsAmbiguous() {
        assertTrue(router.route("turn flashlight on and turn torch off") is CommandRouteResult.Ambiguous)
    }

    @Test fun multipleIntentsAreAmbiguous() {
        assertTrue(router.route("turn on flashlight and set timer for 5 minutes") is CommandRouteResult.Ambiguous)
    }

    @Test fun missingTimerDurationIsAmbiguous() {
        assertTrue(router.route("start a timer") is CommandRouteResult.Ambiguous)
    }

    @Test fun multipleTimerDurationsAreAmbiguous() {
        assertTrue(router.route("timer for 2 minutes and 5 seconds") is CommandRouteResult.Ambiguous)
    }

    @Test fun overflowingTimerInputIsAmbiguous() {
        assertTrue(router.route("timer 999999999999999999999 hours") is CommandRouteResult.Ambiguous)
    }
}
