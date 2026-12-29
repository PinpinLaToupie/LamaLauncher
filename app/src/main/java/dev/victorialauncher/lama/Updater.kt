// SPDX-License-Identifier: GPL-3.0-or-later
package dev.victorialauncher.lama

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import dev.victorialauncher.BuildConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

data class Release(val code: Int, val name: String, val notes: String, val apk: String, val size: Long)

/**
 * The release in GitHub's answer, if it is newer than [installed] and has a file for [flavor].
 * Releases are tagged with their version code, which is what Android itself goes by.
 */
internal fun parseRelease(text: String, installed: Int, flavor: String): Release? {
    val json = JSONObject(text)
    val code = json.getString("tag_name").removePrefix("lama-").toIntOrNull() ?: return null
    if (code <= installed) return null
    val assets = json.getJSONArray("assets")
    val asset = (0 until assets.length()).map { assets.getJSONObject(it) }
        .firstOrNull { it.getString("name") == "LamaLauncher-$flavor.apk" } ?: return null
    return Release(
        code, json.optString("name"), json.optString("body"),
        asset.getString("browser_download_url"), asset.optLong("size"),
    )
}

/**
 * Keeps the launcher up to date from its own repository. Only ever the edition already
 * installed, and Android accepts it only if it carries the same signature.
 */
object Updater {
    private const val LATEST = "https://api.github.com/repos/PinpinLaToupie/LamaLauncher/releases/latest"
    private const val EVERY_MS = 6 * 3_600_000L
    private const val STORE = "lama_updates"

    sealed interface State {
        data object Idle : State
        data object Checking : State
        data object UpToDate : State
        data class Available(val release: Release) : State
        data class Downloading(val release: Release, val percent: Int) : State
        data class Installing(val release: Release) : State
        data class Failed(val message: String, val release: Release?) : State
    }

    private val _state = MutableStateFlow<State>(State.Idle)
    val state: StateFlow<State> = _state
    private val busy = Mutex()

    suspend fun check(context: Context, force: Boolean = false) {
        if (!busy.tryLock()) return
        try {
            val store = context.getSharedPreferences(STORE, Context.MODE_PRIVATE)
            val now = System.currentTimeMillis()
            if (!force && (_state.value is State.Available || now - store.getLong("at", 0L) in 0 until EVERY_MS)) {
                // Found before the launcher last stopped, and still not installed.
                if (_state.value == State.Idle) {
                    store.getString("json", null)
                        ?.let { runCatching { parseRelease(it, BuildConfig.VERSION_CODE, BuildConfig.FLAVOR) }.getOrNull() }
                        ?.let { _state.value = State.Available(it) }
                }
                return
            }
            if (force) _state.value = State.Checking
            val text = withContext(Dispatchers.IO) { attempt { read(LATEST) } }
            if (text == null) {
                if (force) _state.value = State.Failed("Pas de réponse. Vérifie ta connexion.", null)
                return
            }
            store.edit().putLong("at", now).putString("json", text).apply()
            val release = runCatching { parseRelease(text, BuildConfig.VERSION_CODE, BuildConfig.FLAVOR) }.getOrNull()
            _state.value = if (release == null) State.UpToDate else State.Available(release)
        } finally {
            busy.unlock()
        }
    }

    fun mayInstall(context: Context): Boolean = context.packageManager.canRequestPackageInstalls()

    /** The system's own screen for letting this app install others. */
    fun permissionIntent(context: Context): Intent =
        Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    fun start(context: Context, release: Release) {
        scope.launch { install(context, release) }
    }

    private suspend fun install(context: Context, release: Release) {
        if (!busy.tryLock()) return
        try {
            _state.value = State.Downloading(release, 0)
            val file = File(context.cacheDir, "mise-a-jour.apk")
            val done = withContext(Dispatchers.IO) { attempt { download(release, file); true } } ?: false
            if (!done || !isOurs(context, file, release)) {
                file.delete()
                _state.value = State.Failed("Le téléchargement n'a pas abouti.", release)
                return
            }
            _state.value = State.Installing(release)
            val handed = withContext(Dispatchers.IO) { attempt { hand(context, file); true } } ?: false
            file.delete()
            if (!handed) _state.value = State.Failed("Android a refusé l'installation.", release)
        } finally {
            busy.unlock()
        }
    }

