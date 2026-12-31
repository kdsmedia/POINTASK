package com.altomedia.pointask

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.isActive
import java.util.Locale

private data class WithdrawalProof(val name: String, val amount: Long)

// Dummy social-proof data for display only; not a record of real transactions.
private val withdrawalProofs = listOf(
    WithdrawalProof("MAMAN SULAEMAN", 500_000),
    WithdrawalProof("SUSI", 750_000),
    WithdrawalProof("ANDI SETIAWAN", 250_000),
    WithdrawalProof("RINA WULANDARI", 1_000_000),
    WithdrawalProof("DEDI KURNIAWAN", 350_000),
    WithdrawalProof("SITI AMINAH", 850_000),
    WithdrawalProof("BUDI SANTOSO", 450_000),
    WithdrawalProof("NINA HERLINA", 1_250_000),
    WithdrawalProof("AGUS SALIM", 600_000),
    WithdrawalProof("DEWI LESTARI", 900_000),
    WithdrawalProof("RUDI HARTONO", 150_000),
    WithdrawalProof("FITRI HANDAYANI", 700_000),
    WithdrawalProof("JOKO SUSILO", 1_500_000),
    WithdrawalProof("LINA MARLINA", 550_000),
    WithdrawalProof("TEGUH PRATAMA", 300_000),
    WithdrawalProof("YUNI ASTUTI", 1_100_000),
    WithdrawalProof("ARIF HIDAYAT", 400_000),
    WithdrawalProof("WATI NURJANAH", 650_000),
    WithdrawalProof("EKO PRASETYO", 2_000_000),
    WithdrawalProof("MAYA SARI", 800_000),
    WithdrawalProof("RAHMAT HIDAYAT", 950_000),
    WithdrawalProof("NUR AINI", 200_000),
    WithdrawalProof("FERI IRAWAN", 1_350_000),
    WithdrawalProof("LIA ANGGRAENI", 500_000),
    WithdrawalProof("DADANG SUHERMAN", 1_750_000),
    WithdrawalProof("RIKA PUSPITA", 450_000),
    WithdrawalProof("HENDRA GUNAWAN", 1_200_000),
    WithdrawalProof("TUTI ALAWIYAH", 300_000),
    WithdrawalProof("IMAM MAULANA", 700_000),
    WithdrawalProof("ELSA NOVITASARI", 1_600_000),
    WithdrawalProof("YANTO PERMANA", 550_000),
    WithdrawalProof("INDAH PERMATASARI", 850_000),
    WithdrawalProof("CECEP SUPRIATNA", 250_000),
    WithdrawalProof("RAHAYU FITRI", 1_450_000),
    WithdrawalProof("DONI FIRMANSYAH", 650_000),
    WithdrawalProof("MELATI PUTRI", 400_000),
    WithdrawalProof("WAWAN SETIAWAN", 1_900_000),
    WithdrawalProof("NENENG HASANAH", 750_000),
    WithdrawalProof("ILHAM RAMADHAN", 350_000),
    WithdrawalProof("DESI PUSPITASARI", 1_300_000),
    WithdrawalProof("ASEP SAEPULOH", 500_000),
    WithdrawalProof("RANI OKTAVIA", 950_000),
    WithdrawalProof("BAYU PRATAMA", 1_150_000),
    WithdrawalProof("SRI WAHYUNI", 600_000),
    WithdrawalProof("DANI FIRMANSYAH", 275_000),
    WithdrawalProof("NURUL HIDAYAH", 1_800_000),
    WithdrawalProof("FAJAR MAULANA", 700_000),
    WithdrawalProof("EVI SUSANTI", 425_000),
    WithdrawalProof("YUSUF ABDULLAH", 1_050_000),
    WithdrawalProof("RIKA AMELIA", 325_000),
    WithdrawalProof("AGUNG NUGRAHA", 2_250_000),
    WithdrawalProof("TIKA APRILIA", 800_000),
    WithdrawalProof("RIZKI FADILLAH", 475_000),
    WithdrawalProof("NIA KURNIASIH", 1_400_000),
    WithdrawalProof("DEDI MULYADI", 625_000),
    WithdrawalProof("PUTRI RAMADHANI", 900_000),
    WithdrawalProof("SUHERMAN", 1_650_000),
    WithdrawalProof("ANISA RAHMA", 375_000),
    WithdrawalProof("IRFAN SETIAWAN", 1_250_000),
    WithdrawalProof("ELSA FITRIANI", 525_000),
    WithdrawalProof("KUSNADI", 700_000),
    WithdrawalProof("VINA APRILIANI", 1_100_000),
    WithdrawalProof("DADAN RAMDANI", 450_000),
    WithdrawalProof("NURHAYATI", 1_950_000),
    WithdrawalProof("RANGGA SAPUTRA", 850_000),
    WithdrawalProof("SANDRA DEWI", 300_000),
    WithdrawalProof("MUKHLISIN", 1_500_000),
    WithdrawalProof("WULAN SARI", 575_000),
    WithdrawalProof("HARIYANTO", 400_000),
    WithdrawalProof("RAHMAWATI", 1_750_000),
    WithdrawalProof("FIKRI AKBAR", 650_000),
    WithdrawalProof("NENI ROHAYATI", 1_300_000),
    WithdrawalProof("GALIH PERMANA", 225_000),
    WithdrawalProof("YULIANA", 950_000),
    WithdrawalProof("RONI KURNIA", 1_450_000),
    WithdrawalProof("MEGA PUSPITA", 725_000),
    WithdrawalProof("JAJANG NURJAMAN", 550_000),
    WithdrawalProof("LESTARI", 1_850_000),
    WithdrawalProof("RAKA FIRMANSYAH", 325_000),
    WithdrawalProof("NURJANAH", 1_050_000),
    WithdrawalProof("DWI CAHYONO", 475_000),
    WithdrawalProof("SASKIA PUTRI", 1_600_000),
    WithdrawalProof("TARMAN", 775_000),
    WithdrawalProof("AYU LESTARI", 250_000),
    WithdrawalProof("RENDI SAPUTRA", 1_350_000),
    WithdrawalProof("YANTI SUSILAWATI", 625_000),
    WithdrawalProof("FAHMI AKBAR", 2_100_000),
    WithdrawalProof("RIRIN ANGGRAENI", 875_000),
    WithdrawalProof("OMAR FARUK", 400_000),
    WithdrawalProof("SULASTRI", 1_700_000),
    WithdrawalProof("ALDI PRATAMA", 525_000),
    WithdrawalProof("NUR FITRI", 950_000),
    WithdrawalProof("RIZAL MAULANA", 1_250_000),
    WithdrawalProof("EKA WULANDARI", 350_000),
    WithdrawalProof("SUKIRMAN", 1_550_000),
    WithdrawalProof("DIAN PERTIWI", 675_000),
    WithdrawalProof("WAHYU HIDAYAT", 2_500_000),
    WithdrawalProof("ROSITA", 825_000),
    WithdrawalProof("ADITYA FIRMANSYAH", 1_400_000),
    WithdrawalProof("NURUL AULIA", 725_000),
)

