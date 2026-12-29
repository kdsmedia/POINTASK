package com.altomedia.pointask

import org.junit.Assert.assertEquals
import org.junit.Test

class RewardsTest {
    @Test fun tanggalWibMasihDiHariYangSama() =
        assertEquals("2026-12-30", Rewards.wibDate(1_798_649_999_000L))

    @Test fun tanggalWibBergantiSetelahTengahMalam() =
        assertEquals("2026-12-31", Rewards.wibDate(1_798_650_000_000L))

    @Test fun bonusCheckInTetapLimaPuluhPoin() =
        assertEquals(50L, PointRules.DAILY_CHECKIN)
}
