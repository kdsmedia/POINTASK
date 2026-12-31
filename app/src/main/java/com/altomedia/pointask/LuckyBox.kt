package com.altomedia.pointask

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.MutableData
import com.google.firebase.database.ServerValue
import com.google.firebase.database.Transaction
import com.google.firebase.database.ValueEventListener
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.time.LocalDate
import java.time.ZoneId
import java.util.Date
import java.util.Locale
import kotlin.math.sin
import kotlin.random.Random

data class LuckyPrize(val points: Long, val zonk: Boolean = false) {
    val label: String get() = if (zonk) "ZONK" else "${points} Poin"
}

object LuckyBoxRules {
    const val BOX_COUNT = 9
    const val AD_BOX_COUNT = 6
    const val MAX_HISTORY = 200

    // 8 hadiah poin + 5 ZONK = 13 kemungkinan hasil.
    val PRIZES: List<LuckyPrize> = listOf(
        LuckyPrize(10),
        LuckyPrize(20),
        LuckyPrize(30),
        LuckyPrize(50),
        LuckyPrize(75),
        LuckyPrize(100),
        LuckyPrize(150),
        LuckyPrize(200),
        LuckyPrize(0, zonk = true),
        LuckyPrize(0, zonk = true),
        LuckyPrize(0, zonk = true),
        LuckyPrize(0, zonk = true),
        LuckyPrize(0, zonk = true),
    )

    private val zone: ZoneId = ZoneId.of("Asia/Jakarta")

    fun drawPrize(random: Random = Random.Default): LuckyPrize =
        PRIZES[random.nextInt(PRIZES.size)]

    fun randomAdBoxes(random: Random = Random.Default): Set<Int> =
        (0 until BOX_COUNT).shuffled(random).take(AD_BOX_COUNT).toSet()

    fun prizeFor(points: Long): LuckyPrize? = PRIZES.firstOrNull { it.points == points }

    fun today(): String = LocalDate.now(zone).toString()
}

data class LuckyBoxResult(
    val box: Int,
    val prize: LuckyPrize,
    val date: String,
    val at: Long,
)

data class LuckyBoxState(
    val points: Long = 0L,
    val sessionDate: String = "",
    val adBoxes: Set<Int> = emptySet(),
    val opened: Map<Int, LuckyBoxResult> = emptyMap(),
    val history: List<LuckyBoxResult> = emptyList(),
) {
    val chances: Int get() = (LuckyBoxRules.BOX_COUNT - opened.size).coerceAtLeast(0)

    /** Satu kotak hanya bisa diklaim sekali dalam satu sesi. */
    fun claim(box: Int, prize: LuckyPrize, date: String, at: Long): Pair<LuckyBoxState, LuckyBoxResult>? {
        if (box !in 0 until LuckyBoxRules.BOX_COUNT || opened.containsKey(box) || chances <= 0) return null
        val result = LuckyBoxResult(box = box, prize = prize, date = date, at = at)
        return copy(
            points = points + prize.points,
            opened = opened + (box to result),
            history = (history + result).takeLast(LuckyBoxRules.MAX_HISTORY),
        ) to result
    }
}

/** Semua data Lucky Box dan hadiah poin disimpan di Firebase, menyatu dengan saldo utama. */
object LuckyBoxStore {
    data class PreparedBox(
        val box: Int,
        val prize: LuckyPrize,
        val requiresAd: Boolean,
        val sessionDate: String,
    )

    sealed interface PrepareResult {
        data class Ready(val prepared: PreparedBox) : PrepareResult
        data class Denied(val message: String) : PrepareResult
    }

    sealed interface ClaimResult {
        data class Success(val result: LuckyBoxResult, val points: Long) : ClaimResult
        data class Denied(val message: String) : ClaimResult
    }

