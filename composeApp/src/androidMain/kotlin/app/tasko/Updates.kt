package app.tasko

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import app.tasko.ui.*
import kotlinx.coroutines.*
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.json.JSONObject
import java.io.File
import java.net.URL
import javax.net.ssl.HttpsURLConnection

private const val repo = "zainalhassan/tasko"
private val downloadLock = Mutex()
private val versionPattern = Regex("""v?(\d+)\.(\d+)\.(\d+)""")

private data class Release(val version: String, val notes: String, val url: String?)

private fun newer(tag: String): Boolean {
    fun parts(value: String) = requireNotNull(versionPattern.matchEntire(value))
        .groupValues.drop(1).map { it.toInt() }
    val current = parts(BuildConfig.VERSION_NAME)
    for ((index, number) in parts(tag).withIndex()) {
        if (number != current[index]) return number > current[index]
    }
    return false
}

private fun <R> fetch(url: String, read: (java.io.InputStream) -> R): R {
    val connection = URL(url).openConnection() as HttpsURLConnection
    connection.connectTimeout = 10000
    connection.readTimeout = 30000
    connection.setRequestProperty("User-Agent", "Tasko/${BuildConfig.VERSION_NAME}")
    try {
        return connection.inputStream.use(read)
    } finally {
        connection.disconnect()
    }
}

private fun latest(): Release? {
    val data = fetch("https://api.github.com/repos/$repo/releases/latest") {
        JSONObject(it.bufferedReader().readText())
    }
    val tag = data.getString("tag_name")
    if (!newer(tag)) return null
    val assets = data.getJSONArray("assets")
    val urls = (0 until assets.length()).map { assets.getJSONObject(it).getString("browser_download_url") }
        .filter { it.startsWith("https://github.com/$repo/releases/download/") && it.endsWith(".apk") }
    return Release(tag, data.optString("body").trim(), urls.singleOrNull())
}

@Suppress("DEPRECATION")
private suspend fun download(context: Context, release: Release): Uri = downloadLock.withLock {
    val dir = File(context.cacheDir, "updates")
    dir.mkdirs()
    val apk = File(dir, "tasko-${release.version}.apk")
    val temp = File.createTempFile("update", ".apk", dir)
    try {
        fetch(requireNotNull(release.url)) { input ->
            temp.outputStream().use { output -> input.copyTo(output) }
        }
        currentCoroutineContext().ensureActive()
        val pm = context.packageManager
        val installed = pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNATURES)
        val candidate = pm.getPackageArchiveInfo(temp.path, PackageManager.GET_SIGNATURES)
        if (candidate == null || candidate.packageName != installed.packageName ||
            candidate.versionCode <= installed.versionCode ||
            candidate.versionName != release.version.removePrefix("v") ||
            installed.signatures.isNullOrEmpty() ||
            !installed.signatures.contentEquals(candidate.signatures)
        ) error("Incompatible APK")
        check(temp.renameTo(apk))
        FileProvider.getUriForFile(context, "${context.packageName}.updates", apk)
    } finally {
        temp.delete()
    }
}

@Composable
actual fun UpdateSetting() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var release by remember { mutableStateOf<Release?>(null) }
    var busy by remember { mutableStateOf(false) }
    var status by remember { mutableStateOf("") }
    val update = release
    Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        T("Tasko ${BuildConfig.VERSION_NAME}", ts(15f, 750))
        if (update != null) {
            T("${update.version} available", ts(14f, 750))
            if (update.notes.isNotBlank()) T(update.notes, ts(13f, 600, C.Body2, lineHeight = 19f))
        }
        if (status.isNotEmpty()) T(status, ts(13f, 600, C.Muted, lineHeight = 18f))
        val label = when {
            update == null -> "Check for updates"
            update.url == null -> "View GitHub release"
            else -> "Download and install"
        }
        if (!busy) Box(Modifier.fillMaxWidth().tap {
            busy = true
            scope.launch {
                try {
                    when {
                        update == null -> {
                            status = "Checking GitHub…"
                            release = withContext(Dispatchers.IO) { latest() }
                            status = if (release == null) "You’re up to date." else ""
                        }
                        update.url == null -> {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/$repo/releases/latest")))
                        }
                        !context.packageManager.canRequestPackageInstalls() -> {
                            status = "Allow installs from Tasko, then tap Download and install again."
                            context.startActivity(Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}")))
                        }
                        else -> {
                            status = "Downloading and verifying update…"
                            val uri = withContext(Dispatchers.IO) { download(context, update) }
                            context.startActivity(Intent(Intent.ACTION_VIEW)
                                .setDataAndType(uri, "application/vnd.android.package-archive")
                                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION))
                            status = ""
                        }
                    }
                } catch (cancel: CancellationException) {
                    throw cancel
                } catch (e: Exception) {
                    status = when {
                        update == null -> "Couldn’t check GitHub. Try again later."
                        e.message == "Incompatible APK" -> "This APK doesn’t match your installation or version."
                        else -> "Couldn’t open the update. Try again."
                    }
                } finally {
                    busy = false
                }
            }
        }.padding(vertical = 10.dp)) { T(label, ts(15f, 750, C.AccentText)) }
    }
}
