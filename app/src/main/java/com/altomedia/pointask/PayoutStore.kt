package com.altomedia.pointask

import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.MutableData
import com.google.firebase.database.ServerValue
import com.google.firebase.database.Transaction
import java.util.Locale

/** Kunci unik dari metode, bank, dan nomor rekening. Nama tidak ikut agar satu rekening tetap satu pemilik. */
fun payoutAccountKey(method: String, bank: String, number: String): String {
    val methodPart = method.lowercase(Locale.ROOT).filter { it in 'a'..'z' || it in '0'..'9' }
    val bankSlug = bank.lowercase(Locale.ROOT).filter { it in 'a'..'z' || it in '0'..'9' }
    val bankPart = bankSlug.removePrefix("bank").ifBlank { bankSlug.ifBlank { "bank" } }
    val numberPart = canonicalPayoutNumber(method, number).filter(Char::isDigit)
    return "${methodPart}_${bankPart}_$numberPart"
}

fun canonicalPayoutNumber(method: String, number: String): String {
    val digits = number.filter(Char::isDigit)
    if (method.lowercase(Locale.ROOT) == "bank") return digits
    val local = when {
        digits.startsWith("62") -> digits.drop(2)
        digits.startsWith("0") -> digits.drop(1)
        else -> digits
    }
    return "+62$local"
}

object PayoutStore {
    sealed interface ClaimResult {
        data object Success : ClaimResult
        data object Duplicate : ClaimResult
        data class Error(val message: String) : ClaimResult
    }

    fun claim(
        uid: String,
        method: PayoutMethod,
        bank: String,
        number: String,
        name: String,
        onResult: (ClaimResult) -> Unit,
    ) {
        val key = payoutAccountKey(method.key, bank, number)
        val indexNumber = canonicalPayoutNumber(method.key, number)
        val ref = FirebaseDatabase.getInstance().getReference("payoutAccounts/$key")
        var duplicate = false
        ref.runTransaction(object : Transaction.Handler {
            override fun doTransaction(current: MutableData): Transaction.Result {
                val owner = current.child("uid").getValue(String::class.java)
                if (owner != null && owner != uid) {
                    duplicate = true
                    return Transaction.abort()
                }
                current.value = mapOf(
                    "uid" to uid,
                    "accountKey" to key,
                    "method" to method.key,
                    "bank" to bank,
                    "number" to indexNumber,
                    "name" to name,
                    "createdAt" to ServerValue.TIMESTAMP,
                    "updatedAt" to ServerValue.TIMESTAMP,
                )
                return Transaction.success(current)
            }

            override fun onComplete(error: DatabaseError?, committed: Boolean, snapshot: DataSnapshot?) {
                when {
                    error?.code == DatabaseError.PERMISSION_DENIED -> onResult(ClaimResult.Duplicate)
                    error != null -> onResult(ClaimResult.Error("Gagal memeriksa rekening: ${error.message}"))
                    duplicate || !committed -> onResult(ClaimResult.Duplicate)
                    else -> onResult(ClaimResult.Success)
                }
            }
        })
    }
}
