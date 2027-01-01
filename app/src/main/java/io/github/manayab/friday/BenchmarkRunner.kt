package io.github.manayab.friday

import android.os.PowerManager
import io.github.manayab.friday.core.llm.FridayModelProfile
import io.github.manayab.friday.core.llm.ModelPromptFormatter
import java.io.File
import java.util.Locale
import kotlin.math.max

class BenchmarkRunner(
    private val engine: FridayLlamaEngine,
    private val sampleProcessPssKb: () -> Long,
    private val sampleThermalStatus: () -> Int
) {
    fun run(
        modelFiles: Map<BenchmarkModel, File>,
        onProgress: (String) -> Unit
    ): String {
        val report = StringBuilder()
        report.appendLine("FRIDAY ON-DEVICE MODEL BENCHMARK")
        report.appendLine("Device: record Redmi Note 14 5G / Android 16 during owner test")
        report.appendLine("Native engine: llama.cpp 9965d267ddb48a24f3031691528c0a02b622bd99")
        report.appendLine("Settings: CPU only, 4 threads, context 1024, greedy sampling, max 64 output tokens")
        report.appendLine("Thinking: disabled for both models")
        report.appendLine("Models are loaded one at a time. No model is downloaded by Friday.")
        report.appendLine()

        val prompts = listOf(
            TestPrompt("English", "In two short sentences, explain why sleep matters."),
            TestPrompt("Hindi", "पानी बचाने के तीन आसान तरीके बताइए।"),
            TestPrompt("Hinglish", "Mujhe subah jaldi uthne ke liye teen practical tips do.")
        )

        for (model in listOf(BenchmarkModel.QWEN35, BenchmarkModel.MINICPM5)) {
            val file = modelFiles[model]
            if (file == null || !file.isFile) {
                report.appendLine("${model.displayName}: NOT RUN — imported model file is missing.")
                report.appendLine()
                continue
            }

            onProgress("Loading ${model.displayName}…")
            val baselinePss = sampleProcessPssKb()
            var peakThermalStatus = sampleThermalStatus()
            val loadStarted = System.nanoTime()
            val loadError = engine.loadModel(
                modelPath = file.absolutePath,
                threads = THREAD_COUNT,
                contextSize = CONTEXT_SIZE
            )
            val loadMs = (System.nanoTime() - loadStarted) / 1_000_000.0

            if (loadError != null) {
                report.appendLine("${model.displayName}: LOAD FAILED — $loadError")
                report.appendLine()
                engine.unloadModel()
                continue
            }

            var sampledPeakPss = max(baselinePss, sampleProcessPssKb())
            peakThermalStatus = max(peakThermalStatus, sampleThermalStatus())
            val profile = when (model) {
                BenchmarkModel.QWEN35 -> FridayModelProfile.QWEN35_08B
                BenchmarkModel.MINICPM5 -> FridayModelProfile.MINICPM5_1B
            }

            try {
                onProgress("Warming up ${model.displayName}…")
                engine.generate(
                    ModelPromptFormatter.format(profile, "Reply with one short greeting."),
                    WARMUP_OUTPUT_TOKENS
                )
                sampledPeakPss = max(sampledPeakPss, sampleProcessPssKb())
                peakThermalStatus = max(peakThermalStatus, sampleThermalStatus())

                val samples = mutableListOf<NativeGeneration>()
                for ((index, prompt) in prompts.withIndex()) {
                    onProgress("${model.displayName}: ${prompt.language} test ${index + 1}/${prompts.size}…")
                    val result = engine.generate(
                        ModelPromptFormatter.format(profile, prompt.text),
                        MAX_OUTPUT_TOKENS
                    )
                    samples += result
                    sampledPeakPss = max(sampledPeakPss, sampleProcessPssKb())
                    peakThermalStatus = max(peakThermalStatus, sampleThermalStatus())
                }

                val averageTtft = samples.map { it.timeToFirstTokenMs }.average()
                val averageTps = samples.map { it.generationTokensPerSecond }.average()
                val totalPromptTokens = samples.sumOf { it.promptTokens }
                val totalOutputTokens = samples.sumOf { it.outputTokens }

                report.appendLine(model.displayName)
                report.appendLine("  Model file: ${file.name}")
                report.appendLine("  Load + context setup: ${format(loadMs)} ms")
                report.appendLine("  Average time to first token: ${format(averageTtft)} ms")
                report.appendLine("  Average generation speed: ${format(averageTps)} tokens/sec")
                report.appendLine("  Prompt tokens across tests: $totalPromptTokens")
                report.appendLine("  Output tokens across tests: $totalOutputTokens")
                report.appendLine("  Baseline process PSS: ${format(baselinePss / 1024.0)} MB")
                report.appendLine("  Sampled peak process PSS: ${format(sampledPeakPss / 1024.0)} MB")
                report.appendLine("  Sampled PSS delta: ${format((sampledPeakPss - baselinePss) / 1024.0)} MB")
                report.appendLine("  Peak sampled Android thermal status: ${thermalLabel(peakThermalStatus)}")
                report.appendLine("  Responses for quality review:")
                samples.forEachIndexed { index, sample ->
                    val preview = sample.text.replace(Regex("\\s+"), " ").trim().take(360)
                    report.appendLine("    ${prompts[index].language}: $preview")
                }
                report.appendLine()
            } catch (exception: Exception) {
                report.appendLine("${model.displayName}: INFERENCE FAILED — ${exception.message ?: "unknown error"}")
                report.appendLine()
            } finally {
                engine.unloadModel()
            }
        }

        report.appendLine("Interpretation:")
        report.appendLine("- TTFT includes prompt tokenization and prompt evaluation.")
        report.appendLine("- Generation tokens/sec excludes the first token's TTFT interval.")
        report.appendLine("- PSS is sampled after load and after each prompt; it is not a continuous peak-memory measurement.")
        report.appendLine("- Thermal status is sampled at load and after prompts; it is not a temperature reading.")
        report.appendLine("- Run the same test more than once after cooling the phone before choosing a model.")
        report.appendLine("- This report is a device measurement, not a CI performance claim.")
        return report.toString()
    }

    private fun thermalLabel(status: Int): String = when (status) {
        PowerManager.THERMAL_STATUS_NONE -> "NONE"
        PowerManager.THERMAL_STATUS_LIGHT -> "LIGHT"
        PowerManager.THERMAL_STATUS_MODERATE -> "MODERATE"
        PowerManager.THERMAL_STATUS_SEVERE -> "SEVERE"
        PowerManager.THERMAL_STATUS_CRITICAL -> "CRITICAL"
        PowerManager.THERMAL_STATUS_EMERGENCY -> "EMERGENCY"
        PowerManager.THERMAL_STATUS_SHUTDOWN -> "SHUTDOWN"
        else -> "UNKNOWN($status)"
    }

    private fun format(value: Double): String = String.format(Locale.US, "%.2f", value)

    private data class TestPrompt(val language: String, val text: String)

    private companion object {
        const val THREAD_COUNT = 4
        const val CONTEXT_SIZE = 1024
        const val WARMUP_OUTPUT_TOKENS = 16
        const val MAX_OUTPUT_TOKENS = 64
    }
}
