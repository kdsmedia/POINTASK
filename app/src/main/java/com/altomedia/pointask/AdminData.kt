package com.altomedia.pointask

import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.MutableData
import com.google.firebase.database.ServerValue
import com.google.firebase.database.Transaction

const val ADMIN_EMAIL = "appsidhanie@gmail.com"

data class AdminUser(
    val uid: String = "",
    val name: String = "",
    val email: String = "",
    val photo: String = "",
    val whatsapp: String = "",
    val points: Long = 0,
    val status: String = "active",
    val vip: String = "vip0",
    val createdAt: Long = 0,
    val lastLoginAt: Long = 0,
    val tasksDone: Long = 0,
    val referrals: Long = 0,
    val checkins: Long = 0,
    val redeemed: Long = 0,
    val payoutMethod: String = "",
    val payoutBank: String = "",
    val payoutNumber: String = "",
    val payoutName: String = "",
) {
    val active: Boolean get() = status == "active"
    val blocked: Boolean get() = status == "blocked"
    val deleted: Boolean get() = status == "deleted"
}

data class AdminTask(
    val id: String = "",
    val title: String = "",
    val desc: String = "",
    val category: String = "",
    val points: Long = 0,
    val url: String = "",
    val durationSeconds: Int = 0,
    val thumbnail: String = "",
    val packageName: String = "",
    val durationDays: Int = 0,
    val active: Boolean = true,
    val icon: String = "",
    val terms: String = "",
    val verification: String = "",
    val startAt: Long = 0,
    val endAt: Long = 0,
    val limit: Long = 0,
    val order: Long = 0,
    val createdAt: Long = 0,
)

data class AdminLog(
    val id: String = "",
    val action: String = "",
    val detail: String = "",
    val target: String = "",
    val admin: String = "",
    val at: Long = 0,
)

data class AdminRedemption(
    val id: String = "",
    val uid: String = "",
    val name: String = "",
    val points: Long = 0,
    val value: String = "",
    val method: String = "",
    val destination: String = "",
    val status: String = "pending",
    val at: Long = 0,
    val payoutMethod: String = "",
    val payoutBank: String = "",
    val payoutNumber: String = "",
    val payoutName: String = "",
)

data class AdminTransaction(
    val id: String = "",
    val uid: String = "",
    val userName: String = "",
    val type: String = "",
    val points: Long = 0,
    val reason: String = "",
    val at: Long = 0,
)

data class AdminCategory(val id: String = "", val name: String = "", val active: Boolean = true, val order: Long = 0)

data class AdminReferral(
    val ownerUid: String = "",
    val ownerName: String = "",
    val inviteeUid: String = "",
    val inviteeName: String = "",
    val email: String = "",
    val status: String = "",
    val bonus: Long = 0,
    val joinedAt: Long = 0,
)

data class AdminTotals(
    val earned: Long = 0,
    val redeemed: Long = 0,
    val bonus: Long = 0,
    val transactions: Long = 0,
    val taskClaims: Long = 0,
    val newUsers: Long = 0,
)

data class AdminBundle(
    val users: List<AdminUser> = emptyList(),
    val tasks: List<AdminTask> = emptyList(),
    val logs: List<AdminLog> = emptyList(),
    val redemptions: List<AdminRedemption> = emptyList(),
    val referrals: List<AdminReferral> = emptyList(),
    val categories: List<AdminCategory> = emptyList(),
    val config: AdminConfig = AdminConfig(),
    val totals: AdminTotals = AdminTotals(),
    val taskCounts: Map<String, Long> = emptyMap(),
    val dailyUsers: Map<String, Long> = emptyMap(),
    val dailyTransactions: Map<String, Long> = emptyMap(),
    val dailyBonus: Map<String, Long> = emptyMap(),
    val dailyTasks: Map<String, Long> = emptyMap(),
    val transactions: List<AdminTransaction> = emptyList(),
)

