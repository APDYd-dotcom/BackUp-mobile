package bi.apdy.backup.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf

/** True while the animated splash covers the app, so the status bar stays light-on-dark. */
val LocalSplashVisible = compositionLocalOf { false }

/** Uses light status-bar icons when [darkBackground] is true (or the splash is showing), dark icons otherwise. */
@Composable
fun SystemBarIcons(darkBackground: Boolean) {
    PlatformSystemBarIcons(darkBackground || LocalSplashVisible.current)
}

@Composable
internal expect fun PlatformSystemBarIcons(darkBackground: Boolean)
