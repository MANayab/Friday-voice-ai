package io.github.manayab.friday.core.speech

import org.junit.Assert.assertEquals
import org.junit.Test

class SpeechRecognitionLanguageTest {
    @Test
    fun englishUsesMultilingualWhisperWithEnglishHint() {
        assertEquals("en", SpeechRecognitionLanguage.ENGLISH.sherpaLanguageCode)
        assertEquals(
            SpeechRecognitionModel.MULTILINGUAL_WHISPER,
            SpeechRecognitionLanguage.ENGLISH.model
        )
    }

    @Test
    fun hindiUsesMultilingualWhisperWithHindiHint() {
        assertEquals("hi", SpeechRecognitionLanguage.HINDI.sherpaLanguageCode)
        assertEquals(
            SpeechRecognitionModel.MULTILINGUAL_WHISPER,
            SpeechRecognitionLanguage.HINDI.model
        )
    }

    @Test
    fun hinglishUsesDedicatedHinglishWhisperModel() {
        assertEquals("hi", SpeechRecognitionLanguage.HINGLISH.sherpaLanguageCode)
        assertEquals(
            SpeechRecognitionModel.HINGLISH_WHISPER,
            SpeechRecognitionLanguage.HINGLISH.model
        )
    }
}
