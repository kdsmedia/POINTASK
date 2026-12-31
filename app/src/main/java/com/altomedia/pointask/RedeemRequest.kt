package com.altomedia.pointask

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.text.KeyboardOptions
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ServerValue

@Composable
fun RedeemRequestDialog(
    uid: String,
    name: String,
    email: String,
    points: Long,
    payout: PayoutAccount,
    onClose: () -> Unit,
    onSubmitted: (String) -> Unit,
) {
    var amount by remember { mutableStateOf(points.coerceAtLeast(PointRules.MIN_REDEEM).toString()) }
    var error by remember { mutableStateOf("") }
    var saving by remember { mutableStateOf(false) }
    val value = amount.filter(Char::isDigit).toLongOrNull() ?: 0L
    PointaskDialog(
        title = "Ajukan Penukaran",
        confirmText = if (saving) "Mengirim..." else "Ajukan",
        confirmEnabled = !saving && payout.isConfigured && value >= PointRules.MIN_REDEEM && value <= points,
        onConfirm = {
            if (value < PointRules.MIN_REDEEM) {
                error = "Minimum penukaran ${Rewards.formatPoints(PointRules.MIN_REDEEM)} poin."
            } else if (value > points) {
                error = "Saldo poin tidak mencukupi."
            } else if (!payout.isConfigured) {
                error = "Lengkapi rekening tujuan terlebih dahulu."
            } else {
                saving = true
                val ref = FirebaseDatabase.getInstance().getReference("redemptions").push()
                ref.setValue(
                    mapOf(
                        "uid" to uid,
                        "name" to name.ifBlank { email },
                        "points" to value,
                        "value" to "USD ${"%.2f".format(value / PointRules.POINTS_PER_USD.toDouble())}",
                        "method" to payout.label,
                        "destination" to "${payout.name} · ${payout.displayNumber()}",
                        "payoutMethod" to payout.method,
                        "payoutBank" to payout.bank,
                        "payoutNumber" to payout.number,
                        "payoutName" to payout.name,
                        "status" to "pending",
                        "at" to ServerValue.TIMESTAMP,
                    ),
                ).addOnSuccessListener {
                    val id = ref.key
                    if (!id.isNullOrBlank()) {
                        FirebaseDatabase.getInstance()
                            .getReference("users/$uid/transactions/redeem-$id")
                            .setValue(
                                mapOf(
                                    "type" to "redeem",
                                    "points" to 0L,
                                    "title" to "PENGAJUAN PENARIKAN: PENDING",
                                    "reason" to "Menunggu persetujuan admin",
                                    "at" to ServerValue.TIMESTAMP,
                                ),
                            )
                    }
                    UserNotificationStore.push(
                        uid,
                        "Pengajuan penukaran",
                        "Penukaran ${Rewards.formatPoints(value)} poin sedang menunggu persetujuan admin.",
                    )
                    onSubmitted("Permintaan penukaran dikirim. Tunggu persetujuan admin.")
                    onClose()
                }.addOnFailureListener {
                    saving = false
                    error = it.message ?: "Gagal mengirim permintaan."
                }
            }
        },
        onDismiss = onClose,
        cancelText = "Batal",
    ) {
        Text("Saldo: ${Rewards.formatPoints(points)} poin", color = PointaskBlue, fontSize = 12.sp, fontWeight = FontWeight.Bold)
        Text("Tujuan: ${payout.label} · ${payout.displayNumber()}", color = PointaskMuted, fontSize = 10.sp)
        OutlinedTextField(
            value = amount,
            onValueChange = { amount = it.filter(Char::isDigit); error = "" },
            label = { Text("Jumlah poin (min. ${Rewards.formatPoints(PointRules.MIN_REDEEM)})") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.fillMaxWidth(),
        )
        if (error.isNotBlank()) Text(error, color = androidx.compose.ui.graphics.Color(0xFFC62828), fontSize = 10.sp)
        Text("Setara USD ${"%.2f".format(value / PointRules.POINTS_PER_USD.toDouble())} · status akan ditinjau admin.", color = PointaskMuted, fontSize = 10.sp)
    }
}
