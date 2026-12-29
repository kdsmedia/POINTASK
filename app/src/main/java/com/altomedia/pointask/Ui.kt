package com.altomedia.pointask

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
            Modifier.widthIn(max = 480.dp).safeDrawingPadding().verticalScroll(rememberScrollState()).padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
            content = content,
        )
    }

@Composable
fun BrandTitle() = Column(horizontalAlignment = Alignment.CenterHorizontally) {
    Row {
        Text("Poin", color = Color.White, fontSize = 34.sp, fontWeight = FontWeight.ExtraBold)
        Text("Task", color = Gold, fontSize = 34.sp, fontWeight = FontWeight.ExtraBold)
    }
    Text("Complete Tasks. Earn Points.", color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 12.sp)
}

@Composable
fun Art(id: Int, width: Dp) =
    Image(painterResource(id), null, Modifier.width(width), contentScale = ContentScale.FillWidth)

@Composable
fun WhiteCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) =
    Card(modifier.fillMaxWidth(), RoundedCornerShape(18.dp), CardDefaults.cardColors(Color.White),
        CardDefaults.cardElevation(3.dp)) {
        Column(Modifier.fillMaxWidth().padding(10.dp), Arrangement.spacedBy(7.dp), Alignment.CenterHorizontally, content)
    }

@Composable
fun Headline(title: String, body: String) {
    Text(title, color = Ink, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center)
    Text(body, color = Ink, fontSize = 12.sp, textAlign = TextAlign.Center)
}

@Composable
fun Header(title: String, back: (() -> Unit)? = null) =
    Box(Modifier.fillMaxWidth().background(Hero, RoundedCornerShape(bottomStart = 24.dp, bottomEnd = 24.dp))
        .statusBarsPadding().padding(horizontal = 12.dp, vertical = 8.dp).heightIn(min = 40.dp), Alignment.Center) {
        if (back != null) BackButton(back, Modifier.align(Alignment.CenterStart).size(40.dp))
        Text(title, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
    }

@Composable
fun BackButton(onClick: () -> Unit, modifier: Modifier = Modifier) =
    Box(modifier.clickable(onClick = onClick), Alignment.Center) {
        Image(
            painterResource(R.drawable.btn_back),
            contentDescription = "Kembali",
            modifier = Modifier.fillMaxWidth().aspectRatio(1.445f),
            contentScale = ContentScale.Fit,
        )
    }
