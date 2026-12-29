package com.altomedia.pointask

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class LuckyBoxTest {
    @Test
    fun daftarHadiahLuckyBoxSesuaiKetentuan() {
        assertEquals(13, LuckyBoxRules.PRIZES.size)
        assertEquals(
            listOf(10L, 20L, 30L, 50L, 75L, 100L, 150L, 200L),
            LuckyBoxRules.PRIZES.filter { !it.zonk }.map { it.points },
        )
        assertEquals(5, LuckyBoxRules.PRIZES.count { it.zonk })
    }

    @Test
    fun pengacakanSelaluMenghasilkanHadiahDariDaftar() {
        val random = Random(42)
        repeat(500) {
            assertNotNull(LuckyBoxRules.prizeFor(LuckyBoxRules.drawPrize(random).points))
        }
    }

    @Test
    fun posisiKotakIklanSelaluEnamDanUnik() {
        repeat(100) { seed ->
            val boxes = LuckyBoxRules.randomAdBoxes(Random(seed))
            assertEquals(6, boxes.size)
            assertTrue(boxes.all { it in 0 until LuckyBoxRules.BOX_COUNT })
        }
    }

    @Test
    fun kesempatanBerkurangSaatKotakDibuka() {
        val state = LuckyBoxState(opened = mapOf(0 to LuckyBoxResult(0, LuckyPrize(10), "2026-12-29", 1L)))
        assertEquals(8, state.chances)
    }
}
