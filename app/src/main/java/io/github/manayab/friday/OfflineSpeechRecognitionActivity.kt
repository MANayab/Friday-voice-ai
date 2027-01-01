package io.github.manayab.friday

import android.Manifest
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.k2fsa.sherpa.onnx.FeatureConfig
import com.k2fsa.sherpa.onnx.OfflineModelConfig
import com.k2fsa.sherpa.onnx.OfflineRecognizer
import com.k2fsa.sherpa.onnx.OfflineRecognizerConfig
import com.k2fsa.sherpa.onnx.OfflineWhisperModelConfig
import io.github.manayab.friday.core.speech.SpeechRecognitionLanguage
import io.github.manayab.friday.core.speech.SpeechRecognitionModel
import java.io.File
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

class OfflineSpeechRecognitionActivity : ComponentActivity() {
    private val importer by lazy { OfflineAsrModelImporter(this) }
    private val worker = Executors.newSingleThreadExecutor()
    private val recording = AtomicBoolean(false)
    @Volatile private var audioRecord: AudioRecord? = null
    @Volatile private var screenVisible = false
    private var pendingModel: SpeechRecognitionModel? = null

    private var selectedLanguage by mutableStateOf(SpeechRecognitionLanguage.ENGLISH)
    private var status by mutableStateOf("Choose a language and import its offline model files.")
    private var transcript by mutableStateOf("")
    private var isBusy by mutableStateOf(false)
    private var isRecording by mutableStateOf(false)
    private var multilingualImported by mutableStateOf(false)
    private var hinglishImported by mutableStateOf(false)

