package io.github.manayab.friday.core.tools

/** Platform boundary implemented by the Android app and faked in core tests. */
interface FlashlightController {
    fun setEnabled(enabled: Boolean)
}

class FlashlightOnTool(private val controller: FlashlightController) : Tool {
    override val spec = ToolSpec(
        name = "flashlight_on",
        description = "Turn the device flashlight on."
    )

    override fun execute(call: ToolCall): ToolResult {
        controller.setEnabled(true)
        return ToolResult.Success("Flashlight turned on.")
    }
}

class FlashlightOffTool(private val controller: FlashlightController) : Tool {
    override val spec = ToolSpec(
        name = "flashlight_off",
        description = "Turn the device flashlight off."
    )

    override fun execute(call: ToolCall): ToolResult {
        controller.setEnabled(false)
        return ToolResult.Success("Flashlight turned off.")
    }
}
