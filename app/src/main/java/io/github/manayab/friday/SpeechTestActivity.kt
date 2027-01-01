package io.github.manayab.friday

import android.content.Context
import android.os.Bundle
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.manayab.friday.core.speech.SpeechLanguage
import io.github.manayab.friday.core.speech.SpeechLanguageResolver
import java.util.Locale
import java.util.UUID

class SpeechTestActivity : ComponentActivity() {
    private var speechStatus by mutableStateOf("Initializing Android text-to-speech…")
    private var speechReady by mutableStateOf(false)
    private var selectedLanguage by mutableStateOf(SpeechLanguage.AUTO)
    private var speechOutput: AndroidSpeechOutput? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        speechOutput = AndroidSpeechOutput(this) { status, ready ->
            runOnUiThread {
                if (!isDestroyed) {
                    speechStatus = status
                    speechReady = ready
                }
            }
        }

        setContent {
            var textToSpeak by remember { mutableStateOf("") }
            var hinglishPreview by remember { mutableStateOf("") }
            var transliterationStatus by remember { mutableStateOf("Select Hinglish and convert Roman text to review the Hindi-script preview.") }
            MaterialTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(24.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text("Friday text-to-speech test", style = MaterialTheme.typography.headlineSmall)
                        Text(
                            "Enter text, choose a language, then test an installed offline voice.",
                            style = MaterialTheme.typography.bodyMedium
                        )
                        OutlinedTextField(
                            value = textToSpeak,
                            onValueChange = {
                                textToSpeak = it
                                hinglishPreview = ""
                                transliterationStatus = "Text changed. Convert it again to refresh the preview."
                            },
                            label = { Text("Text to speak") },
                            modifier = Modifier.fillMaxWidth(),
                            minLines = 3
                        )
                        Text("Language", style = MaterialTheme.typography.titleMedium)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            LanguageButton("Auto", SpeechLanguage.AUTO, Modifier.weight(1f))
                            LanguageButton("English", SpeechLanguage.ENGLISH, Modifier.weight(1f))
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            LanguageButton("Hindi", SpeechLanguage.HINDI, Modifier.weight(1f))
                            LanguageButton("Hinglish", SpeechLanguage.HINGLISH, Modifier.weight(1f))
                        }
                        if (selectedLanguage == SpeechLanguage.HINGLISH) {
                            Button(
                                enabled = textToSpeak.isNotBlank(),
                                modifier = Modifier.fillMaxWidth(),
                                onClick = {
                                    val converted = AndroidHinglishTransliterator.transliterate(textToSpeak)
                                    if (converted == null) {
                                        hinglishPreview = ""
                                        transliterationStatus =
                                            "This phone does not provide the Latin-Devanagari transliterator. " +
                                            "No automatic conversion was applied; choose Hindi or English manually."
                                    } else {
                                        hinglishPreview = converted
                                        transliterationStatus =
                                            "Review and edit this Hindi-script preview before speaking. " +
                                            "Transliteration is approximate, not language translation."
                                    }
                                }
                            ) {
                                Text("Convert Hinglish to Hindi script")
                            }
                            OutlinedTextField(
                                value = hinglishPreview,
                                onValueChange = { hinglishPreview = it },
                                label = { Text("Hindi-script preview (editable)") },
                                modifier = Modifier.fillMaxWidth(),
                                minLines = 2
                            )
                            Text(transliterationStatus, style = MaterialTheme.typography.bodySmall)
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                enabled = speechReady &&
                                    (if (selectedLanguage == SpeechLanguage.HINGLISH) {
                                        hinglishPreview.isNotBlank()
                                    } else {
                                        textToSpeak.isNotBlank()
                                    }),
                                modifier = Modifier.weight(1f),
                                onClick = {
                                    if (selectedLanguage == SpeechLanguage.HINGLISH) {
                                        speechOutput?.speak(hinglishPreview, SpeechLanguage.HINDI)
                                    } else {
                                        speechOutput?.speak(textToSpeak, selectedLanguage)
                                    }
                                }
                            ) {
                                Text("Speak")
                            }
                            Button(
                                enabled = speechReady,
                                modifier = Modifier.weight(1f),
                                onClick = { speechOutput?.stop() }
                            ) {
                                Text("Stop")
                            }
                        }
                        Text(speechStatus, style = MaterialTheme.typography.bodyMedium)
                        Text(
                            "Auto selects Hindi only when Devanagari characters are present. Hinglish offers " +
                                "an optional Android ICU Latin-to-Devanagari preview; review and edit it before " +
                                "speaking with the offline hi-IN voice. If this phone lacks that transliterator, " +
                                "no conversion is applied. Friday uses only voices Android reports as offline.",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
        }
    }

    @Composable
    private fun LanguageButton(
        label: String,
        language: SpeechLanguage,
        modifier: Modifier = Modifier
    ) {
        Button(
            modifier = modifier,
            onClick = { selectedLanguage = language }
        ) {
            Text(if (selectedLanguage == language) "✓ $label" else label)
        }
    }

    override fun onStop() {
        speechOutput?.stop()
        super.onStop()
    }

    override fun onDestroy() {
        speechOutput?.shutdown()
        speechOutput = null
        super.onDestroy()
    }
}

