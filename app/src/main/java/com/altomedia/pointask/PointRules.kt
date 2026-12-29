package com.altomedia.pointask

/** Ketetapan bisnis (Brief.txt bagian 6-9). Hanya untuk tampilan; saldo wajib dihitung di server. */
object PointRules {
    const val POINTS_PER_USD = 10_000L
    const val MIN_REDEEM = 10_000L
    const val DAILY_CHECKIN = 50L
    const val REFERRAL_BONUS = 500L
    const val MAX_REFERRALS = 50

    fun toUsd(points: Long): Double = points.toDouble() / POINTS_PER_USD
    fun canRedeem(amount: Long, available: Long) = amount >= MIN_REDEEM && amount <= available
    fun referralTotal(friends: Int): Long = friends.coerceIn(0, MAX_REFERRALS) * REFERRAL_BONUS
}
