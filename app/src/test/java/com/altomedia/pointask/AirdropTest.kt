package com.altomedia.pointask

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class AirdropTest {
    private val wib = ZoneId.of("Asia/Jakarta")

    @Test
    fun categoriesHaveRequiredCostsAndPrizes() {
        assertEquals(listOf(2_000L, 5_000L, 10_000L), AirdropRules.CATEGORIES.map { it.cost })
        assertEquals(listOf(5_000L, 12_000L, 25_000L), AirdropRules.CATEGORIES.map { it.prize })
    }

    @Test
    fun currentPeriodIsMondayToSunday() {
        val monday = ZonedDateTime.of(2026, 12, 28, 10, 0, 0, 0, wib)
        assertEquals("2026-12-28", AirdropRules.currentPeriod(monday))
        assertEquals("2026-12-21", AirdropRules.lastCompletedPeriod(monday))

        val sundayBeforeDraw = ZonedDateTime.of(2027, 1, 3, 22, 0, 0, 0, wib)
        assertEquals("2026-12-28", AirdropRules.currentPeriod(sundayBeforeDraw))
        assertEquals("2026-12-21", AirdropRules.lastCompletedPeriod(sundayBeforeDraw))
    }

    @Test
    fun drawStartsNextPeriodAfterSundayDeadline() {
        val sundayAfterDraw = ZonedDateTime.of(2027, 1, 3, 23, 59, 1, 0, wib)
        assertEquals("2027-01-04", AirdropRules.currentPeriod(sundayAfterDraw))
        assertEquals("2026-12-28", AirdropRules.lastCompletedPeriod(sundayAfterDraw))
        assertTrue(AirdropRules.countdown(sundayAfterDraw).isNotBlank())
    }

    @Test
    fun periodLabelsUseWibDates() {
        assertEquals("28 Des – 03 Jan 2027", AirdropRules.periodLabel("2026-12-28"))
        assertTrue(AirdropRules.drawLabel("2026-12-28").contains("23.59 WIB"))
    }
}
