package bi.apdy.backup.ui.components

import androidx.compose.runtime.Composable

/**
 * Returns a function that opens the system photo picker. The chosen photo is resized to at most
 * 1600 px, re-encoded as JPEG under about 3 MB, and delivered as a `data:image/jpeg;base64,...` URL.
 * [onPicked] receives null when nothing was chosen; [onError] a friendly message when it can't be read.
 */
@Composable
expect fun rememberImagePicker(onPicked: (String?) -> Unit, onError: (String) -> Unit): () -> Unit

/** False where the photo picker is not available yet. */
expect val imagePickerSupported: Boolean
