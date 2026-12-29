package com.altomedia.pointask

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Email
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import coil.compose.AsyncImage
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ServerValue
import com.google.firebase.database.ValueEventListener
import kotlinx.coroutines.launch
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

private val CardShape = RoundedCornerShape(18.dp)
private val HeaderShape = RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp)
private val RowBlue = Color(0xFF2F6BFF)
private val GoldBrown = Color(0xFF6B3D00)
private val Muted = Color(0xFF6F6C8A)
private val DividerColor = Color(0xFFE9E7F7)
private val BankOptions = listOf(
    "BCA", "BRI", "BNI", "Mandiri", "CIMB Niaga", "Permata", "Danamon", "BSI", "BTN", "BJB",
    "Bank Mega", "OCBC", "Panin", "Maybank", "Bank Sinarmas", "Bank Jago", "SeaBank", "blu",
    "Allo Bank", "Neo Bank", "Bank DKI", "Bank Jatim", "Bank Sumsel Babel", "Bank Kalsel",
    "Bank Muamalat", "Bank BTPN", "Bank UOB", "Bank Bukopin", "Bank MNC", "Bank Commonwealth",
)

private data class ProfileNumbers(
    val points: Long = 0,
    val tasks: Long = 0,
    val referrals: Long = 0,
    val checkins: Long = 0,
    val redeemed: Long = 0,
    val unread: Long = 0,
)

private fun DataSnapshot.number(path: String) = (child(path).value as? Number)?.toLong() ?: 0L

private fun Long.grouped() = NumberFormat.getIntegerInstance(Locale("id", "ID")).format(this)

