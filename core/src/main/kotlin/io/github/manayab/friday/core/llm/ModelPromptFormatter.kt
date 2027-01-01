package io.github.manayab.friday.core.llm

/**
 * Minimal text-only framing aligned with each candidate's documented GGUF chat format.
 * LLM replies remain plain text and are never interpreted as device tool calls.
 */
enum class FridayModelProfile(
    val stopTokens: List<String>
) {
    QWEN35_08B(listOf("<|im_end|>")),
    QWEN35_2B(listOf("<|im_end|>")),
    MINICPM5_1B(listOf("<|im_end|>"))
}

object ModelPromptFormatter {
    fun format(profile: FridayModelProfile, userText: String): String {
        require(userText.isNotBlank()) { "Prompt must not be blank." }

        val chatPrefix = "<|im_start|>user\n$userText<|im_end|>\n" +
            "<|im_start|>assistant\n"

        return when (profile) {
            FridayModelProfile.MINICPM5_1B ->
                // OpenBMB's tokenizer config sets add_bos_token=false; include <s> explicitly.
                // The no-think branch closes an empty think block; BOS must be explicit.
                "<s>$chatPrefix<think>\n\n</think>\n\n"
            FridayModelProfile.QWEN35_08B,
            FridayModelProfile.QWEN35_2B ->
                // Qwen3.5's non-thinking branch uses an explicitly closed empty think block.
                chatPrefix + "<think>\n\n</think>\n\n"
        }
    }
}
