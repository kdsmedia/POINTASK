package com.altomedia.pointask

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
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

    val shape = RoundedCornerShape(24.dp)
    Box(Modifier.fillMaxWidth().padding(top = 2.dp, bottom = 3.dp)) {
        Box(
            Modifier.matchParentSize().offset(y = 7.dp).clip(shape)
                .background(Brush.horizontalGradient(listOf(Color(0xFF2A1178), Color(0xFF8B35F0)))),
        )
        Column(
            Modifier.fillMaxWidth()
                .shadow(
                    18.dp, shape,
                    spotColor = Color(0xFF5B2BE0).copy(alpha = .48f),
                    ambientColor = Color(0xFF8B35F0).copy(alpha = .30f),
                )
                .clip(shape)
                .background(
                    Brush.linearGradient(
                        listOf(Color(0xFF1B0F8F), Color(0xFF4A22D9), Color(0xFF8B35F0)),
                    )
                )
                .border(1.dp, Color.White.copy(alpha = .24f), shape)
                .padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                Modifier.align(Alignment.End).offset(x = 22.dp, y = (-26).dp).size(92.dp)
                    .background(Color.White.copy(alpha = .08f), CircleShape),
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        "KODE REFERRAL ANDA",
                        color = Gold,
                        fontSize = 9.sp,
                        letterSpacing = 1.4.sp,
                        fontWeight = FontWeight.ExtraBold,
                    )
                    Text(
                        code ?: "------",
                        color = Color.White,
                        fontSize = 30.sp,
                        letterSpacing = 5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                    )
                    Text(
                        "Bagikan kode ini ke teman. Mereka dapat bonus, Anda juga.",
                        color = Color.White.copy(alpha = .78f),
                        fontSize = 10.sp,
                        lineHeight = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
                Art(R.drawable.art_gifts, 82.dp)
            }

            when {
                code != null -> Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    CodeAction("Salin Kode", "📋", primary = true, modifier = Modifier.weight(1f)) {
                        context.getSystemService(ClipboardManager::class.java)
                            .setPrimaryClip(ClipData.newPlainText("Kode referral", code))
                        Toast.makeText(context, "Kode disalin", Toast.LENGTH_SHORT).show()
                    }
                    CodeAction("Bagikan", "🚀", primary = false, modifier = Modifier.weight(1f)) { share(context, code!!) }
                }
                failed -> {
                    Text(
                        "Kode belum bisa dibuat. Periksa koneksi internet.",
                        color = Color(0xFFFFD166),
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                    CodeAction("Coba Lagi", "↻", primary = true, modifier = Modifier.fillMaxWidth()) { retry++ }
                }
                else -> {
                    Text(
                        "Menyiapkan kode referral...",
                        color = Color.White.copy(alpha = .72f),
                        fontSize = 10.sp,
                    )
                    LinearProgressIndicator(
                        modifier = Modifier.fillMaxWidth().height(4.dp).clip(CircleShape),
                        color = Gold,
                        trackColor = Color.White.copy(alpha = .18f),
                    )
                }
            }
        }
    }
}

@Composable
private fun CodeAction(
    label: String,
    icon: String,
    primary: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(13.dp)
    Row(
        modifier.height(40.dp).clip(shape)
            .background(
                if (primary) {
                    Brush.horizontalGradient(listOf(Gold, Color(0xFFFF9F1C)))
                } else {
                    Brush.horizontalGradient(listOf(Color.White.copy(alpha = .20f), Color.White.copy(alpha = .10f)))
                }
            )
            .border(1.dp, Color.White.copy(alpha = .24f), shape)
            .clickable(onClick = onClick),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(icon, fontSize = 12.sp)
        Text(
            label,
            modifier = Modifier.padding(start = 5.dp),
            color = if (primary) Ink else Color.White,
            fontSize = 10.5.sp,
            fontWeight = FontWeight.ExtraBold,
            maxLines = 1,
        )
    }
}

private fun share(context: Context, code: String) {
    val text = "Yuk coba PoinTask! Kode referral saya: $code\n" +
        "https://play.google.com/store/apps/details?id=${context.packageName}"
    val intent = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
    runCatching { context.startActivity(Intent.createChooser(intent, "Bagikan kode")) }
}