@Composable
fun ProfilPage(back: () -> Unit, history: () -> Unit) {
    val user = rememberUser() ?: return
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val userRef = remember(user.uid) { FirebaseDatabase.getInstance().getReference("users/${user.uid}") }
    var name by remember(user.uid) { mutableStateOf(user.displayName.orEmpty()) }
    var phone by remember(user.uid) { mutableStateOf("") }
    var payout by remember(user.uid) { mutableStateOf(PayoutAccount()) }
    var numbers by remember(user.uid) { mutableStateOf(ProfileNumbers()) }
    var editing by remember { mutableStateOf(false) }
    var leaving by remember { mutableStateOf(false) }
    var help by remember { mutableStateOf(false) }
    var settings by remember { mutableStateOf(false) }
    var checkingUpdate by remember { mutableStateOf(false) }
    var updateMessage by remember { mutableStateOf("") }
    var release by remember { mutableStateOf<Release?>(null) }
    var info by remember { mutableStateOf<Pair<String, String>?>(null) }

    DisposableEffect(userRef) {
        val listener = object : ValueEventListener {
            override fun onDataChange(snap: DataSnapshot) {
                snap.child("profile/name").getValue(String::class.java)?.let { name = it }
                snap.child("profile/whatsapp").getValue(String::class.java)?.let { phone = it }
                payout = snap.child("payout").toPayoutAccount()
                numbers = ProfileNumbers(
                    points = if (snap.child("rewards/points").exists()) snap.number("rewards/points") else snap.number("points"),
                    tasks = snap.number("stats/tasksDone"),
                    referrals = snap.child("referrals").childrenCount,
                    checkins = if (snap.child("rewards/checkinCount").exists()) snap.number("rewards/checkinCount") else snap.child("checkins").childrenCount,
                    redeemed = snap.child("redemptions").childrenCount,
                    unread = snap.child("notifications").children.count { it.child("read").value != true }.toLong(),
                )
            }

            override fun onCancelled(error: DatabaseError) {
                info = "Profil" to "Profil gagal dimuat: ${error.message}"
            }
        }
        userRef.addValueEventListener(listener)
        onDispose { userRef.removeEventListener(listener) }
    }

    val joined = remember(user.uid) {
        user.metadata?.creationTimestamp?.let {
            SimpleDateFormat("d MMMM yyyy", Locale("id", "ID"))
                .apply { timeZone = TimeZone.getTimeZone("Asia/Jakarta") }
                .format(Date(it))
        } ?: "-"
    }

    Column(Modifier.fillMaxWidth()) {
        Box(Modifier.fillMaxWidth().clip(HeaderShape)) {
            ProfileHeaderBackground(Modifier.matchParentSize())
            Column(Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
                ProfilTopBar(
                    back = back,
                    unread = numbers.unread,
                    bell = { info = "Notifikasi" to "Belum ada notifikasi." },
                    onSettings = { settings = true },
                )
                HeroCard(
                    user = user,
                    name = name,
                    numbers = numbers,
                    modifier = Modifier.padding(horizontal = 12.dp),
                )
            }
        }
        Column(Modifier.padding(horizontal = 10.dp, vertical = 8.dp), Arrangement.spacedBy(8.dp)) {
            InfoCard(name = name, email = user.email.orEmpty(), phone = phone, joined = joined) { editing = true }
            PayoutCard(payout) { editing = true }
            StatsCard(numbers)
            MenuCard(history = history, onHelp = { help = true }) { title, body -> info = title to body }
            AdBanner()
            LogoutButton { leaving = true }
            Spacer(Modifier.height(2.dp))
        }
    }

    if (editing) {
        var newName by remember { mutableStateOf(name) }
        var newPhone by remember { mutableStateOf(phone) }
        var payoutMethod by remember { mutableStateOf(payout.method) }
        var bankName by remember { mutableStateOf(payout.bank) }
        var accountNumber by remember { mutableStateOf(payout.number) }
        var accountName by remember { mutableStateOf(payout.name) }
        var saving by remember { mutableStateOf(false) }
        var error by remember { mutableStateOf("") }
        PointaskDialog(
            title = "Edit Informasi Akun",
            confirmText = if (saving) "Menyimpan..." else "Simpan",
            onConfirm = {
                val wa = PointRules.normalizeWhatsapp(newPhone)
                val method = PayoutMethod.fromKey(payoutMethod)
                val holder = accountName.trim()
                val bank = bankName.trim()
                val number = when {
                    method == null -> ""
                    method.bank -> accountNumber.filter(Char::isDigit)
                    else -> PointRules.normalizeWhatsapp(accountNumber).orEmpty()
                }
                when {
                    newName.isBlank() || wa == null ->
                        error = "Isi nama dan nomor WhatsApp yang valid (08...)."
                    method != null && holder.isBlank() ->
                        error = "Nama pemilik rekening wajib diisi."
                    method != null && method.bank && bank.isBlank() ->
                        error = "Pilih bank terlebih dahulu."
                    method != null && method.bank && number.length !in 6..20 ->
                        error = "Nomor rekening harus 6–20 digit."
                    method != null && !method.bank && number.isEmpty() ->
                        error = "Nomor ${method.label} tidak valid (08...)."
                    else -> {
                        saving = true
                        error = ""
                        val profile = mapOf(
                            "name" to newName.trim(),
                            "email" to user.email,
                            "whatsapp" to wa,
                            "photo" to user.photoUrl?.toString().orEmpty(),
                            "updatedAt" to ServerValue.TIMESTAMP,
                        )
                        val updates = mutableMapOf<String, Any>("profile" to profile)
                        fun saveProfile() {
                            userRef.updateChildren(updates)
                                .addOnSuccessListener {
                                    name = newName.trim()
                                    phone = wa
                                    if (method != null) payout = PayoutAccount(method.key, if (method.bank) bank else "", number, holder)
                                    editing = false
                                }
                                .addOnFailureListener { saving = false; error = "Gagal menyimpan: ${it.localizedMessage}" }
                        }
                        if (method == null) {
                            saveProfile()
                        } else {
                            val payoutBank = if (method.bank) bank else ""
                            val accountKey = payoutAccountKey(method.key, payoutBank, number)
                            updates["payout"] = mapOf(
                                "method" to method.key,
                                "bank" to payoutBank,
                                "number" to number,
                                "name" to holder,
                                "accountKey" to accountKey,
                                "updatedAt" to ServerValue.TIMESTAMP,
                            )
                            PayoutStore.claim(user.uid, method, payoutBank, number, holder) { result ->
                                when (result) {
                                    is PayoutStore.ClaimResult.Success -> saveProfile()
                                    is PayoutStore.ClaimResult.Duplicate -> {
                                        saving = false
                                        error = "REKENING SUDAH DIGUNAKAN"
                                    }
                                    is PayoutStore.ClaimResult.Error -> {
                                        saving = false
                                        error = result.message
                                    }
                                }
                            }
                        }
                    }
                }
            },
            onDismiss = { if (!saving) editing = false },
            cancelText = "Batal",
            onCancel = { if (!saving) editing = false },
            confirmEnabled = !saving,
            cancelEnabled = !saving,
            dismissible = !saving,
        ) {
            val fieldColors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = PointaskBlue,
                unfocusedBorderColor = Color(0xFF9CC8F0),
                focusedLabelColor = PointaskBlue,
                unfocusedLabelColor = PointaskMuted,
                cursorColor = PointaskBlue,
            )
            OutlinedTextField(
                newName, { newName = it.take(80) },
                modifier = Modifier.fillMaxWidth(), label = { Text("Nama") }, singleLine = true, colors = fieldColors,
            )
            OutlinedTextField(
                newPhone, { newPhone = it.take(20) },
                modifier = Modifier.fillMaxWidth(), label = { Text("Nomor WhatsApp") }, singleLine = true,
                colors = fieldColors,
            )
            Text(
                "INFORMASI REKENING", Modifier.fillMaxWidth().padding(top = 2.dp),
                color = PointaskMuted, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold,
            )
            PayoutPicker(payoutMethod) { picked ->
                payoutMethod = picked.key
                if (!picked.bank) bankName = ""
            }
            val method = PayoutMethod.fromKey(payoutMethod)
            if (method == null) {
                Text("Pilih jenis rekening untuk penukaran poin.", color = PointaskMuted, fontSize = 11.sp)
            } else {
                if (method.bank) {
                    val bankOptions = remember(bankName) {
                        if (bankName.isBlank() || bankName in BankOptions) BankOptions else listOf(bankName) + BankOptions
                    }
                    BankDropdown(bankName, bankOptions) { bankName = it }
                }
                OutlinedTextField(
                    accountNumber,
                    {
                        accountNumber = if (method.bank) {
                            it.filter { ch -> ch.isDigit() || ch == ' ' || ch == '-' }.take(24)
                        } else {
                            it.filter { ch -> ch.isDigit() || ch == '+' || ch == ' ' || ch == '-' }.take(20)
                        }
                    },
                    modifier = Modifier.fillMaxWidth(),
                    label = { Text(if (method.bank) "Nomor Rekening *" else "Nomor ${method.label} *") },
                    singleLine = true, colors = fieldColors,
                )
                OutlinedTextField(
                    accountName, { accountName = it.take(80) },
                    modifier = Modifier.fillMaxWidth(), label = { Text("Nama Pemilik Rekening *") },
                    singleLine = true, colors = fieldColors,
                )
                Text(
                    "Rekening ini otomatis dipakai saat penukaran poin.",
                    color = PointaskMuted, fontSize = 10.sp,
                )
            }
            if (error.isNotEmpty()) Text(error, color = Color(0xFFC62828), fontSize = 12.sp)
        }
    }
    if (leaving) PointaskDialog(
        title = "Keluar dari Akun",
        confirmText = "Keluar",
        onConfirm = {
            leaving = false
            val manager = CredentialManager.create(context)
            scope.launch {
                runCatching { manager.clearCredentialState(ClearCredentialStateRequest()) }
                FirebaseAuth.getInstance().signOut()
            }
        },
        onDismiss = { leaving = false },
        cancelText = "Batal",
    ) { Text("Keluar dari akun ini?") }
    info?.let { (title, body) ->
        PointaskDialog(
            title = title,
            confirmText = "Mengerti",
            onConfirm = { info = null },
            onDismiss = { info = null },
            cancelText = null,
        ) { Text(body) }
    }
    if (settings) SettingsDialog(
        checking = checkingUpdate,
        message = updateMessage,
        version = "${BuildConfig.VERSION_NAME} (build ${BuildConfig.VERSION_CODE})",
        onClose = { settings = false },
        onAbout = { settings = false; info = Page.ABOUT.title to Page.ABOUT.body },
        onPrivacy = { settings = false; info = Page.PRIVACY.title to Page.PRIVACY.body },
        onDisclaimer = { settings = false; info = Page.DISCLAIMER.title to Page.DISCLAIMER.body },
        onContact = { settings = false; contact(context) },
        onCheckUpdate = {
            if (!checkingUpdate) {
                if (!BuildConfig.OTA) {
                    settings = false
                    openStore(context)
                } else {
                    checkingUpdate = true
                    updateMessage = ""
                    scope.launch {
                        latestRelease()
                            .onSuccess {
                                if (it.code > BuildConfig.VERSION_CODE) {
                                    settings = false
                                    release = it
                                } else {
                                    updateMessage = "Aplikasi sudah versi terbaru."
                                }
                            }
                            .onFailure {
                                updateMessage = "Gagal memeriksa pembaruan: ${it.message ?: "tidak diketahui"}"
                            }
                        checkingUpdate = false
                    }
                }
            }
        },
    )
    release?.let { UpdateDialog(it) { release = null } }
    if (help) PointaskDialog(
        title = "Bantuan & Dukungan",
        confirmText = "Email",
        onConfirm = { help = false; contact(context) },
        onDismiss = { help = false },
        cancelText = "Tutup",
    ) {
        Text("Hubungi tim support PoinTask atau periksa pembaruan aplikasi.")
        CheckUpdateButton { openStore(context) }
        Text(
            "Versi ${BuildConfig.VERSION_NAME} (build ${BuildConfig.VERSION_CODE})",
            color = PointaskMuted, fontSize = 11.sp,
        )
    }
}

