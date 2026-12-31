package com.altomedia.pointask

/** Ketetapan bisnis (Brief.txt bagian 6-9). Hanya untuk tampilan; saldo wajib dihitung di server. */
object PointRules {
    val POINTS_PER_USD: Long get() = AppConfig.current.pointValue.coerceAtLeast(1)
    val MIN_REDEEM: Long get() = AppConfig.current.minRedeem.coerceAtLeast(1)
    val DAILY_CHECKIN: Long get() = AppConfig.current.checkinBonus.coerceAtLeast(1)
    val REFERRAL_BONUS: Long get() = AppConfig.current.referralBonus.coerceAtLeast(1)
    val REFERRAL_JOIN_BONUS: Long get() = AppConfig.current.referralBonus.coerceAtLeast(1)
    val MAX_REFERRALS: Int get() = AppConfig.current.maxReferral.coerceIn(1, 1000).toInt()

    /** 08.., 628.., +628.. menjadi +628..; null jika tidak valid. */
    fun normalizeWhatsapp(input: String): String? {
        var n = input.filterNot { it == ' ' || it == '-' }.removePrefix("+")
        if (n.startsWith("08")) n = "62" + n.drop(1)
        return if (Regex("628[0-9]{7,12}").matches(n)) "+$n" else null
    }
    fun toUsd(points: Long): Double = points.toDouble() / POINTS_PER_USD
    fun canRedeem(amount: Long, available: Long) = amount >= MIN_REDEEM && amount <= available
    fun referralTotal(friends: Int): Long = friends.coerceIn(0, MAX_REFERRALS) * REFERRAL_BONUS
}
