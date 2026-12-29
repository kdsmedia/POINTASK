package com.altomedia.pointask

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

@Composable
fun LoginScreen() = Box(
    Modifier.fillMaxSize().background(Brush.verticalGradient(
        listOf(Color(0xFF5B2BEF), Color(0xFF1238C8), Color(0xFF5C86FB)))),
    Alignment.TopCenter,
) {
    Column(
        Modifier.widthIn(max = 480.dp).safeDrawingPadding().verticalScroll(rememberScrollState()),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Image(painterResource(R.drawable.art_login), "PoinTask. Complete Tasks. Earn Points.",
            Modifier.fillMaxWidth(), contentScale = ContentScale.FillWidth)
        Column(
            Modifier.padding(horizontal = 20.dp).fillMaxWidth()
                .background(Color(0xF2E9EDFF), RoundedCornerShape(28.dp)).padding(18.dp),
            Arrangement.spacedBy(10.dp), Alignment.CenterHorizontally,
        ) {
            Text("Login dengan Google", color = Ink, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold)
            Text("Masuk ke akun Google Anda untuk melanjutkan ke PoinTask", color = Ink, textAlign = TextAlign.Center)
            AccountSection()
        }
        Row(Modifier.padding(16.dp).fillMaxWidth().height(IntrinsicSize.Min), Arrangement.spacedBy(8.dp)) {
            listOf("🛡️" to "Aman &\nTerpercaya", "⚡" to "Proses\nCepat", "🔒" to "Data Anda\nTerlindungi")
                .forEach { (icon, label) ->
                    Column(
                        Modifier.weight(1f).fillMaxHeight()
                            .background(Color.White.copy(alpha = .18f), RoundedCornerShape(18.dp)).padding(8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(icon, fontSize = 22.sp)
                        Text(label, color = Color.White, fontSize = 12.sp, textAlign = TextAlign.Center)
                    }
                }
        }
        Text("Powered by", color = Color.White, fontSize = 13.sp)
        Text("ALTOMEDIA", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.ExtraBold)
        LoginLinks()
    }
}
