package io.github.manayab.friday

internal class FridayLlamaNative {
    companion object {
        init {
            System.loadLibrary("friday_llama")
        }
    }

    external fun nativeLoadModel(modelPath: String, threadCount: Int, contextSize: Int): String?

    external fun nativeGenerate(
        promptUtf8: ByteArray,
        maxNewTokens: Int,
        stopTokenStrings: Array<String>
    ): Array<Any>

    external fun nativeSetCancellation(cancelled: Boolean)

    external fun nativeUnloadModel()
}

data class NativeGeneration(
    val text: String,
    val timeToFirstTokenMs: Double,
    val generationTokensPerSecond: Double,
    val promptTokens: Int,
    val outputTokens: Int,
    val tokenIds: List<Int>
)

class BlankModelReplyException(val tokenIds: List<Int>) : IllegalStateException(
    "Blank model reply; generated token IDs: [${tokenIds.joinToString(", ")}]"
)

class FridayLlamaEngine {
    private val native = FridayLlamaNative()

    fun loadModel(modelPath: String, threads: Int, contextSize: Int): String? =
        native.nativeLoadModel(modelPath, threads, contextSize)

    fun generate(
        prompt: String,
        maxNewTokens: Int,
        stopTokenStrings: Array<String> = emptyArray()
    ): NativeGeneration {
        val values = native.nativeGenerate(
            prompt.toByteArray(Charsets.UTF_8),
            maxNewTokens,
            stopTokenStrings
        )
        if (values.size < 6) error("Native inference returned an incomplete result.")
        val outputBytes = values[0] as? ByteArray
            ?: error("Native inference returned invalid UTF-8 output bytes.")
        val outputText = io.github.manayab.friday.core.llm.Utf8OutputDecoder.decode(outputBytes)
        val tokenIds = (values[5] as? String)
            .orEmpty()
            .split(',')
            .mapNotNull { it.trim().toIntOrNull() }

        if (outputText.startsWith("ERROR:")) {
            val message = outputText.removePrefix("ERROR:").trim()
            if (message == "Generation cancelled.") {
                throw java.util.concurrent.CancellationException(message)
            }
            error(message)
        }
        if (outputText.isBlank()) throw BlankModelReplyException(tokenIds)

        return NativeGeneration(
            text = outputText,
            timeToFirstTokenMs = (values[1] as? String)?.toDoubleOrNull() ?: 0.0,
            generationTokensPerSecond = (values[2] as? String)?.toDoubleOrNull() ?: 0.0,
            promptTokens = (values[3] as? String)?.toIntOrNull() ?: 0,
            outputTokens = (values[4] as? String)?.toIntOrNull() ?: 0,
            tokenIds = tokenIds
        )
    }

    fun cancelGeneration() = native.nativeSetCancellation(true)

    fun resetCancellation() = native.nativeSetCancellation(false)

    fun unloadModel() = native.nativeUnloadModel()
}
