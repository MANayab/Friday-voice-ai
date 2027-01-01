package io.github.manayab.friday.core.speech

enum class SpeechRecognitionModel(val directoryName: String) {
    MULTILINGUAL_WHISPER("whisper-multilingual-swift"),
    HINGLISH_WHISPER("hi-hinglish-swift")
}

enum class SpeechRecognitionLanguage(
    val sherpaLanguageCode: String,
    val model: SpeechRecognitionModel
) {
    ENGLISH("en", SpeechRecognitionModel.MULTILINGUAL_WHISPER),
    HINDI("hi", SpeechRecognitionModel.MULTILINGUAL_WHISPER),
    HINGLISH("hi", SpeechRecognitionModel.HINGLISH_WHISPER)
}
