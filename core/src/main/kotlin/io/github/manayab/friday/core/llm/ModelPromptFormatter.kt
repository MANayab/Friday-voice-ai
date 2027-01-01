package io.github.manayab.friday.core.llm

/**
 * Minimal text-only chat framing copied from each selected GGUF tokenizer.chat_template.
 * LLM replies remain plain text and are never interpreted as device tool calls.
 */
enum class FridayModelProfile {
    QWEN35_08B,
    MINICPM5_1B
}

object ModelPromptFormatter {
    fun format(profile: FridayModelProfile, userText: String): String {
        require(userText.isNotBlank()) { "Prompt must not be blank." }
        // Both embedded templates emit this assistant prefix with thinking disabled:
        // an explicitly empty think block followed by a blank line.
        return "<|im_start|>user\n$userText<|im_end|>\n" +
            "<|im_start|>assistant\n<think>\n\n</think>\n\n"
    }
}
