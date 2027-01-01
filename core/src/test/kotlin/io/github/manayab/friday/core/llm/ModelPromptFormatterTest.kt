package io.github.manayab.friday.core.llm

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ModelPromptFormatterTest {
    @Test
    fun qwenProfilesUseTheirNonThinkingAssistantPrefix() {
        val expected = "<|im_start|>user\nHello<|im_end|>\n" +
            "<|im_start|>assistant\n<think>\n\n</think>\n\n"
        assertEquals(expected, ModelPromptFormatter.format(FridayModelProfile.QWEN35_08B, "Hello"))
        assertEquals(expected, ModelPromptFormatter.format(FridayModelProfile.QWEN35_2B, "Hello"))
    }

    @Test
    fun miniCpmAddsExplicitBosAndUsesPlainChatMlAssistantPrefix() {
        val expected = "<s><|im_start|>user\nHello<|im_end|>\n" +
            "<|im_start|>assistant\n<think>\n\n</think>\n\n"
        assertEquals(expected, ModelPromptFormatter.format(FridayModelProfile.MINICPM5_1B, "Hello"))
        assertTrue(FridayModelProfile.MINICPM5_1B.stopTokens.contains("<|im_end|>"))
    }

    @Test
    fun hindiAndEmojiPromptTextIsPreserved() {
        val text = "नमस्ते 👋🙂"
        FridayModelProfile.entries.forEach { profile ->
            assertTrue(ModelPromptFormatter.format(profile, text).contains(text))
        }
    }

    @Test(expected = IllegalArgumentException::class)
    fun blankPromptIsRejected() {
        ModelPromptFormatter.format(FridayModelProfile.QWEN35_08B, "   ")
    }
}
