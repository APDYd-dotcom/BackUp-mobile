package bi.apdy.backup.ui.components

import androidx.compose.runtime.Composable

actual val imagePickerSupported: Boolean = false

@Composable
actual fun rememberImagePicker(onPicked: (String?) -> Unit, onError: (String) -> Unit): () -> Unit =
    { onError("Uploading the payment photo is not available on iOS yet. Use the web app to send it.") }
