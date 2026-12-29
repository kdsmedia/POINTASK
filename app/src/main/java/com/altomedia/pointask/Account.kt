package com.altomedia.pointask

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import coil.compose.AsyncImage
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.database.FirebaseDatabase
import com.google.firebase.database.ServerValue
import kotlinx.coroutines.launch

@Composable
fun rememberUser(): FirebaseUser? {
    val auth = remember { FirebaseAuth.getInstance() }
    var user by remember { mutableStateOf(auth.currentUser) }
    DisposableEffect(auth) {
        val listener = FirebaseAuth.AuthStateListener { user = it.currentUser }
        auth.addAuthStateListener(listener)
        onDispose { auth.removeAuthStateListener(listener) }
    }
    return user
}

@Composable
fun AccountSection() {
    val user = rememberUser()
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentials = remember { CredentialManager.create(context) }
    var message by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (user == null) {
            val login = {
                busy = true; message = ""
                scope.launch {
                    try {
                        val option = GetSignInWithGoogleOption.Builder(context.getString(R.string.default_web_client_id)).build()
                        val result = credentials.getCredential(context,
                            GetCredentialRequest.Builder().addCredentialOption(option).build())
                        val data = (result.credential as CustomCredential).data
                        val token = GoogleIdTokenCredential.createFrom(data).idToken
                        FirebaseAuth.getInstance()
                            .signInWithCredential(GoogleAuthProvider.getCredential(token, null))
                            .addOnCompleteListener {
                                busy = false
                                if (!it.isSuccessful) message = "Login gagal: ${it.exception?.localizedMessage}"
                            }
                    } catch (e: Exception) {
                        busy = false
                        message = "Login gagal: ${e.localizedMessage}"
                    }
                }
            }
            Row(
                Modifier.fillMaxWidth().clip(CircleShape)
                    .background(Brush.horizontalGradient(listOf(Color(0xFF2F6BFF), Color(0xFF0B1FB8))))
                    .clickable(enabled = !busy) { login() }.padding(6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Image(painterResource(R.drawable.art_google), null, Modifier.size(52.dp).clip(CircleShape))
                Text(if (busy) "Memproses..." else "Login dengan Google", Modifier.weight(1f),
                    color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
                Text("›", Modifier.padding(end = 10.dp), color = Color.White, fontSize = 30.sp)
            }
        }
        if (message.isNotEmpty()) Text(message, color = Ink)
    }
}