data class AdminConfig(
    val pointValue: Long = 10000,
    val checkinBonus: Long = 50,
    val referralBonus: Long = 500,
    val maxReferral: Long = 50,
    val vipMultiplier: String = "1.0",
    val vipMultiplierValue: Double = 1.0,
    val maintenance: Boolean = false,
    val announcement: String = "",
    val minRedeem: Long = 10000,
    val eventBonus: Long = 1000,
    val vipBonus: Long = 500,
    val promoBonus: Long = 250,
    val checkinActive: Boolean = true,
    val referralActive: Boolean = true,
    val eventActive: Boolean = true,
    val vipActive: Boolean = true,
    val promoActive: Boolean = true,
    val bonusStartAt: Long = 0,
    val bonusEndAt: Long = 0,
    val bonusLimit: Long = 0,
    val bonusTerms: String = "",
    val notifyNewUser: Boolean = true,
    val notifyRedemption: Boolean = true,
    val notifyTask: Boolean = true,
    val notifySuspicious: Boolean = true,
    val notifySystem: Boolean = true,
)

internal fun DataSnapshot.adminText(key: String): String = child(key).getValue(String::class.java).orEmpty()
internal fun DataSnapshot.adminNumber(key: String): Long = (child(key).value as? Number)?.toLong() ?: 0L
internal fun DataSnapshot.adminFlag(key: String): Boolean = child(key).value == true

internal fun DataSnapshot.toAdminUser(): AdminUser {
    val profile = child("profile")
    val rewards = child("rewards")
    val payout = child("payout")
    return AdminUser(
        uid = key.orEmpty(),
        name = profile.adminText("name").ifBlank { "Pengguna" },
        email = profile.adminText("email"),
        photo = profile.adminText("photo"),
        whatsapp = profile.adminText("whatsapp"),
        points = if (rewards.child("points").exists()) rewards.adminNumber("points") else adminNumber("points"),
        status = adminText("adminStatus").ifBlank { "active" },
        vip = adminText("vip").ifBlank { "vip0" },
        createdAt = adminNumber("createdAt"),
        lastLoginAt = adminNumber("lastLoginAt"),
        tasksDone = child("stats").adminNumber("tasksDone"),
        referrals = if (child("referralCount").exists()) adminNumber("referralCount") else child("referrals").childrenCount,
        checkins = if (rewards.child("checkinCount").exists()) rewards.adminNumber("checkinCount") else child("checkins").childrenCount,
        redeemed = child("redemptions").childrenCount,
        payoutMethod = payout.adminText("method"),
        payoutBank = payout.adminText("bank"),
        payoutNumber = payout.adminText("number"),
        payoutName = payout.adminText("name"),
    )
}

internal fun DataSnapshot.toAdminTask(): AdminTask = AdminTask(
    id = key.orEmpty(),
    title = adminText("title"),
    desc = adminText("desc"),
    category = adminText("category"),
    points = adminNumber("points"),
    url = adminText("url"),
    durationSeconds = ((child("durationSeconds").value as? Number)?.toInt() ?: 0),
    thumbnail = adminText("thumbnail"),
    packageName = adminText("packageName"),
    durationDays = ((child("durationDays").value as? Number)?.toInt() ?: 0),
    active = adminFlag("active"),
    icon = adminText("icon"),
    terms = adminText("terms"),
    verification = adminText("verification"),
    startAt = adminNumber("startAt"),
    endAt = adminNumber("endAt"),
    limit = adminNumber("limit"),
    order = adminNumber("order"),
    createdAt = adminNumber("createdAt"),
)

internal fun DataSnapshot.toAdminLog(): AdminLog = AdminLog(
    id = key.orEmpty(),
    action = adminText("action"),
    detail = adminText("detail"),
    target = adminText("target"),
    admin = adminText("admin"),
    at = adminNumber("at"),
)

internal fun DataSnapshot.toAdminRedemption(): AdminRedemption = AdminRedemption(
    id = key.orEmpty(),
    uid = adminText("uid"),
    name = adminText("name"),
    points = adminNumber("points"),
    value = adminText("value"),
    method = adminText("method"),
    destination = adminText("destination"),
    status = adminText("status").ifBlank { "pending" },
    at = adminNumber("at"),
    payoutMethod = adminText("payoutMethod"),
    payoutBank = adminText("payoutBank"),
    payoutNumber = adminText("payoutNumber"),
    payoutName = adminText("payoutName"),
)

internal fun DataSnapshot.toAdminCategory(): AdminCategory = AdminCategory(
    id = key.orEmpty(),
    name = adminText("name"),
    active = adminFlag("active"),
    order = adminNumber("order"),
)