    fun prepare(state: LuckyBoxState, box: Int): PrepareResult {
        if (box !in 0 until LuckyBoxRules.BOX_COUNT) return PrepareResult.Denied("Kotak tidak valid.")
        if (state.opened.containsKey(box)) return PrepareResult.Denied("Kotak ini sudah dibuka.")
        if (state.chances <= 0) return PrepareResult.Denied("Kesempatan Lucky Box hari ini sudah habis.")
        return PrepareResult.Ready(
            PreparedBox(
                box = box,
                prize = LuckyBoxRules.drawPrize(),
                requiresAd = state.adBoxes.contains(box),
                sessionDate = state.sessionDate,
            ),
        )
    }

    fun claim(uid: String?, prepared: PreparedBox, onResult: (ClaimResult) -> Unit) {
        if (uid == null) {
            onResult(ClaimResult.Denied("Silakan login terlebih dahulu."))
            return
        }
        val ref = FirebaseDatabase.getInstance().getReference("users/$uid/rewards")
        var outcome: ClaimResult? = null
        ref.runTransaction(object : Transaction.Handler {
            override fun doTransaction(current: MutableData): Transaction.Result {
                val sessionDate = current.child("luckyBox").child("sessionDate")
                    .getValue(String::class.java).orEmpty()
                if (sessionDate != prepared.sessionDate) {
                    outcome = ClaimResult.Denied("Sesi Lucky Box sudah berganti. Muat ulang halaman.")
                    return Transaction.abort()
                }
                if (current.child("luckyBox").child("opened").child(prepared.box.toString()).value != null) {
                    outcome = ClaimResult.Denied("Kotak ini sudah dibuka.")
                    return Transaction.abort()
                }
                val oldPoints = (current.child("points").value as? Number)?.toLong() ?: 0L
                val nextPoints = oldPoints + prepared.prize.points
                val result = LuckyBoxResult(
                    box = prepared.box,
                    prize = prepared.prize,
                    date = sessionDate,
                    at = System.currentTimeMillis(),
                )
                val record = mapOf(
                    "box" to prepared.box,
                    "prize" to prepared.prize.points,
                    "zonk" to prepared.prize.zonk,
                    "date" to sessionDate,
                    "at" to ServerValue.TIMESTAMP,
                )
                current.child("points").value = nextPoints
                current.child("luckyBox").child("lastPrize").value = prepared.prize.points
                current.child("luckyBox").child("lastBox").value = prepared.box.toString()
                current.child("luckyBox").child("opened").child(prepared.box.toString()).value = record
                current.child("luckyBox").child("history").child("$sessionDate-${prepared.box}").value = record
                current.child("luckyBox").child("updatedAt").value = ServerValue.TIMESTAMP
                outcome = ClaimResult.Success(result, nextPoints)
                return Transaction.success(current)
            }

            override fun onComplete(error: DatabaseError?, committed: Boolean, snapshot: DataSnapshot?) {
                if (error == null && committed) {
                    (outcome as? ClaimResult.Success)?.let { success ->
                        val result = success.result
                        FirebaseDatabase.getInstance()
                            .getReference("users/$uid/transactions/luckybox-${result.date}-${result.box}")
                            .setValue(mapOf(
                                "type" to "luckybox",
                                "points" to result.prize.points,
                                "day" to result.date,
                                "at" to ServerValue.TIMESTAMP,
                                "box" to result.box,
                            ))
                        UserNotificationStore.push(
                            uid,
                            "Lucky Box",
                            if (result.prize.zonk) "Belum beruntung. Coba box lain besok."
                            else "+${Rewards.formatPoints(result.prize.points)} poin dari Lucky Box.",
                        )
                    }
                }
                onResult(
                    when {
                        error != null -> ClaimResult.Denied("Hadiah gagal disimpan: ${error.message}")
                        !committed && outcome is ClaimResult.Success -> ClaimResult.Denied("Hadiah tidak tersimpan. Coba lagi.")
                        else -> outcome ?: ClaimResult.Denied("Hadiah tidak dapat diproses.")
                    },
                )
            }
        })
    }

