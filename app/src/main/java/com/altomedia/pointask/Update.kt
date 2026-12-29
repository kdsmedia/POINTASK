package com.altomedia.pointask

import android.content.Intent
import android.net.Uri
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

private const val BASE = "https://raw.githubusercontent.com/kdsmedia/POINTASK/main/ALTOMEDIA/"

private class Release(val code: Int, val name: String, val file: String)

private suspend fun latest(): Release? = withContext(Dispatchers.IO) {
    runCatching {
        val c = URL(BASE + "version.json").openConnection() as HttpURLConnection
        c.connectTimeout = 8000
        c.readTimeout = 8000
        try {
            val j = JSONObject(c.inputStream.bufferedReader().use { it.readText() })
            Release(j.getInt("versionCode"), j.getString("versionName"), j.getString("file"))
        } finally { c.disconnect() }
    }.getOrNull()
}

/** Popup pembaruan untuk APK di luar Play Store. Build Play Store mematikannya. */
@Composable
fun UpdatePopup() {
    if (!BuildConfig.OTA) return
    val context = LocalContext.current
    var release by remember { mutableStateOf<Release?>(null) }
    LaunchedEffect(Unit) { release = latest()?.takeIf { it.code > BuildConfig.VERSION_CODE } }
    release?.let { r ->
        AlertDialog(
            onDismissRequest = { release = null },
            title = { Text("Pembaruan tersedia") },
            text = { Text("PoinTask ${r.name} (build ${r.code}) sudah tersedia. Unduh lalu pasang untuk memperbarui.") },
            confirmButton = {
                Button({
                    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(BASE + r.file))) }
                    release = null
                }) { Text("Update") }
            },
            dismissButton = { TextButton({ release = null }) { Text("Nanti") } },
        )
    }
}
