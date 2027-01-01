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
    val expectedSha256: String,
    val filePageSizeLabel: String
) {
    QWEN35(
        displayName = "Qwen3.5-0.8B Q4_K_M",
        fileName = "qwen3.5-0.8b-q4_k_m.gguf",
        expectedSha256 = "f5b14da98939b60bbe1019a964eba656407e1e0b64f1fe3003ff6d650e93bfec",
        filePageSizeLabel = "528 MB shown on Hugging Face file page; exact bytes not exposed"
    ),
    MINICPM5(
        displayName = "MiniCPM5-1B Q4_K_M",
        fileName = "minicpm5-1b-q4_k_m.gguf",
        expectedSha256 = "81b64d05a23b17b34c475f42b3e72fbde62d4b92cc34541f7a8031d0752deafa",
        filePageSizeLabel = "688 MB shown on OpenBMB Hugging Face file page; exact bytes not exposed"
    ),
    QWEN35_2B(
        displayName = "Qwen3.5-2B Q4_K_M",
        fileName = "Qwen3.5-2B-Q4_K_M.gguf",
        expectedSha256 = "aaf42c8b7c3cab2bf3d69c355048d4a0ee9973d48f16c731c0520ee914699223",
        filePageSizeLabel = "1.28 GB shown on Unsloth Hugging Face file page; exact bytes not exposed"
    )
}

class FileVerificationException(val diagnosticReport: String) : IOException(
    "File verification failed. Details are available below and can be copied."
)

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

        val sourceMetadata = queryMetadata(uri)
        val expectedSize = sourceMetadata.sizeBytes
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

            val actualHash = digest.digest().joinToString("") {
                "%02x".format(Locale.US, it.toInt() and 0xff)
            }

            if (!hasGgufMagic(temporary)) {
                throw IOException(
                    "Selected file is not GGUF.\n" +
                        "Selected filename: ${sourceMetadata.displayName}\n" +
                        "Actual size: ${copied} bytes\n" +
                        "Expected size: ${model.filePageSizeLabel}\n" +
                        "Actual SHA-256: $actualHash\n" +
                        "Expected SHA-256: ${model.expectedSha256}"
                )
            }

            if (!actualHash.equals(model.expectedSha256, ignoreCase = true)) {
                val report = buildString {
                    appendLine("FRIDAY MODEL FILE VERIFICATION FAILED")
                    appendLine("Model: ${model.displayName}")
                    appendLine("Selected filename: ${sourceMetadata.displayName}")
                    appendLine("Actual size: ${copied} bytes")
                    appendLine("Picker-reported size: ${if (expectedSize >= 0L) "$expectedSize bytes" else "unavailable"}")
                    appendLine("Expected file-page size: ${model.filePageSizeLabel}")
                    appendLine("Actual SHA-256: $actualHash")
                    appendLine("Expected SHA-256: ${model.expectedSha256}")
                    appendLine("Verification remains mandatory. This file was not imported.")
                }.trim()
                throw FileVerificationException(report)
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

    private data class SourceMetadata(val displayName: String, val sizeBytes: Long)

    private fun queryMetadata(uri: Uri): SourceMetadata {
        return appContext.contentResolver.query(
            uri,
            arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
            null,
            null,
            null
        )?.use { cursor ->
            if (!cursor.moveToFirst()) return@use SourceMetadata(uri.lastPathSegment ?: "unknown", -1L)
            val nameIndex = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
            val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
            val name = if (nameIndex >= 0 && !cursor.isNull(nameIndex)) {
                cursor.getString(nameIndex)
            } else {
                uri.lastPathSegment ?: "unknown"
            }
            val size = if (sizeIndex >= 0 && !cursor.isNull(sizeIndex)) cursor.getLong(sizeIndex) else -1L
            SourceMetadata(name, size)
        } ?: SourceMetadata(uri.lastPathSegment ?: "unknown", -1L)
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
