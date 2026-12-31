package com.altomedia.pointask

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.DatabaseReference
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.MutableData
import com.google.firebase.database.ServerValue
import com.google.firebase.database.Transaction
import com.google.firebase.database.ValueEventListener

data class ReferralEntry(
    val uid: String,
    val name: String,
    val email: String,
    val joinedAt: Long,
    val status: String,
    val bonus: Long,
)

object ReferralStore {
    private const val PENDING = "pending"
    private const val SUCCESS = "success"

    sealed interface ClaimResult {
        data class Success(val code: String, val ownerUid: String, val bonus: Long) : ClaimResult
        data object AlreadyClaimed : ClaimResult
        data object OwnCode : ClaimResult
        data object InvalidCode : ClaimResult
        data object LimitReached : ClaimResult
        data class Error(val message: String) : ClaimResult
    }

    private enum class PayOutcome { Paid, AlreadyPaid, Limit, NotReady }

    fun claim(rawCode: String, onResult: (ClaimResult) -> Unit) {
        val user = FirebaseAuth.getInstance().currentUser
        if (user == null) {
            onResult(ClaimResult.Error("Silakan login terlebih dahulu."))
            return
        }
        val code = rawCode.trim()
        if (!Regex("^[0-9]{6}$").matches(code)) {
            onResult(ClaimResult.InvalidCode)
            return
        }
        val uid = user.uid
        val root = FirebaseDatabase.getInstance().reference
        root.child("users/$uid").get()
            .addOnSuccessListener { me ->
                if (me.child("rewards/referralClaimed").getValue(Boolean::class.java) == true) {
                    onResult(ClaimResult.AlreadyClaimed)
                    return@addOnSuccessListener
                }
                val ownCode = me.child("referralCode").getValue(String::class.java).orEmpty()
                if (ownCode == code) {
                    onResult(ClaimResult.OwnCode)
                    return@addOnSuccessListener
                }
                val name = me.child("profile/name").getValue(String::class.java)
                    ?.trim()?.takeIf { it.isNotEmpty() }
                    ?: user.displayName?.trim()?.takeIf { it.isNotEmpty() }
                    ?: user.email?.substringBefore('@')?.ifEmpty { "Pengguna" }
                    ?: "Pengguna"
                val email = user.email.orEmpty()
                root.child("referralCodes/$code").get()
                    .addOnSuccessListener { ownerSnapshot ->
                        val ownerUid = ownerSnapshot.getValue(String::class.java)
                        if (ownerUid.isNullOrBlank()) {
                            onResult(ClaimResult.InvalidCode)
                            return@addOnSuccessListener
                        }
                        if (ownerUid == uid) {
                            onResult(ClaimResult.OwnCode)
                            return@addOnSuccessListener
                        }
                        root.child("referralCounts/$ownerUid").get()
                            .addOnSuccessListener { countSnapshot ->
                                val count = (countSnapshot.value as? Number)?.toLong() ?: 0L
                                if (count >= PointRules.MAX_REFERRALS) {
                                    onResult(ClaimResult.LimitReached)
                                    return@addOnSuccessListener
                                }
                                ensureClaim(root, uid, ownerUid, code) { claimError ->
                                    if (claimError != null) {
                                        onResult(claimError)
                                        return@ensureClaim
                                    }
                                    ensureReferralRecord(root, ownerUid, uid, code, name, email) { recordError ->
                                        if (recordError != null) {
                                            onResult(recordError)
                                            return@ensureReferralRecord
                                        }
                                        creditInvitee(root, uid, ownerUid, code, onResult)
                                    }
                                }
                            }
                            .addOnFailureListener { onResult(ClaimResult.Error("Gagal memeriksa batas referral: ${it.message}")) }
                    }
                    .addOnFailureListener { onResult(ClaimResult.Error("Gagal memeriksa kode referral: ${it.message}")) }
            }
            .addOnFailureListener { onResult(ClaimResult.Error("Gagal memuat profil: ${it.message}")) }
    }

    private fun ensureClaim(
        root: DatabaseReference,
        uid: String,
        ownerUid: String,
        code: String,
        done: (ClaimResult?) -> Unit,
    ) {
        val ref = root.child("referralClaims/$uid")
        ref.get().addOnSuccessListener { snapshot ->
            if (snapshot.exists()) {
                val oldOwner = snapshot.child("ownerUid").getValue(String::class.java)
                val oldCode = snapshot.child("code").getValue(String::class.java)
                val oldStatus = snapshot.child("status").getValue(String::class.java)
                done(if (oldOwner == ownerUid && oldCode == code && oldStatus == PENDING) null else ClaimResult.AlreadyClaimed)
            } else {
                ref.setValue(
                    mapOf(
                        "ownerUid" to ownerUid,
                        "code" to code,
                        "status" to PENDING,
                        "at" to ServerValue.TIMESTAMP,
                    )
                ).addOnSuccessListener { done(null) }
                    .addOnFailureListener { done(ClaimResult.Error("Kode referral gagal disimpan: ${it.message}")) }
            }
        }.addOnFailureListener { done(ClaimResult.Error("Gagal memeriksa kode referral: ${it.message}")) }
    }