@Composable
private fun ProfilTopBar(back: () -> Unit, unread: Long, bell: () -> Unit, onSettings: () -> Unit) {
    Box(
        Modifier.fillMaxWidth().statusBarsPadding().padding(horizontal = 10.dp, vertical = 4.dp).height(36.dp),
        contentAlignment = Alignment.Center,
    ) {
        BackButton(back, Modifier.align(Alignment.CenterStart).size(36.dp))
        Text("Profil", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
        Row(
            Modifier.align(Alignment.CenterEnd),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Box(
                Modifier.size(34.dp).clickable(onClick = onSettings),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Filled.Settings,
                    contentDescription = "Pengaturan",
                    tint = Color.White,
                    modifier = Modifier.size(22.dp),
                )
            }
            Box(Modifier.size(34.dp).clickable(onClick = bell), contentAlignment = Alignment.Center) {
                Image(painterResource(R.drawable.prof_bell), "Notifikasi", Modifier.size(26.dp))
                if (unread > 0) Box(
                    Modifier.align(Alignment.TopEnd).offset(x = 3.dp, y = (-2).dp).size(15.dp)
                        .clip(CircleShape).background(Color(0xFFE53935)).border(1.5.dp, Color.White, CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        if (unread > 9) "9+" else unread.toString(), color = Color.White,
                        fontSize = 8.sp, fontWeight = FontWeight.Bold, maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
private fun SettingsDialog(
    checking: Boolean,
    message: String,
    version: String,
    onClose: () -> Unit,
    onAbout: () -> Unit,
    onPrivacy: () -> Unit,
    onDisclaimer: () -> Unit,
    onContact: () -> Unit,
    onCheckUpdate: () -> Unit,
) {
    PointaskDialog(
        title = "Pengaturan",
        confirmText = "Tutup",
        onConfirm = onClose,
        onDismiss = onClose,
        cancelText = null,
    ) {
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            SettingsRow(Icons.Filled.Info, "About", "Tentang PoinTask", onAbout)
            SettingsRow(Icons.Filled.Lock, "Privacy", "Kebijakan privasi", onPrivacy)
            SettingsRow(Icons.Filled.Warning, "Disclaimer", "Ketentuan penggunaan poin", onDisclaimer)
            SettingsRow(Icons.Filled.Email, "Contact", "Hubungi tim support", onContact)
            SettingsRow(
                Icons.Filled.Refresh,
                if (checking) "Memeriksa pembaruan..." else "Periksa Pembaruan",
                "Cek versi terbaru aplikasi",
                onCheckUpdate,
                enabled = !checking,
            )
            if (checking) LinearProgressIndicator(
                Modifier.fillMaxWidth().padding(horizontal = 6.dp).height(3.dp),
                color = PointaskBlue,
                trackColor = Color(0xFFCBE6FF),
            )
            if (message.isNotEmpty()) Text(
                message,
                color = if (message.startsWith("Gagal")) Color(0xFFC62828) else Muted,
                fontSize = 10.sp,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
            )
            HorizontalDivider(Modifier.padding(horizontal = 2.dp, vertical = 2.dp), color = DividerColor)
            SettingsRow(Icons.Filled.Info, "Versi Aplikasi", version)
        }
    }
}

@Composable
private fun SettingsRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    onClick: (() -> Unit)? = null,
    enabled: Boolean = true,
) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp))
            .then(
                if (onClick != null) Modifier.clickable(enabled = enabled, onClick = onClick)
                else Modifier
            )
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier.size(30.dp).clip(CircleShape).background(PointaskBlue.copy(alpha = .1f)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, null, tint = PointaskBlue.copy(alpha = if (enabled) 1f else .45f), modifier = Modifier.size(17.dp))
        }
        Column(Modifier.weight(1f).padding(horizontal = 8.dp)) {
            Text(
                title, color = Ink.copy(alpha = if (enabled) 1f else .55f),
                fontSize = 12.5.sp, fontWeight = FontWeight.ExtraBold,
            )
            Text(subtitle, color = Muted, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        if (onClick != null) Icon(
            Icons.AutoMirrored.Filled.KeyboardArrowRight, null,
            tint = Ink.copy(alpha = if (enabled) .55f else .25f),
            modifier = Modifier.size(17.dp),
        )
    }
}

@Composable
private fun HeroCard(user: FirebaseUser, name: String, numbers: ProfileNumbers, modifier: Modifier = Modifier) {
    Column(
        modifier.fillMaxWidth().clip(RoundedCornerShape(26.dp))
            .background(Brush.linearGradient(listOf(Color(0x3DFFFFFF), Color(0x14FFFFFF))))
            .border(1.dp, Color(0x55FFFFFF), RoundedCornerShape(26.dp))
            .padding(9.dp),
        verticalArrangement = Arrangement.spacedBy(7.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Avatar(user.photoUrl)
            Column(Modifier.weight(1f).padding(start = 8.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        name.ifBlank { "Pengguna" }, Modifier.weight(1f), color = Color.White,
                        fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                    VerifiedBadge(Modifier.padding(start = 5.dp).size(15.dp))
                }
                Text(
                    user.email.orEmpty(), color = Color.White.copy(alpha = 0.92f), fontSize = 11.sp,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                MemberVipPill()
            }
            Image(painterResource(R.drawable.prof_logo), null, Modifier.size(56.dp).padding(start = 2.dp))
        }
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp)) {
            StatMini("Saldo Poin", numbers.points.grouped(), Brush.linearGradient(listOf(Color(0xFF2233AE), Color(0xFF2F53E8)))) {
                Image(painterResource(R.drawable.art_coins), null, Modifier.size(24.dp))
            }
            StatMini("Total Tugas", numbers.tasks.toString(), Brush.linearGradient(listOf(Color(0xFF1E63F0), Color(0xFF3FA4FF)))) {
                Image(painterResource(R.drawable.art_calendar), null, Modifier.size(24.dp))
            }
            StatMini("Referral", numbers.referrals.toString(), Brush.linearGradient(listOf(Color(0xFF6A2FD8), Color(0xFF9A5CFF)))) {
                PeopleGlyph(Modifier.size(24.dp), color = Color(0xFFE9DCFF))
            }
        }
    }
}