internal fun DataSnapshot.toAdminConfig(): AdminConfig = AdminConfig(
    pointValue = adminNumber("pointValue").takeIf { it > 0 } ?: 10000,
    checkinBonus = adminNumber("checkinBonus").takeIf { it > 0 } ?: 50,
    referralBonus = adminNumber("referralBonus").takeIf { it > 0 } ?: 500,
    maxReferral = adminNumber("maxReferral").takeIf { it > 0 } ?: 50,
    vipMultiplier = adminText("vipMultiplier").ifBlank { "1.0" },
    vipMultiplierValue = ((child("vipMultiplierValue").value as? Number)?.toDouble() ?: 1.0).coerceIn(1.0, 10.0),
    maintenance = adminFlag("maintenance"),
    announcement = adminText("announcement"),
    minRedeem = adminNumber("minRedeem").takeIf { it > 0 } ?: 10000,
    eventBonus = adminNumber("eventBonus").takeIf { it > 0 } ?: 1000,
    vipBonus = adminNumber("vipBonus").takeIf { it > 0 } ?: 500,
    promoBonus = adminNumber("promoBonus").takeIf { it > 0 } ?: 250,
    checkinActive = if (child("checkinActive").exists()) adminFlag("checkinActive") else true,
    referralActive = if (child("referralActive").exists()) adminFlag("referralActive") else true,
    eventActive = if (child("eventActive").exists()) adminFlag("eventActive") else true,
    vipActive = if (child("vipActive").exists()) adminFlag("vipActive") else true,
    promoActive = if (child("promoActive").exists()) adminFlag("promoActive") else true,
    bonusStartAt = adminNumber("bonusStartAt"),
    bonusEndAt = adminNumber("bonusEndAt"),
    bonusLimit = adminNumber("bonusLimit"),
    bonusTerms = adminText("bonusTerms"),
    notifyNewUser = if (child("notifyNewUser").exists()) adminFlag("notifyNewUser") else true,
    notifyRedemption = if (child("notifyRedemption").exists()) adminFlag("notifyRedemption") else true,
    notifyTask = if (child("notifyTask").exists()) adminFlag("notifyTask") else true,
    notifySuspicious = if (child("notifySuspicious").exists()) adminFlag("notifySuspicious") else true,
    notifySystem = if (child("notifySystem").exists()) adminFlag("notifySystem") else true,
)

sealed interface AdminResult {
    data class Success(val message: String) : AdminResult
    data class Error(val message: String) : AdminResult
}

object AdminStore {
    private val db get() = FirebaseDatabase.getInstance()
    private val adminEmail get() = FirebaseAuth.getInstance().currentUser?.email.orEmpty()

    fun log(action: String, detail: String, target: String = "") {
        db.getReference("adminLogs").push().setValue(
            mapOf(
                "action" to action,
                "detail" to detail,
                "target" to target,
                "admin" to adminEmail,
                "at" to ServerValue.TIMESTAMP,
            ),
        )
    }

    fun setStatus(uid: String, status: String, onResult: (AdminResult) -> Unit) {
        db.getReference("users/$uid").updateChildren(mapOf("adminStatus" to status))
            .addOnSuccessListener {
                UserNotificationStore.push(uid, "Status akun", "Status akun Anda sekarang: $status.", sender = adminEmail)
                log("Status akun", "Status diubah menjadi $status", uid)
                onResult(AdminResult.Success("Status akun diperbarui."))
            }
            .addOnFailureListener { onResult(AdminResult.Error(it.message ?: "Gagal memperbarui status.")) }
    }

    fun setVip(uid: String, vip: String, onResult: (AdminResult) -> Unit) {
        db.getReference("users/$uid").updateChildren(mapOf("vip" to vip))
            .addOnSuccessListener {
                UserNotificationStore.push(uid, "Level member", "Level member Anda diperbarui menjadi ${vip.uppercase()}.", sender = adminEmail)
                log("Level member", "Level diubah menjadi $vip", uid)
                onResult(AdminResult.Success("Level member diperbarui."))
            }
            .addOnFailureListener { onResult(AdminResult.Error(it.message ?: "Gagal memperbarui level.")) }
    }

    fun reverseTransaction(uid: String, transaction: AdminTransaction, reason: String, onResult: (AdminResult) -> Unit) {
        if (transaction.points == 0L) {
            onResult(AdminResult.Error("Transaksi bernilai nol tidak dapat dibatalkan."))
            return
        }
        if (transaction.reason.startsWith("Pembatalan transaksi")) {
            onResult(AdminResult.Error("Transaksi pembatalan tidak dapat dibatalkan lagi."))
            return
        }
        changePoints(uid, -transaction.points, "Pembatalan transaksi ${transaction.id}: ${reason.ifBlank { "koreksi admin" }}", onResult)
    }

