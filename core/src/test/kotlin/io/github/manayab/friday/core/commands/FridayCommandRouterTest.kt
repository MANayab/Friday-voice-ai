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

    @Test fun exactTimerForPhraseStillWorks() {
        assertEquals(
            CommandRouteResult.Routed(ToolCall("timer_start", mapOf("duration_seconds" to 5L))),
            router.route("timer for 5 seconds")
        )
    }

    @Test fun approvedExtraWordsMaySurroundACommand() {
        assertEquals(
            CommandRouteResult.Routed(ToolCall("flashlight_on")),
            router.route("Hey Friday, please turn on the torch, zara")
        )
    }

    @Test fun unknownInputDoesNotCreateCall() {
        assertEquals(CommandRouteResult.Unknown, router.route("What is the weather today"))
    }

    @Test fun contradictoryFlashlightInputDoesNotCreateCall() {
        assertEquals(
            CommandRouteResult.Unknown,
            router.route("turn flashlight on and turn torch off")
        )
    }

    @Test fun multipleIntentsDoNotCreateCall() {
        assertEquals(
            CommandRouteResult.Unknown,
            router.route("turn on flashlight and set timer for 5 minutes")
        )
    }

    @Test fun missingTimerDurationDoesNotCreateCall() {
        assertEquals(CommandRouteResult.Unknown, router.route("start a timer"))
    }

    @Test fun multipleTimerDurationsDoNotCreateCall() {
        assertEquals(CommandRouteResult.Unknown, router.route("timer for 2 minutes and 5 seconds"))
    }

    @Test fun overflowingTimerInputDoesNotCreateCall() {
        assertEquals(CommandRouteResult.Unknown, router.route("timer 999999999999999999999 hours"))
    }

    @Test fun negatedEnglishFlashlightCommandDoesNotRun() {
        assertEquals(CommandRouteResult.Unknown, router.route("don't turn on torch"))
    }

    @Test fun negatedHinglishFlashlightCommandDoesNotRun() {
        assertEquals(CommandRouteResult.Unknown, router.route("torch on mat karo"))
    }

    @Test fun torchOnlineDoesNotRun() {
        assertEquals(CommandRouteResult.Unknown, router.route("torch online"))
    }

    @Test fun cancelTimerDoesNotRun() {
        assertEquals(CommandRouteResult.Unknown, router.route("cancel the 5 minute timer"))
    }

    @Test fun stopTimerDoesNotRun() {
        assertEquals(CommandRouteResult.Unknown, router.route("stop timer 5 minutes"))
    }

    @Test fun decimalTimerDurationDoesNotRun() {
        assertEquals(CommandRouteResult.Unknown, router.route("timer for 5.5 minutes"))
    }

    @Test fun unsupportedTimerUnitDoesNotRun() {
        assertEquals(CommandRouteResult.Unknown, router.route("timer 5 months"))
    }

    @Test fun nonTimeWordAfterTimerDoesNotRun() {
        assertEquals(CommandRouteResult.Unknown, router.route("timer 2 samosas"))
    }

    @Test fun negatedHindiFlashlightCommandDoesNotRun() {
        assertEquals(CommandRouteResult.Unknown, router.route("टॉर्च मत जलाओ"))
    }

    @Test fun unapprovedExtraWordAtTheEndDoesNotRun() {
        assertEquals(CommandRouteResult.Unknown, router.route("turn on torch now"))
    }

    @Test fun englishFlashlightAcceptsTrailingFullStop() {
        assertEquals(
            CommandRouteResult.Routed(ToolCall("flashlight_on")),
            router.route("turn on torch.")
        )
    }

    @Test fun hindiFlashlightAcceptsTrailingDanda() {
        assertEquals(
            CommandRouteResult.Routed(ToolCall("flashlight_on")),
            router.route("टॉर्च जलाओ।")
        )
    }

    @Test fun englishTimerAcceptsTrailingFullStop() {
        assertEquals(
            CommandRouteResult.Routed(ToolCall("timer_start", mapOf("duration_seconds" to 300L))),
            router.route("timer for 5 minutes.")
        )
    }

    @Test fun hindiTimerAcceptsTrailingDanda() {
        assertEquals(
            CommandRouteResult.Routed(ToolCall("timer_start", mapOf("duration_seconds" to 120L))),
            router.route("२ मिनट का टाइमर लगाओ।")
        )
    }

    @Test fun internalFullStopIsNotIgnored() {
        assertEquals(CommandRouteResult.Unknown, router.route("turn.on torch"))
    }

    @Test fun repeatedTrailingPunctuationDoesNotRun() {
        assertEquals(CommandRouteResult.Unknown, router.route("turn on torch.."))
        assertEquals(CommandRouteResult.Unknown, router.route("turn on torch।."))
    }
}
