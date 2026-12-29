package com.altomedia.pointask

import com.google.firebase.auth.FirebaseUser
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ServerValue

/** Membuat data pengguna awal tanpa menimpa data yang sudah ada. */
object UserStore {
    fun ensure(user: FirebaseUser) {
        val ref = FirebaseDatabase.getInstance().getReference("users/${user.uid}")
        ref.get().addOnSuccessListener { snap ->
            val updates = mutableMapOf<String, Any>()
            val now = ServerValue.TIMESTAMP
            val email = user.email.orEmpty()

            if (!snap.child("profile").exists() && email.isNotEmpty()) {
                val name = user.displayName?.trim()?.takeIf { it.isNotEmpty() }
                    ?: email.substringBefore('@').ifEmpty { "Pengguna" }
                updates["profile"] = mapOf(
                    "name" to name.take(80),
                    "email" to email,
                    "whatsapp" to "",
                    "photo" to user.photoUrl?.toString().orEmpty().take(2048),
                    "updatedAt" to now,
                )
            }
            if (!snap.child("rewards").exists()) {
                updates["rewards"] = mapOf(
                    "points" to 0L,
                    "watchDay" to "",
                    "watchCount" to 0L,
                    "lastCheckin" to "",
                    "checkinCount" to 0L,
                    "streakDay" to 0L,
                    "lastCheckinPoints" to 0L,
                    "referralClaimed" to false,
                    "referralOwner" to "",
                    "referralCode" to "",
                    "referralBonusFor" to "",
                    "referralBonusCount" to 0L,
                    "spinDay" to "",
                    "spinCount" to 0L,
                    "lastSpinPrize" to 0L,
                    "lastSpinIndex" to 0L,
                    "lastSpinAt" to 0L,
                )
            }
            if (!snap.child("stats").exists()) {
                updates["stats"] = mapOf("tasksDone" to 0L)
            }
            if (!snap.child("createdAt").exists()) updates["createdAt"] = now
            updates["lastLoginAt"] = now

            if (updates.isNotEmpty()) ref.updateChildren(updates)

            // Daftarkan rekening lama agar tetap terkunci untuk pemiliknya.
            val payout = snap.child("payout")
            val payoutMethod = PayoutMethod.fromKey(payout.child("method").getValue(String::class.java))
            val payoutBank = payout.child("bank").getValue(String::class.java).orEmpty()
            val payoutNumber = payout.child("number").getValue(String::class.java).orEmpty()
            val payoutName = payout.child("name").getValue(String::class.java).orEmpty()
            if (payoutMethod != null && payoutNumber.isNotBlank() && payoutName.isNotBlank() &&
                (!payoutMethod.bank || payoutBank.isNotBlank())
            ) {
                PayoutStore.claim(
                    user.uid,
                    payoutMethod,
                    if (payoutMethod.bank) payoutBank else "",
                    payoutNumber,
                    payoutName,
                ) { }
            }
        }
    }
}
