package bi.apdy.backup.update

import androidx.compose.runtime.Composable

/** iOS apps update through the App Store or TestFlight, not from an APK. */
@Composable
actual fun rememberAppInstaller(): AppInstaller? = null