    fun resetSession(uid: String?, state: LuckyBoxState, onResult: (String?) -> Unit = {}) {
        if (uid == null) {
            onResult("Silakan login terlebih dahulu.")
            return
        }
        val ref = FirebaseDatabase.getInstance().getReference("users/$uid/rewards/luckyBox")
        ref.child("opened").removeValue()
        val updates = mapOf<String, Any>(
            "sessionDate" to state.sessionDate,
            "adBoxes" to state.adBoxes.associate { it.toString() to true },
            "updatedAt" to ServerValue.TIMESTAMP,
        )
        ref.updateChildren(updates)
            .addOnSuccessListener { onResult(null) }
            .addOnFailureListener { onResult("Gagal menyiapkan sesi Lucky Box: ${it.message}") }
    }

    fun fromSnapshot(snapshot: DataSnapshot): LuckyBoxState {
        val opened = snapshot.child("opened").children.mapNotNull { child ->
            val box = child.key?.toIntOrNull() ?: return@mapNotNull null
            val result = resultFromSnapshot(child, box) ?: return@mapNotNull null
            box to result
        }.toMap()
        val history = snapshot.child("history").children.mapNotNull { child ->
            val box = (child.child("box").value as? Number)?.toInt() ?: return@mapNotNull null
            resultFromSnapshot(child, box)
        }.toList().sortedBy { it.at }
        val adBoxes = snapshot.child("adBoxes").children.mapNotNull { child ->
            child.key?.toIntOrNull()?.takeIf { child.value == true }
        }.toSet()
        return LuckyBoxState(
            sessionDate = snapshot.child("sessionDate").getValue(String::class.java).orEmpty(),
            adBoxes = adBoxes,
            opened = opened,
            history = history,
        )
    }

    private fun resultFromSnapshot(snapshot: DataSnapshot, box: Int): LuckyBoxResult? {
        val prizePoints = (snapshot.child("prize").value as? Number)?.toLong() ?: return null
        val prize = LuckyBoxRules.prizeFor(prizePoints) ?: return null
        if (box !in 0 until LuckyBoxRules.BOX_COUNT) return null
        return LuckyBoxResult(
            box = box,
            prize = prize,
            date = snapshot.child("date").getValue(String::class.java).orEmpty(),
            at = (snapshot.child("at").value as? Number)?.toLong() ?: 0L,
        )
    }
}

