package com.altomedia.pointask

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ValueEventListener

private data class VipRow(val uid: String, val name: String, val points: Long)

fun vipLevelForRank(rank: Int): Int = when (rank) {
    1 -> 5
    2 -> 4
    3 -> 3
    4 -> 2
    else -> 1
}

fun vipFrameForLevel(level: Int): Int = when (level) {
    5 -> R.drawable.vip5
    4 -> R.drawable.vip4
    3 -> R.drawable.vip3
    2 -> R.drawable.vip2
    else -> R.drawable.vip1
}

/** Mengikuti badge yang sama dengan papan peringkat: peringkat 1 = VIP 5, dst. */
@Composable
fun rememberVipLevel(uid: String?): Int {
    var level by remember(uid) { mutableIntStateOf(1) }
    DisposableEffect(uid) {
        if (uid == null) {
            onDispose { }
        } else {
            val ref = FirebaseDatabase.getInstance().getReference("leaderboard")
            val listener = object : ValueEventListener {
                override fun onDataChange(snap: DataSnapshot) {
                    val rows = snap.children.mapNotNull { child ->
                        val id = child.key ?: return@mapNotNull null
                        VipRow(
                            uid = id,
                            name = child.child("name").getValue(String::class.java).orEmpty(),
                            points = (child.child("points").value as? Number)?.toLong() ?: 0L,
                        )
                    }.sortedWith(compareByDescending<VipRow> { it.points }.thenBy { it.name.lowercase() })
                    val index = rows.indexOfFirst { it.uid == uid }
                    level = if (index < 0) 1 else vipLevelForRank(index + 1)
                }

                override fun onCancelled(error: DatabaseError) {
                    level = 1
                }
            }
            ref.addValueEventListener(listener)
            onDispose { ref.removeEventListener(listener) }
        }
    }
    return level
}

@Composable
fun VipPhotoFrame(
    photo: Any?,
    level: Int,
    size: Dp,
    modifier: Modifier = Modifier,
) {
    val empty = photo == null || (photo is String && photo.isBlank())
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        Box(
            Modifier.fillMaxSize().padding(size * .22f).clip(CircleShape).background(Color(0xFF2438B8)),
            contentAlignment = Alignment.Center,
        ) {
            AsyncImage(
                model = photo,
                contentDescription = "Foto profil",
                modifier = Modifier.fillMaxSize().clip(CircleShape),
                contentScale = ContentScale.Crop,
            )
            if (empty) Text("👤", fontSize = (size.value * .22f).sp, color = Color.White)
        }
        Image(
            painterResource(vipFrameForLevel(level)),
            contentDescription = "Bingkai VIP $level",
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Fit,
        )
    }
}
