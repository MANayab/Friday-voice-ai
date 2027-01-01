package io.github.manayab.friday

internal class FridayLlamaNative {
    companion object {
        init {
            System.loadLibrary("friday_llama")
        }
    }

    external fun nativeLoadModel(
        modelPath: String,
        threadCount: Int,
        contextSize: Int
    ): String?

    external fun nativeGenerate(prompt: String, maxNewTokens: Int): Array<String>

    external fun nativeUnloadModel()
}

data class NativeGeneration(
    val text: String,
    val timeToFirstTokenMs: Double,
    val generationTokensPerSecond: Double,
    val promptTokens: Int,
    val outputTokens: Int
)

class FridayLlamaEngine {
    private val native = FridayLlamaNative()

    fun loadModel(modelPath: String, threads: Int, contextSize: Int): String? =
        native.nativeLoadModel(modelPath, threads, contextSize)

    fun generate(prompt: String, maxNewTokens: Int): NativeGeneration {
        val values = native.nativeGenerate(prompt, maxNewTokens)
        if (values.isEmpty()) error("Native inference returned no result.")
        if (values[0].startsWith("ERROR:")) error(values[0].removePrefix("ERROR:").trim())
        if (values.size < 5) error("Native inference returned an incomplete result.")

        return NativeGeneration(
            text = values[0],
            timeToFirstTokenMs = values[1].toDoubleOrNull() ?: 0.0,
            generationTokensPerSecond = values[2].toDoubleOrNull() ?: 0.0,
            promptTokens = values[3].toIntOrNull() ?: 0,
            outputTokens = values[4].toIntOrNull() ?: 0
        )
    }

    fun unloadModel() = native.nativeUnloadModel()
}
