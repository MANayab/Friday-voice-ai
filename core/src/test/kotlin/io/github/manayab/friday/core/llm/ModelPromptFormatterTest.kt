package io.github.manayab.friday.core.llm

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ModelPromptFormatterTest {
    @Test
    fun qwenUsesChatFramingAndNoThinkingDefault() {
        val prompt = ModelPromptFormatter.format(
            FridayModelProfile.QWEN35_08B,
            "Explain a timer."
        )

        assertTrue(prompt.startsWith("<|im_start|>user\n"))
        assertTrue(prompt.endsWith("<|im_start|>assistant\n"))
        assertTrue(prompt.contains("Explain a timer."))
        assertFalse(prompt.contains("<think>"))
    }

    @Test
    fun miniCpmExplicitlyClosesThinkingBlock() {
        val prompt = ModelPromptFormatter.format(
            FridayModelProfile.MINICPM5_1B,
            "Explain a timer."
        )

        assertTrue(prompt.endsWith("<|im_start|>assistant\n<think>\n\n</think>\n\n"))
        assertTrue(prompt.contains("Explain a timer."))
    }

    @Test
    fun bothProfilesPreserveHindiAndHinglishText() {
        val hindi = "पानी बचाने के तरीके बताइए।"
        val hinglish = "Mujhe teen tips do."

        assertTrue(
            ModelPromptFormatter.format(FridayModelProfile.QWEN35_08B, hindi).contains(hindi)
        )
        assertTrue(
            ModelPromptFormatter.format(FridayModelProfile.MINICPM5_1B, hinglish).contains(hinglish)
        )
    }

    @Test(expected = IllegalArgumentException::class)
    fun blankPromptIsRejected() {
        ModelPromptFormatter.format(FridayModelProfile.QWEN35_08B, "   ")
    }
}
