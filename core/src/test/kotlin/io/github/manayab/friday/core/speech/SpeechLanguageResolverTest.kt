package io.github.manayab.friday.core.speech

import org.junit.Assert.assertEquals
import org.junit.Test

class SpeechLanguageResolverTest {
    @Test
    fun autoSelectsHindiForDevanagariText() {
        assertEquals("hi-IN", SpeechLanguageResolver.localeTag("नमस्ते Friday", SpeechLanguage.AUTO))
    }

    @Test
    fun autoSelectsIndianEnglishForRomanText() {
        assertEquals("en-IN", SpeechLanguageResolver.localeTag("Hello Friday", SpeechLanguage.AUTO))
        assertEquals("en-IN", SpeechLanguageResolver.localeTag("kaise ho", SpeechLanguage.AUTO))
    }

    @Test
    fun explicitLanguageOverridesAutomaticScriptDetection() {
        assertEquals("en-IN", SpeechLanguageResolver.localeTag("नमस्ते", SpeechLanguage.ENGLISH))
        assertEquals("hi-IN", SpeechLanguageResolver.localeTag("hello", SpeechLanguage.HINDI))
    }

    @Test
    fun hinglishUsesIndianEnglishVoiceForRomanizedText() {
        assertEquals("en-IN", SpeechLanguageResolver.localeTag("kaise ho Friday", SpeechLanguage.HINGLISH))
    }
}
