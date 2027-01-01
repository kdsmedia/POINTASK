package com.altomedia.pointask

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.*
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

private data class ManifestSource(val url: String, val accept: String)

private val MANIFEST_SOURCES = listOf(
    ManifestSource("https://api.github.com/repos/kdsmedia/POINTASK/contents/ALTOMEDIA/version.json?ref=main", "application/vnd.github.raw"),
    ManifestSource("https://raw.githubusercontent.com/kdsmedia/POINTASK/main/ALTOMEDIA/version.json", "*/*"),
    ManifestSource("https://github.com/kdsmedia/POINTASK/raw/main/ALTOMEDIA/version.json", "*/*"),
    ManifestSource("https://cdn.jsdelivr.net/gh/kdsmedia/POINTASK@main/ALTOMEDIA/version.json", "*/*"),
    ManifestSource("https://raw.githack.com/kdsmedia/POINTASK/main/ALTOMEDIA/version.json", "*/*"),
)

private val DOWNLOAD_BASES = listOf(
    "https://raw.githubusercontent.com/kdsmedia/POINTASK/main/ALTOMEDIA/",
    "https://cdn.jsdelivr.net/gh/kdsmedia/POINTASK@main/ALTOMEDIA/",
    "https://github.com/kdsmedia/POINTASK/raw/main/ALTOMEDIA/",
    "https://raw.githack.com/kdsmedia/POINTASK/main/ALTOMEDIA/",
)

private const val CHECK_INTERVAL_MS = 10 * 60 * 1000L

class Release(
    val code: Int,
    val name: String,
    val file: String,
    val notes: String,
    val sha256: String?,
)

private fun connect(url: String, accept: String = "*/*"): HttpURLConnection =
    (URL(url).openConnection() as HttpURLConnection).apply {
        connectTimeout = 10_000
        readTimeout = 30_000
        useCaches = false
        instanceFollowRedirects = true
        setRequestProperty("Cache-Control", "no-cache")
        setRequestProperty("Pragma", "no-cache")
        setRequestProperty("Accept", accept)
        setRequestProperty("User-Agent", "PoinTask/${BuildConfig.VERSION_NAME}")
        if (responseCode !in 200..299) error("Server membalas $responseCode")
    }

suspend fun latestRelease(): Result<Release> = withContext(Dispatchers.IO) {
    var failure: Throwable? = null
    for (source in MANIFEST_SOURCES) {
        val attempt = runCatching {
            val separator = if ("?" in source.url) "&" else "?"
            val c = connect(source.url + separator + "t=" + System.currentTimeMillis(), source.accept)
            try {
                val json = JSONObject(c.inputStream.bufferedReader().use { it.readText() })
                Release(
                    code = json.getInt("versionCode"),
                    name = json.getString("versionName"),
                    file = json.getString("file"),
                    notes = json.optString("notes"),
                    sha256 = json.optString("sha256").takeIf { it.isNotBlank() },
                )
            } finally {
                c.disconnect()
            }
        }
        attempt.getOrNull()?.let { return@withContext Result.success(it) }
        val error = attempt.exceptionOrNull()
        if (error is CancellationException) throw error
        failure = error
    }
    Result.failure(failure ?: IllegalStateException("Tidak ada server pembaruan yang dapat dihubungi"))
}

private fun sha256(file: File): String {
    val digest = MessageDigest.getInstance("SHA-256")
    file.inputStream().use { input ->
        val buffer = ByteArray(64 * 1024)
        while (true) {
            val read = input.read(buffer)
            if (read < 0) break
            digest.update(buffer, 0, read)
        }
    }
    return digest.digest().joinToString("") { "%02x".format(it) }
}

/** Mengunduh APK ke cache; progress 0..1. */
private suspend fun download(context: Context, release: Release, progress: (Float) -> Unit): File =
    withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "update").apply { deleteRecursively(); mkdirs() }
        val target = File(dir, "PoinTask.apk")
        var failure: Throwable? = null
        for (base in DOWNLOAD_BASES) {
            target.delete()
            val attempt = runCatching { fetch(base + release.file, target, release.sha256, progress) }
            if (attempt.isSuccess) return@withContext target
            val error = attempt.exceptionOrNull()
            if (error is CancellationException) throw error
            failure = error
        }
        throw failure ?: IllegalStateException("Tidak ada server unduhan yang dapat dihubungi")
    }

private suspend fun fetch(url: String, target: File, expectedSha: String?, progress: (Float) -> Unit) {
    progress(0f)
    val c = connect(url)
    try {
        val total = c.contentLengthLong
        var done = 0L
        c.inputStream.use { input ->
            target.outputStream().use { output ->
                val buffer = ByteArray(64 * 1024)
                while (true) {
                    currentCoroutineContext().ensureActive()
                    val read = input.read(buffer)
                    if (read < 0) break
                    output.write(buffer, 0, read)
                    done += read
                    if (total > 0) progress(done.toFloat() / total)
                }
            }
        }
        if (done <= 0L) error("Unduhan kosong")
        if (total > 0 && done != total) error("Unduhan tidak lengkap")
        if (expectedSha != null && !sha256(target).equals(expectedSha, ignoreCase = true)) {
            target.delete()
            error("Berkas unduhan tidak valid")
        }
    } finally {
        c.disconnect()
    }
}

