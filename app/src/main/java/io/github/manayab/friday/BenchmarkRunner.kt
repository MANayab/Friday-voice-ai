package io.github.manayab.friday

import android.os.PowerManager
import io.github.manayab.friday.core.llm.FridayModelProfile
import io.github.manayab.friday.core.llm.ModelPromptFormatter
import java.io.File
import java.util.Locale
import java.util.concurrent.CancellationException
import kotlin.math.max

class BenchmarkRunner(
    private val engine: FridayLlamaEngine,
    private val sampleProcessPssKb: () -> Long,
    private val sampleThermalStatus: () -> Int
) {
    fun run(
        modelFiles: Map<BenchmarkModel, File>,
        selectedModel: BenchmarkModel,
        shouldCancel: () -> Boolean,
        onProgress: (String, Int, Int) -> Unit
    ): String {
        val report = StringBuilder()
        val threads = BENCHMARK_THREADS
        val prompts = listOf(
            TestPrompt("English", "In two short sentences, explain why sleep matters."),
            TestPrompt("Hindi", "पानी बचाने के तीन आसान तरीके बताइए।"),
            TestPrompt("Hinglish", "Mujhe subah jaldi uthne ke liye teen practical tips do."),
            TestPrompt("English", "Give two practical ways to reduce phone battery use."),
            TestPrompt("Hindi", "अच्छी आदत बनाने का एक आसान तरीका बताइए।")
        )
        val totalSteps = 2 + MEASURED_RUNS
        var completedSteps = 0
        fun progress(message: String) = onProgress(message, completedSteps, totalSteps)
        fun stepDone(message: String) {
            completedSteps++
            onProgress(message, completedSteps, totalSteps)
        }

        report.appendLine("FRIDAY ON-DEVICE MODEL BENCHMARK")
        report.appendLine("Native engine: llama.cpp 9965d267ddb48a24f3031691528c0a02b622bd99")
        report.appendLine("CPU-only arm64-v8a; context 1024; greedy sampling; max 64 output tokens")
        report.appendLine("Selected model only: ${selectedModel.displayName}")
        report.appendLine("CPU threads: $threads. One warm-up + $MEASURED_RUNS measured runs.")
        report.appendLine("Thinking: disabled. Models are loaded one at a time.")
        report.appendLine()

        if (shouldCancel()) {
            report.appendLine("BENCHMARK CANCELLED BEFORE START")
            return report.toString()
        }

        val file = modelFiles[selectedModel]
        if (file == null || !file.isFile) {
            report.appendLine("${selectedModel.displayName}: NOT RUN — imported model file is missing.")
            report.appendLine("BENCHMARK FAILED")
            return report.toString()
        }

        val profile = when (selectedModel) {
            BenchmarkModel.QWEN35 -> FridayModelProfile.QWEN35_08B
            BenchmarkModel.MINICPM5 -> FridayModelProfile.MINICPM5_1B
            BenchmarkModel.QWEN35_2B -> FridayModelProfile.QWEN35_2B
        }

        progress("Loading ${selectedModel.displayName} with $threads threads…")
        val baselinePss = sampleProcessPssKb()
        var peakPss = baselinePss
        var peakThermal = sampleThermalStatus()
        val loadStarted = System.nanoTime()
        val loadError = engine.loadModel(file.absolutePath, threads, CONTEXT_SIZE)
        val loadMs = (System.nanoTime() - loadStarted) / 1_000_000.0
        stepDone("Loaded ${selectedModel.displayName} ($threads threads)")
        if (loadError != null) {
            report.appendLine("${selectedModel.displayName} ($threads threads): LOAD FAILED — $loadError")
            report.appendLine("BENCHMARK FAILED")
            engine.unloadModel()
            return report.toString()
        }

        val samples = mutableListOf<MeasuredSample>()
        var failedRuns = 0
        var warmupCompleted = false
        var cancelled = false
        try {
            if (shouldCancel()) throw CancellationException("Cancelled by owner.")
            progress("Warming up ${selectedModel.displayName} · $threads threads…")
            engine.generate(
                ModelPromptFormatter.format(profile, "Reply with one short greeting."),
                WARMUP_OUTPUT_TOKENS,
                profile.stopTokens.toTypedArray()
            )
            peakPss = max(peakPss, sampleProcessPssKb())
            peakThermal = max(peakThermal, sampleThermalStatus())
            stepDone("Warm-up complete · ${selectedModel.displayName} · $threads threads")
            warmupCompleted = true

            for (runIndex in 0 until MEASURED_RUNS) {
                if (shouldCancel()) throw CancellationException("Cancelled by owner.")
                val prompt = prompts[runIndex]
                progress("${selectedModel.displayName} · $threads threads · measured run ${runIndex + 1}/$MEASURED_RUNS (${prompt.language})…")
                try {
                    val result = engine.generate(
                        ModelPromptFormatter.format(profile, prompt.text),
                        MAX_OUTPUT_TOKENS,
                        profile.stopTokens.toTypedArray()
                    )
                    samples += MeasuredSample(prompt.language, result)
                    peakPss = max(peakPss, sampleProcessPssKb())
                    peakThermal = max(peakThermal, sampleThermalStatus())
                    stepDone("${selectedModel.displayName} · $threads threads · run ${runIndex + 1}/$MEASURED_RUNS complete")
                } catch (exception: CancellationException) {
                    throw exception
                } catch (exception: Exception) {
                    failedRuns++
                    report.appendLine("  Run ${runIndex + 1} · ${prompt.language}: FAILED — ${exception.message ?: "unknown inference error"}")
                    stepDone("${selectedModel.displayName} · $threads threads · run ${runIndex + 1}/$MEASURED_RUNS failed")
                }
            }
        } catch (exception: CancellationException) {
            cancelled = true
            report.appendLine("${selectedModel.displayName} ($threads threads): CANCELLED.")
        } catch (exception: Exception) {
            val phase = if (warmupCompleted) "INFERENCE FAILED" else "WARM-UP FAILED"
            report.appendLine("${selectedModel.displayName} ($threads threads): $phase — ${exception.message ?: "unknown error"}")
        } finally {
            engine.unloadModel()
        }

        report.appendLine("${selectedModel.displayName} · $threads threads")
        report.appendLine("  Load + context setup: ${format(loadMs)} ms")
        if (samples.isNotEmpty()) {
            report.appendLine("  Successful measured runs: ${samples.size}/$MEASURED_RUNS")
            report.appendLine("  Failed measured runs: $failedRuns/$MEASURED_RUNS")
            report.appendLine("  Median TTFT: ${format(median(samples.map { it.result.timeToFirstTokenMs }))} ms")
            report.appendLine("  Median generation speed: ${format(median(samples.map { it.result.generationTokensPerSecond }))} tokens/sec")
            report.appendLine("  TTFT samples ms: ${samples.joinToString { format(it.result.timeToFirstTokenMs) }}")
            report.appendLine("  Generation samples tokens/sec: ${samples.joinToString { format(it.result.generationTokensPerSecond) }}")
            report.appendLine("  Prompt/output tokens: ${samples.sumOf { it.result.promptTokens }}/${samples.sumOf { it.result.outputTokens }}")
            report.appendLine("  Responses for quality review:")
            samples.forEachIndexed { index, sample ->
                val preview = sample.result.text.replace(Regex("\\s+"), " ").trim().take(360)
                report.appendLine("    Success ${index + 1} · ${sample.language}: $preview")
                report.appendLine("      Sampled token IDs: ${sample.result.tokenIds.joinToString(", ")}")
            }
        } else if (failedRuns > 0) {
            report.appendLine("  Measured runs: FAILED (0/$MEASURED_RUNS successful; $failedRuns failed)")
            report.appendLine("  No TTFT or tokens/sec median is reported for blank/failed replies.")
        } else if (!warmupCompleted) {
            report.appendLine("  Measured runs: NOT RUN — warm-up did not complete.")
        }
        report.appendLine("  Baseline process PSS: ${format(baselinePss / 1024.0)} MB")
        report.appendLine("  Sampled peak process PSS: ${format(peakPss / 1024.0)} MB")
        report.appendLine("  Sampled PSS delta: ${format((peakPss - baselinePss) / 1024.0)} MB")
        report.appendLine("  Peak sampled Android thermal status: ${thermalLabel(peakThermal)}")
        report.appendLine()

        report.appendLine(
            when {
                cancelled -> "BENCHMARK CANCELLED BY OWNER"
                !warmupCompleted -> "BENCHMARK FAILED"
                failedRuns > 0 && samples.isEmpty() -> "BENCHMARK FAILED — all measured replies failed"
                failedRuns > 0 -> "BENCHMARK COMPLETE WITH FAILED RUNS"
                else -> "BENCHMARK COMPLETE"
            }
        )
        report.appendLine("Interpretation:")
        report.appendLine("- Only the owner-selected model is benchmarked, at exactly 2 CPU threads.")
        report.appendLine("- One warm-up precedes five measured prompts; warm-up is excluded from medians.")
        report.appendLine("- Blank replies are failures and include sampled token IDs; they are excluded from speed statistics.")
        report.appendLine("- TTFT includes prompt tokenization and prompt evaluation.")
        report.appendLine("- Generation tokens/sec excludes the first-token TTFT interval.")
        report.appendLine("- PSS and thermal status are sampled, not continuous peak/temperature measurements.")
        report.appendLine("- These are device measurements, not CI performance claims.")
        return report.toString()
    }

    private fun median(values: List<Double>): Double {
        if (values.isEmpty()) return 0.0
        val sorted = values.sorted()
        val middle = sorted.size / 2
        return if (sorted.size % 2 == 1) sorted[middle]
        else (sorted[middle - 1] + sorted[middle]) / 2.0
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
    private data class MeasuredSample(val language: String, val result: NativeGeneration)

    private companion object {
        const val CONTEXT_SIZE = 1024
        const val WARMUP_OUTPUT_TOKENS = 16
        const val MAX_OUTPUT_TOKENS = 64
        const val MEASURED_RUNS = 5
        const val BENCHMARK_THREADS = 2
    }
}
