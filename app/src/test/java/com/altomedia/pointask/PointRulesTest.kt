package com.altomedia.pointask

import org.junit.Assert.*
import org.junit.Test

class PointRulesTest {
    @Test fun konversi() = assertEquals(0.5, PointRules.toUsd(5_000), 0.0)
    @Test fun minimumPenukaran() {
        assertFalse(PointRules.canRedeem(9_999, 20_000))
        assertTrue(PointRules.canRedeem(10_000, 10_000))
        assertFalse(PointRules.canRedeem(20_000, 10_000))
    }
    @Test fun nomorWhatsapp() {
        assertEquals("+6281234567890", PointRules.normalizeWhatsapp("0812-3456-7890"))
        assertNull(PointRules.normalizeWhatsapp("12345"))
    }
    @Test fun batasReferral() = assertEquals(25_000L, PointRules.referralTotal(80))
    @Test fun bonusPenggunaBaru() = assertEquals(500L, PointRules.REFERRAL_JOIN_BONUS)
}
