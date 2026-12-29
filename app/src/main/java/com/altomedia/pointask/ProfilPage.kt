package com.altomedia.pointask

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import coil.compose.AsyncImage
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ServerValue
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

private val Round = RoundedCornerShape(20.dp)

@Composable
private fun Bold(text: String, size: Int = 15, color: Color = Ink) =
    Text(text, color = color, fontSize = size.sp, fontWeight = FontWeight.ExtraBold)

@Composable
fun ProfilPage(back: () -> Unit, history: () -> Unit) {
    val user = rememberUser() ?: return
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val ref = remember(user.uid) { FirebaseDatabase.getInstance().getReference("users/${user.uid}/profile") }
    var name by remember(user.uid) { mutableStateOf(user.displayName.orEmpty()) }
    var phone by remember(user.uid) { mutableStateOf("") }
    var editing by remember { mutableStateOf(false) }
    var leaving by remember { mutableStateOf(false) }
    var info by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(user.uid) {
        ref.get().addOnSuccessListener { snap ->
            snap.child("name").getValue(String::class.java)?.let { name = it }
            snap.child("whatsapp").getValue(String::class.java)?.let { phone = it }
        }.addOnFailureListener { info = "Profil gagal dimuat: ${it.localizedMessage}" }
    }
    val joined = remember(user.uid) {
        user.metadata?.creationTimestamp?.let {
            SimpleDateFormat("d MMMM yyyy", Locale("id", "ID")).apply { timeZone = TimeZone.getTimeZone("Asia/Jakarta") }.format(Date(it))
        } ?: "-"
    }

    Column(Modifier.fillMaxWidth().background(Hero).statusBarsPadding().padding(12.dp), Arrangement.spacedBy(10.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(46.dp).clip(CircleShape).background(Brand).clickable(onClick = back), Alignment.Center) {
                Bold("←", 26, Color.White)
            }
            Text("Profil", Modifier.weight(1f), color = Color.White, fontSize = 28.sp,
                fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center)
            TextButton({ info = "Belum ada notifikasi." }) { Text("🔔", fontSize = 24.sp) }
        }
        Column(Modifier.fillMaxWidth().background(Color.White.copy(alpha = .14f), Round).padding(10.dp), Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                AsyncImage(user.photoUrl, "Foto profil", Modifier.size(86.dp).clip(CircleShape).background(Gold).padding(3.dp).clip(CircleShape))
                Column(Modifier.weight(1f).padding(horizontal = 10.dp)) {
                    Bold(name, 19, Color.White)
                    Text(user.email.orEmpty(), color = Color.White, fontSize = 12.sp)
                }
                Image(painterResource(R.drawable.prof_logo), null, Modifier.size(78.dp))
            }
            Stats(listOf("Saldo Poin", "Total Tugas", "Referral"), listOf(Brand, Color(0xFF1677F2), Violet))
        }
    }
    Column(Modifier.padding(10.dp), Arrangement.spacedBy(10.dp)) {
        WhiteCard {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) { Bold("👤 Informasi Akun", 17) }
                Button({ editing = true }) { Text("✏ Edit") }
            }
            listOf("👤 Nama Lengkap" to name, "✉ Email" to user.email.orEmpty(), "📞 No. HP" to phone.ifEmpty { "Belum diisi" },
                "⭐ Status Akun" to "✅ Aktif", "📅 Bergabung Sejak" to joined).forEach { (label, value) ->
                Row(Modifier.fillMaxWidth()) {
                    Text(label, Modifier.weight(1f), color = Ink, fontSize = 13.sp)
                    Text(value, Modifier.weight(1.3f), color = Ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                }
                HorizontalDivider(color = Page_)
            }
        }
        WhiteCard {
            Box(Modifier.fillMaxWidth()) { Bold("📊 Statistik Anda", 17) }
            Stats(listOf("Tugas\nSelesai", "Check-in", "Teman\nDireferal", "Hadiah\nDitukar"),
                listOf(Color(0xFF1677F2), Color(0xFF1FB34A), Color(0xFFFF8A00), Color(0xFF7B2FF0)))
        }
        WhiteCard {
            MenuRow(R.drawable.prof_lock, "Keamanan Akun", "Keamanan login Google") {
                info = "Anda masuk dengan Google, jadi PoinTask tidak menyimpan kata sandi. Atur kata sandi dan verifikasi 2 langkah di akun Google Anda."
            }
            MenuRow(R.drawable.prof_bell, "Notifikasi", "Pemberitahuan aplikasi") { info = "Belum ada notifikasi." }
            MenuRow(R.drawable.prof_doc, "Riwayat Transaksi", "Lihat riwayat poin Anda", history)
            MenuRow(R.drawable.prof_help, "Bantuan & Dukungan", "Hubungi tim support kami") { contact(context) }
        }
        AdBanner()
        WhiteCard { ProfileScreen() }
        Button({ leaving = true }, Modifier.fillMaxWidth().heightIn(min = 52.dp),
            colors = ButtonDefaults.buttonColors(Color(0xFF4B16B8))) { Text("⎋  Logout", fontWeight = FontWeight.Bold) }
    }

    if (editing) {
        var newName by remember { mutableStateOf(name) }
        var newPhone by remember { mutableStateOf(phone) }
        var error by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { editing = false },
            title = { Text("Edit Profil") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(newName, { newName = it.take(80) }, label = { Text("Nama") }, singleLine = true)
                    OutlinedTextField(newPhone, { newPhone = it.take(20) }, label = { Text("Nomor WhatsApp") }, singleLine = true)
                    if (error.isNotEmpty()) Text(error)
                }
            },
            confirmButton = {
                Button({
                    val wa = PointRules.normalizeWhatsapp(newPhone)
                    if (newName.isBlank() || wa == null) error = "Isi nama dan nomor yang valid (08...)."
                    else {
                        error = "Menyimpan..."
                        ref.setValue(mapOf("name" to newName.trim(), "email" to user.email, "whatsapp" to wa,
                            "photo" to user.photoUrl?.toString().orEmpty(), "updatedAt" to ServerValue.TIMESTAMP))
                            .addOnSuccessListener { name = newName.trim(); phone = wa; editing = false }
                            .addOnFailureListener { error = "Gagal menyimpan: ${it.localizedMessage}" }
                    }
                }) { Text("Simpan") }
            },
            dismissButton = { TextButton({ editing = false }) { Text("Batal") } },
        )
    }
    if (leaving) AlertDialog(
        onDismissRequest = { leaving = false }, text = { Text("Keluar dari akun ini?") },
        confirmButton = {
            Button({
                leaving = false
                val manager = CredentialManager.create(context)
                scope.launch { runCatching { manager.clearCredentialState(ClearCredentialStateRequest()) }
                    FirebaseAuth.getInstance().signOut() }
            }) { Text("Keluar") }
        },
        dismissButton = { TextButton({ leaving = false }) { Text("Batal") } },
    )
    info?.let { AlertDialog(onDismissRequest = { info = null }, text = { Text(it) },
        confirmButton = { TextButton({ info = null }) { Text("Tutup") } }) }
}

/** Angka masih nol sampai pencatatan poin tersedia. */
@Composable
private fun Stats(labels: List<String>, colors: List<Color>) =
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), Arrangement.spacedBy(6.dp)) {
        labels.forEachIndexed { i, label ->
            Column(Modifier.weight(1f).fillMaxHeight()
                .background(Brush.verticalGradient(listOf(colors[i].copy(alpha = .75f), colors[i])), RoundedCornerShape(14.dp))
                .padding(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                Text(label, color = Color.White, fontSize = 11.sp, textAlign = TextAlign.Center)
                Bold("0", 24, Color.White)
            }
        }
    }

@Composable
private fun MenuRow(icon: Int, title: String, body: String, onClick: () -> Unit) =
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Image(painterResource(icon), null, Modifier.size(38.dp))
        Column(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            Bold(title, 14)
            Text(body, color = Ink, fontSize = 12.sp)
        }
        Bold("›", 24)
    }