@Composable
fun LuckyBoxBlock() {
    val uid = rememberUser()?.uid
    val rewardState = rememberRewardState(uid)
    var state by remember(uid) { mutableStateOf<LuckyBoxState?>(null) }
    var sessionReady by remember(uid) { mutableStateOf(false) }
    var resetting by remember(uid) { mutableStateOf(false) }
    var pendingBox by remember(uid) { mutableStateOf<LuckyBoxStore.PreparedBox?>(null) }
    var adPending by remember(uid) { mutableStateOf(false) }
    var revealingBox by remember(uid) { mutableStateOf<Int?>(null) }
    var popup by remember(uid) { mutableStateOf<LuckyBoxResult?>(null) }
    var message by remember(uid) { mutableStateOf("") }
    val ad = rememberRewardedAd(AdIds.rewarded)
    val scope = rememberCoroutineScope()

    DisposableEffect(uid) {
        if (uid == null) {
            onDispose { }
        } else {
            val ref = FirebaseDatabase.getInstance().getReference("users/$uid/rewards/luckyBox")
            val listener = object : ValueEventListener {
                override fun onDataChange(snap: DataSnapshot) {
                    val today = LuckyBoxRules.today()
                    var remote = LuckyBoxStore.fromSnapshot(snap)
                    if (remote.sessionDate != today || remote.adBoxes.size != LuckyBoxRules.AD_BOX_COUNT) {
                        sessionReady = false
                        if (resetting) return
                        remote = remote.copy(
                            sessionDate = today,
                            adBoxes = LuckyBoxRules.randomAdBoxes(),
                            opened = emptyMap(),
                        )
                        resetting = true
                        LuckyBoxStore.resetSession(uid, remote) { error ->
                            resetting = false
                            if (error != null) {
                                message = error
                            } else {
                                state = remote
                                sessionReady = true
                                message = ""
                            }
                        }
                    } else {
                        resetting = false
                        state = remote
                        sessionReady = true
                    }
                }

                override fun onCancelled(error: DatabaseError) {
                    sessionReady = false
                    message = "Lucky Box gagal dimuat: ${error.message}"
                }
            }
            ref.addValueEventListener(listener)
            onDispose { ref.removeEventListener(listener) }
        }
    }

    fun showResult(result: LuckyBoxResult) {
        revealingBox = result.box
        scope.launch {
            kotlinx.coroutines.delay(760)
            revealingBox = null
            popup = result
        }
    }

    fun commit(prepared: LuckyBoxStore.PreparedBox) {
        LuckyBoxStore.claim(uid, prepared) { result ->
            when (result) {
                is LuckyBoxStore.ClaimResult.Success -> {
                    state = state?.let { current ->
                        current.copy(
                            opened = current.opened + (prepared.box to result.result),
                            history = (current.history + result.result).takeLast(LuckyBoxRules.MAX_HISTORY),
                        )
                    }
                    adPending = false
                    pendingBox = null
                    showResult(result.result)
                }
                is LuckyBoxStore.ClaimResult.Denied -> {
                    adPending = false
                    pendingBox = null
                    message = result.message
                }
            }
        }
    }

    fun openBox(index: Int) {
        if (adPending || revealingBox != null) return
        val current = state ?: return
        message = ""
        when (val prepared = LuckyBoxStore.prepare(current, index)) {
            is LuckyBoxStore.PrepareResult.Denied -> message = prepared.message
            is LuckyBoxStore.PrepareResult.Ready -> {
                val box = prepared.prepared
                if (!box.requiresAd) {
                    commit(box)
                } else {
                    pendingBox = box
                    adPending = true
                    ad.show(
                        onReward = {
                            if (pendingBox == box) {
                                pendingBox = null
                                adPending = false
                                commit(box)
                            }
                        },
                        onUnavailable = { reason ->
                            if (pendingBox == box) {
                                pendingBox = null
                                adPending = false
                                message = reason
                            }
                        },
                        onDismissed = {
                            if (pendingBox == box) {
                                pendingBox = null
                                adPending = false
                                message = "Hadiah tidak diberikan karena tayangan belum selesai."
                            }
                        },
                    )
                }
            }
        }
    }

    if (state == null || !sessionReady) {
        WhiteCard {
            Text(
                message.ifBlank { "Memuat Lucky Box..." },
                color = if (message.isBlank()) PointaskMuted else Color(0xFFC62828),
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold,
            )
        }
        return
    }
    val current = state!!

    WhiteCard {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("🎁 Lucky Box", color = Ink, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold)
                Text(
                    "Pilih kotak, buka, dan menangkan hadiah poin.",
                    color = PointaskMuted,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
            Art(R.drawable.bonus_lucky, 82.dp)
        }
        Row(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
                .background(Brush.horizontalGradient(listOf(Color(0xFFF3EEFF), Color(0xFFFFF4D8))))
                .padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text("Saldo Poin", color = PointaskMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                Text(Rewards.formatPoints(rewardState.points), color = Brand, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
            }
            Column(horizontalAlignment = Alignment.End) {
                Text("Kesempatan", color = PointaskMuted, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                Text(
                    "${current.chances}/${LuckyBoxRules.BOX_COUNT}",
                    color = Color(0xFF7A2BE2),
                    fontSize = 17.sp,
                    fontWeight = FontWeight.ExtraBold,
                )
            }
        }
        LuckyBoxGrid(
            state = current,
            revealingBox = revealingBox,
            enabled = !adPending && revealingBox == null,
            onOpen = ::openBox,
        )
        Text(
            text = when {
                current.chances <= 0 -> "Semua kesempatan hari ini sudah dipakai. Kembali besok."
                adPending -> "Selesaikan tayangan sampai selesai untuk membuka kotak."
                revealingBox != null -> "Membuka kotak..."
                message.isNotBlank() -> message
                else -> "Pilih kotak yang masih tertutup."
            },
            color = when {
                message.isNotBlank() && current.chances > 0 -> Color(0xFFC62828)
                current.chances <= 0 -> Color(0xFFB45309)
                else -> PointaskMuted
            },
            fontSize = 10.5.sp,
            fontWeight = FontWeight.SemiBold,
            textAlign = TextAlign.Center,
            modifier = Modifier.fillMaxWidth(),
        )
    }
    LuckyBoxHistory(current.history)
    popup?.let { result ->
        LuckyBoxResultDialog(result) { popup = null }
    }
}

@Composable
private fun LuckyBoxGrid(
    state: LuckyBoxState,
    revealingBox: Int?,
    enabled: Boolean,
    onOpen: (Int) -> Unit,
) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        (0 until LuckyBoxRules.BOX_COUNT).chunked(3).forEach { indexes ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                indexes.forEach { index ->
                    LuckyBoxTile(
                        index = index,
                        result = state.opened[index],
                        revealing = revealingBox == index,
                        enabled = enabled && !state.opened.containsKey(index) && state.chances > 0,
                        modifier = Modifier.weight(1f),
                        onClick = { onOpen(index) },
                    )
                }
            }
        }
    }
}