private val withdrawalTickerText: AnnotatedString = buildAnnotatedString {
    withdrawalProofs.forEach { proof ->
        withStyle(SpanStyle(color = Color.Black, fontWeight = FontWeight.SemiBold)) { append(proof.name) }
        withStyle(SpanStyle(color = Color(0xFF16A34A), fontWeight = FontWeight.SemiBold)) { append(" Telah Menarik ") }
        withStyle(SpanStyle(color = Color(0xFFDC2626), fontWeight = FontWeight.ExtraBold)) {
            append(rupiah(proof.amount))
            append(",")
        }
        append("      ")
    }
}

private fun rupiah(amount: Long): String =
    "Rp." + String.format(Locale("id", "ID"), "%,d", amount).replace(',', '.')

@Composable
fun WithdrawalTicker(modifier: Modifier = Modifier) {
    val scrollState = rememberScrollState()
    var copyWidthPx by remember { mutableIntStateOf(0) }
    val density = LocalDensity.current

    LaunchedEffect(copyWidthPx) {
        if (copyWidthPx <= 0) return@LaunchedEffect
        scrollState.scrollTo(0)
        val speedPxPerSecond = with(density) { 42.dp.toPx() }
        val duration = ((copyWidthPx / speedPxPerSecond) * 1000f).toInt().coerceAtLeast(12_000)
        while (isActive) {
            scrollState.animateScrollTo(
                value = copyWidthPx,
                animationSpec = tween(durationMillis = duration, easing = LinearEasing),
            )
            scrollState.scrollTo(0)
        }
    }

    val shape = RoundedCornerShape(12.dp)
    Box(
        modifier.fillMaxWidth().height(36.dp)
            .shadow(
                3.dp, shape,
                spotColor = Color(0xFF0F172A).copy(alpha = .10f),
                ambientColor = Color(0xFF0F172A).copy(alpha = .04f),
            )
            .clip(shape)
            .background(Color.White)
            .border(1.dp, Color(0xFFE7EAF0), shape)
            .clipToBounds(),
        contentAlignment = Alignment.CenterStart,
    ) {
        Row(
            Modifier.fillMaxWidth().horizontalScroll(scrollState, enabled = false),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            WithdrawalTrack(Modifier.onGloballyPositioned { copyWidthPx = it.size.width })
            WithdrawalTrack()
        }
    }
}

@Composable
private fun WithdrawalTrack(modifier: Modifier = Modifier) {
    Row(modifier.padding(vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        Spacer(Modifier.width(12.dp))
        Text(
            text = withdrawalTickerText,
            color = Color.Black,
            fontSize = 12.sp,
            lineHeight = 15.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            softWrap = false,
            overflow = TextOverflow.Visible,
        )
        Spacer(Modifier.width(12.dp))
    }
}
