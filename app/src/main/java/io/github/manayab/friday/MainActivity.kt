package io.github.manayab.friday

import android.content.ClipData
import android.content.Intent
import android.content.ClipboardManager
import android.content.pm.ActivityInfo
import android.net.Uri
import android.os.Bundle
import android.os.Debug
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.ActivityResultLauncher
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import io.github.manayab.friday.core.commands.CommandRouteResult
import io.github.manayab.friday.core.commands.FridayCommandRouter
import io.github.manayab.friday.core.llm.FridayModelProfile
import io.github.manayab.friday.core.llm.ModelPromptFormatter
import io.github.manayab.friday.core.tools.FlashlightOffTool
import io.github.manayab.friday.core.tools.FlashlightOnTool
import io.github.manayab.friday.core.tools.ToolRegistry
import io.github.manayab.friday.core.tools.ToolResult
import io.github.manayab.friday.core.tools.TimerTool
import java.io.File
import java.util.Locale
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicBoolean

class MainActivity : ComponentActivity() {
    private var resultMessage by mutableStateOf("Type a command, then tap Run.")
    private var benchmarkStatus by mutableStateOf("Import any verified candidate, select one model, then benchmark at 2 threads.")
    private var benchmarkReport by mutableStateOf("")
    private var importDiagnostic by mutableStateOf("")
    private var importStatus by mutableStateOf("Models stay in Friday's private app storage.")
    private var modelPromptStatus by mutableStateOf("Enter a prompt and choose which model to try.")
    private var modelPromptReply by mutableStateOf("")
    private var benchmarkBusy by mutableStateOf(false)
    private var benchmarkRunning by mutableStateOf(false)
    private var benchmarkProgress by mutableStateOf(0f)
    private var benchmarkElapsedMs by mutableStateOf(0L)
    private var qwenImported by mutableStateOf(false)
    private var miniCpmImported by mutableStateOf(false)
    private var qwen2Imported by mutableStateOf(false)
    private var selectedBenchmarkModel by mutableStateOf(BenchmarkModel.QWEN35_2B)

