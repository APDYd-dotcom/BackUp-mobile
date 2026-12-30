package bi.apdy.backup.update

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import bi.apdy.backup.data.remote.VaultApiClient
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import kotlinx.serialization.Serializable
import kotlin.time.Duration.Companion.minutes
import kotlin.time.TimeSource

/** The latest build the mobile CI published (`/vault/downloads/version.json`). */
@Serializable
data class AppRelease(
    val versionName: String,
    val versionCode: Int,
    val file: String,
    val size: Long = 0,
    val sha256: String = ""
)

/** Final answer from the system installer. */
enum class InstallResult { Installed, Cancelled, Failed }

/** Downloads an APK and hands it to the system installer, which asks the user to confirm. */
interface AppInstaller {
    /** versionCode of the running app. */
    val installedVersionCode: Int

    /** Whether Android already lets this app install updates ("Allow from this source"). */
    fun canInstallUpdates(): Boolean

    /**
     * Downloads [url], checks it against [release]'s SHA-256, then opens the system install
     * prompt. Suspends until the user installed or cancelled. [onProgress] gets 0..1.
     */
    suspend fun install(url: String, release: AppRelease, onProgress: (Float) -> Unit): InstallResult
}

/** The platform installer, or null where in-app updates are not possible (iOS, debug builds). */
@Composable
expect fun rememberAppInstaller(): AppInstaller?

sealed interface UpdateState {
    data object None : UpdateState
    data class Available(val release: AppRelease) : UpdateState
    data class Downloading(val release: AppRelease, val progress: Float) : UpdateState
    data class Installing(val release: AppRelease) : UpdateState
    data class Failed(val release: AppRelease, val message: String) : UpdateState
}

/**
 * Checks for a newer build when the app starts and whenever it comes back to the screen (at most
 * every 10 minutes: phones keep apps in memory, so "opening" Vault often doesn't restart it),
 * and drives the update dialog.
 */
class AppUpdateController(private val apiClient: VaultApiClient, private val installer: AppInstaller) {
    var state: UpdateState by mutableStateOf(UpdateState.None)
        private set

    /**
     * True after Android cancelled an attempt to ask for "Allow from this source". When the user
     * comes back with it turned on, [onResume] continues the update without a second tap.
     */
    private var resumeAfterPermission = false

    private var lastCheck: TimeSource.Monotonic.ValueTimeMark? = null

    /** versionCode the user put off with "Later"; not offered again until a newer one appears. */
    private var dismissedVersion = 0

    private val downloadsUrl = apiClient.baseUrl.removeSuffix("/").removeSuffix("/api") + "/downloads/"

    suspend fun check() {
        val release = runCatching {
            val text = apiClient.client.get(downloadsUrl + "version.json").bodyAsText()
            apiClient.json.decodeFromString(AppRelease.serializer(), text)
        }.getOrNull() ?: return // Offline or nothing published: say nothing, try again later.
        lastCheck = TimeSource.Monotonic.markNow()
        if (state != UpdateState.None) return // A download or prompt is already under way.
        if (release.versionCode > installer.installedVersionCode &&
            release.versionCode > dismissedVersion &&
            release.file.endsWith(".apk")
        ) {
            state = UpdateState.Available(release)
        }
    }

    suspend fun update() {
        val release = when (val s = state) {
            is UpdateState.Available -> s.release
            is UpdateState.Failed -> s.release
            else -> return
        }
        val allowedBefore = installer.canInstallUpdates()
        resumeAfterPermission = false
        state = UpdateState.Downloading(release, 0f)
        val result = runCatching {
            installer.install(downloadsUrl + release.file, release) { progress ->
                state = if (progress >= 1f) UpdateState.Installing(release) else UpdateState.Downloading(release, progress)
            }
        }
        state = when (result.getOrNull()) {
            InstallResult.Installed -> UpdateState.None
            InstallResult.Cancelled -> {
                resumeAfterPermission = !allowedBefore
                UpdateState.Available(release)
            }
            InstallResult.Failed, null -> UpdateState.Failed(
                release,
                result.exceptionOrNull()?.message?.takeIf { it.isNotBlank() }
                    ?: "The update could not be installed. Check your connection and try again."
            )
        }
    }

    /** Called when the app is back in front, e.g. after the "Install unknown apps" settings page. */
    suspend fun onResume() {
        if (resumeAfterPermission && state is UpdateState.Available && installer.canInstallUpdates()) {
            resumeAfterPermission = false
            update()
            return
        }
        val last = lastCheck
        if (state == UpdateState.None && (last == null || last.elapsedNow() >= 10.minutes)) check()
    }

    fun later() {
        resumeAfterPermission = false
        (state as? UpdateState.Available)?.let { dismissedVersion = it.release.versionCode }
        (state as? UpdateState.Failed)?.let { dismissedVersion = it.release.versionCode }
        state = UpdateState.None
    }
}