    private val modelPicker = registerForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris: List<Uri> ->
        val model = pendingModel
        pendingModel = null
        if (model == null || uris.isEmpty()) {
            status = "Model import cancelled."
            isBusy = false
        } else {
            worker.execute {
                try {
                    importer.importFiles(model, uris)
                    runOnUiThread {
                        refreshImportedState()
                        status = "Model files copied and checked in Friday's private storage."
                        isBusy = false
                    }
                } catch (exception: Exception) {
                    runOnUiThread {
                        status = "Import failed: ${exception.message ?: "unknown error"}"
                        isBusy = false
                    }
                }
            }
        }
    }

    private val microphonePermission = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            startRecognitionSession()
        } else {
            status = "Microphone permission was denied. No audio was recorded."
        }
    }

    override fun onStart() {
        super.onStart()
        screenVisible = true
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        refreshImportedState()

        setContent {
            MaterialTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(24.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text("Offline speech recognition test", style = MaterialTheme.typography.headlineSmall)
                        Text(
                            "Manual test only. Friday records a short sample after you tap Start, " +
                                "transcribes it on-device, and shows the text for review. It never runs commands."
                        )

                        Text("Choose spoken language", style = MaterialTheme.typography.titleMedium)
                        SpeechRecognitionLanguage.entries.forEach { language ->
                            Row(modifier = Modifier.fillMaxWidth()) {
                                RadioButton(
                                    selected = selectedLanguage == language,
                                    onClick = { selectedLanguage = language },
                                    enabled = !isBusy && !isRecording
                                )
                                Text(language.name.lowercase().replaceFirstChar { it.uppercase() })
                            }
                        }

                        Button(
                            enabled = !isBusy && !isRecording,
                            modifier = Modifier.fillMaxWidth(),
                            onClick = { requestModelImport(SpeechRecognitionModel.MULTILINGUAL_WHISPER) }
                        ) {
                            Text(if (multilingualImported) "Replace English + Hindi model" else "Import English + Hindi model")
                        }
                        Text(
                            if (multilingualImported) "English + Hindi model: imported" else
                                "Select encoder.int8.onnx, decoder.int8.onnx and tokens.txt together."
                        )

                        Button(
                            enabled = !isBusy && !isRecording,
                            modifier = Modifier.fillMaxWidth(),
                            onClick = { requestModelImport(SpeechRecognitionModel.HINGLISH_WHISPER) }
                        ) {
                            Text(if (hinglishImported) "Replace Hinglish model" else "Import Hinglish model")
                        }
                        Text(
                            if (hinglishImported) "Hinglish model: imported" else
                                "Select the three files from the hi-hinglish-swift model folder."
                        )

                        Button(
                            enabled = !isBusy && !isRecording && selectedModelImported(),
                            modifier = Modifier.fillMaxWidth(),
                            onClick = { requestMicrophoneAndStart() }
                        ) {
                            Text(if (isBusy) "Preparing…" else "Start recording")
                        }
                        if (isRecording) {
                            Button(
                                modifier = Modifier.fillMaxWidth(),
                                onClick = { stopRecording() }
                            ) {
                                Text("Stop and transcribe")
                            }
                        }
                        Text(status, style = MaterialTheme.typography.bodyMedium)
                        Text("Recognized text", style = MaterialTheme.typography.titleMedium)
                        Text(transcript.ifBlank { "No transcript yet." })
                        Text(
                            "Recording limit: 15 seconds. Audio is processed in memory and is not saved. " +
                                "No cloud service, model download, or internet permission is used.",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
        }
    }

    private fun selectedModelImported(): Boolean =
        when (selectedLanguage.model) {
            SpeechRecognitionModel.MULTILINGUAL_WHISPER -> multilingualImported
            SpeechRecognitionModel.HINGLISH_WHISPER -> hinglishImported
        }

    private fun refreshImportedState() {
        multilingualImported = importer.isImported(SpeechRecognitionModel.MULTILINGUAL_WHISPER)
        hinglishImported = importer.isImported(SpeechRecognitionModel.HINGLISH_WHISPER)
    }

    private fun requestModelImport(model: SpeechRecognitionModel) {
        pendingModel = model
        isBusy = true
        status = "Select the three model files in one selection."
        modelPicker.launch(arrayOf("*/*"))
    }

    private fun requestMicrophoneAndStart() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED
        ) {
            startRecognitionSession()
        } else {
            microphonePermission.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    private fun startRecognitionSession() {
        val language = selectedLanguage
        val model = language.model
        isBusy = true
        transcript = ""
        status = "Loading the offline model…"
        worker.execute {
            var recognizer: OfflineRecognizer? = null
            var recorder: AudioRecord? = null
            try {
                val directory = importer.modelDirectory(model)
                check(importer.isImported(model)) { "Import the selected model before recording." }
                recognizer = createRecognizer(directory, language.sherpaLanguageCode)
                check(screenVisible) { "Speech test stopped because the screen left the foreground." }

                val minBuffer = AudioRecord.getMinBufferSize(
                    SAMPLE_RATE,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT
                )
                check(minBuffer > 0) { "This device cannot initialize 16 kHz mono audio recording." }
                recorder = AudioRecord(
                    MediaRecorder.AudioSource.MIC,
                    SAMPLE_RATE,
                    AudioFormat.CHANNEL_IN_MONO,
                    AudioFormat.ENCODING_PCM_16BIT,
                    maxOf(minBuffer * 2, SAMPLE_RATE / 2)
                )
                check(recorder.state == AudioRecord.STATE_INITIALIZED) {
                    "Android could not initialize the microphone recorder."
                }
                audioRecord = recorder
                recorder.startRecording()
                recording.set(true)
                runOnUiThread {
                    isBusy = false
                    isRecording = true
                    status = "Recording… speak now, then tap Stop and transcribe. Maximum 15 seconds."
                }

                val captured = ArrayList<Float>(SAMPLE_RATE * MAX_SECONDS)
                val buffer = ShortArray(SAMPLE_RATE / 10)
                while (recording.get() && captured.size < SAMPLE_RATE * MAX_SECONDS) {
                    val count = recorder.read(buffer, 0, buffer.size)
                    if (count > 0) {
                        for (index in 0 until count) {
                            captured.add(buffer[index] / 32768.0f)
                        }
                    } else if (count < 0) {
                        if (!recording.get()) break
                        error("Microphone read failed with code $count.")
                    }
                }
                recording.set(false)
                try {
                    recorder.stop()
                } catch (_: IllegalStateException) {
                    // The user may have stopped the recorder while the read loop was exiting.
                }
                recorder.release()
                audioRecord = null
                recorder = null

                check(screenVisible) { "Speech test stopped because the screen left the foreground." }
                check(captured.size >= SAMPLE_RATE / 2) {
                    "Recording was too short. Record at least half a second and try again."
                }
                runOnUiThread {
                    isRecording = false
                    isBusy = true
                    status = "Transcribing offline…"
                }

                val samples = FloatArray(captured.size) { captured[it] }
                val stream = recognizer.createStream()
                try {
                    stream.acceptWaveform(samples, sampleRate = SAMPLE_RATE)
                    recognizer.decode(stream)
                    val result = recognizer.getResult(stream).text.trim()
                    runOnUiThread {
                        transcript = result
                        status = if (result.isBlank()) {
                            "Transcription finished, but no text was recognized. Try a clearer or longer sample."
                        } else {
                            "Transcription complete. Review the text; it has not been executed."
                        }
                        isBusy = false
                    }
                } finally {
                    stream.release()
                }
            } catch (exception: Exception) {
                runOnUiThread {
                    isRecording = false
                    isBusy = false
                    status = "Speech test failed: ${exception.message ?: "unknown error"}"
                }
            } finally {
                recording.set(false)
                if (recorder != null) {
                    try {
                        if (recorder.recordingState == AudioRecord.RECORDSTATE_RECORDING) recorder.stop()
                    } catch (_: Exception) {
                    }
                    recorder.release()
                }
                audioRecord = null
                recognizer?.release()
            }
        }
    }

    private fun createRecognizer(directory: File, language: String): OfflineRecognizer {
        val modelConfig = OfflineModelConfig(
            whisper = OfflineWhisperModelConfig(
                encoder = File(directory, "encoder.int8.onnx").absolutePath,
                decoder = File(directory, "decoder.int8.onnx").absolutePath,
                language = language,
                task = "transcribe"
            ),
            tokens = File(directory, "tokens.txt").absolutePath,
            numThreads = 2,
            provider = "cpu",
            modelType = "whisper"
        )
        return OfflineRecognizer(
            config = OfflineRecognizerConfig(
                featConfig = FeatureConfig(sampleRate = SAMPLE_RATE, featureDim = 80),
                modelConfig = modelConfig,
                decodingMethod = "greedy_search"
            )
        )
    }

    private fun stopRecording() {
        recording.set(false)
        try {
            audioRecord?.stop()
        } catch (_: Exception) {
        }
        status = "Stopping capture…"
    }

    override fun onStop() {
        screenVisible = false
        recording.set(false)
        try {
            audioRecord?.stop()
        } catch (_: Exception) {
        }
        super.onStop()
    }

    override fun onDestroy() {
        recording.set(false)
        try {
            audioRecord?.stop()
        } catch (_: Exception) {
        }
        worker.shutdownNow()
        super.onDestroy()
    }

    companion object {
        private const val SAMPLE_RATE = 16_000
        private const val MAX_SECONDS = 15
    }
}
