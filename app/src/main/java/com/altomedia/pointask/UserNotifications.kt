package com.altomedia.pointask

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ServerValue
import com.google.firebase.database.ValueEventListener
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

data class UserNotification(
    val id: String = "",
    val title: String = "",
    val body: String = "",
    val url: String = "",
    val at: Long = 0,
    val read: Boolean = false,
    val sender: String = "",
)

object UserNotificationStore {
    fun push(
        uid: String?,
        title: String,
        body: String,
        url: String = "",
        sender: String = "sistem",
        onComplete: (Boolean) -> Unit = {},
    ) {
        val userId = uid?.takeIf { it.isNotBlank() } ?: return onComplete(false)
        val message = body.trim().take(1000)
        if (message.isBlank()) return onComplete(false)
        val ref = FirebaseDatabase.getInstance().getReference("users/$userId/notifications").push()
        val id = ref.key ?: return onComplete(false)
        ref.setValue(
            mapOf(
                "title" to title.trim().take(120),
                "body" to message,
                "url" to url.trim().take(2048),
                "at" to ServerValue.TIMESTAMP,
                "read" to false,
                "sender" to sender.take(200),
            ),
        ).addOnSuccessListener { onComplete(true) }
            .addOnFailureListener { onComplete(false) }
    }
}

@Composable
fun rememberUserNotifications(uid: String?): List<UserNotification> {
    var items by remember(uid) { mutableStateOf(emptyList<UserNotification>()) }
    if (uid.isNullOrBlank()) return emptyList()
    DisposableEffect(uid) {
        val ref = FirebaseDatabase.getInstance().getReference("users/$uid/notifications")
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                items = snapshot.children.map { it.toUserNotification() }.sortedByDescending { it.at }
            }

            override fun onCancelled(error: DatabaseError) {
                items = emptyList()
            }
        }
        ref.addValueEventListener(listener)
        onDispose { ref.removeEventListener(listener) }
    }
    return items
}

private fun DataSnapshot.toUserNotification(): UserNotification = UserNotification(
    id = key.orEmpty(),
    title = child("title").getValue(String::class.java).orEmpty(),
    body = child("body").getValue(String::class.java).orEmpty(),
    url = child("url").getValue(String::class.java).orEmpty(),
    at = (child("at").value as? Number)?.toLong() ?: 0L,
    read = child("read").value == true,
    sender = child("sender").getValue(String::class.java).orEmpty(),
)

@Composable
fun UserNotificationsDialog(
    uid: String?,
    notifications: List<UserNotification>,
    onClose: () -> Unit,
) {
    val context = LocalContext.current
    LaunchedEffect(uid, notifications) {
        val userId = uid ?: return@LaunchedEffect
        val unread = notifications.filter { !it.read && it.id.isNotBlank() }
        if (unread.isEmpty()) return@LaunchedEffect
        val updates = unread.associate { "users/$userId/notifications/${it.id}/read" to true }
        FirebaseDatabase.getInstance().getReference().updateChildren(updates)
    }
    PointaskDialog(
        title = "Notifikasi",
        confirmText = "Tutup",
        onConfirm = onClose,
        onDismiss = onClose,
        cancelText = null,
    ) {
        if (notifications.isEmpty()) {
            Column(
                Modifier.fillMaxWidth().padding(vertical = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Image(painterResource(R.drawable.prof_bell), null, Modifier.size(58.dp))
                Text("Belum ada notifikasi.", color = PointaskMuted, fontSize = 11.sp)
            }
        } else {
            notifications.forEach { item -> NotificationCard(item, context) }
        }
    }
}

@Composable
private fun NotificationCard(item: UserNotification, context: Context) {
    val shape = RoundedCornerShape(14.dp)
    Column(
        Modifier.fillMaxWidth().clip(shape)
            .background(Color.White.copy(alpha = .84f))
            .border(1.dp, Color(0xFFB9E4FF), shape)
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Image(painterResource(R.drawable.prof_bell), null, Modifier.size(24.dp))
            Spacer(Modifier.width(7.dp))
            Column(Modifier.weight(1f)) {
                Text(
                    item.title.ifBlank { "Pesan dari Admin" },
                    color = Ink, fontSize = 11.5.sp, fontWeight = FontWeight.ExtraBold,
                    maxLines = 2, overflow = TextOverflow.Ellipsis,
                )
                Text(notificationDate(item.at), color = PointaskMuted, fontSize = 8.sp)
            }
            if (!item.read) Box(Modifier.size(8.dp).clip(CircleShape).background(PointaskBlue))
        }
        Text(item.body, color = Ink.copy(alpha = .84f), fontSize = 10.sp)
        if (item.url.isNotBlank()) {
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(11.dp))
                    .background(Brush.horizontalGradient(listOf(PointaskBlue, Color(0xFF6D28D9))))
                    .clickable { openNotificationLink(context, item.url) }
                    .padding(vertical = 8.dp),
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text("Buka Tautan", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold)
                Spacer(Modifier.width(4.dp))
                Image(painterResource(R.drawable.admin_ic_arrow_right), null, Modifier.size(15.dp))
            }
            Text(item.url, color = PointaskMuted, fontSize = 7.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

private fun notificationDate(value: Long): String {
    if (value <= 0L) return "-"
    return SimpleDateFormat("dd MMM yyyy HH:mm", Locale("id", "ID"))
        .apply { timeZone = TimeZone.getTimeZone("Asia/Jakarta") }
        .format(Date(value))
}

private fun openNotificationLink(context: Context, url: String) {
    val uri = Uri.parse(url)
    if (uri.scheme != "http" && uri.scheme != "https") return
    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, uri)) }
}
