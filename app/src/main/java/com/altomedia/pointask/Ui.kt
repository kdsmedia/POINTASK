package com.altomedia.pointask

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

val Brand = Color(0xFF4A22D9)
val Deep = Color(0xFF1B0F8F)
val Violet = Color(0xFF8B35F0)
val Gold = Color(0xFFFFC22E)
val Page_ = Color(0xFFF1F0FD)
val Ink = Color(0xFF15124A)
val Hero = Brush.linearGradient(listOf(Deep, Brand, Violet))

@Composable
fun Backdrop(content: @Composable ColumnScope.() -> Unit) =
    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Deep, Color(0xFF4632D8), Deep))), Alignment.TopCenter) {
        Column(
            Modifier.widthIn(max = 480.dp).safeDrawingPadding().verticalScroll(rememberScrollState()).padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(20.dp),
            content = content,
        )
    }

@Composable
fun BrandTitle() = Column(horizontalAlignment = Alignment.CenterHorizontally) {
    Row {
        Text("Poin", color = Color.White, fontSize = 44.sp, fontWeight = FontWeight.ExtraBold)
        Text("Task", color = Gold, fontSize = 44.sp, fontWeight = FontWeight.ExtraBold)
    }
    Text("Complete Tasks. Earn Points.", color = Color.White, fontWeight = FontWeight.SemiBold)
}

@Composable
fun Art(id: Int, width: Dp) =
    Image(painterResource(id), null, Modifier.width(width), contentScale = ContentScale.FillWidth)

@Composable
fun WhiteCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) =
    Card(modifier.fillMaxWidth(), RoundedCornerShape(20.dp), CardDefaults.cardColors(Color.White),
        CardDefaults.cardElevation(4.dp)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), Arrangement.spacedBy(10.dp), Alignment.CenterHorizontally, content)
    }

@Composable
fun Headline(title: String, body: String) {
    Text(title, color = Ink, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center)
    Text(body, color = Ink, textAlign = TextAlign.Center)
}

@Composable
fun Header(title: String, back: (() -> Unit)? = null) =
    Box(Modifier.fillMaxWidth().background(Hero, RoundedCornerShape(bottomStart = 28.dp, bottomEnd = 28.dp))
        .statusBarsPadding().padding(12.dp).heightIn(min = 48.dp), Alignment.Center) {
        if (back != null) TextButton(back, Modifier.align(Alignment.CenterStart)) {
            Text("←", color = Color.White, fontSize = 26.sp)
        }
        Text(title, color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold)
    }
