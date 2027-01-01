package io.github.manayab.friday.core.speech

enum class SpeechLanguage {
    AUTO,
    ENGLISH,
    HINDI,
    HINGLISH
}

/**
 * Selects a device TTS locale without pretending that Roman Hinglish can be
 * reliably distinguished from English using a dependency-free heuristic.
 */
object SpeechLanguageResolver {
    fun localeTag(text: String, selection: SpeechLanguage): String = when (selection) {
        SpeechLanguage.ENGLISH -> "en-IN"
        SpeechLanguage.HINDI -> "hi-IN"
        SpeechLanguage.HINGLISH -> "en-IN"
        SpeechLanguage.AUTO -> if (containsDevanagari(text)) "hi-IN" else "en-IN"
    }

    private fun containsDevanagari(text: String): Boolean =
        text.any { Character.UnicodeScript.of(it.code) == Character.UnicodeScript.DEVANAGARI }
}