@Composable
private fun LuckyBoxTile(
    index: Int,
    result: LuckyBoxResult?,
    revealing: Boolean,
    enabled: Boolean,
    modifier: Modifier,
    onClick: () -> Unit,
) {
    val opening by animateFloatAsState(
        targetValue = if (revealing) 1f else 0f,
        animationSpec = tween(
            durationMillis = 720,
            easing = CubicBezierEasing(0.34f, 1.56f, 0.64f, 1f),
        ),
        label = "luckyBoxOpening",
    )
    val shown = result != null && !revealing
    val shape = RoundedCornerShape(14.dp)
    val background = when {
        shown && result?.prize?.zonk == true -> Brush.verticalGradient(listOf(Color(0xFFFFE8E8), Color(0xFFFFC9C9)))
        shown -> Brush.verticalGradient(listOf(Color(0xFFFFF7D6), Color(0xFFFFD65C)))
        else -> Brush.verticalGradient(listOf(Color(0xFFF8F5FF), Color(0xFFE7E0FF)))
    }
    val border = when {
        shown && result?.prize?.zonk == true -> Color(0xFFE85D75)
        shown -> Color(0xFFFFB300)
        else -> Color(0x22000000)
    }

    Box(
        modifier.aspectRatio(0.92f)
            .graphicsLayer {
                val scale = 1f + 0.14f * opening
                scaleX = scale
                scaleY = scale
                rotationZ = 4f * sin(opening * Math.PI * 3.0).toFloat()
            }
            .clip(shape)
            .background(background)
            .border(1.5.dp, border, shape)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(4.dp),
        contentAlignment = Alignment.Center,
    ) {
        if (shown && result != null) {
            Column(
                Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                if (result.prize.zonk) {
                    Text("😵", fontSize = 25.sp)
                    Text("ZONK", color = Color(0xFFB42318), fontSize = 12.sp, fontWeight = FontWeight.ExtraBold)
                } else {
                    Image(
                        painterResource(R.drawable.art_coins),
                        null,
                        Modifier.height(30.dp),
                        contentScale = ContentScale.Fit,
                    )
                    Text(
                        "+${Rewards.formatPoints(result.prize.points)}",
                        color = Color(0xFF8A4B00),
                        fontSize = 13.sp,
                        fontWeight = FontWeight.ExtraBold,
                    )
                }
                Text(
                    "Kotak ${index + 1}",
                    color = Ink,
                    fontSize = 8.sp,
                    fontWeight = FontWeight.SemiBold,
                )
            }
        } else {
            Column(
                Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Image(
                    painterResource(R.drawable.art_gift),
                    null,
                    Modifier.fillMaxWidth().weight(1f),
                    contentScale = ContentScale.Fit,
                )
                Text(
                    if (revealing) "Membuka..." else "Kotak ${index + 1}",
                    color = Ink,
                    fontSize = 8.sp,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
        if (revealing) {
            Box(
                Modifier.matchParentSize().background(
                    Brush.radialGradient(
                        listOf(Color.White.copy(alpha = .38f), Color.Transparent),
                    ),
                ),
            )
            Text("✨", Modifier.align(Alignment.TopEnd).padding(2.dp), fontSize = 14.sp)
        }
    }
}

@Composable
private fun LuckyBoxHistory(history: List<LuckyBoxResult>) {
    WhiteCard {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("🕘 Riwayat Lucky Box", Modifier.weight(1f), color = Ink, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold)
            Text("${history.size} hadiah", color = PointaskMuted, fontSize = 9.5.sp, fontWeight = FontWeight.Bold)
        }
        if (history.isEmpty()) {
            Text("Belum ada hadiah. Buka kotak pertamamu!", color = PointaskMuted, fontSize = 11.sp)
        } else {
            history.takeLast(8).reversed().forEach { result ->
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(11.dp)).background(Page_)
                        .padding(horizontal = 7.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(if (result.prize.zonk) "😵" else "🪙", fontSize = 16.sp)
                    Column(Modifier.weight(1f).padding(horizontal = 6.dp)) {
                        Text(result.prize.label, color = Ink, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
                        Text(historyTime(result), color = PointaskMuted, fontSize = 8.5.sp)
                    }
                    Text(
                        if (result.prize.zonk) "ZONK" else "+${Rewards.formatPoints(result.prize.points)}",
                        color = if (result.prize.zonk) Color(0xFFC62828) else Color(0xFF178A3A),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.ExtraBold,
                    )
                }
            }
        }
    }
}

@Composable
private fun LuckyBoxResultDialog(result: LuckyBoxResult, onDismiss: () -> Unit) {
    PointaskDialog(
        title = if (result.prize.zonk) "ZONK" else "Hadiah Lucky Box",
        confirmText = if (result.prize.zonk) "Tutup" else "Ambil",
        onConfirm = onDismiss,
        onDismiss = onDismiss,
        cancelText = null,
    ) {
        Column(
            Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(7.dp),
        ) {
            if (result.prize.zonk) {
                Text("😵", fontSize = 43.sp)
                Text("Belum beruntung", color = Ink, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
                Text("Kotak ini ZONK. Coba kotak lain.", color = PointaskMuted, fontSize = 12.sp, textAlign = TextAlign.Center)
            } else {
                Art(R.drawable.art_coins, 92.dp)
                Text(
                    "+${Rewards.formatPoints(result.prize.points)} Poin",
                    color = Brand,
                    fontSize = 24.sp,
                    fontWeight = FontWeight.ExtraBold,
                )
                Text("Hadiah sudah masuk ke saldo utama.", color = PointaskMuted, fontSize = 12.sp, textAlign = TextAlign.Center)
            }
        }
    }
}

private fun historyTime(result: LuckyBoxResult): String {
    val formatter = SimpleDateFormat("dd MMM • HH:mm", Locale("id", "ID"))
    val value = if (result.at > 0L) result.at else System.currentTimeMillis()
    return formatter.format(Date(value))
}
