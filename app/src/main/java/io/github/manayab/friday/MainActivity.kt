package io.github.manayab.friday

import android.net.Uri
import android.os.Bundle
import android.os.Debug
import android.os.PowerManager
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
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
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

class MainActivity : ComponentActivity() {
    private var resultMessage by mutableStateOf("Type a command, then tap Run.")
    private var benchmarkStatus by mutableStateOf("Import both verified GGUF files to enable the benchmark.")
    private var benchmarkReport by mutableStateOf("")
    private var importStatus by mutableStateOf("Models stay in Friday's private app storage.")
    private var modelPromptStatus by mutableStateOf("Enter a prompt and choose which model to try.")
    private var modelPromptReply by mutableStateOf("")
    private var benchmarkBusy by mutableStateOf(false)
    private var qwenImported by mutableStateOf(false)
    private var miniCpmImported by mutableStateOf(false)

    private lateinit var modelPicker: ActivityResultLauncher<Array<String>>
    private lateinit var modelImporter: ModelImporter
    private lateinit var llamaEngine: FridayLlamaEngine
    private var pendingImportModel: BenchmarkModel? = null
    private val worker = Executors.newSingleThreadExecutor()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val timerScheduler = AndroidTimerScheduler(this)
        modelImporter = ModelImporter(this)
        llamaEngine = FridayLlamaEngine()
        qwenImported = modelImporter.isImported(BenchmarkModel.QWEN35)
        miniCpmImported = modelImporter.isImported(BenchmarkModel.MINICPM5)

        modelPicker = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
            val selectedModel = pendingImportModel
            pendingImportModel = null

            if (uri == null || selectedModel == null) {
                benchmarkBusy = false
                importStatus = "Model import cancelled."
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
                            importStatus = "Verified and imported ${selectedModel.displayName}."
                            benchmarkStatus = "Both model files are ready. Tap Run benchmark."
                        }
                    } catch (exception: Exception) {
                        runOnUiThread {
                            benchmarkBusy = false
                            importStatus = "Import failed: ${exception.message ?: "unknown error"}"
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
                            "Import the two Q4_K_M GGUF files with Android's file picker. Friday " +
                                "verifies each file's SHA-256, copies it into private app storage, " +
                                "and never downloads models or uses app network access.",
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
                            enabled = !benchmarkBusy && qwenImported && miniCpmImported,
                            modifier = Modifier.fillMaxWidth(),
                            onClick = { startBenchmark() }
                        ) {
                            Text(if (benchmarkBusy) "Benchmark running…" else "Run benchmark (both models)")
                        }

                        Text(importStatus, style = MaterialTheme.typography.bodySmall)
                        Text(benchmarkStatus, style = MaterialTheme.typography.bodyMedium)
                        if (benchmarkReport.isNotBlank()) {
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
                        Text(modelPromptStatus, style = MaterialTheme.typography.bodySmall)
                        if (modelPromptReply.isNotBlank()) {
                            Text(modelPromptReply, style = MaterialTheme.typography.bodyLarge)
                        }
                        Text(
                            "Each one-off prompt loads one model, returns plain text and unloads it. " +
                                "LLM output is never routed to device tools.",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            }
        }
    }

    private fun requestModelImport(model: BenchmarkModel) {
        pendingImportModel = model
        benchmarkBusy = true
        importStatus = "Choose the exact ${model.displayName} GGUF file."
        modelPicker.launch(arrayOf("*/*"))
    }

    private fun startBenchmark() {
        if (benchmarkBusy || !qwenImported || !miniCpmImported) return

        benchmarkBusy = true
        benchmarkReport = ""
        benchmarkStatus = "Starting on-device benchmark…"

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
                        BenchmarkModel.MINICPM5 to modelImporter.modelFile(BenchmarkModel.MINICPM5)
                    ),
                    onProgress = { message ->
                        runOnUiThread { benchmarkStatus = message }
                    }
                )

                val reportFile = File(filesDir, "benchmark/latest-report.txt")
                reportFile.parentFile?.mkdirs()
                reportFile.writeText(report)

                runOnUiThread {
                    benchmarkBusy = false
                    benchmarkStatus = "Benchmark finished. Report saved privately in Friday's app storage."
                    benchmarkReport = report
                }
            } catch (exception: Exception) {
                llamaEngine.unloadModel()
                runOnUiThread {
                    benchmarkBusy = false
                    benchmarkStatus = "Benchmark failed: ${exception.message ?: "unknown error"}"
                }
            }
        }
    }

    private fun runSinglePrompt(model: BenchmarkModel, prompt: String) {
        if (benchmarkBusy || prompt.isBlank()) return

        benchmarkBusy = true
        modelPromptReply = ""
        modelPromptStatus = "Loading ${model.displayName}…"
        worker.execute {
            try {
                val loadError = llamaEngine.loadModel(
                    modelPath = modelImporter.modelFile(model).absolutePath,
                    threads = 4,
                    contextSize = 1024
                )
                if (loadError != null) error(loadError)

                val profile = when (model) {
                    BenchmarkModel.QWEN35 -> FridayModelProfile.QWEN35_08B
                    BenchmarkModel.MINICPM5 -> FridayModelProfile.MINICPM5_1B
                }
                val response = llamaEngine.generate(
                    ModelPromptFormatter.format(profile, prompt),
                    maxNewTokens = 128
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

    override fun onDestroy() {
        worker.shutdown()
        super.onDestroy()
    }
}
