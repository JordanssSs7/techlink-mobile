package com.techlink.tecsup.ui.login

import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.techlink.tecsup.BuildConfig
import com.techlink.tecsup.R
import com.techlink.tecsup.ui.theme.Plomo200
import com.techlink.tecsup.ui.theme.Tinta
import kotlinx.coroutines.launch

// HU-31: pantalla de inicio de sesión. Estudiantes y mentores entran solo con su cuenta institucional de Google
// (el acceso con contraseña es del panel web). Imagen de textura a pantalla completa con el contenido centrado.
@Composable
fun LoginScreen(viewModel: LoginViewModel) {
    val estado by viewModel.estado.collectAsState()
    val contexto = LocalContext.current
    val alcance = rememberCoroutineScope()

    fun iniciarConGoogle() {
        if (BuildConfig.GOOGLE_CLIENT_ID.isBlank()) {
            viewModel.mostrarError("Falta GOOGLE_CLIENT_ID en local.properties.")
            return
        }
        alcance.launch {
            pedirTokenDeGoogle(contexto)
                .onSuccess { viewModel.entrarConGoogle(it) }
                .onFailure { if (it !is GetCredentialCancellationException) viewModel.mostrarError(mensajeDeGoogle(it)) }
        }
    }

    Box(Modifier.fillMaxSize().background(Color.White)) {
    // La imagen de textura de la web ocupa toda la pantalla; un velo blanco suave deja leer el texto.
    Image(painterResource(R.drawable.login_bg), contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
    Box(Modifier.fillMaxSize().background(Color(0x8CFFFFFF)))
    Column(
        modifier = Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Column(Modifier.widthIn(max = 380.dp).fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Image(painter = painterResource(R.drawable.logo_techlink), contentDescription = "TechLink", modifier = Modifier.size(68.dp))
            Spacer(Modifier.height(24.dp))
            Text("Iniciar sesión", fontSize = 26.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp, color = Tinta)
            Text(
                "Conecta con mentores, agenda sesiones y sigue tu avance.",
                fontSize = 15.sp, lineHeight = 22.sp, color = Tinta, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = 8.dp, bottom = 36.dp),
            )

            OutlinedButton(
                onClick = ::iniciarConGoogle,
                enabled = !estado.cargando,
                shape = CircleShape,
                modifier = Modifier.fillMaxWidth().height(54.dp),
                border = BorderStroke(1.dp, Plomo200),
                colors = ButtonDefaults.outlinedButtonColors(containerColor = Color.White, contentColor = Tinta),
            ) {
                Image(painter = painterResource(R.drawable.ic_google), contentDescription = null, modifier = Modifier.size(20.dp))
                Spacer(Modifier.width(10.dp))
                Text("Continuar con Google", fontWeight = FontWeight.Medium, fontSize = 14.sp)
            }

            if (estado.cargando) {
                Spacer(Modifier.height(20.dp))
                CircularProgressIndicator(color = Tinta, strokeWidth = 2.dp, modifier = Modifier.size(24.dp))
            }
            estado.error?.let {
                Text(it, color = Tinta, fontSize = 12.sp, fontWeight = FontWeight.Medium, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 16.dp))
            }
            Text(
                "Usa tu cuenta institucional de Tecsup",
                fontSize = 12.sp, color = Tinta, fontWeight = FontWeight.Medium, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 24.dp),
            )
        }
    }
    }
}

// Abre el selector de cuentas de Google del teléfono y devuelve el token de identidad que el servidor verifica.
private suspend fun pedirTokenDeGoogle(contexto: Context): Result<String> = runCatching {
    val opcion = GetSignInWithGoogleOption.Builder(BuildConfig.GOOGLE_CLIENT_ID).build()
    val peticion = GetCredentialRequest.Builder().addCredentialOption(opcion).build()
    val credencial = CredentialManager.create(contexto).getCredential(contexto, peticion).credential
    check(credencial is CustomCredential && credencial.type == GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
        "Respuesta de Google no reconocida."
    }
    GoogleIdTokenCredential.createFrom(credencial.data).idToken
}

private fun mensajeDeGoogle(error: Throwable): String =
    if (error is GetCredentialException) "No se pudo iniciar con Google. Revisa que el teléfono tenga una cuenta de Google agregada."
    else error.message ?: "No se pudo iniciar con Google."
