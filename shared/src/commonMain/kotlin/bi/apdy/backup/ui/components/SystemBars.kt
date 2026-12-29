package bi.apdy.backup.ui.components

import androidx.compose.runtime.Composable

/** Uses light status-bar icons when [darkBackground] is true, dark icons otherwise. */
@Composable
expect fun SystemBarIcons(darkBackground: Boolean)
