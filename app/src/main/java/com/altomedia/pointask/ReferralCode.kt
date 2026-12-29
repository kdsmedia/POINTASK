package com.altomedia.pointask

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.database.FirebaseDatabase
import java.security.SecureRandom
import java.util.Locale

/** Membuat kode unik sekali per akun. Aturan database menolak kode yang sudah dipakai. */
private fun createCode(uid: String, attempt: Int, done: (String?) -> Unit) {
    val code = String.format(Locale.US, "%06d", SecureRandom().nextInt(1_000_000))
    val root = FirebaseDatabase.getInstance().reference
    root.updateChildren(mapOf<String, Any>("referralCodes/$code" to uid, "users/$uid/referralCode" to code))
        .addOnSuccessListener { done(code) }
        .addOnFailureListener { if (attempt < 5) createCode(uid, attempt + 1, done) else done(null) }
}

@Composable
fun ReferralCodeSection() {
    val user = rememberUser() ?: return
    val context = LocalContext.current
    var code by remember(user.uid) { mutableStateOf<String?>(null) }
    var failed by remember(user.uid) { mutableStateOf(false) }
    var retry by remember { mutableIntStateOf(0) }

    LaunchedEffect(user.uid, retry) {
        failed = false
        FirebaseDatabase.getInstance().getReference("users/${user.uid}/referralCode").get()
            .addOnSuccessListener { saved ->
                val value = saved.getValue(String::class.java)
                if (value != null) code = value
                else createCode(user.uid, 1) { code = it; failed = it == null }
            }
            .addOnFailureListener { failed = true }
    }

    Text("Kode Referral Anda", color = Ink, fontWeight = FontWeight.Bold, fontSize = 13.sp)
    val value = code
    if (value != null) {
        Text(value, color = Brand, fontSize = 30.sp, letterSpacing = 4.sp, fontWeight = FontWeight.ExtraBold)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton({
                context.getSystemService(ClipboardManager::class.java)
                    .setPrimaryClip(ClipData.newPlainText("Kode referral", value))
                Toast.makeText(context, "Kode disalin", Toast.LENGTH_SHORT).show()
            }, Modifier.height(34.dp), contentPadding = PaddingValues(horizontal = 12.dp)) { Text("Salin", fontSize = 12.sp) }
            Button({ share(context, value) }, Modifier.height(34.dp), contentPadding = PaddingValues(horizontal = 12.dp)) { Text("Bagikan", fontSize = 12.sp) }
        }
    } else if (failed) {
        Text("Kode belum bisa dibuat. Periksa koneksi internet.", color = Ink)
        Button({ retry++ }) { Text("Coba lagi") }
    } else LinearProgressIndicator(Modifier.fillMaxWidth())
}

private fun share(context: Context, code: String) {
    val text = "Yuk coba PoinTask! Kode referral saya: $code\n" +
        "https://play.google.com/store/apps/details?id=${context.packageName}"
    val intent = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
    runCatching { context.startActivity(Intent.createChooser(intent, "Bagikan kode")) }
}
