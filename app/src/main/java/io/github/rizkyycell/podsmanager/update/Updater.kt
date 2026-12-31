package io.github.rizkyycell.podsmanager.update

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.net.ConnectivityManager
import android.os.Build
import io.github.rizkyycell.podsmanager.BuildConfig
import io.github.rizkyycell.podsmanager.core.VersionCompare
import io.github.rizkyycell.podsmanager.core.tr
import io.github.rizkyycell.podsmanager.data.PodsRepository
import io.github.rizkyycell.podsmanager.data.Prefs
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.json.JSONObject

data class Release(
    val version: String,
    val notes: String,
    val url: String,
    val size: Long,
    val sha256: String?,
)

sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    data object Latest : UpdateState
    data class Available(val release: Release) : UpdateState
    data class Downloading(val release: Release, val progress: Float) : UpdateState
    data class Installing(val release: Release) : UpdateState
    data class Failed(val message: String, val release: Release?) : UpdateState
}

object Updater {
    private const val CHECK_INTERVAL = 10 * 60_000L
    private const val AUTO_INTERVAL = 6 * 3_600_000L
    private const val TIMEOUT = 20_000
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val current = MutableStateFlow<UpdateState>(UpdateState.Idle)
    private var checkedAt = 0L
    private var autoAt = 0L
    private var pending: Release? = null
    private var work: Job? = null
    val state: StateFlow<UpdateState> = current.asStateFlow()
    val dismissed = MutableStateFlow<String?>(null)

    private val busy: Boolean
        get() = when (current.value) {
            is UpdateState.Checking, is UpdateState.Downloading, is UpdateState.Installing -> true
            else -> false
        }

    fun check(manual: Boolean) {
        val now = System.currentTimeMillis()
        val stuck = manual && current.value is UpdateState.Installing
        if ((busy && !stuck) || (!manual && now - checkedAt < CHECK_INTERVAL)) return
        checkedAt = now
        if (manual) dismissed.value = null
        current.value = UpdateState.Checking
        scope.launch {
            current.value = try {
                val release = fetch()
                if (release != null && VersionCompare.isNewer(release.version, BuildConfig.VERSION_NAME)) {
                    UpdateState.Available(release)
                } else {
                    UpdateState.Latest
                }
            } catch (error: Exception) {
                if (manual) UpdateState.Failed(explain(error), null) else UpdateState.Idle
            }
        }
    }

    fun auto(source: Context) {
        val now = System.currentTimeMillis()
        if (!Prefs.settings.value.autoUpdate || busy || now - autoAt < AUTO_INTERVAL || PodsRepository.uiVisible.value) return
        val context = source.applicationContext
        if (!canInstall(context) || context.getSystemService(ConnectivityManager::class.java).isActiveNetworkMetered) return
        autoAt = now
        scope.launch {
            val release = runCatching { fetch() }.getOrNull() ?: return@launch
            if (!VersionCompare.isNewer(release.version, BuildConfig.VERSION_NAME)) return@launch
            current.value = UpdateState.Available(release)
            PodsRepository.log("update otomatis ${release.version}")
            install(context, release)
        }
    }

    fun canInstall(context: Context): Boolean = context.packageManager.canRequestPackageInstalls()

    fun install(context: Context, release: Release) {
        if (busy) return
        val app = context.applicationContext
        pending = release
        current.value = UpdateState.Downloading(release, 0f)
        work = scope.launch {
            try {
                val file = download(app, release)
                ensureActive()
                current.value = UpdateState.Installing(release)
                commit(app, file)
                file.delete()
            } catch (stopped: CancellationException) {
                throw stopped
            } catch (error: Exception) {
                if (isActive) current.value = UpdateState.Failed(explain(error), release)
            }
        }
    }

    fun cancel() {
        val active = current.value as? UpdateState.Downloading ?: return
        work?.cancel()
        dismissed.value = active.release.version
        current.value = UpdateState.Available(active.release)
    }

    fun onInstallCancelled() {
        current.value = pending?.let { UpdateState.Available(it) } ?: UpdateState.Idle
    }

    fun onInstallFailed(message: String) {
        current.value = UpdateState.Failed(message, pending)
    }

    private fun fetch(): Release? {
        val connection = open("https://api.github.com/repos/${BuildConfig.UPDATE_REPO}/releases/latest")
        try {
            connection.setRequestProperty("Accept", "application/vnd.github+json")
            if (connection.responseCode == HttpURLConnection.HTTP_NOT_FOUND) return null
            requireOk(connection)
            val json = JSONObject(connection.inputStream.bufferedReader().use { it.readText() })
            val assets = json.getJSONArray("assets")
            val apk = (0 until assets.length()).map { assets.getJSONObject(it) }
                .firstOrNull { it.getString("name").endsWith(".apk") } ?: return null
            return Release(
                version = json.getString("tag_name").removePrefix("v"),
                notes = json.optString("body").trim(),
                url = apk.getString("browser_download_url"),
                size = apk.getLong("size"),
                sha256 = apk.optString("digest").takeIf { it.startsWith("sha256:") }?.removePrefix("sha256:"),
            )
        } finally {
            connection.disconnect()
        }
    }

    private suspend fun download(context: Context, release: Release): File {
        val file = File(context.cacheDir, "update.apk")
        val digest = MessageDigest.getInstance("SHA-256")
        val connection = open(release.url)
        try {
            requireOk(connection)
            var done = 0L
            connection.inputStream.use { input ->
                file.outputStream().use { output ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        val count = input.read(buffer)
                        if (count < 0) break
                        currentCoroutineContext().ensureActive()
                        output.write(buffer, 0, count)
                        digest.update(buffer, 0, count)
                        done += count
                        current.value = UpdateState.Downloading(
                            release,
                            (done.toFloat() / release.size.coerceAtLeast(1)).coerceIn(0f, 1f),
                        )
                    }
                }
            }
            val hash = digest.digest().joinToString("") { "%02x".format(it) }
            val intact = done == release.size && (release.sha256 == null || release.sha256.equals(hash, true))
            if (!intact) throw IOException(tr("File update tidak utuh, coba lagi"))
            return file
        } finally {
            connection.disconnect()
        }
    }

    private fun commit(context: Context, file: File) {
        val installer = context.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL)
        params.setAppPackageName(context.packageName)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            params.setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
        }
        val id = installer.createSession(params)
        installer.openSession(id).use { session ->
            session.openWrite("update", 0, file.length()).use { output ->
                file.inputStream().use { it.copyTo(output) }
                session.fsync(output)
            }
            val mutable = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0
            val result = PendingIntent.getBroadcast(
                context,
                id,
                Intent(context, InstallReceiver::class.java),
                PendingIntent.FLAG_UPDATE_CURRENT or mutable,
            )
            session.commit(result.intentSender)
        }
    }

    private fun open(address: String): HttpURLConnection =
        (URL(address).openConnection() as HttpURLConnection).apply {
            connectTimeout = TIMEOUT
            readTimeout = TIMEOUT
            setRequestProperty("User-Agent", "PodsManagerPro/${BuildConfig.VERSION_NAME}")
        }

    private fun requireOk(connection: HttpURLConnection) {
        val code = connection.responseCode
        if (code != HttpURLConnection.HTTP_OK) throw IOException(tr("Server menjawab kode {0}", code))
    }

    private fun explain(error: Exception): String = when (error) {
        is java.net.UnknownHostException -> tr("Tidak ada koneksi internet")
        is java.net.SocketTimeoutException -> tr("Koneksi terlalu lambat")
        else -> error.message ?: tr("Terjadi kesalahan")
    }
}