private fun install(context: Context, apk: File) {
    val uri = FileProvider.getUriForFile(context, "${context.packageName}.files", apk)
    context.startActivity(
        Intent(Intent.ACTION_VIEW)
            .setDataAndType(uri, "application/vnd.android.package-archive")
            .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
    )
}

private val RELEASE_VERSION = Regex("""(?i)\b(?:PoinTask|Panel admin)\s+v?(\d+\.\d+\.\d+)\b""")

private fun cleanReleaseNotes(raw: String, versionName: String): String {
    val lines = raw.lineSequence()
        .map { it.trim().trimStart('•', '-', '*').trim() }
        .filter { it.isNotBlank() }
        .map { line -> line to RELEASE_VERSION.find(line)?.groupValues?.get(1) }
        .toList()
    val current = lines.filter { it.second == versionName }.map { it.first }
    val generic = lines.filter { it.second == null }.map { it.first }
    val selected = (if (current.isNotEmpty()) current else generic).distinct().take(6)
    if (selected.isEmpty()) return "Perbaikan dan peningkatan aplikasi."
    val text = selected.joinToString("\n") { "• $it" }
    return if (text.length <= 1500) text else text.take(1499) + "…"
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

    fun open(file: File) {
        error = ""
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && !context.packageManager.canRequestPackageInstalls()) {
            error = "Izinkan PoinTask memasang aplikasi, lalu tekan Pasang."
            runCatching {
                context.startActivity(
                    Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:${context.packageName}"))
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                )
            }.onFailure {
                error = "Buka Setelan > Aplikasi > PoinTask > Instal aplikasi tak dikenal."
            }
            return
        }
        runCatching { install(context, file) }.onFailure { error = "Pemasang tidak dapat dibuka." }
    }

    val notes = remember(release.notes, release.name) {
        cleanReleaseNotes(release.notes, release.name)
    }

    PointaskDialog(
        title = "Pembaruan ${release.name}",
        confirmText = if (apk != null) "Pasang" else if (busy) "Mengunduh..." else "Update",
        onConfirm = {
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
        },
        onDismiss = { job?.cancel(); close() },
        cancelText = if (busy) "Batal" else "Nanti",
        onCancel = { job?.cancel(); close() },
        confirmEnabled = !busy,
        dismissible = !busy,
    ) {
        Text("Catatan pembaruan (build ${release.code}):")
        Text(notes)
        if (busy) {
            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier.fillMaxWidth(),
                color = PointaskBlue,
                trackColor = Color(0xFFCBE6FF),
            )
            Text("Mengunduh ${(progress * 100).toInt()}%")
        }
        if (apk != null) Text("Unduhan selesai. Jika diminta, izinkan PoinTask memasang aplikasi, lalu tekan Pasang.")
        if (error.isNotEmpty()) Text(error, color = Color(0xFFC62828))
    }
}

/** Popup otomatis saat aplikasi dibuka/di-resume. Build Play Store mematikannya. */
@Composable
fun UpdatePopup() {
    if (!BuildConfig.OTA) return
    val owner = LocalLifecycleOwner.current
    var release by remember { mutableStateOf<Release?>(null) }
    var resumeTick by remember { mutableIntStateOf(0) }
    var lastCheck by remember { mutableLongStateOf(0L) }

    DisposableEffect(owner) {
        val observer = object : LifecycleEventObserver {
            override fun onStateChanged(source: LifecycleOwner, event: Lifecycle.Event) {
                if (event == Lifecycle.Event.ON_RESUME) resumeTick++
            }
        }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(resumeTick) {
        val now = System.currentTimeMillis()
        if (lastCheck != 0L && now - lastCheck < CHECK_INTERVAL_MS) return@LaunchedEffect
        val result = latestRelease()
        if (result.isSuccess) lastCheck = now
        result.getOrNull()?.takeIf { it.code > BuildConfig.VERSION_CODE }?.let { release = it }
    }

    release?.let { UpdateDialog(it) { release = null } }
}

/** Tombol cek manual di dialog Bantuan & Dukungan. */
@Composable
fun CheckUpdateButton(openStore: () -> Unit) {
    val scope = rememberCoroutineScope()
    var checking by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    var release by remember { mutableStateOf<Release?>(null) }
    FilledTonalButton(
        enabled = !checking, modifier = Modifier.fillMaxWidth().heightIn(min = 52.dp),
        colors = ButtonDefaults.filledTonalButtonColors(
            containerColor = PointaskBlue.copy(alpha = .12f),
            contentColor = PointaskBlue,
            disabledContainerColor = Color(0xFFE4EFFA),
            disabledContentColor = PointaskMuted,
        ),
        onClick = {
            if (!BuildConfig.OTA) openStore()
            else {
                checking = true
                message = ""
                scope.launch {
                    latestRelease()
                        .onSuccess {
                            if (it.code > BuildConfig.VERSION_CODE) release = it
                            else message = "Aplikasi sudah versi terbaru."
                        }
                        .onFailure {
                            message = "Gagal memeriksa pembaruan: ${it.message ?: "tidak diketahui"}"
                        }
                    checking = false
                }
            }
        },
    ) { Text(if (checking) "Memeriksa..." else "PERIKSA PEMBARUAN", fontWeight = FontWeight.Bold, fontSize = 13.sp) }
    if (message.isNotEmpty()) Text(
        message,
        color = if (message.startsWith("Gagal")) Color(0xFFC62828) else PointaskMuted,
        fontSize = 12.sp,
    )
    release?.let { UpdateDialog(it) { release = null } }
}
