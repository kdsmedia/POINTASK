package com.altomedia.pointask

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.database.*

data class Task(val title: String, val desc: String, val category: String, val points: Long, val url: String)

private const val ADMIN = "appsidhanie@gmail.com"
private val Round = RoundedCornerShape(20.dp)
private val filters = listOf("" to "⭐ Semua", "video" to "▶ Video", "survey" to "📋 Survey", "game" to "🎮 Game", "other" to "🎁 Lainnya")

private fun seed(title: String, desc: String, category: String, points: Int) =
    mapOf("title" to title, "desc" to desc, "category" to category, "points" to points, "url" to "", "active" to true)

private val samples = mapOf(
    "video" to seed("Tonton Video YouTube", "Tonton video minimal 2 menit.", "video", 50),
    "survey" to seed("Isi Survey Kepuasan", "Isi survey untuk meningkatkan layanan kami.", "survey", 100),
    "game" to seed("Main Game Seru", "Main game dan selesaikan levelnya.", "game", 75),
    "share" to seed("Bagikan Aplikasi", "Bagikan PoinTask ke teman Anda.", "share", 150),
    "event" to seed("Ikuti Event Spesial", "Selesaikan misi event.", "event", 500),
)

@Composable
private fun Bold(text: String, size: Int = 15, color: Color = Ink) =
    Text(text, color = color, fontSize = size.sp, fontWeight = FontWeight.ExtraBold)

@Composable
fun TaskScreen(back: () -> Unit) {
    val context = LocalContext.current
    val ref = remember { FirebaseDatabase.getInstance().getReference("tasks") }
    var tasks by remember { mutableStateOf<List<Task>?>(null) }
    var error by remember { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf("") }
    var dialog by remember { mutableStateOf<String?>(null) }
    val admin = rememberUser()?.email == ADMIN

    DisposableEffect(ref) {
        val listener = object : ValueEventListener {
            override fun onDataChange(s: DataSnapshot) {
                error = ""
                tasks = s.children.filter { it.child("active").value == true }.map {
                    fun text(k: String) = it.child(k).value?.toString().orEmpty()
                    Task(text("title"), text("desc"), text("category"), (it.child("points").value as? Long) ?: 0, text("url"))
                }
            }
            override fun onCancelled(e: DatabaseError) { error = "Tugas gagal dimuat: ${e.message}" }
        }
        ref.addValueEventListener(listener)
        onDispose { ref.removeEventListener(listener) }
    }

    Column(Modifier.fillMaxWidth().background(Hero).statusBarsPadding().padding(horizontal = 12.dp, vertical = 8.dp), Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(40.dp).clip(CircleShape).background(Brand).clickable(onClick = back), Alignment.Center) {
                Bold("←", 20, Color.White)
            }
            Column(Modifier.weight(1f).padding(start = 10.dp)) {
                Bold("PoinTask", 18, Gold)
                Text("Selesaikan Tugas, Kumpulkan Poin!", color = Color.White, fontSize = 10.sp)
            }
            Bold("Task", 22, Color.White)
        }
        Row(Modifier.fillMaxWidth().background(Color.White.copy(alpha = .14f), Round).padding(6.dp),
            Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Image(painterResource(R.drawable.art_trophy), null, Modifier.weight(1f).height(50.dp), contentScale = ContentScale.Fit)
            listOf("Total Poin" to "0", "Selesai" to "0").forEach { (label, value) ->
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    Bold(label, 11, Color.White); Bold(value, 22, Gold)
                }
            }
            TextButton({ dialog = "Belum ada riwayat tugas." },
                Modifier.height(34.dp), contentPadding = PaddingValues(horizontal = 4.dp)) {
                Bold("Riwayat\nTugas ›", 11, Color.White)
            }
        }
    }
    Column(Modifier.padding(9.dp), Arrangement.spacedBy(8.dp)) {
        Row(Modifier.horizontalScroll(rememberScrollState()).background(Color.White, Round).padding(4.dp)) {
            filters.forEach { (key, label) ->
                val on = key == filter
                Box(Modifier.clip(Round).background(if (on) Brand else Color.White).clickable { filter = key }
                    .padding(horizontal = 12.dp, vertical = 7.dp)) { Bold(label, 12, if (on) Color.White else Ink) }
            }
        }
        val shown = tasks.orEmpty().filter {
            filter == "" || it.category == filter || (filter == "other" && it.category !in listOf("video", "survey", "game"))
        }
        when {
            error.isNotEmpty() -> Text(error, color = Ink)
            tasks == null -> LinearProgressIndicator(Modifier.fillMaxWidth())
            shown.isEmpty() -> WhiteCard { Headline("Belum ada tugas", "Tugas dari admin akan tampil di sini.") }
        }
        if (admin && tasks?.isEmpty() == true) Button({
            ref.updateChildren(samples).addOnFailureListener { dialog = "Gagal mengisi: ${it.localizedMessage}" }
        }, Modifier.fillMaxWidth()) { Text("Admin: isi 5 contoh tugas") }

        shown.forEach { task ->
            val icon = when (task.category) {
                "video" -> R.drawable.task_video
                "survey" -> R.drawable.task_survey
                "game" -> R.drawable.task_game
                "share" -> R.drawable.task_share
                else -> R.drawable.task_event
            }
            Row(Modifier.fillMaxWidth().background(Color.White, Round).padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Image(painterResource(icon), null, Modifier.size(48.dp))
                Column(Modifier.weight(1f).padding(horizontal = 8.dp)) {
                    Bold(task.title, 13)
                    Text(task.desc, color = Ink, fontSize = 11.sp, maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                }
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Bold("🪙 +${task.points}", 12, Color(0xFF8A5A00))
                    Button({
                        val intent = when {
                            task.category == "share" -> Intent.createChooser(Intent(Intent.ACTION_SEND).setType("text/plain")
                                .putExtra(Intent.EXTRA_TEXT, "PoinTask: https://play.google.com/store/apps/details?id=${context.packageName}"), "Bagikan")
                            task.url.startsWith("https://") -> Intent(Intent.ACTION_VIEW, Uri.parse(task.url))
                            else -> null
                        }
                        if (intent == null) dialog = "Tautan tugas ini belum tersedia."
                        else runCatching { context.startActivity(intent) }.onFailure { dialog = "Tugas tidak dapat dibuka." }
                    }, Modifier.height(30.dp), contentPadding = PaddingValues(horizontal = 10.dp, vertical = 0.dp)) {
                        Text(if (task.category == "share") "Bagikan" else "Mulai", fontSize = 12.sp)
                    }
                }
            }
        }
        Text("Pencatatan poin belum aktif. Tugas yang dibuka saat ini belum menambah saldo.", color = Ink, fontSize = 11.sp)
        Row(Modifier.fillMaxWidth().background(Hero, Round).padding(8.dp), verticalAlignment = Alignment.CenterVertically) {
            Image(painterResource(R.drawable.art_crown), null, Modifier.weight(.7f).height(50.dp), contentScale = ContentScale.Fit)
            Column(Modifier.weight(2f).padding(horizontal = 8.dp)) { Bold("Selesaikan Semua Task\ndan Raih Bonus!", 13, Gold) }
            Image(painterResource(R.drawable.art_gifts2), null, Modifier.weight(1f).height(50.dp), contentScale = ContentScale.Fit)
        }
    }
    dialog?.let { message ->
        PointaskDialog(
            title = "Informasi",
            confirmText = "Mengerti",
            onConfirm = { dialog = null },
            onDismiss = { dialog = null },
            cancelText = null,
        ) { Text(message) }
    }
}