    private fun ensureReferralRecord(
        root: DatabaseReference,
        ownerUid: String,
        uid: String,
        code: String,
        name: String,
        email: String,
        done: (ClaimResult?) -> Unit,
    ) {
        val ref = root.child("referrals/$ownerUid/$uid")
        ref.get().addOnSuccessListener { snapshot ->
            if (snapshot.exists()) {
                val oldCode = snapshot.child("code").getValue(String::class.java)
                val oldOwner = snapshot.child("ownerUid").getValue(String::class.java)
                done(if (oldCode == code && oldOwner == ownerUid) null else ClaimResult.AlreadyClaimed)
            } else {
                ref.setValue(
                    mapOf(
                        "ownerUid" to ownerUid,
                        "inviteeUid" to uid,
                        "code" to code,
                        "name" to name.take(80),
                        "email" to email.take(120),
                        "status" to PENDING,
                        "bonus" to 0L,
                        "joinedAt" to ServerValue.TIMESTAMP,
                    )
                ).addOnSuccessListener { done(null) }
                    .addOnFailureListener { done(ClaimResult.Error("Data referral gagal disimpan: ${it.message}")) }
            }
        }.addOnFailureListener { done(ClaimResult.Error("Gagal memeriksa data referral: ${it.message}")) }
    }

    private fun creditInvitee(
        root: DatabaseReference,
        uid: String,
        ownerUid: String,
        code: String,
        onResult: (ClaimResult) -> Unit,
    ) {
        var outcome: ClaimResult? = null
        root.child("users/$uid/rewards").runTransaction(object : Transaction.Handler {
            override fun doTransaction(current: MutableData): Transaction.Result {
                if (current.child("referralClaimed").getValue(Boolean::class.java) == true) {
                    outcome = ClaimResult.AlreadyClaimed
                    return Transaction.abort()
                }
                current.child("points").value = current.long("points") + PointRules.REFERRAL_JOIN_BONUS
                current.child("referralClaimed").value = true
                current.child("referralOwner").value = ownerUid
                current.child("referralCode").value = code
                outcome = ClaimResult.Success(code, ownerUid, PointRules.REFERRAL_JOIN_BONUS)
                return Transaction.success(current)
            }

            override fun onComplete(error: DatabaseError?, committed: Boolean, snapshot: DataSnapshot?) {
                if (error == null && committed && outcome is ClaimResult.Success) {
                    recordTransaction(
                        uid,
                        "referral-invitee-$uid-$code",
                        PointRules.REFERRAL_JOIN_BONUS,
                    )
                }
                when {
                    error != null -> onResult(ClaimResult.Error("Gagal menyimpan bonus: ${error.message}"))
                    outcome is ClaimResult.Success && !committed ->
                        onResult(ClaimResult.Error("Klaim tidak dapat diproses."))
                    else -> onResult(outcome ?: ClaimResult.Error("Klaim tidak dapat diproses."))
                }
            }
        })
    }

    fun payOwnerBonus(ownerUid: String, inviteeUid: String, done: () -> Unit) {
        var outcome: PayOutcome? = null
        FirebaseDatabase.getInstance().getReference("users/$ownerUid/rewards")
            .runTransaction(object : Transaction.Handler {
                override fun doTransaction(current: MutableData): Transaction.Result {
                    if (current.child("referralPaid").child(inviteeUid).value == true) {
                        outcome = PayOutcome.AlreadyPaid
                        return Transaction.abort()
                    }
                    if (current.child("points").value == null) {
                        outcome = PayOutcome.NotReady
                        return Transaction.abort()
                    }
                    if (current.long("referralBonusCount") >= PointRules.MAX_REFERRALS) {
                        outcome = PayOutcome.Limit
                        return Transaction.abort()
                    }
                    current.child("points").value = current.long("points") + PointRules.REFERRAL_BONUS
                    current.child("referralBonusFor").value = inviteeUid
                    current.child("referralPaid").child(inviteeUid).value = true
                    current.child("referralBonusCount").value = current.long("referralBonusCount") + 1
                    outcome = PayOutcome.Paid
                    return Transaction.success(current)
                }

                override fun onComplete(error: DatabaseError?, committed: Boolean, snapshot: DataSnapshot?) {
                    val paid = outcome == PayOutcome.Paid && committed
                    if (error == null && paid) {
                        recordTransaction(
                            ownerUid,
                            "referral-owner-$ownerUid-$inviteeUid",
                            PointRules.REFERRAL_BONUS,
                        )
                    }
                    if (error == null && (paid || outcome == PayOutcome.AlreadyPaid)) {
                        markReferralSuccess(ownerUid, inviteeUid, done)
                    } else {
                        done()
                    }
                }
            })
    }