    internal fun report(message: String) {
        val release = (_state.value as? State.Installing)?.release
        _state.value = if (release != null) State.Failed(message, release) else State.Idle
    }

    internal fun cancelled() {
        (_state.value as? State.Installing)?.let { _state.value = State.Available(it.release) }
    }

    /** Android checks the signature itself; this only spares a confusing refusal after the fact. */
    private fun isOurs(context: Context, file: File, release: Release): Boolean {
        val info = context.packageManager.getPackageArchiveInfo(file.path, 0) ?: return false
        @Suppress("DEPRECATION")
        return info.packageName == context.packageName && info.versionCode == release.code
    }

    private fun hand(context: Context, file: File) {
        val installer = context.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
            setAppPackageName(context.packageName)
            setSize(file.length())
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
            }
        }
        val id = installer.createSession(params)
        installer.openSession(id).use { session ->
            session.openWrite("base.apk", 0, file.length()).use { out ->
                file.inputStream().use { it.copyTo(out) }
                session.fsync(out)
            }
            val answer = PendingIntent.getBroadcast(
                context, id, Intent(context, UpdateReceiver::class.java),
                // Mutable, because what comes back is written into it.
                PendingIntent.FLAG_UPDATE_CURRENT or
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0,
            )
            session.commit(answer.intentSender)
        }
    }

    private fun download(release: Release, to: File) {
        val connection = open(release.apk)
        try {
            check(connection.responseCode == 200) { "HTTP ${connection.responseCode}" }
            val total = connection.contentLengthLong.takeIf { it > 0 } ?: release.size
            connection.inputStream.use { input ->
                to.outputStream().use { out ->
                    val buffer = ByteArray(64 * 1024)
                    var read = 0L
                    while (true) {
                        val n = input.read(buffer)
                        if (n < 0) break
                        out.write(buffer, 0, n)
                        read += n
                        if (total > 0) {
                            val percent = (read * 100 / total).toInt().coerceIn(0, 100)
                            if ((_state.value as? State.Downloading)?.percent != percent) {
                                _state.value = State.Downloading(release, percent)
                            }
                        }
                    }
                    check(release.size <= 0 || read == release.size) { "incomplete" }
                }
            }
        } finally {
            connection.disconnect()
        }
    }

    private fun read(url: String): String {
        val connection = open(url)
        return try {
            // No release published yet, which is an answer and not a failure.
            if (connection.responseCode == 404) return "{}"
            check(connection.responseCode == 200) { "HTTP ${connection.responseCode}" }
            connection.inputStream.bufferedReader().use { it.readText() }
        } finally {
            connection.disconnect()
        }
    }

    private fun open(url: String) = (URL(url).openConnection() as HttpURLConnection).apply {
        connectTimeout = 15_000
        readTimeout = 30_000
        setRequestProperty("Accept", "application/vnd.github+json, application/octet-stream")
    }

    private fun <T> attempt(block: () -> T): T? = try {
        block()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        null
    }
}

/** Hears from Android how an installation went, and shows its question when it has one. */
class UpdateReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        when (intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                @Suppress("DEPRECATION")
                val ask = intent.getParcelableExtra<Intent>(Intent.EXTRA_INTENT)
                if (ask != null) runCatching { context.startActivity(ask.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            }
            PackageInstaller.STATUS_SUCCESS -> Unit
            PackageInstaller.STATUS_FAILURE_ABORTED -> Updater.cancelled()
            // Android's own words come too: the code alone covers several different refusals.
            else -> {
                val why = intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE).orEmpty().take(160)
                Updater.report(
                    "Android a refusé l'installation depuis l'appli. Passe par le navigateur, juste en dessous." +
                        if (why.isBlank()) "" else "\n\nDétail : $why",
                )
            }
        }
    }
}