    fun updateProfile(uid: String, name: String, email: String, photo: String, onResult: (AdminResult) -> Unit) {
        db.getReference("users/$uid/profile").updateChildren(
            mapOf(
                "name" to name.trim().take(80),
                "email" to email.trim(),
                "photo" to photo.trim().take(2048),
                "updatedAt" to ServerValue.TIMESTAMP,
            ),
        ).addOnSuccessListener {
            UserNotificationStore.push(uid, "Profil diperbarui", "Administrator memperbarui profil akun Anda.", sender = adminEmail)
            log("Edit pengguna", "Profil pengguna diperbarui", uid)
            onResult(AdminResult.Success("Profil pengguna diperbarui."))
        }.addOnFailureListener { onResult(AdminResult.Error(it.message ?: "Gagal memperbarui profil.")) }
    }

    fun changePoints(uid: String, delta: Long, reason: String, onResult: (AdminResult) -> Unit) =
        changePoints(uid, delta, reason, true, onResult)

    fun changePoints(
        uid: String,
        delta: Long,
        reason: String,
        logTransaction: Boolean,
        onResult: (AdminResult) -> Unit,
    ) {
        if (delta == 0L) {
            onResult(AdminResult.Error("Nominal perubahan tidak boleh 0."))
            return
        }
        val ref = db.getReference("users/$uid/rewards/points")
        var before = 0L
        var after = 0L
        ref.runTransaction(object : Transaction.Handler {
            override fun doTransaction(current: MutableData): Transaction.Result {
                before = (current.value as? Number)?.toLong() ?: 0L
                after = (before + delta).coerceIn(0L, 1_000_000_000L)
                current.value = after
                return Transaction.success(current)
            }

            override fun onComplete(error: DatabaseError?, committed: Boolean, snapshot: DataSnapshot?) {
                if (error != null || !committed) {
                    onResult(AdminResult.Error(error?.message ?: "Perubahan saldo gagal."))
                    return
                }
                if (logTransaction) {
                    val key = "admin-${System.currentTimeMillis()}"
                    db.getReference("users/$uid/transactions/$key").setValue(
                        mapOf(
                            "type" to "admin",
                            "points" to (after - before),
                            "before" to before,
                            "after" to after,
                            "reason" to reason.ifBlank { "Koreksi saldo" },
                            "admin" to adminEmail,
                            "at" to ServerValue.TIMESTAMP,
                        ),
                    )
                }
                val actualDelta = after - before
                UserNotificationStore.push(
                    uid,
                    "Saldo poin diperbarui",
                    "${if (actualDelta >= 0) "+" else ""}${Rewards.formatPoints(actualDelta)} poin · ${reason.ifBlank { "Koreksi saldo" }}",
                    sender = adminEmail,
                )
                log("Ubah saldo", "$actualDelta poin · ${reason.ifBlank { "Koreksi saldo" }}", uid)
                onResult(AdminResult.Success("Saldo diperbarui: ${Rewards.formatPoints(after)} poin."))
            }
        })
    }

    fun setPoints(uid: String, target: Long, reason: String, current: Long, onResult: (AdminResult) -> Unit) =
        changePoints(uid, target.coerceAtLeast(0) - current, reason, onResult)

    fun deleteUser(uid: String, onResult: (AdminResult) -> Unit) {
        db.getReference("users/$uid").updateChildren(
            mapOf("adminStatus" to "deleted", "accountDeleted" to true),
        ).addOnSuccessListener {
            UserNotificationStore.push(uid, "Akun dinonaktifkan", "Akun Anda telah dihapus oleh administrator.", sender = adminEmail)
            log("Hapus akun", "Akun ditandai terhapus", uid)
            onResult(AdminResult.Success("Akun berhasil dihapus dari daftar aktif."))
        }.addOnFailureListener { onResult(AdminResult.Error(it.message ?: "Gagal menghapus akun.")) }
    }

