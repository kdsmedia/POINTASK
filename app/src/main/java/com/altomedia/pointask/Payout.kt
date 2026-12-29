package com.altomedia.pointask

import com.google.firebase.database.DataSnapshot

enum class PayoutMethod(val key: String, val label: String, val logo: Int, val bank: Boolean) {
    BANK("bank", "Bank", R.drawable.pay_bank, true),
    OVO("ovo", "OVO", R.drawable.pay_ovo, false),
    GOPAY("gopay", "GoPay", R.drawable.pay_gopay, false),
    DANA("dana", "DANA", R.drawable.pay_dana, false),
    LINKAJA("linkaja", "LinkAja", R.drawable.pay_linkaja, false);

    companion object {
        fun fromKey(key: String?): PayoutMethod? = entries.firstOrNull { it.key == key }
    }
}

data class PayoutAccount(
    val method: String = "",
    val bank: String = "",
    val number: String = "",
    val name: String = "",
) {
    val type: PayoutMethod? get() = PayoutMethod.fromKey(method)
    val label: String
        get() {
            val t = type
            return if (t?.bank == true && bank.isNotBlank()) "${t.label} • $bank" else t?.label.orEmpty()
        }
    val isConfigured: Boolean
        get() = type != null && number.isNotBlank() && name.isNotBlank() &&
            (type?.bank != true || bank.isNotBlank())

    fun displayNumber(): String {
        val digits = number.filter(Char::isDigit)
        return when {
            type?.bank == true -> digits.chunked(4).joinToString(" ")
            number.startsWith("+62") -> "+62 " + digits.drop(2).chunked(4).joinToString("-")
            else -> number
        }
    }

    fun maskedNumber(): String = if (number.length <= 4) number else "•••• ${number.takeLast(4)}"
}

fun DataSnapshot.toPayoutAccount() = PayoutAccount(
    method = child("method").getValue(String::class.java).orEmpty(),
    bank = child("bank").getValue(String::class.java).orEmpty(),
    number = child("number").getValue(String::class.java).orEmpty(),
    name = child("name").getValue(String::class.java).orEmpty(),
)
