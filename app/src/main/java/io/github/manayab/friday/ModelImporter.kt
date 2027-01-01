package io.github.manayab.friday

import android.content.Context
import android.net.Uri
import android.os.StatFs
import android.provider.OpenableColumns
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.security.MessageDigest
import java.util.Locale

enum class BenchmarkModel(
    val displayName: String,
    val fileName: String,
    val expectedSha256: String
) {
    QWEN35(
        displayName = "Qwen3.5-0.8B Q4_K_M",
        fileName = "qwen3.5-0.8b-q4_k_m.gguf",
        expectedSha256 = "f5b14da98939b60bbe1019a964eba656407e1e0b64f1fe3003ff6d650e93bfec"
    ),
    MINICPM5(
        displayName = "MiniCPM5-1B Q4_K_M",
        fileName = "minicpm5-1b-q4_k_m.gguf",
        expectedSha256 = "81b64d05a23b17b34c475f42b3e72fbde62d4b92cc34541f7a8031d0752deafa"
    )
}

class ModelImporter(context: Context) {
    private val appContext = context.applicationContext
    private val modelDirectory = File(appContext.filesDir, "models")

    fun modelFile(model: BenchmarkModel): File = File(modelDirectory, model.fileName)

    fun isImported(model: BenchmarkModel): Boolean = modelFile(model).isFile

    @Throws(IOException::class)
    fun importModel(
        uri: Uri,
        model: BenchmarkModel,
        onProgress: (Int) -> Unit
    ): File {
        if (!modelDirectory.exists() && !modelDirectory.mkdirs()) {
            throw IOException("Could not create Friday's private model folder.")
        }

        val expectedSize = querySize(uri)
        if (expectedSize > 0L) {
            val available = StatFs(modelDirectory.absolutePath).availableBytes
            if (available < expectedSize + MINIMUM_FREE_SPACE_BYTES) {
                throw IOException("Not enough free internal storage to import this model safely.")
            }
        }

        val destination = modelFile(model)
        val temporary = File(modelDirectory, "${model.fileName}.partial")
        val digest = MessageDigest.getInstance("SHA-256")
        var copied = 0L
        var lastProgressBytes = 0L

        try {
            val input = appContext.contentResolver.openInputStream(uri)
                ?: throw IOException("Android could not open the selected file.")

            input.use { source ->
                FileOutputStream(temporary).use { output ->
                    val buffer = ByteArray(COPY_BUFFER_BYTES)
                    while (true) {
                        val count = source.read(buffer)
                        if (count < 0) break
                        if (count == 0) continue
                        digest.update(buffer, 0, count)
                        output.write(buffer, 0, count)
                        copied += count

                        if (expectedSize > 0L && copied - lastProgressBytes >= PROGRESS_STEP_BYTES) {
                            onProgress(((copied * 100L) / expectedSize).toInt().coerceIn(0, 99))
                            lastProgressBytes = copied
                        }
                    }
                    output.fd.sync()
                }
            }

            if (!hasGgufMagic(temporary)) {
                throw IOException("The selected file is not a valid GGUF file.")
            }

            val actualHash = digest.digest().joinToString("") {
                "%02x".format(Locale.US, it.toInt() and 0xff)
            }
            if (!actualHash.equals(model.expectedSha256, ignoreCase = true)) {
                throw IOException(
                    "File verification failed. Select the exact published ${model.displayName} GGUF."
                )
            }

            if (destination.exists() && !destination.delete()) {
                throw IOException("Could not replace the previous private model copy.")
            }
            if (!temporary.renameTo(destination)) {
                throw IOException("Could not finish importing the verified model.")
            }

            onProgress(100)
            return destination
        } catch (exception: Exception) {
            temporary.delete()
            if (exception is IOException) throw exception
            throw IOException("Model import failed: ${exception.message ?: "unknown error"}", exception)
        }
    }

    private fun querySize(uri: Uri): Long {
        return appContext.contentResolver.query(
            uri,
            arrayOf(OpenableColumns.SIZE),
            null,
            null,
            null
        )?.use { cursor ->
            if (cursor.moveToFirst()) {
                val index = cursor.getColumnIndex(OpenableColumns.SIZE)
                if (index >= 0 && !cursor.isNull(index)) cursor.getLong(index) else -1L
            } else {
                -1L
            }
        } ?: -1L
    }

    private fun hasGgufMagic(file: File): Boolean {
        return file.inputStream().use { input ->
            val header = ByteArray(4)
            var offset = 0
            while (offset < header.size) {
                val count = input.read(header, offset, header.size - offset)
                if (count < 0) return false
                offset += count
            }
            header.contentEquals(byteArrayOf(0x47, 0x47, 0x55, 0x46))
        }
    }

    private companion object {
        const val COPY_BUFFER_BYTES = 1024 * 1024
        const val PROGRESS_STEP_BYTES = 4L * 1024L * 1024L
        const val MINIMUM_FREE_SPACE_BYTES = 32L * 1024L * 1024L
    }
}
