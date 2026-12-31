package com.altomedia.pointask

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RewardsTest {
    @Test fun tanggalWibMasihDiHariYangSama() =
        assertEquals("2026-12-30", Rewards.wibDate(1_798_649_999_000L))

    @Test fun tanggalWibBergantiSetelahTengahMalam() =
        assertEquals("2026-12-31", Rewards.wibDate(1_798_650_000_000L))

    @Test fun bonusCheckInTetapLimaPuluhPoin() =
        assertEquals(50L, PointRules.DAILY_CHECKIN)

    @Test fun bonusTujuhHari() =
        assertEquals(listOf(50L, 100L, 150L, 200L, 250L, 300L, 500L), Rewards.CHECKIN_BONUS.toList())

    @Test fun streakMulaiDariHariSatu() =
        assertEquals(1, Rewards.nextStreakDay("", 0, "2026-12-30"))

    @Test fun streakBerlanjutJikaKemarinCheckIn() =
        assertEquals(4, Rewards.nextStreakDay("2026-12-29", 3, "2026-12-30"))

    @Test fun streakPutusJikaMelewatkanSehari() =
        assertEquals(1, Rewards.nextStreakDay("2026-12-28", 3, "2026-12-30"))

    @Test fun siklusBaruSetelahHariTujuh() =
        assertEquals(1, Rewards.nextStreakDay("2026-12-29", 7, "2026-12-30"))

    @Test fun hariYangSudahDiklaim() {
        assertEquals(3, Rewards.claimedStreakDays("2026-12-29", 3, "2026-12-30"))
        assertEquals(0, Rewards.claimedStreakDays("2026-12-29", 7, "2026-12-30"))
        assertEquals(3, Rewards.claimedStreakDays("2026-12-30", 3, "2026-12-30"))
        assertEquals(0, Rewards.claimedStreakDays("2026-12-28", 3, "2026-12-30"))
    }

    @Test fun poinSesuaiHari() {
        assertEquals(50L, Rewards.checkinPoints(1))
        assertEquals(500L, Rewards.checkinPoints(7))
    }

    @Test fun spinBerhentiDiSektorYangDitentukan() {
        assertEquals(0f, spinTarget(0f, 0) % 360f, 0.001f)
        assertEquals(315f, spinTarget(0f, 1) % 360f, 0.001f)
        assertEquals(270f, spinTarget(0f, 2) % 360f, 0.001f)
        assertEquals(45f, spinTarget(0f, 7) % 360f, 0.001f)
    }

    @Test fun spinSelaluBerputarKeDepan() {
        assertEquals(true, spinTarget(1_000f, 3) > 1_000f)
        assertEquals(225f, spinTarget(1_000f, 3) % 360f, 0.001f)
    }

    @Test fun urutanHadiahRodaSesuaiGambar() {
        assertEquals(listOf(10L, 0L, 20L, 30L, 0L, 40L, 50L, 0L), SpinStore.sectorPrizes.toList())
    }

    @Test fun fallbackGratisSelaluZonk() {
        val outcome = SpinStore.localZonkOutcome(now = 1_798_650_000_000L, index = 4)
        assertEquals(4, outcome.index)
        assertEquals(0L, outcome.prize)
        assertEquals(0, outcome.chances)
        assertEquals("2026-12-31", outcome.date)
        assertTrue(outcome.local)
    }

    @Test fun fallbackGratisHanyaBerhentiDiSektorZonk() {
        listOf(1, 4, 7).forEach { index ->
            val outcome = SpinStore.localZonkOutcome(index = index)
            assertEquals(0L, outcome.prize)
            assertTrue(outcome.index in listOf(1, 4, 7))
        }
    }

    @Test fun kesempatanSpinDefaultLimaPerHari() {
        assertEquals(5, SpinStore.dailyChances("", "2026-12-31", 1, 0))
        assertEquals(5, SpinStore.dailyChances("2026-12-31", "2026-12-31", 1, 0))
        assertEquals(5, SpinStore.dailyChances("2026-12-30", "2026-12-31", 0, 7))
        assertEquals(4, SpinStore.dailyChances("2026-12-31", "2026-12-31", 4, 1))
        assertEquals(0, SpinStore.dailyChances("2026-12-31", "2026-12-31", 0, 5))
    }

    @Test fun kesempatanIklanTidakMelebihiLima() {
        assertEquals(1, SpinStore.nextChance(0))
        assertEquals(5, SpinStore.nextChance(4))
        assertEquals(5, SpinStore.nextChance(5))
    }

    @Test fun riwayatPoinMengenaliSemuaJenisTransaksi() {
        assertEquals("checkin", pointTransactionType("checkin"))
        assertEquals("referral", pointTransactionType("referral"))
        assertEquals("event", pointTransactionType("spin"))
        assertEquals("event", pointTransactionType("watch"))
        assertEquals("event", pointTransactionType("luckybox"))
        assertEquals("Spin Bonus", pointTransactionTitle("spin"))
        assertEquals("Tonton video", pointTransactionTitle("watch"))
        assertEquals("", pointTransactionTime(0L))
    }

    @Test fun tautanVideoYouTubeMengambilIdDanThumbnail() {
        assertEquals("aqz-KE-bpKQ", youtubeVideoId("https://www.youtube.com/watch?v=aqz-KE-bpKQ"))
        assertEquals("aqz-KE-bpKQ", youtubeVideoId("https://youtu.be/aqz-KE-bpKQ?t=10"))
        assertEquals("aqz-KE-bpKQ", youtubeVideoId("https://www.youtube.com/shorts/aqz-KE-bpKQ"))
        assertEquals(
            "https://img.youtube.com/vi/aqz-KE-bpKQ/hqdefault.jpg",
            taskVideoThumbnail(Task(title = "Video", desc = "", category = "video", points = 50, url = "https://youtu.be/aqz-KE-bpKQ")),
        )
    }

    @Test fun hasilServerLamaDipetakanKeSektorYangBenar() {
        assertEquals(2, SpinStore.wheelIndexFor(1, 20L))
        assertEquals(3, SpinStore.wheelIndexFor(2, 30L))
        assertEquals(5, SpinStore.wheelIndexFor(4, 40L))
        assertEquals(6, SpinStore.wheelIndexFor(5, 50L))
        assertEquals(1, SpinStore.wheelIndexFor(3, 0L))
        assertEquals(4, SpinStore.wheelIndexFor(4, 0L))
        assertEquals(7, SpinStore.wheelIndexFor(7, 0L))
        assertNull(SpinStore.wheelIndexFor(0, 25L))
    }
}