    private lateinit var modelPicker: ActivityResultLauncher<Array<String>>
    private lateinit var modelImporter: ModelImporter
    private lateinit var llamaEngine: FridayLlamaEngine
    private var pendingImportModel: BenchmarkModel? = null
    private var previousRequestedOrientation: Int? = null
    private val cancelRequested = AtomicBoolean(false)
    private val worker = Executors.newSingleThreadExecutor()
    private val elapsedHandler = Handler(Looper.getMainLooper())
    private var benchmarkStartedAt = 0L
    private val elapsedTicker = object : Runnable {
        override fun run() {
            if (benchmarkRunning) {
                benchmarkElapsedMs = SystemClock.elapsedRealtime() - benchmarkStartedAt
                elapsedHandler.postDelayed(this, 1_000L)
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val timerScheduler = AndroidTimerScheduler(this)
        modelImporter = ModelImporter(this)
        llamaEngine = FridayLlamaEngine()
        qwenImported = modelImporter.isImported(BenchmarkModel.QWEN35)
        miniCpmImported = modelImporter.isImported(BenchmarkModel.MINICPM5)
        qwen2Imported = modelImporter.isImported(BenchmarkModel.QWEN35_2B)

        modelPicker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
            val selectedModel = pendingImportModel
            pendingImportModel = null

            if (uri == null || selectedModel == null) {
                benchmarkBusy = false
                importStatus = "Model import cancelled."
                endLongOperation()
            } else {
                worker.execute {
                    try {
                        modelImporter.importModel(uri, selectedModel) { percent ->
                            runOnUiThread {
                                importStatus = "Importing ${selectedModel.displayName}: $percent%"
                            }
                        }
                        runOnUiThread {
                            benchmarkBusy = false
                            if (selectedModel == BenchmarkModel.QWEN35) qwenImported = true
                            if (selectedModel == BenchmarkModel.MINICPM5) miniCpmImported = true
                            if (selectedModel == BenchmarkModel.QWEN35_2B) qwen2Imported = true
                            importDiagnostic = ""
                            importStatus = "Verified and imported ${selectedModel.displayName}."
                            benchmarkStatus = "Model import complete. Select one verified model and run at 2 threads."
                            endLongOperation()
                        }
                    } catch (exception: Exception) {
                        runOnUiThread {
                            benchmarkBusy = false
                            if (exception is FileVerificationException) {
                                importDiagnostic = exception.diagnosticReport
                                importStatus = "Import failed: file verification did not match. Copy the diagnostic details below."
                            } else {
                                importDiagnostic = exception.message.orEmpty()
                                importStatus = "Import failed: ${exception.message ?: "unknown error"}"
                            }
                            endLongOperation()
                        }
                    }
                }
            }
        }

        setContent {
            var command by remember { mutableStateOf("") }
            var modelPrompt by remember { mutableStateOf("") }
            val router = remember { FridayCommandRouter() }
            val registry = remember {
                val flashlight = AndroidFlashlightController(this)
                ToolRegistry().apply {
                    register(FlashlightOnTool(flashlight))
                    register(FlashlightOffTool(flashlight))
                    register(TimerTool(timerScheduler))
                }
            }

            MaterialTheme {
                Surface(modifier = Modifier.fillMaxSize()) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                            .padding(24.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Button(
                            modifier = Modifier.fillMaxWidth(),
                            onClick = { startActivity(Intent(this@MainActivity, SpeechTestActivity::class.java)) }
                        ) {
                            Text("Open text-to-speech test")
                        }

                        Button(
                            modifier = Modifier.fillMaxWidth(),
                            onClick = {
                                startActivity(
                                    Intent(this@MainActivity, OfflineSpeechRecognitionActivity::class.java)
                                )
                            }
                        ) {
                            Text("Open offline speech recognition test")
                        }

                        Text("Friday command test", style = MaterialTheme.typography.headlineSmall)
                        OutlinedTextField(
                            value = command,
                            onValueChange = { command = it },
                            label = { Text("English, Hindi or Hinglish command") },
                            modifier = Modifier.fillMaxWidth(),
                            singleLine = true
                        )
                        Button(onClick = {
                            resultMessage = when (val routed = router.route(command)) {
                                is CommandRouteResult.Routed -> when (
                                    val result = registry.execute(routed.call)
                                ) {
                                    is ToolResult.Success -> result.message
                                    is ToolResult.Error -> "Error: ${result.reason}"
                                    is ToolResult.Denied -> "Denied: ${result.reason}"
                                }
                                is CommandRouteResult.Ambiguous -> "Not run: ${routed.reason}"
                                CommandRouteResult.Unknown -> "Not run: I did not understand that command."
                            }
                        }) {
                            Text("Run command")
                        }
                        Text(resultMessage, style = MaterialTheme.typography.bodyLarge)
                        Text(
                            "Timer requests are handed to the Clock app. Friday cannot confirm " +
                                "whether the Clock app accepted or started the timer.",
                            style = MaterialTheme.typography.bodySmall
                        )

                        Text("On-device model benchmark", style = MaterialTheme.typography.headlineSmall)
                        Text(
                            "Import any Q4_K_M GGUF candidate with Android's file picker, then select exactly one " +
                                "model for a 2-thread benchmark. Friday verifies SHA-256 and never " +
                                "downloads models or uses app network access.",
                            style = MaterialTheme.typography.bodySmall
                        )

                        Button(
                            enabled = !benchmarkBusy,
                            modifier = Modifier.fillMaxWidth(),
                            onClick = { requestModelImport(BenchmarkModel.QWEN35) }
                        ) {
                            Text(if (qwenImported) "Replace Qwen3.5 model" else "Import Qwen3.5 Q4_K_M")
                        }
                        Text(
                            if (qwenImported) "Qwen3.5: verified and imported" else "Qwen3.5: not imported",
                            style = MaterialTheme.typography.bodySmall
                        )

                        Button(
                            enabled = !benchmarkBusy,
                            modifier = Modifier.fillMaxWidth(),
                            onClick = { requestModelImport(BenchmarkModel.MINICPM5) }
                        ) {
                            Text(if (miniCpmImported) "Replace MiniCPM5 model" else "Import MiniCPM5 Q4_K_M")
                        }
                        Text(
                            if (miniCpmImported) "MiniCPM5: verified and imported" else "MiniCPM5: not imported",
                            style = MaterialTheme.typography.bodySmall
                        )

                        Button(
                            enabled = !benchmarkBusy,
                            modifier = Modifier.fillMaxWidth(),
                            onClick = { requestModelImport(BenchmarkModel.QWEN35_2B) }
                        ) {
                            Text(if (qwen2Imported) "Replace Qwen3.5-2B model" else "Import Qwen3.5-2B Q4_K_M")
                        }
                        Text(
                            if (qwen2Imported) "Qwen3.5-2B: verified and imported" else "Qwen3.5-2B: not imported",
                            style = MaterialTheme.typography.bodySmall
                        )

                        Text("Select one model to benchmark at 2 threads", style = MaterialTheme.typography.titleMedium)
                        RadioButton(
                            selected = selectedBenchmarkModel == BenchmarkModel.QWEN35,
                            onClick = { selectedBenchmarkModel = BenchmarkModel.QWEN35 },
                            enabled = !benchmarkBusy
                        )
                        Text("Qwen3.5-0.8B")
                        RadioButton(
                            selected = selectedBenchmarkModel == BenchmarkModel.MINICPM5,
                            onClick = { selectedBenchmarkModel = BenchmarkModel.MINICPM5 },
                            enabled = !benchmarkBusy
                        )
                        Text("MiniCPM5-1B")
                        RadioButton(
                            selected = selectedBenchmarkModel == BenchmarkModel.QWEN35_2B,
                            onClick = { selectedBenchmarkModel = BenchmarkModel.QWEN35_2B },
                            enabled = !benchmarkBusy
                        )
                        Text("Qwen3.5-2B")

                        val selectedModelImported = when (selectedBenchmarkModel) {
                            BenchmarkModel.QWEN35 -> qwenImported
                            BenchmarkModel.MINICPM5 -> miniCpmImported
                            BenchmarkModel.QWEN35_2B -> qwen2Imported
                        }
                        Button(
                            enabled = !benchmarkBusy && selectedModelImported,
                            modifier = Modifier.fillMaxWidth(),
                            onClick = { startBenchmark() }
                        ) {
                            Text(if (benchmarkRunning) "Benchmark running…" else "Run selected model benchmark (2 threads)")
                        }
                        if (benchmarkRunning) {
                            LinearProgressIndicator(
                                progress = { benchmarkProgress },
                                modifier = Modifier.fillMaxWidth()
                            )
                            Text(
                                "${(benchmarkProgress * 100).toInt()}% · elapsed ${formatElapsed(benchmarkElapsedMs)}",
                                style = MaterialTheme.typography.bodySmall
                            )
                            Button(
                                onClick = { cancelBenchmark() },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Cancel benchmark")
                            }
                        }

                        Text(importStatus, style = MaterialTheme.typography.bodySmall)
                        if (importDiagnostic.isNotBlank()) {
                            Text(importDiagnostic, style = MaterialTheme.typography.bodySmall)
                            Button(
                                onClick = { copyImportDiagnostic() },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Copy verification details")
                            }
                        }
                        Text(benchmarkStatus, style = MaterialTheme.typography.bodyMedium)
                        if (benchmarkReport.isNotBlank()) {
                            Button(
                                onClick = { copyBenchmarkReport() },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Copy report")
                            }
                            Text(benchmarkReport, style = MaterialTheme.typography.bodySmall)
                        }

                        Text("Try a text prompt", style = MaterialTheme.typography.headlineSmall)
                        OutlinedTextField(
                            value = modelPrompt,
                            onValueChange = { modelPrompt = it },
                            label = { Text("Ask either local model") },
                            modifier = Modifier.fillMaxWidth(),
                            minLines = 2
                        )
                        Button(
                            enabled = !benchmarkBusy && qwenImported && modelPrompt.isNotBlank(),
                            modifier = Modifier.fillMaxWidth(),
                            onClick = { runSinglePrompt(BenchmarkModel.QWEN35, modelPrompt) }
                        ) {
                            Text("Ask Qwen3.5")
                        }
                        Button(
                            enabled = !benchmarkBusy && miniCpmImported && modelPrompt.isNotBlank(),
                            modifier = Modifier.fillMaxWidth(),
                            onClick = { runSinglePrompt(BenchmarkModel.MINICPM5, modelPrompt) }
                        ) {
                            Text("Ask MiniCPM5")
                        }
                        Button(
                            enabled = !benchmarkBusy && qwen2Imported && modelPrompt.isNotBlank(),
                            modifier = Modifier.fillMaxWidth(),
                            onClick = { runSinglePrompt(BenchmarkModel.QWEN35_2B, modelPrompt) }
                        ) {
                            Text("Ask Qwen3.5-2B")
                        }
                        Text(modelPromptStatus, style = MaterialTheme.typography.bodySmall)
                        if (modelPromptReply.isNotBlank()) {
                            Text(modelPromptReply, style = MaterialTheme.typography.bodyLarge)
                        }
                        Text(
                            "Each one-off prompt loads one model, returns UTF-8 text and unloads it. " +
                                "LLM output is never routed to device tools.",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
        }
    }

    private fun beginLongOperation() {
        if (previousRequestedOrientation == null) {
            previousRequestedOrientation = requestedOrientation
            requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_LOCKED
        }
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
    }

    private fun endLongOperation() {
        window.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        previousRequestedOrientation?.let { requestedOrientation = it }
        previousRequestedOrientation = null
    }

    private fun requestModelImport(model: BenchmarkModel) {
        pendingImportModel = model
        importDiagnostic = ""
        benchmarkBusy = true
        importStatus = "Choose the exact ${model.displayName} GGUF file."
        beginLongOperation()
        modelPicker.launch(arrayOf("*/*"))
    }

    private fun startBenchmark() {
        val selectedModelImported = when (selectedBenchmarkModel) {
            BenchmarkModel.QWEN35 -> qwenImported
            BenchmarkModel.MINICPM5 -> miniCpmImported
            BenchmarkModel.QWEN35_2B -> qwen2Imported
        }
        if (benchmarkBusy || !selectedModelImported) return

        benchmarkBusy = true
        benchmarkRunning = true
        benchmarkProgress = 0f
        benchmarkElapsedMs = 0L
        benchmarkStartedAt = SystemClock.elapsedRealtime()
        cancelRequested.set(false)
        llamaEngine.resetCancellation()
        benchmarkReport = ""
        benchmarkStatus = "Starting on-device benchmark…"
        beginLongOperation()
        elapsedHandler.post(elapsedTicker)

        worker.execute {
            try {
                val powerManager = getSystemService(PowerManager::class.java)
                val runner = BenchmarkRunner(
                    engine = llamaEngine,
                    sampleProcessPssKb = { Debug.getPss().toLong() },
                    sampleThermalStatus = {
                        powerManager?.currentThermalStatus ?: PowerManager.THERMAL_STATUS_NONE
                    }
                )
                val report = runner.run(
                    modelFiles = mapOf(
                        BenchmarkModel.QWEN35 to modelImporter.modelFile(BenchmarkModel.QWEN35),
                        BenchmarkModel.MINICPM5 to modelImporter.modelFile(BenchmarkModel.MINICPM5),
                        BenchmarkModel.QWEN35_2B to modelImporter.modelFile(BenchmarkModel.QWEN35_2B)
                    ),
                    selectedModel = selectedBenchmarkModel,
                    shouldCancel = { cancelRequested.get() },
                    onProgress = { message, completed, total ->
                        runOnUiThread {
                            benchmarkStatus = message
                            benchmarkProgress = if (total > 0) completed.toFloat() / total else 0f
                            benchmarkElapsedMs = SystemClock.elapsedRealtime() - benchmarkStartedAt
                        }
                    }
                )

                val reportFile = File(filesDir, "benchmark/latest-report.txt")
                reportFile.parentFile?.mkdirs()
                reportFile.writeText(report)

                runOnUiThread {
                    benchmarkBusy = false
                    benchmarkRunning = false
                    elapsedHandler.removeCallbacks(elapsedTicker)
                    benchmarkElapsedMs = SystemClock.elapsedRealtime() - benchmarkStartedAt
                    benchmarkStatus = when {
                        cancelRequested.get() ->
                            "Benchmark cancelled. Partial report is available to copy."
                        report.contains("BENCHMARK FAILED") ->
                            "BENCHMARK FAILED. Copy the report to see blank-reply token IDs."
                        report.contains("FAILED RUNS") ->
                            "Benchmark completed with failed runs. Copy the report for details."
                        else ->
                            "Benchmark finished. Report saved privately in Friday's app storage."
                    }
                    benchmarkReport = report
                    endLongOperation()
                }
            } catch (exception: Exception) {
                llamaEngine.unloadModel()
                runOnUiThread {
                    benchmarkBusy = false
                    benchmarkRunning = false
                    elapsedHandler.removeCallbacks(elapsedTicker)
                    benchmarkStatus = "Benchmark failed: ${exception.message ?: "unknown error"}"
                    endLongOperation()
                }
            }
        }
    }

    private fun cancelBenchmark() {
        if (!benchmarkRunning) return
        cancelRequested.set(true)
        llamaEngine.cancelGeneration()
        benchmarkStatus = "Cancellation requested. Friday will stop after the current native step."
    }

    private fun copyImportDiagnostic() {
        if (importDiagnostic.isBlank()) return
        val clipboard = getSystemService(ClipboardManager::class.java)
        clipboard?.setPrimaryClip(ClipData.newPlainText("Friday model verification diagnostic", importDiagnostic))
        importStatus = "Verification details copied to clipboard."
    }

    private fun copyBenchmarkReport() {
        if (benchmarkReport.isBlank()) return
        val clipboard = getSystemService(ClipboardManager::class.java)
        clipboard?.setPrimaryClip(ClipData.newPlainText("Friday benchmark report", benchmarkReport))
        benchmarkStatus = "Benchmark report copied to clipboard."
    }

    private fun runSinglePrompt(model: BenchmarkModel, prompt: String) {
        if (benchmarkBusy || prompt.isBlank()) return

        benchmarkBusy = true
        modelPromptReply = ""
        modelPromptStatus = "Loading ${model.displayName}…"
        worker.execute {
            try {
                llamaEngine.resetCancellation()
                val loadError = llamaEngine.loadModel(
                    modelPath = modelImporter.modelFile(model).absolutePath,
                    threads = 2,
                    contextSize = 1024
                )
                if (loadError != null) error(loadError)

                val profile = when (model) {
                    BenchmarkModel.QWEN35 -> FridayModelProfile.QWEN35_08B
                    BenchmarkModel.MINICPM5 -> FridayModelProfile.MINICPM5_1B
                    BenchmarkModel.QWEN35_2B -> FridayModelProfile.QWEN35_2B
                }
                val response = llamaEngine.generate(
                    ModelPromptFormatter.format(profile, prompt),
                    maxNewTokens = 128,
                    stopTokenStrings = profile.stopTokens.toTypedArray()
                )
                runOnUiThread {
                    modelPromptReply = response.text
                    modelPromptStatus = String.format(
                        Locale.US,
                        "%s · TTFT %.1f ms · %.2f generated tokens/sec",
                        model.displayName,
                        response.timeToFirstTokenMs,
                        response.generationTokensPerSecond
                    )
                }
            } catch (exception: Exception) {
                runOnUiThread {
                    modelPromptStatus = "Prompt failed: ${exception.message ?: "unknown error"}"
                }
            } finally {
                llamaEngine.unloadModel()
                runOnUiThread { benchmarkBusy = false }
            }
        }
    }

    private fun formatElapsed(milliseconds: Long): String {
        val totalSeconds = milliseconds / 1_000L
        return String.format(Locale.US, "%02d:%02d", totalSeconds / 60, totalSeconds % 60)
    }

    override fun onDestroy() {
        cancelRequested.set(true)
        if (::llamaEngine.isInitialized) {
            llamaEngine.cancelGeneration()
            llamaEngine.unloadModel()
        }
        elapsedHandler.removeCallbacks(elapsedTicker)
        worker.shutdownNow()
        endLongOperation()
        super.onDestroy()
    }
}
