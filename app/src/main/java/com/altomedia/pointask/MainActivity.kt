package com.altomedia.pointask

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val clear = android.graphics.Color.TRANSPARENT
        enableEdgeToEdge(SystemBarStyle.dark(clear), SystemBarStyle.light(clear, clear))
        setContent { PoinTaskApp() }
    }
}

@Composable
fun PoinTaskApp() {
    var splash by rememberSaveable { mutableStateOf(true) }
    LaunchedEffect(Unit) { delay(1500); splash = false }
    val user = rememberUser()

    MaterialTheme(colorScheme = lightColorScheme(primary = Brand, background = Page_, surface = Color.White)) {
        when {
            splash -> Backdrop {
                Spacer(Modifier.height(60.dp))
                Art(R.drawable.art_logo, 160.dp); BrandTitle()
                Art(R.drawable.art_gift, 260.dp)
                LinearProgressIndicator(Modifier.fillMaxWidth(.6f), color = Gold)
            }
            user == null -> Backdrop {
                BrandTitle()
                Art(R.drawable.art_robot, 260.dp)
                AccountSection()
                LoginLinks()
            }
            else -> Main()
        }
    }
}

@Composable
private fun Main() {
    var tab by rememberSaveable { mutableStateOf(Menu.HOME) }
    var sub by rememberSaveable { mutableStateOf<Sub?>(null) }
    BackHandler(sub != null || tab != Menu.HOME) { if (sub != null) sub = null else tab = Menu.HOME }

    Scaffold(
        containerColor = Page_,
        contentWindowInsets = WindowInsets(0),
        bottomBar = {
            NavigationBar(containerColor = Color.White) {
                Menu.entries.forEach { m ->
                    NavigationBarItem(
                        selected = m == tab,
                        onClick = { tab = m; sub = null },
                        icon = { NavIcon(m.glyph, if (m == tab) Brand else Color(0xFF8A88A8), Modifier.size(26.dp)) },
                        colors = NavigationBarItemDefaults.colors(
                            selectedTextColor = Brand, indicatorColor = Page_),
                        label = { Text(m.label, fontSize = 12.sp, maxLines = 1) },
                    )
                }
            }
        },
    ) { pad ->
        Box(Modifier.fillMaxSize().padding(pad), Alignment.TopCenter) {
            key(tab, sub) {
                Column(Modifier.widthIn(max = 600.dp).fillMaxSize().verticalScroll(rememberScrollState())) {
                    Screen(tab, sub, open = { sub = it }, go = { tab = it; sub = null }, back = { sub = null })
                }
            }
        }
    }
}
