package com.altomedia.pointask

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

private const val CONTACT = "altomediaindonesia@gmail.com"

private enum class Page(val title: String, val body: String) {
    ABOUT("About", "PoinTask adalah aplikasi tugas dan poin buatan ALTOMEDIA.\n\nComplete Tasks. Earn Points."),
    PRIVACY("Privacy Policy",
        "Saat Anda login, PoinTask menerima nama, email, dan foto akun Google Anda. Nomor WhatsApp Anda isi sendiri. " +
        "Data ini disimpan di Google Firebase untuk mengelola akun dan layanan PoinTask.\n\n" +
        "PoinTask menampilkan iklan Google AdMob. Google dapat memproses ID iklan, informasi perangkat, alamat IP, dan interaksi iklan untuk menayangkan serta mengukur iklan.\n\n" +
        "Anda dapat mengubah nama dan nomor di menu Profil. Untuk meminta penghapusan akun dan data, gunakan menu Contact."),
    DISCLAIMER("Disclaimer",
        "Poin bukan uang, simpanan, atau investasi. Konversi 10.000 poin = 1 USD berlaku untuk penukaran " +
        "sesuai ketentuan PoinTask, setelah fitur penukaran tersedia. PoinTask tidak menjanjikan penghasilan tertentu. " +
        "Poin dari kecurangan atau akun ganda dapat dibatalkan."),
}

@Composable
fun ProfileScreen() {
    val context = LocalContext.current
    var open by rememberSaveable { mutableStateOf<Page?>(null) }
    BackHandler(enabled = open != null) { open = null }

    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        val page = open
        if (page != null) {
            TextButton(onClick = { open = null }) { Text("Kembali") }
            Text(page.title, style = MaterialTheme.typography.titleLarge)
            Text(page.body)
        } else {
            Page.entries.forEach { Item(it.title) { open = it } }
            Item("Contact") { contact(context) }
            CheckUpdateButton { rate(context) }
            Item("Beri rating di Play Store") { rate(context) }
            Text("Versi ${BuildConfig.VERSION_NAME} (build ${BuildConfig.VERSION_CODE})",
                style = MaterialTheme.typography.bodySmall)
        }
    }
}

@Composable
private fun Item(label: String, onClick: () -> Unit) =
    FilledTonalButton(onClick, Modifier.fillMaxWidth().heightIn(min = 52.dp)) { Text(label) }

private fun Context.tryOpen(intent: Intent) = try {
    startActivity(intent); true
} catch (e: ActivityNotFoundException) { false }

fun contact(c: Context) {
    val mail = Intent(Intent.ACTION_SENDTO, Uri.parse("mailto:$CONTACT"))
        .putExtra(Intent.EXTRA_SUBJECT, "PoinTask ${BuildConfig.VERSION_NAME}")
    if (!c.tryOpen(mail)) Toast.makeText(c, "Aplikasi email tidak ditemukan", Toast.LENGTH_SHORT).show()
}

private fun rate(c: Context) = openStore(c)

fun openStore(c: Context) {
    val id = c.packageName
    if (!c.tryOpen(Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$id"))) &&
        !c.tryOpen(Intent(Intent.ACTION_VIEW, Uri.parse("https://play.google.com/store/apps/details?id=$id")))
    ) Toast.makeText(c, "Play Store tidak dapat dibuka", Toast.LENGTH_SHORT).show()
}

@Composable
fun LoginLinks() {
    var open by remember { mutableStateOf<Page?>(null) }
    Row {
        listOf(Page.PRIVACY, Page.DISCLAIMER).forEach {
            TextButton({ open = it }) { Text(it.title, color = androidx.compose.ui.graphics.Color.White) }
        }
    }
    open?.let {
        PointaskDialog(
            title = it.title,
            confirmText = "Tutup",
            onConfirm = { open = null },
            onDismiss = { open = null },
            cancelText = null,
        ) { Text(it.body) }
    }
}
