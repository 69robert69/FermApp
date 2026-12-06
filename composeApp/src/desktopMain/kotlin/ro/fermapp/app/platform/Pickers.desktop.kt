package ro.fermapp.app.platform

import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.awt.FileDialog
import java.awt.Frame
import java.io.File
import java.net.URLConnection

/** The Windows open-file dialog, filtered to images when only images are wanted. */
@Composable
actual fun rememberFilePicker(mimeTypes: List<String>, onPicked: (PickedFile) -> Unit): () -> Unit {
    val callback = rememberUpdatedState(onPicked)
    val scope = rememberCoroutineScope()
    val images = mimeTypes.isNotEmpty() && mimeTypes.all { it.startsWith("image/") }
    return {
        val dialog = FileDialog(null as Frame?, if (images) "Choose a photo" else "Choose a file", FileDialog.LOAD)
        if (images) dialog.file = "*.jpg;*.jpeg;*.png;*.webp"
        dialog.isVisible = true
        val name = dialog.file
        val dir = dialog.directory
        if (name != null && dir != null) {
            scope.launch {
                val file = File(dir, name)
                val bytes = withContext(Dispatchers.IO) { file.readBytes() }
                val type = URLConnection.guessContentTypeFromName(file.name) ?: "application/octet-stream"
                callback.value(PickedFile(file.name, type, bytes))
            }
        }
    }
}
