package io.github.manayab.friday.core.llm

/**
 * Minimal text-only chat framing for the two pinned benchmark models.
 * The LLM is a reply engine only; it never receives or dispatches device tools.
 */
enum class FridayModelProfile {
    QWEN35_08B,
    MINICPM5_1B
}

object ModelPromptFormatter {
    fun format(profile: FridayModelProfile, userText: String): String {
        require(userText.isNotBlank()) { "Prompt must not be blank." }
        return when (profile) {
            // Qwen3.5-0.8B uses non-thinking mode by default.
            FridayModelProfile.QWEN35_08B ->
                "<|im_start|>user\n$userText<|im_end|>\n<|im_start|>assistant\n"

            // MiniCPM5's documented no-think template prefix closes the think block.
            FridayModelProfile.MINICPM5_1B ->
                "<|im_start|>user\n$userText<|im_end|>\n" +
                    "<|im_start|>assistant\n<think>\n\n</think>\n\n"
        }
    }
}
