package com.altomedia.pointask

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener
import java.text.NumberFormat
import java.util.Locale

private data class RankUser(
    val uid: String,
    val name: String,
    val photo: String,
    val points: Long,
)

private fun frameForRank(rank: Int): Int = when (rank) {
    1 -> R.drawable.vip5
    2 -> R.drawable.vip4
    3 -> R.drawable.vip3
    4 -> R.drawable.vip2
    else -> R.drawable.vip1
}

private fun Long.pointText() = "${NumberFormat.getIntegerInstance(Locale("id", "ID")).format(this)} poin"

/**
 * Menjaga ringkasan publik untuk papan peringkat. Hanya nama, foto, dan poin
 * yang disalin; email dan nomor WhatsApp tidak pernah masuk ke node ini.
 */
@Composable
fun LeaderboardSync(user: FirebaseUser) {
    DisposableEffect(user.uid) {
        val root = FirebaseDatabase.getInstance().reference
        val userRef = root.child("users").child(user.uid)
        val publicRef = root.child("leaderboard").child(user.uid)
        val listener = object : ValueEventListener {
            override fun onDataChange(snap: DataSnapshot) {
                val name = snap.child("profile/name").getValue(String::class.java)
                    ?.trim()?.takeIf { it.isNotEmpty() }
                    ?: user.displayName.orEmpty()
                val photo = snap.child("profile/photo").getValue(String::class.java)
                    ?.takeIf { it.isNotEmpty() }
                    ?: user.photoUrl?.toString().orEmpty()
                val points = (snap.child("rewards/points").value as? Number)?.toLong()
                    ?: (snap.child("points").value as? Number)?.toLong() ?: 0L
                publicRef.setValue(
                    mapOf(
                        "name" to name.take(80),
                        "photo" to photo.take(2048),
                        "points" to points,
                    )
                )
            }

            override fun onCancelled(error: DatabaseError) = Unit
        }
        userRef.addValueEventListener(listener)
        onDispose { userRef.removeEventListener(listener) }
    }
}