    fun saveTask(task: AdminTask, onResult: (AdminResult) -> Unit) {
        val title = if (task.category.trim() == "video") "TONTON VIDEO" else task.title.trim()
        if (title.isBlank() || task.category.isBlank()) {
            onResult(AdminResult.Error("Nama dan kategori task wajib diisi."))
            return
        }
        val id = task.id.ifBlank { db.getReference("tasks").push().key.orEmpty() }
        val now = System.currentTimeMillis()
        val data = mutableMapOf<String, Any>(
            "title" to title.take(120),
            "desc" to task.desc.trim().take(500),
            "category" to task.category.trim().take(30),
            "points" to task.points.coerceIn(0L, 100000L),
            "url" to task.url.trim().take(2048),
            "active" to task.active,
            "durationSeconds" to task.durationSeconds.coerceIn(0, 7200),
            "thumbnail" to task.thumbnail.trim().take(2048),
            "icon" to task.icon.trim().take(2048),
            "terms" to task.terms.trim().take(1000),
            "verification" to task.verification.trim().take(100),
            "startAt" to task.startAt.coerceAtLeast(0),
            "endAt" to task.endAt.coerceAtLeast(0),
            "limit" to task.limit.coerceAtLeast(0),
            "order" to task.order.coerceAtLeast(0),
            "createdAt" to (task.createdAt.takeIf { it > 0 } ?: now),
            "updatedAt" to now,
        )
        if (task.packageName.isNotBlank()) data["packageName"] = task.packageName.trim().take(200)
        if (task.durationDays > 0) data["durationDays"] = task.durationDays.coerceIn(1, 365)
        db.getReference("tasks/$id").setValue(data)
            .addOnSuccessListener {
                log(if (task.id.isBlank()) "Tambah task" else "Edit task", title, id)
                onResult(AdminResult.Success(if (task.id.isBlank()) "Task baru ditambahkan." else "Task diperbarui."))
            }
            .addOnFailureListener { onResult(AdminResult.Error(it.message ?: "Gagal menyimpan task.")) }
    }

    fun toggleTask(task: AdminTask, onResult: (AdminResult) -> Unit) {
        db.getReference("tasks/${task.id}/active").setValue(!task.active)
            .addOnSuccessListener {
                log(if (task.active) "Nonaktifkan task" else "Aktifkan task", if (task.category == "video") "TONTON VIDEO" else task.title, task.id)
                onResult(AdminResult.Success(if (task.active) "Task dinonaktifkan." else "Task diaktifkan."))
            }
            .addOnFailureListener { onResult(AdminResult.Error(it.message ?: "Gagal mengubah status task.")) }
    }

    fun duplicateTask(task: AdminTask, onResult: (AdminResult) -> Unit) {
        saveTask(task.copy(id = "", title = if (task.category == "video") "TONTON VIDEO" else "${task.title} (Salinan)", createdAt = 0), onResult)
    }

    fun deleteTask(task: AdminTask, onResult: (AdminResult) -> Unit) {
        db.getReference("tasks/${task.id}").removeValue()
            .addOnSuccessListener {
                log("Hapus task", task.title, task.id)
                onResult(AdminResult.Success("Task dihapus."))
            }
            .addOnFailureListener { onResult(AdminResult.Error(it.message ?: "Gagal menghapus task.")) }
    }

    fun saveCategory(category: AdminCategory, onResult: (AdminResult) -> Unit) {
        val id = category.id.ifBlank { db.getReference("taskCategories").push().key.orEmpty() }
        db.getReference("taskCategories/$id").setValue(
            mapOf("name" to category.name.trim().take(60), "active" to category.active, "order" to category.order),
        ).addOnSuccessListener {
            log("Kategori task", "Kategori ${category.name} disimpan", id)
            onResult(AdminResult.Success("Kategori disimpan."))
        }.addOnFailureListener { onResult(AdminResult.Error(it.message ?: "Gagal menyimpan kategori.")) }
    }

    fun deleteCategory(category: AdminCategory, onResult: (AdminResult) -> Unit) {
        db.getReference("taskCategories/${category.id}").removeValue()
            .addOnSuccessListener {
                log("Hapus kategori", category.name, category.id)
                onResult(AdminResult.Success("Kategori dihapus."))
            }
            .addOnFailureListener { onResult(AdminResult.Error(it.message ?: "Gagal menghapus kategori.")) }
    }