private class AndroidSpeechOutput(
    context: Context,
    private val onStatus: (String, Boolean) -> Unit
) {
    private var engine: TextToSpeech? = null
    private var ready = false
    private var closed = false

    init {
        engine = TextToSpeech(context.applicationContext, TextToSpeech.OnInitListener { result ->
            if (closed) return@OnInitListener
            if (result != TextToSpeech.SUCCESS) {
                onStatus("Android text-to-speech initialization failed.", false)
            } else {
                ready = true
                engine?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        report("Speaking…")
                    }

                    override fun onDone(utteranceId: String?) {
                        report("Speech finished.")
                    }

                    override fun onError(utteranceId: String?) {
                        report("Speech failed in the selected TTS engine.")
                    }

                    override fun onError(utteranceId: String?, errorCode: Int) {
                        report("Speech failed in the selected TTS engine (error $errorCode).")
                    }
                })
                onStatus("TTS engine ready. Only installed offline voices will be used.", true)
            }
        })
    }

    fun speak(text: String, language: SpeechLanguage) {
        val activeEngine = engine
        if (!ready || activeEngine == null || closed) {
            onStatus("TTS engine is not ready.", ready)
            return
        }

        val locale = Locale.forLanguageTag(SpeechLanguageResolver.localeTag(text, language))
        val voice = activeEngine.voices.orEmpty()
            .filter { candidate ->
                candidate.locale.language.equals(locale.language, ignoreCase = true) &&
                    candidate.locale.country.equals(locale.country, ignoreCase = true) &&
                    !candidate.isNetworkConnectionRequired
            }
            .sortedBy { it.name }
            .firstOrNull()

        if (voice == null) {
            onStatus(
                "No installed offline ${locale.toLanguageTag()} voice was found. " +
                    "Install an offline voice in Android text-to-speech settings.",
                true
            )
            return
        }

        if (activeEngine.setVoice(voice) == TextToSpeech.ERROR) {
            onStatus("Android could not select the offline ${locale.toLanguageTag()} voice.", true)
            return
        }

        val result = activeEngine.speak(
            text.trim(),
            TextToSpeech.QUEUE_FLUSH,
            Bundle(),
            UUID.randomUUID().toString()
        )
        if (result == TextToSpeech.ERROR) {
            onStatus("Android could not start speech with the selected voice.", true)
        } else {
            onStatus("Queued ${locale.toLanguageTag()} offline voice: ${voice.name}", true)
        }
    }

    fun stop() {
        engine?.stop()
        if (ready && !closed) onStatus("Speech stopped.", true)
    }

    fun shutdown() {
        closed = true
        ready = false
        engine?.stop()
        engine?.shutdown()
        engine = null
    }

    private fun report(message: String) {
        if (!closed) onStatus(message, ready)
    }
}
