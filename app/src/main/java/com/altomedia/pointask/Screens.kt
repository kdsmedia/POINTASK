package com.altomedia.pointask

import androidx.compose.foundation.layout.*
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

enum class Sub(val title: String) { CHECKIN("Check-in Harian"), REFERRAL("Referral"), REDEEM("Penukaran") }

@Composable
fun Screen(tab: Menu, sub: Sub?, open: (Sub) -> Unit, go: (Menu) -> Unit, back: () -> Unit) {
    if (sub != null) {
        Header(sub.title, back)
        Column(Modifier.padding(16.dp)) {
            WhiteCard {
                when (sub) {
                    Sub.CHECKIN -> {
                        Art(R.drawable.art_calendar, 150.dp)
                        Headline("Check-in Harian", "+ ${PointRules.DAILY_CHECKIN} poin setiap hari")
                    }
                    Sub.REFERRAL -> {
                        Art(R.drawable.art_gifts, 200.dp)
                        Headline("Undang Teman\nDapatkan ${PointRules.REFERRAL_BONUS} Poin",
                            "untuk setiap teman yang bergabung, maksimal ${PointRules.MAX_REFERRALS} teman.")
                    }
                    Sub.REDEEM -> {
                        Art(R.drawable.art_prize, 210.dp)
                        Headline("Tukar Poin Anda", "Minimum 10.000 poin (setara 1 USD).")
                    }
                }
                if (sub == Sub.REFERRAL) {
                    ReferralCodeSection()
                    Text("Bonus referral belum aktif.", color = Brand, fontWeight = FontWeight.Bold)
                } else Text("Segera hadir", color = Brand, fontWeight = FontWeight.Bold)
            }
        }
        return
    }
    when (tab) {
        Menu.HOME -> HomeScreen(go, open)
        Menu.BONUS -> BonusScreen(back = { go(Menu.HOME) }, checkin = { open(Sub.CHECKIN) }, referral = { open(Sub.REFERRAL) })
        Menu.TASK -> TaskScreen(back = { go(Menu.HOME) })
        Menu.POIN -> PoinScreen(back = { go(Menu.HOME) }, redeem = { open(Sub.REDEEM) }, bonus = { go(Menu.BONUS) })
        Menu.PROFIL -> ProfilPage(back = { go(Menu.HOME) }, history = { go(Menu.POIN) })
    }
}