    fun saveConfig(config: AdminConfig, onResult: (AdminResult) -> Unit) {
        db.getReference("config/admin").setValue(
            mapOf(
                "pointValue" to config.pointValue,
                "checkinBonus" to config.checkinBonus,
                "referralBonus" to config.referralBonus,
                "maxReferral" to config.maxReferral,
                "vipMultiplier" to config.vipMultiplier,
                "vipMultiplierValue" to config.vipMultiplierValue.coerceIn(1.0, 10.0),
                "maintenance" to config.maintenance,
                "announcement" to config.announcement.take(500),
                "minRedeem" to config.minRedeem,
                "eventBonus" to config.eventBonus,
                "vipBonus" to config.vipBonus,
                "promoBonus" to config.promoBonus,
                "checkinActive" to config.checkinActive,
                "referralActive" to config.referralActive,
                "eventActive" to config.eventActive,
                "vipActive" to config.vipActive,
                "promoActive" to config.promoActive,
                "bonusStartAt" to config.bonusStartAt,
                "bonusEndAt" to config.bonusEndAt,
                "bonusLimit" to config.bonusLimit,
                "bonusTerms" to config.bonusTerms.take(500),
                "notifyNewUser" to config.notifyNewUser,
                "notifyRedemption" to config.notifyRedemption,
                "notifyTask" to config.notifyTask,
                "notifySuspicious" to config.notifySuspicious,
                "notifySystem" to config.notifySystem,
                "updatedAt" to ServerValue.TIMESTAMP,
            ),
        ).addOnSuccessListener {
            log("Pengaturan", "Konfigurasi aplikasi diperbarui")
            onResult(AdminResult.Success("Pengaturan disimpan."))
        }.addOnFailureListener { onResult(AdminResult.Error(it.message ?: "Gagal menyimpan pengaturan.")) }
    }

    fun sendPasswordReset(email: String, onResult: (AdminResult) -> Unit) {
        val target = email.trim()
        if (target.isBlank()) {
            onResult(AdminResult.Error("Email pengguna kosong."))
            return
        }
        FirebaseAuth.getInstance().sendPasswordResetEmail(target)
            .addOnSuccessListener {
                log("Reset password", "Tautan reset dikirim ke $target", target)
                onResult(AdminResult.Success("Tautan reset password dikirim ke $target."))
            }
            .addOnFailureListener { onResult(AdminResult.Error(it.message ?: "Gagal mengirim reset password.")) }
    }

    fun setAdmin(uid: String, enabled: Boolean, onResult: (AdminResult) -> Unit) {
        db.getReference("admins/$uid").setValue(enabled)
            .addOnSuccessListener {
                log("Hak akses admin", if (enabled) "Admin ditambahkan" else "Admin dicabut", uid)
                onResult(AdminResult.Success(if (enabled) "Akses admin diberikan." else "Akses admin dicabut."))
            }
            .addOnFailureListener { onResult(AdminResult.Error(it.message ?: "Gagal mengubah hak akses.")) }
    }

    fun sendNotification(title: String, body: String, url: String, onResult: (AdminResult) -> Unit) {
        val message = body.trim()
        val heading = title.trim().take(120)
        val link = url.trim()
        if (message.isBlank()) {
            onResult(AdminResult.Error("Isi pesan wajib diisi."))
            return
        }
        if (link.isNotBlank() && !link.startsWith("http://", true) && !link.startsWith("https://", true)) {
            onResult(AdminResult.Error("URL harus diawali http:// atau https://."))
            return
        }
        db.getReference("users").get()
            .addOnSuccessListener { snapshot ->
                val recipients = snapshot.children.filter { user ->
                    user.key != null && user.child("accountDeleted").value != true &&
                        user.child("adminStatus").value != "deleted"
                }
                if (recipients.isEmpty()) {
                    onResult(AdminResult.Error("Belum ada pengguna yang bisa menerima notifikasi."))
                    return@addOnSuccessListener
                }
                val updates = mutableMapOf<String, Any>()
                recipients.forEach { user ->
                    val uid = user.key ?: return@forEach
                    val id = user.ref.child("notifications").push().key ?: return@forEach
                    updates["users/$uid/notifications/$id"] = mapOf(
                        "title" to heading,
                        "body" to message.take(1000),
                        "url" to link.take(2048),
                        "at" to ServerValue.TIMESTAMP,
                        "read" to false,
                        "sender" to adminEmail,
                    )
                }
                db.getReference().updateChildren(updates)
                    .addOnSuccessListener {
                        log("Kirim notifikasi", "${heading.ifBlank { "Tanpa judul" }} · ${recipients.size} pengguna", "broadcast")
                        onResult(AdminResult.Success("Notifikasi terkirim ke ${recipients.size} pengguna."))
                    }
                    .addOnFailureListener { onResult(AdminResult.Error(it.message ?: "Gagal mengirim notifikasi.")) }
            }
            .addOnFailureListener { onResult(AdminResult.Error(it.message ?: "Gagal memuat daftar pengguna.")) }
    }

