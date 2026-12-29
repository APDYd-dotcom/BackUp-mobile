package bi.apdy.backup.update

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import bi.apdy.backup.data.remote.VaultApiClient
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import kotlinx.serialization.Serializable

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

/** Checks for a newer build once per app start and drives the update dialog. */
class AppUpdateController(private val apiClient: VaultApiClient, private val installer: AppInstaller) {
    var state: UpdateState by mutableStateOf(UpdateState.None)
        private set

    private val downloadsUrl = apiClient.baseUrl.removeSuffix("/").removeSuffix("/api") + "/downloads/"

    suspend fun check() {
        val release = runCatching {
            val text = apiClient.client.get(downloadsUrl + "version.json").bodyAsText()
            apiClient.json.decodeFromString(AppRelease.serializer(), text)
        }.getOrNull() ?: return // Offline or nothing published: say nothing.
        if (release.versionCode > installer.installedVersionCode && release.file.endsWith(".apk")) {
            state = UpdateState.Available(release)
        }
    }

    suspend fun update() {
        val release = when (val s = state) {
            is UpdateState.Available -> s.release
            is UpdateState.Failed -> s.release
            else -> return
        }
        state = UpdateState.Downloading(release, 0f)
        val result = runCatching {
            installer.install(downloadsUrl + release.file, release) { progress ->
                state = if (progress >= 1f) UpdateState.Installing(release) else UpdateState.Downloading(release, progress)
            }
        }
        state = when (result.getOrNull()) {
            InstallResult.Installed -> UpdateState.None
            InstallResult.Cancelled -> UpdateState.Available(release)
            InstallResult.Failed, null -> UpdateState.Failed(
                release,
                result.exceptionOrNull()?.message?.takeIf { it.isNotBlank() }
                    ?: "The update could not be installed. Check your connection and try again."
            )
        }
    }

    fun later() {
        state = UpdateState.None
    }
}
