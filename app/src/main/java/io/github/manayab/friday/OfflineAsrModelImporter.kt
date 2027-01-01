package io.github.manayab.friday

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import io.github.manayab.friday.core.speech.SpeechRecognitionModel
import java.io.File
import java.io.FileOutputStream

class OfflineAsrModelImporter(private val context: Context) {
    private val requiredNames = setOf(
        "encoder.int8.onnx",
        "decoder.int8.onnx",
        "tokens.txt"
    )

    fun isImported(model: SpeechRecognitionModel): Boolean {
        val directory = modelDirectory(model)
        return requiredNames.all { name ->
            File(directory, name).let { it.isFile && it.length() > 0L }
        }
    }

    fun importFiles(model: SpeechRecognitionModel, uris: List<Uri>) {
        require(uris.size == requiredNames.size) {
            "Select exactly three files: encoder.int8.onnx, decoder.int8.onnx and tokens.txt."
        }

        val selectedByName = uris.associateBy(::displayName)
        require(selectedByName.keys == requiredNames) {
            "The selected files must be exactly encoder.int8.onnx, decoder.int8.onnx and tokens.txt."
        }

        val parent = File(context.filesDir, "offline-asr")
        check(parent.exists() || parent.mkdirs()) { "Could not create private model storage." }

        val destination = File(parent, model.directoryName)
        val staging = File(parent, "${model.directoryName}.importing")
        val backup = File(parent, "${model.directoryName}.backup")
        staging.deleteRecursively()
        backup.deleteRecursively()
        check(staging.mkdirs()) { "Could not create temporary import folder." }

        try {
            requiredNames.forEach { name ->
                val uri = selectedByName.getValue(name)
                val target = File(staging, name)
                val input = context.contentResolver.openInputStream(uri)
                    ?: error("Could not read selected file: $name")
                input.use { source ->
                    FileOutputStream(target).use { output ->
                        source.copyTo(output, DEFAULT_BUFFER_SIZE)
                        output.fd.sync()
                    }
                }
                check(target.isFile && target.length() > 0L) {
                    "Selected file is empty: $name"
                }
            }

            if (destination.exists()) {
                check(destination.renameTo(backup)) {
                    "Could not preserve the previous imported model."
                }
            }
            if (!staging.renameTo(destination)) {
                backup.renameTo(destination)
                error("Could not finalize the imported model.")
            }
            backup.deleteRecursively()
        } catch (exception: Exception) {
            staging.deleteRecursively()
            if (!destination.exists() && backup.exists()) {
                backup.renameTo(destination)
            }
            throw exception
        }
    }

    fun modelDirectory(model: SpeechRecognitionModel): File =
        File(File(context.filesDir, "offline-asr"), model.directoryName)

    private fun displayName(uri: Uri): String {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)
            .use { cursor ->
                require(cursor != null && cursor.moveToFirst()) {
                    "Could not read the selected file name."
                }
                val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                require(index >= 0) { "The selected provider did not report a file name." }
                return cursor.getString(index)
            }
    }
}
