package com.altomedia.pointask

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import kotlinx.coroutines.*
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

private const val BASE = "https://raw.githubusercontent.com/kdsmedia/POINTASK/main/ALTOMEDIA/"

class Release(val code: Int, val name: String, val file: String, val notes: String)

private fun connect(url: String) = (URL(url).openConnection() as HttpURLConnection).apply {
    connectTimeout = 10_000
    readTimeout = 20_000
    useCaches = false
    if (responseCode != 200) error("Server membalas $responseCode")
}

suspend fun latestRelease(): Result<Release> = withContext(Dispatchers.IO) {
    runCatching {
        val c = connect(BASE + "version.json?t=" + System.currentTimeMillis())
        try {
            val j = JSONObject(c.inputStream.bufferedReader().use { it.readText() })
            Release(j.getInt("versionCode"), j.getString("versionName"), j.getString("file"), j.optString("notes"))
        } finally { c.disconnect() }
    }
}

/** Mengunduh APK ke cache; progress 0..1. */
private suspend fun download(context: Context, release: Release, progress: (Float) -> Unit): File = withContext(Dispatchers.IO) {
    val dir = File(context.cacheDir, "update").apply { deleteRecursively(); mkdirs() }
    val target = File(dir, "PoinTask.apk")
    val c = connect(BASE + release.file)
    try {
        val total = c.contentLengthLong
        var done = 0L
        c.inputStream.use { input ->
            target.outputStream().use { output ->
                val buffer = ByteArray(64 * 1024)
                while (true) {
                    ensureActive()
                    val read = input.read(buffer)
                    if (read < 0) break
                    output.write(buffer, 0, read)
                    done += read
                    if (total > 0) progress(done.toFloat() / total)
                }
            }
        }
        if (total > 0 && done != total) error("Unduhan tidak lengkap")
        target
    } finally { c.disconnect() }
}

private fun install(context: Context, apk: File) {
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", apk)
    context.startActivity(Intent(Intent.ACTION_VIEW)
        .setDataAndType(uri, "application/vnd.android.package-archive")
        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK))
}

@Composable
fun UpdateDialog(release: Release, close: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var job by remember { mutableStateOf<Job?>(null) }
    var progress by remember { mutableFloatStateOf(0f) }
    var apk by remember { mutableStateOf<File?>(null) }
    var error by remember { mutableStateOf("") }
    val busy = job?.isActive == true && apk == null

    fun open(file: File) = runCatching { install(context, file) }.onFailure { error = "Pemasang tidak dapat dibuka." }

    AlertDialog(
        onDismissRequest = { if (!busy) close() },
        title = { Text("Pembaruan ${release.name}") },
        text = {
            Column(Modifier.heightIn(max = 320.dp).verticalScroll(rememberScrollState()), Arrangement.spacedBy(10.dp)) {
                Text("Catatan pembaruan (build ${release.code}):")
                Text(release.notes.ifBlank { "Perbaikan dan peningkatan aplikasi." })
                if (busy) {
                    LinearProgressIndicator(progress = { progress }, modifier = Modifier.fillMaxWidth())
                    Text("Mengunduh ${(progress * 100).toInt()}%")
                }
                if (apk != null) Text("Unduhan selesai. Jika diminta, izinkan PoinTask memasang aplikasi, lalu tekan Pasang.")
                if (error.isNotEmpty()) Text(error, color = MaterialTheme.colorScheme.error)
            }
        },
        confirmButton = {
            Button(enabled = !busy, onClick = {
                error = ""
                val ready = apk
                if (ready != null) open(ready)
                else {
                    progress = 0f
                    job = scope.launch {
                        try {
                            val file = download(context, release) { progress = it }
                            apk = file
                            open(file)
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            error = "Unduhan gagal: ${e.localizedMessage}"
                            job = null
                        }
                    }
                }
            }) { Text(if (apk != null) "Pasang" else if (busy) "Mengunduh..." else "Update") }
        },
        dismissButton = { TextButton({ job?.cancel(); close() }) { Text(if (busy) "Batal" else "Nanti") } },
    )
}

/** Popup otomatis saat aplikasi dibuka. Build Play Store mematikannya. */
@Composable
fun UpdatePopup() {
    if (!BuildConfig.OTA) return
    var release by remember { mutableStateOf<Release?>(null) }
    LaunchedEffect(Unit) { release = latestRelease().getOrNull()?.takeIf { it.code > BuildConfig.VERSION_CODE } }
    release?.let { UpdateDialog(it) { release = null } }
}

/** Tombol cek manual di menu Profil. */
@Composable
fun CheckUpdateButton(openStore: () -> Unit) {
    val scope = rememberCoroutineScope()
    var checking by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    var release by remember { mutableStateOf<Release?>(null) }
    FilledTonalButton(enabled = !checking, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp), onClick = {
        if (!BuildConfig.OTA) openStore()
        else {
            checking = true
            message = ""
            scope.launch {
                latestRelease().onSuccess {
                    if (it.code > BuildConfig.VERSION_CODE) release = it
                    else message = "Aplikasi sudah versi terbaru."
                }.onFailure { message = "Gagal memeriksa. Cek koneksi internet Anda." }
                checking = false
            }
        }
    }) { Text(if (checking) "Memeriksa..." else "PERIKSA PEMBARUAN") }
    if (message.isNotEmpty()) Text(message)
    release?.let { UpdateDialog(it) { release = null } }
}
