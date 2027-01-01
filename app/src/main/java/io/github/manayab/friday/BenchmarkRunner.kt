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
        shouldCancel: () -> Boolean,
        onProgress: (String, Int, Int) -> Unit
    ): String {
        val report = StringBuilder()
        val threadCounts = listOf(2, 4, 6)
        val prompts = listOf(
            TestPrompt("English", "In two short sentences, explain why sleep matters."),
            TestPrompt("Hindi", "पानी बचाने के तीन आसान तरीके बताइए।"),
            TestPrompt("Hinglish", "Mujhe subah jaldi uthne ke liye teen practical tips do."),
            TestPrompt("English", "Give two practical ways to reduce phone battery use."),
            TestPrompt("Hindi", "अच्छी आदत बनाने का एक आसान तरीका बताइए।")
        )
        val totalSteps = threadCounts.size * 2 * (2 + MEASURED_RUNS)
        var completedSteps = 0
        fun progress(message: String) = onProgress(message, completedSteps, totalSteps)
        fun stepDone(message: String) {
            completedSteps++
            onProgress(message, completedSteps, totalSteps)
        }

        report.appendLine("FRIDAY ON-DEVICE MODEL BENCHMARK")
        report.appendLine("Native engine: llama.cpp 9965d267ddb48a24f3031691528c0a02b622bd99")
        report.appendLine("CPU-only arm64-v8a; context 1024; greedy sampling; max 64 output tokens")
        report.appendLine("Thread counts: 2, 4, 6. Each model/thread setting: 1 warm-up + 5 measured runs.")
        report.appendLine("Model order alternates by thread setting to reduce first-run/order bias.")
        report.appendLine("Thinking: disabled for both models. Models are loaded one at a time.")
        report.appendLine()

        val profiles = mapOf(
            BenchmarkModel.QWEN35 to FridayModelProfile.QWEN35_08B,
            BenchmarkModel.MINICPM5 to FridayModelProfile.MINICPM5_1B
        )
        var cancelled = false

        threadLoop@ for ((threadIndex, threads) in threadCounts.withIndex()) {
            if (shouldCancel()) {
                cancelled = true
                break
            }
            val order = if (threadIndex % 2 == 0) {
                listOf(BenchmarkModel.QWEN35, BenchmarkModel.MINICPM5)
            } else {
                listOf(BenchmarkModel.MINICPM5, BenchmarkModel.QWEN35)
            }
            report.appendLine("========== $threads THREADS · ${order.first().displayName} FIRST ==========")

            for (model in order) {
                if (shouldCancel()) {
                    cancelled = true
                    break@threadLoop
                }
                val file = modelFiles[model]
                if (file == null || !file.isFile) {
                    report.appendLine("${model.displayName}: NOT RUN — imported model file is missing.")
                    report.appendLine()
                    completedSteps += 2 + MEASURED_RUNS
                    onProgress("Skipping missing ${model.displayName}", completedSteps, totalSteps)
                    continue
                }

                progress("Loading ${model.displayName} with $threads threads…")
                val baselinePss = sampleProcessPssKb()
                var peakPss = baselinePss
                var peakThermal = sampleThermalStatus()
                val loadStarted = System.nanoTime()
                val loadError = engine.loadModel(file.absolutePath, threads, CONTEXT_SIZE)
                val loadMs = (System.nanoTime() - loadStarted) / 1_000_000.0
                stepDone("Loaded ${model.displayName} ($threads threads)")
                if (loadError != null) {
                    report.appendLine("${model.displayName} ($threads threads): LOAD FAILED — $loadError")
                    report.appendLine()
                    engine.unloadModel()
                    if (shouldCancel()) {
                        cancelled = true
                        break@threadLoop
                    }
                    completedSteps += 1 + MEASURED_RUNS
                    continue
                }

                val samples = mutableListOf<MeasuredSample>()
                var warmupCompleted = false
                try {
                    if (shouldCancel()) throw CancellationException("Cancelled by owner.")
                    progress("Warming up ${model.displayName} · $threads threads…")
                    engine.generate(
                        ModelPromptFormatter.format(profiles.getValue(model), "Reply with one short greeting."),
                        WARMUP_OUTPUT_TOKENS
                    )
                    peakPss = max(peakPss, sampleProcessPssKb())
                    peakThermal = max(peakThermal, sampleThermalStatus())
                    stepDone("Warm-up complete · ${model.displayName} · $threads threads")
                    warmupCompleted = true

                    for (runIndex in 0 until MEASURED_RUNS) {
                        if (shouldCancel()) throw CancellationException("Cancelled by owner.")
                        val prompt = prompts[runIndex]
                        progress("${model.displayName} · $threads threads · measured run ${runIndex + 1}/$MEASURED_RUNS (${prompt.language})…")
                        val result = engine.generate(
                            ModelPromptFormatter.format(profiles.getValue(model), prompt.text),
                            MAX_OUTPUT_TOKENS
                        )
                        samples += MeasuredSample(prompt.language, result)
                        peakPss = max(peakPss, sampleProcessPssKb())
                        peakThermal = max(peakThermal, sampleThermalStatus())
                        stepDone("${model.displayName} · $threads threads · run ${runIndex + 1}/$MEASURED_RUNS complete")
                    }

                    report.appendLine("${model.displayName} · $threads threads")
                    report.appendLine("  Load + context setup (one measurement): ${format(loadMs)} ms")
                    report.appendLine("  Median TTFT (5 runs): ${format(median(samples.map { it.result.timeToFirstTokenMs }))} ms")
                    report.appendLine("  Median generation speed (5 runs): ${format(median(samples.map { it.result.generationTokensPerSecond }))} tokens/sec")
                    report.appendLine("  TTFT samples ms: ${samples.joinToString { format(it.result.timeToFirstTokenMs) }}")
                    report.appendLine("  Generation samples tokens/sec: ${samples.joinToString { format(it.result.generationTokensPerSecond) }}")
                    report.appendLine("  Prompt/output tokens: ${samples.sumOf { it.result.promptTokens }}/${samples.sumOf { it.result.outputTokens }}")
                    report.appendLine("  Baseline process PSS: ${format(baselinePss / 1024.0)} MB")
                    report.appendLine("  Sampled peak process PSS: ${format(peakPss / 1024.0)} MB")
                    report.appendLine("  Sampled PSS delta: ${format((peakPss - baselinePss) / 1024.0)} MB")
                    report.appendLine("  Peak sampled Android thermal status: ${thermalLabel(peakThermal)}")
                    report.appendLine("  Responses for quality review:")
                    samples.forEachIndexed { index, sample ->
                        val preview = sample.result.text.replace(Regex("\\s+"), " ").trim().take(360)
                        report.appendLine("    Run ${index + 1} · ${sample.language}: $preview")
                    }
                    report.appendLine()
                } catch (exception: CancellationException) {
                    cancelled = true
                    report.appendLine("${model.displayName} ($threads threads): CANCELLED.")
                    report.appendLine()
                    break@threadLoop
                } catch (exception: Exception) {
                    report.appendLine("${model.displayName} ($threads threads): INFERENCE FAILED — ${exception.message ?: "unknown error"}")
                    report.appendLine()
                    completedSteps += (if (warmupCompleted) 0 else 1) + (MEASURED_RUNS - samples.size)
                    onProgress("Inference failed for ${model.displayName}", completedSteps, totalSteps)
                } finally {
                    engine.unloadModel()
                }
            }
        }

        report.appendLine(if (cancelled || shouldCancel()) "BENCHMARK CANCELLED BY OWNER" else "BENCHMARK COMPLETE")
        report.appendLine("Interpretation:")
        report.appendLine("- Medians are calculated from five measured generation runs after one warm-up per model/thread setting.")
        report.appendLine("- TTFT includes prompt tokenization and prompt evaluation.")
        report.appendLine("- Generation tokens/sec excludes the first-token TTFT interval.")
        report.appendLine("- PSS and thermal status are sampled, not continuous peak/temperature measurements.")
        report.appendLine("- Model-first order alternates Qwen, MiniCPM5, Qwen across the 2/4/6-thread groups.")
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
    }
}