@Composable
private fun Avatar(photo: android.net.Uri?) {
    Box(Modifier.width(84.dp).height(92.dp), contentAlignment = Alignment.TopCenter) {
        Box(
            Modifier.padding(top = 6.dp).size(76.dp)
                .border(3.dp, Brush.sweepGradient(listOf(Gold, Color(0xFFFF8AD8), Violet, Gold)), CircleShape)
                .padding(3.dp),
        ) {
            AsyncImage(
                photo, "Foto profil",
                Modifier.fillMaxSize().clip(CircleShape).background(Color(0xFF2438B8)),
                contentScale = ContentScale.Crop,
            )
        }
        Image(
            painterResource(R.drawable.art_crown), null,
            Modifier.align(Alignment.TopStart).offset(x = 2.dp, y = (-2).dp).size(32.dp),
        )
        Box(
            Modifier.align(Alignment.BottomCenter).clip(CircleShape)
                .background(Brush.verticalGradient(listOf(Color(0xFFFFE082), Color(0xFFFFB300))))
                .border(2.dp, Color.White, CircleShape).padding(horizontal = 10.dp, vertical = 1.dp),
        ) { Text("VIP", color = GoldBrown, fontSize = 10.sp, fontWeight = FontWeight.Black) }
    }
}

@Composable
private fun MemberVipPill() {
    Row(
        Modifier.clip(CircleShape)
            .background(Brush.horizontalGradient(listOf(Color(0xFF6B2FD8), Color(0xFF9A5CFF))))
            .border(1.dp, Color(0x66FFFFFF), CircleShape)
            .padding(start = 6.dp, end = 10.dp, top = 3.dp, bottom = 3.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Image(painterResource(R.drawable.art_crown), null, Modifier.size(16.dp))
        Text(
            "Member VIP", color = Color.White, fontSize = 11.sp, fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(start = 4.dp),
        )
    }
}

@Composable
private fun RowScope.StatMini(label: String, value: String, brush: Brush, icon: @Composable () -> Unit) {
    Row(
        Modifier.weight(1f).height(46.dp).clip(RoundedCornerShape(14.dp)).background(brush)
            .border(1.dp, Color(0x44FFFFFF), RoundedCornerShape(14.dp)).padding(horizontal = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(24.dp), contentAlignment = Alignment.Center) { icon() }
        Column(Modifier.padding(start = 3.dp)) {
            Text(
                label, color = Color.White.copy(alpha = 0.9f), fontSize = 8.sp,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            Text(value, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
        }
    }
}

@Composable
private fun PayoutPicker(selected: String, onSelect: (PayoutMethod) -> Unit) {
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        PayoutMethod.entries.forEach { method ->
            val on = method.key == selected
            Column(
                Modifier.width(64.dp).clip(RoundedCornerShape(12.dp))
                    .background(if (on) Color(0xFFEDE9FF) else Color.White)
                    .border(if (on) 2.dp else 1.dp, if (on) Brand else Color(0xFFD8D4F0), RoundedCornerShape(12.dp))
                    .clickable { onSelect(method) }.padding(vertical = 5.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Image(painterResource(method.logo), method.label, Modifier.size(34.dp))
                Text(
                    method.label, color = if (on) Brand else Ink, fontSize = 9.sp,
                    fontWeight = FontWeight.Bold, maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun BankDropdown(selected: String, options: List<String>, onSelect: (String) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(4.dp)
    Box(Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().height(56.dp)
                .clip(shape)
                .border(1.dp, if (expanded) PointaskBlue else Color(0xFF9CC8F0), shape)
                .clickable { expanded = true }
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    "Bank *", color = if (expanded) PointaskBlue else PointaskMuted,
                    fontSize = 10.sp, fontWeight = FontWeight.Medium,
                )
                Text(
                    selected.ifBlank { "Pilih bank" },
                    color = if (selected.isBlank()) PointaskMuted else Ink,
                    fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(Icons.Filled.ArrowDropDown, null, tint = PointaskBlue)
        }
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            modifier = Modifier.widthIn(min = 220.dp, max = 320.dp),
        ) {
            options.forEach { bank ->
                DropdownMenuItem(
                    text = {
                        Text(
                            bank, fontSize = 13.sp,
                            fontWeight = if (bank == selected) FontWeight.ExtraBold else FontWeight.Normal,
                        )
                    },
                    onClick = { onSelect(bank); expanded = false },
                    trailingIcon = if (bank == selected) {
                        { Icon(Icons.Filled.Check, null, tint = PointaskBlue, modifier = Modifier.size(17.dp)) }
                    } else null,
                )
            }
        }
    }
}

@Composable
private fun PayoutCard(payout: PayoutAccount, edit: () -> Unit) {
    val method = payout.type
    Column(
        Modifier.fillMaxWidth().shadow(5.dp, CardShape).clip(CardShape).background(Color.White)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(28.dp).clip(RoundedCornerShape(8.dp))
                    .background(Brush.linearGradient(listOf(Color(0xFF3B9CFF), Color(0xFF1D4ED8)))),
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Filled.Info, null, tint = Color.White, modifier = Modifier.size(17.dp)) }
            Text(
                "Informasi Rekening", Modifier.padding(start = 7.dp).weight(1f), color = Ink,
                fontSize = 14.sp, fontWeight = FontWeight.ExtraBold,
            )
            Row(
                Modifier.clip(CircleShape)
                    .background(Brush.horizontalGradient(listOf(Color(0xFF3B9CFF), Color(0xFF1D4ED8))))
                    .clickable(onClick = edit).padding(horizontal = 10.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Filled.Edit, null, tint = Color.White, modifier = Modifier.size(12.dp))
                Text(
                    "Edit", color = Color.White, fontSize = 10.5.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(start = 3.dp),
                )
            }
        }
        HorizontalDivider(color = DividerColor)
        if (method != null && payout.isConfigured) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Image(painterResource(method.logo), method.label, Modifier.size(38.dp))
                Column(Modifier.padding(start = 8.dp)) {
                    Text(payout.label, color = Ink, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold)
                    Text(payout.name, color = Ink, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold)
                    Text(payout.maskedNumber(), color = PointaskMuted, fontSize = 11.sp)
                }
            }
            Text("Rekening ini otomatis dipakai saat penukaran poin.", color = PointaskMuted, fontSize = 10.sp)
        } else {
            Text("Belum diatur. Lengkapi rekening untuk penukaran poin.", color = PointaskMuted, fontSize = 11.sp)
        }
    }
}

@Composable
private fun InfoCard(name: String, email: String, phone: String, joined: String, edit: () -> Unit) {
    Column(
        Modifier.fillMaxWidth().shadow(5.dp, CardShape).clip(CardShape).background(Color.White)
            .padding(horizontal = 10.dp, vertical = 8.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(28.dp).clip(RoundedCornerShape(8.dp))
                    .background(Brush.linearGradient(listOf(Color(0xFF8B4DFF), Color(0xFF4B16B8)))),
                contentAlignment = Alignment.Center,
            ) { Icon(Icons.Filled.Person, null, tint = Color.White, modifier = Modifier.size(17.dp)) }
            Text(
                "Informasi Akun", Modifier.padding(start = 7.dp).weight(1f), color = Ink,
                fontSize = 14.sp, fontWeight = FontWeight.ExtraBold,
            )
            Row(
                Modifier.clip(CircleShape)
                    .background(Brush.horizontalGradient(listOf(Color(0xFF3B9CFF), Color(0xFF1D4ED8))))
                    .clickable(onClick = edit).padding(horizontal = 10.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Filled.Edit, null, tint = Color.White, modifier = Modifier.size(12.dp))
                Text(
                    "Edit", color = Color.White, fontSize = 10.5.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(start = 3.dp),
                )
            }
        }
        HorizontalDivider(Modifier.padding(vertical = 5.dp), color = DividerColor)
        InfoRow(Icons.Filled.Person, "Nama Lengkap", name, RowBlue)
        RowDivider()
        InfoRow(Icons.Filled.Email, "Email", email, RowBlue)
        RowDivider()
        InfoRow(Icons.Filled.Phone, "No. HP", phone.ifEmpty { "Belum diisi" }, RowBlue)
        RowDivider()
        InfoRow(Icons.Filled.Star, "Status Akun", null, Color(0xFFFFB300), active = true)
        RowDivider()
        InfoRow(Icons.Filled.DateRange, "Bergabung Sejak", joined, RowBlue)
    }
}