@Composable
fun RankingScreen() {
    val ref = remember { FirebaseDatabase.getInstance().getReference("leaderboard") }
    var rows by remember { mutableStateOf<List<RankUser>?>(null) }
    var error by remember { mutableStateOf("") }
    var visibleOthers by rememberSaveable { mutableStateOf(20) }

    DisposableEffect(ref) {
        val listener = object : ValueEventListener {
            override fun onDataChange(snap: DataSnapshot) {
                error = ""
                rows = snap.children.mapNotNull { child ->
                    val uid = child.key ?: return@mapNotNull null
                    val name = child.child("name").getValue(String::class.java).orEmpty()
                    val photo = child.child("photo").getValue(String::class.java).orEmpty()
                    val points = (child.child("points").value as? Number)?.toLong() ?: 0L
                    RankUser(uid, name, photo, points)
                }.sortedWith(compareByDescending<RankUser> { it.points }.thenBy { it.name.lowercase() })
            }

            override fun onCancelled(e: DatabaseError) {
                error = "Peringkat gagal dimuat: ${e.message}"
            }
        }
        ref.addValueEventListener(listener)
        onDispose { ref.removeEventListener(listener) }
    }

    val sorted = rows.orEmpty()
    val top = sorted.take(3)
    val others = sorted.drop(3)
    val myUid = FirebaseAuth.getInstance().currentUser?.uid

    Column(Modifier.padding(8.dp), Arrangement.spacedBy(8.dp)) {
        when {
            error.isNotEmpty() -> WhiteCard { Text(error, color = Ink, fontSize = 12.sp) }
            rows == null -> WhiteCard {
                LinearProgressIndicator(Modifier.fillMaxWidth())
                Text("Memuat peringkat...", color = Ink, fontSize = 12.sp)
            }
            sorted.isEmpty() -> WhiteCard {
                Headline("Belum ada peringkat", "Peringkat akan muncul setelah pengguna membuka aplikasi.")
            }
            else -> {
                Podium(top)
                WhiteCard {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text("Peringkat Lainnya", color = Ink, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold)
                        Spacer(Modifier.weight(1f))
                        Text("${others.size} pengguna", color = Color(0xFF6F6C8A), fontSize = 10.sp)
                    }
                    if (others.isEmpty()) {
                        Text("Belum ada pengguna lain.", color = Ink, fontSize = 12.sp)
                    } else {
                        others.take(visibleOthers).forEachIndexed { index, user ->
                            RankRow(user, index + 4, user.uid == myUid)
                        }
                        if (others.size > visibleOthers) {
                            TextButton(
                                onClick = { visibleOthers += 20 },
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text("Tampilkan lebih banyak", color = Brand, fontSize = 12.sp, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun Podium(users: List<RankUser>) {
    Column(
        Modifier.fillMaxWidth().background(Hero, RoundedCornerShape(20.dp)).padding(10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text("🏆 TOP 3 PERINGKAT", color = Gold, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold)
        Text("Poin terbanyak saat ini", color = Color.White.copy(alpha = .72f), fontSize = 10.sp)
        Spacer(Modifier.height(6.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
            PodiumSlot(users.getOrNull(1), 2, Modifier.weight(1f))
            PodiumSlot(users.getOrNull(0), 1, Modifier.weight(1.15f))
            PodiumSlot(users.getOrNull(2), 3, Modifier.weight(1f))
        }
    }
}

@Composable
private fun RowScope.PodiumSlot(user: RankUser?, rank: Int, modifier: Modifier) {
    val first = rank == 1
    Column(
        modifier.padding(horizontal = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            when (rank) {
                1 -> "🥇"
                2 -> "🥈"
                else -> "🥉"
            },
            fontSize = if (first) 24.sp else 20.sp,
        )
        Spacer(Modifier.height(2.dp))
        ProfileFrame(user?.photo, frameForRank(rank), if (first) 104.dp else 82.dp)
        Spacer(Modifier.height(3.dp))
        Text(
            user?.name?.takeIf { it.isNotBlank() } ?: "Belum ada",
            color = Color.White, fontSize = if (first) 12.sp else 11.sp,
            fontWeight = FontWeight.ExtraBold, maxLines = 1, overflow = TextOverflow.Ellipsis,
            textAlign = TextAlign.Center,
        )
        Text(
            user?.points?.pointText() ?: "—",
            color = Gold, fontSize = if (first) 11.sp else 10.sp, fontWeight = FontWeight.Bold,
        )
    }
}

@Composable
private fun RankRow(user: RankUser, rank: Int, isMe: Boolean) {
    Row(
        Modifier.fillMaxWidth()
            .background(if (isMe) Color(0xFFEDE9FF) else Page_, RoundedCornerShape(14.dp))
            .padding(7.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            "$rank", Modifier.width(26.dp), color = Brand, fontSize = 13.sp,
            fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center,
        )
        ProfileFrame(user.photo, frameForRank(rank), 48.dp)
        Column(Modifier.weight(1f).padding(horizontal = 8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    user.name.takeIf { it.isNotBlank() } ?: "Pengguna",
                    Modifier.weight(1f), color = Ink, fontSize = 13.sp,
                    fontWeight = FontWeight.ExtraBold, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                if (isMe) Text("Anda", color = Brand, fontSize = 9.sp, fontWeight = FontWeight.Bold)
            }
            Text(user.points.pointText(), color = Color(0xFF8A5A00), fontSize = 10.5.sp, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun ProfileFrame(photo: String?, frame: Int, size: Dp) {
    Box(Modifier.size(size), contentAlignment = Alignment.Center) {
        Box(
            Modifier.fillMaxSize().padding(size * 0.24f).clip(CircleShape).background(Color.White),
            contentAlignment = Alignment.Center,
        ) {
            AsyncImage(
                model = photo?.takeIf { it.isNotBlank() },
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop,
            )
            if (photo.isNullOrBlank()) Text("👤", fontSize = (size.value * .22f).sp, color = Brand)
        }
        Image(
            painterResource(frame), null,
            Modifier.fillMaxSize(),
            contentScale = ContentScale.Fit,
        )
    }
}