    private fun markReferralSuccess(ownerUid: String, inviteeUid: String, done: () -> Unit) {
        val ref = FirebaseDatabase.getInstance().getReference("referrals/$ownerUid/$inviteeUid")
        ref.get().addOnSuccessListener { snapshot ->
            if (!snapshot.exists()) {
                done()
                return@addOnSuccessListener
            }
            if (snapshot.child("status").getValue(String::class.java) == SUCCESS) {
                done()
                return@addOnSuccessListener
            }
            val data = mapOf(
                "ownerUid" to ownerUid,
                "inviteeUid" to inviteeUid,
                "code" to snapshot.child("code").getValue(String::class.java).orEmpty(),
                "name" to snapshot.child("name").getValue(String::class.java).orEmpty(),
                "email" to snapshot.child("email").getValue(String::class.java).orEmpty(),
                "status" to SUCCESS,
                "bonus" to PointRules.REFERRAL_BONUS,
                "joinedAt" to ((snapshot.child("joinedAt").value as? Number)?.toLong() ?: 0L),
                "completedAt" to ServerValue.TIMESTAMP,
            )
            ref.setValue(data).addOnCompleteListener { done() }
        }.addOnFailureListener { done() }
    }

    private fun recordTransaction(uid: String, id: String, points: Long) {
        FirebaseDatabase.getInstance()
            .getReference("users/$uid/transactions/$id")
            .setValue(mapOf(
                "type" to "referral",
                "points" to points,
                "at" to ServerValue.TIMESTAMP,
            ))
        UserNotificationStore.push(
            uid,
            "Bonus referral",
            "+${Rewards.formatPoints(points)} poin dari bonus referral.",
        )
    }

    private fun MutableData.long(key: String) = (child(key).value as? Number)?.toLong() ?: 0L
}

@Composable
fun ReferralSync(user: FirebaseUser) {
    DisposableEffect(user.uid) {
        val root = FirebaseDatabase.getInstance().reference
        val referralRef = root.child("referrals/${user.uid}")
        val inFlight = mutableSetOf<String>()
        val listener = object : ValueEventListener {
            override fun onDataChange(snapshot: DataSnapshot) {
                val count = snapshot.childrenCount
                root.child("referralCounts/${user.uid}").setValue(count)
                root.child("users/${user.uid}/referralCount").setValue(count)
                snapshot.children.forEach { child ->
                    val inviteeUid = child.key ?: return@forEach
                    val status = child.child("status").getValue(String::class.java).orEmpty()
                    if (status == "pending" && inFlight.add(inviteeUid)) {
                        ReferralStore.payOwnerBonus(user.uid, inviteeUid) {
                            inFlight.remove(inviteeUid)
                        }
                    }
                }
            }

            override fun onCancelled(error: DatabaseError) = Unit
        }
        referralRef.addValueEventListener(listener)
        onDispose { referralRef.removeEventListener(listener) }
    }
}

@Composable
fun rememberReferralEntries(uid: String?): List<ReferralEntry>? {
    var entries by remember(uid) { mutableStateOf<List<ReferralEntry>?>(null) }
    DisposableEffect(uid) {
        if (uid == null) {
            onDispose { }
        } else {
            val ref = FirebaseDatabase.getInstance().getReference("referrals/$uid")
            val listener = object : ValueEventListener {
                override fun onDataChange(snapshot: DataSnapshot) {
                    entries = snapshot.children.mapNotNull { child ->
                        val inviteeUid = child.key ?: return@mapNotNull null
                        ReferralEntry(
                            uid = inviteeUid,
                            name = child.child("name").getValue(String::class.java).orEmpty(),
                            email = child.child("email").getValue(String::class.java).orEmpty(),
                            joinedAt = (child.child("joinedAt").value as? Number)?.toLong() ?: 0L,
                            status = child.child("status").getValue(String::class.java).orEmpty(),
                            bonus = (child.child("bonus").value as? Number)?.toLong() ?: 0L,
                        )
                    }.sortedByDescending { it.joinedAt }
                }

                override fun onCancelled(error: DatabaseError) {
                    entries = emptyList()
                }
            }
            ref.addValueEventListener(listener)
            onDispose { ref.removeEventListener(listener) }
        }
    }
    return entries
}