@Composable
private fun RowDivider() = HorizontalDivider(Modifier.padding(horizontal = 2.dp), color = DividerColor)

@Composable
private fun InfoRow(icon: ImageVector, label: String, value: String?, tint: Color, active: Boolean = false) {
    Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(17.dp))
        Text(
            label, Modifier.padding(start = 7.dp).weight(1.05f), color = Ink, fontSize = 11.5.sp,
            maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
        Text(":", color = Ink, fontSize = 11.5.sp)
        Box(Modifier.padding(start = 5.dp).weight(1.45f)) {
            if (active) ActivePill()
            else Text(
                value.orEmpty(), color = Ink, fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold,
                maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun ActivePill() {
    Row(
        Modifier.clip(CircleShape)
            .background(Brush.horizontalGradient(listOf(Color(0xFF34D058), Color(0xFF16A34A))))
            .padding(horizontal = 8.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Filled.Check, null, tint = Color.White, modifier = Modifier.size(11.dp))
        Text("Aktif", color = Color.White, fontSize = 10.5.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 2.dp))
    }
}

@Composable
private fun StatsCard(numbers: ProfileNumbers) {
    Column(
        Modifier.fillMaxWidth().shadow(5.dp, CardShape).clip(CardShape).background(Color.White)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            BarsGlyph(Modifier.size(18.dp))
            Text("Statistik Anda", Modifier.padding(start = 7.dp), color = Ink, fontSize = 14.sp, fontWeight = FontWeight.ExtraBold)
        }
        Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(7.dp)) {
            StatTile("Tugas Selesai", numbers.tasks.toString(), Brush.verticalGradient(listOf(Color(0xFF3B9CFF), Color(0xFF1D5BFF)))) {
                CheckBubble(Modifier.size(24.dp))
            }
            StatTile("Check-in", numbers.checkins.toString(), Brush.verticalGradient(listOf(Color(0xFF4ADE80), Color(0xFF16A34A)))) {
                Image(painterResource(R.drawable.art_calendar), null, Modifier.size(24.dp))
            }
            StatTile("Teman Direferal", numbers.referrals.toString(), Brush.verticalGradient(listOf(Color(0xFFFFB43B), Color(0xFFFF7A00)))) {
                PeopleGlyph(Modifier.size(24.dp), color = Color(0xFFFFF1CF))
            }
            StatTile("Hadiah Ditukar", numbers.redeemed.toString(), Brush.verticalGradient(listOf(Color(0xFFA855F7), Color(0xFF6D28D9)))) {
                Image(painterResource(R.drawable.art_gifts), null, Modifier.size(24.dp))
            }
        }
    }
}

