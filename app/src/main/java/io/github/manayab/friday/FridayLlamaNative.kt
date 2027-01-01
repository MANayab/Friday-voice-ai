package io.github.manayab.friday

internal class FridayLlamaNative {
    companion object {
        init {
            System.loadLibrary("friday_llama")
        }
    }

    external fun nativeLoadModel(modelPath: String, threadCount: Int, contextSize: Int): String?

    external fun nativeGenerate(promptUtf8: ByteArray, maxNewTokens: Int): Array<Any>

    external fun nativeSetCancellation(cancelled: Boolean)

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
        val values = native.nativeGenerate(prompt.toByteArray(Charsets.UTF_8), maxNewTokens)
        if (values.size < 5) error("Native inference returned an incomplete result.")
        val outputBytes = values[0] as? ByteArray
            ?: error("Native inference returned invalid UTF-8 output bytes.")
        val outputText = io.github.manayab.friday.core.llm.Utf8OutputDecoder.decode(outputBytes)
        if (outputText.startsWith("ERROR:")) {
            val message = outputText.removePrefix("ERROR:").trim()
            if (message == "Generation cancelled.") {
                throw java.util.concurrent.CancellationException(message)
            }
            error(message)
        }

        return NativeGeneration(
            text = outputText,
            timeToFirstTokenMs = (values[1] as? String)?.toDoubleOrNull() ?: 0.0,
            generationTokensPerSecond = (values[2] as? String)?.toDoubleOrNull() ?: 0.0,
            promptTokens = (values[3] as? String)?.toIntOrNull() ?: 0,
            outputTokens = (values[4] as? String)?.toIntOrNull() ?: 0
        )
    }

    fun cancelGeneration() = native.nativeSetCancellation(true)

    fun resetCancellation() = native.nativeSetCancellation(false)

    fun unloadModel() = native.nativeUnloadModel()
}