    fun updateRedemption(redemption: AdminRedemption, status: String, onResult: (AdminResult) -> Unit) {
        val allowed = setOf("pending", "approved", "processing", "rejected", "done")
        if (status !in allowed) {
            onResult(AdminResult.Error("Status penukaran tidak valid."))
            return
        }
        if (status == redemption.status) {
            onResult(AdminResult.Error("Status penukaran sudah $status."))
            return
        }
        fun applyStatus() {
            val title = when (status) {
                "pending" -> "PENGAJUAN PENARIKAN: PENDING"
                "approved" -> "PENGAJUAN PENARIKAN: SETUJU"
                "processing" -> "PENGAJUAN PENARIKAN: PROSES"
                "rejected" -> "PENGAJUAN PENARIKAN: REJECT"
                "done" -> "PENGAJUAN PENARIKAN: SELESAI"
                else -> "PENGAJUAN PENARIKAN: ${status.uppercase()}"
            }
            val reason = when (status) {
                "pending" -> "Menunggu persetujuan admin"
                "approved" -> "Disetujui, poin dipotong"
                "processing" -> "Penukaran sedang diproses"
                "rejected" -> "Penukaran ditolak, poin dikembalikan"
                "done" -> "Penukaran selesai"
                else -> status
            }
            val historyPoints = when (status) {
                "approved", "processing", "done" -> -redemption.points
                else -> 0L
            }
            val updates = mapOf(
                "redemptions/${redemption.id}/status" to status,
                "users/${redemption.uid}/transactions/redeem-${redemption.id}/title" to title,
                "users/${redemption.uid}/transactions/redeem-${redemption.id}/reason" to reason,
                "users/${redemption.uid}/transactions/redeem-${redemption.id}/points" to historyPoints,
            )
            db.reference.updateChildren(updates)
                .addOnSuccessListener {
                    UserNotificationStore.push(
                        redemption.uid,
                        "Penukaran poin",
                        "Status penukaran ${redemption.id} menjadi ${status.uppercase()}.",
                        sender = adminEmail,
                    )
                    log("Penukaran poin", "Status ${redemption.id} menjadi $status", redemption.uid)
                    onResult(AdminResult.Success("Status penukaran diperbarui."))
                }
                .addOnFailureListener { onResult(AdminResult.Error(it.message ?: "Gagal memperbarui penukaran.")) }
        }
        val alreadyDeducted = redemption.status == "approved" || redemption.status == "processing" || redemption.status == "done"
        when {
            status in setOf("approved", "processing", "done") && !alreadyDeducted && redemption.points > 0 -> {
                db.getReference("users/${redemption.uid}/rewards/points").get()
                    .addOnSuccessListener { snapshot ->
                        val balance = (snapshot.value as? Number)?.toLong() ?: 0L
                        if (balance < redemption.points) {
                            onResult(AdminResult.Error("Saldo pengguna tidak cukup untuk penukaran ini."))
                        } else {
                            changePoints(redemption.uid, -redemption.points, "Penukaran poin #${redemption.id}", false) { result ->
                                if (result is AdminResult.Success) applyStatus() else onResult(result)
                            }
                        }
                    }
                    .addOnFailureListener { onResult(AdminResult.Error(it.message ?: "Gagal memeriksa saldo.")) }
            }
            status == "rejected" && alreadyDeducted && redemption.points > 0 ->
                changePoints(redemption.uid, redemption.points, "Pengembalian poin penukaran #${redemption.id}", false) { result ->
                    if (result is AdminResult.Success) applyStatus() else onResult(result)
                }
            status in setOf("approved", "processing", "done") && redemption.points <= 0 ->
                onResult(AdminResult.Error("Nominal penukaran tidak valid."))
            else -> applyStatus()
        }
    }

}
