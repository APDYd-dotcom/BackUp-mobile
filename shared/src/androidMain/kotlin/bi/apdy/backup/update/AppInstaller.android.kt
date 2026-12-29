package bi.apdy.backup.update

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInstaller
import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

@Composable
actual fun rememberAppInstaller(): AppInstaller? {
    val context = LocalContext.current.applicationContext
    return remember(context) {
        // Debug builds are signed with the Android Studio key, so a CI build can't replace them.
        val debuggable = context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE != 0
        if (debuggable) null else AndroidAppInstaller(context)
    }
}

private class AndroidAppInstaller(private val context: Context) : AppInstaller {

    override val installedVersionCode: Int = run {
        val info = context.packageManager.getPackageInfo(context.packageName, 0)
        if (Build.VERSION.SDK_INT >= 28) info.longVersionCode.toInt() else @Suppress("DEPRECATION") info.versionCode
    }

    override fun canInstallUpdates(): Boolean =
        Build.VERSION.SDK_INT < 26 || context.packageManager.canRequestPackageInstalls()

    override suspend fun install(url: String, release: AppRelease, onProgress: (Float) -> Unit): InstallResult {
        val apk = withContext(Dispatchers.IO) { download(url, release, onProgress) }
        try {
            return withContext(Dispatchers.IO) { installApk(apk) }.await()
        } finally {
            apk.delete()
        }
    }

    /** Streams the APK to the cache folder and checks its SHA-256 against version.json. */
    private fun download(url: String, release: AppRelease, onProgress: (Float) -> Unit): File {
        val dir = File(context.cacheDir, "updates").apply { mkdirs() }
        dir.listFiles()?.forEach { it.delete() }
        val target = File(dir, "vault-${release.versionCode}.apk")
        val digest = MessageDigest.getInstance("SHA-256")

        val connection = (URL(url).openConnection() as HttpURLConnection).apply {
            connectTimeout = 20_000
            readTimeout = 30_000
        }
        try {
            if (connection.responseCode != HttpURLConnection.HTTP_OK) {
                throw IOException("The update could not be downloaded. Try again later.")
            }
            val total = connection.contentLengthLong.takeIf { it > 0 } ?: release.size
            var read = 0L
            var lastReported = -1
            connection.inputStream.use { input ->
                target.outputStream().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        val n = input.read(buffer)
                        if (n < 0) break
                        output.write(buffer, 0, n)
                        digest.update(buffer, 0, n)
                        read += n
                        if (total > 0) {
                            val percent = (read * 100 / total).toInt()
                            if (percent != lastReported) {
                                lastReported = percent
                                onProgress((read.toFloat() / total).coerceAtMost(0.99f))
                            }
                        }
                    }
                }
            }
        } catch (e: IOException) {
            target.delete()
            throw IOException(
                e.message?.takeIf { it.startsWith("The update") }
                    ?: "The download stopped. Check your connection and try again.",
                e
            )
        } finally {
            connection.disconnect()
        }

        val sha = digest.digest().joinToString("") { "%02x".format(it) }
        if (release.sha256.isNotBlank() && !sha.equals(release.sha256, ignoreCase = true)) {
            target.delete()
            throw IOException("The downloaded update was damaged. Try again.")
        }
        onProgress(1f)
        return target
    }

    /**
     * Writes the APK into a PackageInstaller session and commits it. The system then shows its
     * "Do you want to update this app?" prompt (and, the first time, asks to allow installs from
     * Vault). The returned value completes when the user installed or cancelled.
     */
    @SuppressLint("RequestInstallPackagesPolicy")
    private fun installApk(apk: File): CompletableDeferred<InstallResult> {
        val installer = context.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
            setAppPackageName(context.packageName)
            setSize(apk.length())
            if (Build.VERSION.SDK_INT >= 31) setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_REQUIRED)
        }
        val sessionId = installer.createSession(params)
        val result = CompletableDeferred<InstallResult>()
        val action = "${context.packageName}.UPDATE_STATUS.$sessionId"

        val receiver = object : BroadcastReceiver() {
            override fun onReceive(ctx: Context, intent: Intent) {
                when (intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
                    PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                        @Suppress("DEPRECATION")
                        val confirm = intent.getParcelableExtra<Intent>(Intent.EXTRA_INTENT)
                        if (confirm == null) finish(InstallResult.Failed)
                        else ctx.startActivity(confirm.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    }
                    PackageInstaller.STATUS_SUCCESS -> finish(InstallResult.Installed)
                    PackageInstaller.STATUS_FAILURE_ABORTED -> finish(InstallResult.Cancelled)
                    else -> finish(InstallResult.Failed)
                }
            }

            private fun finish(value: InstallResult) {
                runCatching { context.unregisterReceiver(this) }
                result.complete(value)
            }
        }
        ContextCompat.registerReceiver(context, receiver, IntentFilter(action), ContextCompat.RECEIVER_NOT_EXPORTED)

        try {
            installer.openSession(sessionId).use { session ->
                session.openWrite("vault.apk", 0, apk.length()).use { out ->
                    apk.inputStream().use { it.copyTo(out) }
                    session.fsync(out)
                }
                val flags = PendingIntent.FLAG_UPDATE_CURRENT or
                    (if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0)
                val status = PendingIntent.getBroadcast(
                    context, sessionId, Intent(action).setPackage(context.packageName), flags
                )
                session.commit(status.intentSender)
            }
        } catch (e: Exception) {
            runCatching { context.unregisterReceiver(receiver) }
            runCatching { installer.abandonSession(sessionId) }
            throw IOException("The update could not be prepared. Try again.", e)
        }
        return result
    }
}