@Composable
private fun RowScope.StatTile(label: String, value: String, brush: Brush, icon: @Composable () -> Unit) {
    Column(
        Modifier.weight(1f).height(64.dp).clip(RoundedCornerShape(13.dp)).background(brush)
            .padding(horizontal = 3.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(1.dp),
    ) {
        Box(Modifier.size(24.dp), contentAlignment = Alignment.Center) { icon() }
        Text(
            label, color = Color.White, fontSize = 8.sp, fontWeight = FontWeight.SemiBold,
            maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center,
        )
        Text(value, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.ExtraBold, maxLines = 1)
    }
}

@Composable
private fun MenuCard(history: () -> Unit, onHelp: () -> Unit, info: (String, String) -> Unit) {
    Column(
        Modifier.fillMaxWidth().shadow(5.dp, CardShape).clip(CardShape).background(Color.White)
            .padding(horizontal = 10.dp, vertical = 2.dp),
    ) {
        MenuRow(
            R.drawable.prof_lock, "Keamanan Akun", "Ubah kata sandi dan pengaturan keamanan",
        ) {
            info(
                "Keamanan Akun",
                "Anda masuk dengan Google, jadi PoinTask tidak menyimpan kata sandi. Atur kata sandi dan verifikasi 2 langkah di akun Google Anda.",
            )
        }
        HorizontalDivider(Modifier.padding(horizontal = 2.dp), color = DividerColor)
        MenuRow(R.drawable.prof_bell, "Notifikasi", "Atur notifikasi aplikasi") {
            info("Notifikasi", "Belum ada notifikasi.")
        }
        HorizontalDivider(Modifier.padding(horizontal = 2.dp), color = DividerColor)
        MenuRow(R.drawable.prof_doc, "Riwayat Transaksi", "Lihat semua riwayat transaksi Anda", history)
        HorizontalDivider(Modifier.padding(horizontal = 2.dp), color = DividerColor)
        MenuRow(R.drawable.prof_help, "Bantuan & Dukungan", "Hubungi tim support kami", onHelp)
    }
}

@Composable
private fun MenuRow(icon: Int, title: String, body: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Image(painterResource(icon), null, Modifier.size(26.dp))
        Column(Modifier.weight(1f).padding(horizontal = 8.dp)) {
            Text(title, color = Ink, fontSize = 12.5.sp, fontWeight = FontWeight.ExtraBold)
            Text(body, color = Muted, fontSize = 10.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = Ink, modifier = Modifier.size(18.dp))
    }
}

@Composable
private fun LogoutButton(logout: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().height(40.dp).clip(CircleShape)
            .background(Brush.horizontalGradient(listOf(Color(0xFF5B21B6), Color(0xFF7C3AED))))
            .clickable(onClick = logout),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.AutoMirrored.Filled.ExitToApp, null, tint = Color.White, modifier = Modifier.size(17.dp))
        Text("Logout", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.ExtraBold, modifier = Modifier.padding(start = 7.dp))
    }
}
