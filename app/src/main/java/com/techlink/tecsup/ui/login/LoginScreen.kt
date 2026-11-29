package com.techlink.tecsup.ui.login

import android.content.Context
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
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
import com.techlink.tecsup.ui.theme.Plomo400
import com.techlink.tecsup.ui.theme.Plomo600
import com.techlink.tecsup.ui.theme.Tinta
import kotlinx.coroutines.launch

// HU-31: pantalla de inicio de sesión, con el mismo diseño de la web: logo, tipografía, imagen de textura y botones redondeados.
// Estudiantes y mentores entran con su cuenta institucional de Google. En compilaciones de desarrollo (debug) también se
// muestra el acceso con correo y contraseña, para probar en el emulador con una cuenta de prueba.
@Composable
fun LoginScreen(viewModel: LoginViewModel) {
    val estado by viewModel.estado.collectAsState()
    val contexto = LocalContext.current
    val alcance = rememberCoroutineScope()
    var verClave by remember { mutableStateOf(false) }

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

    Surface(modifier = Modifier.fillMaxSize(), color = Color.White) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .imePadding(),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Imagen de textura de la web, que se desvanece hacia el blanco donde empieza el formulario.
            Box(Modifier.fillMaxWidth().height(190.dp)) {
                Image(
                    painter = painterResource(R.drawable.login_bg),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
                Box(
                    Modifier.fillMaxSize().background(
                        Brush.verticalGradient(0.45f to Color.Transparent, 1f to Color.White),
                    ),
                )
            }

            Column(
                modifier = Modifier
                    .widthIn(max = 420.dp)
                    .fillMaxWidth()
                    .padding(horizontal = 28.dp)
                    .padding(bottom = 32.dp),
            ) {
                Image(painter = painterResource(R.drawable.logo_techlink), contentDescription = "TechLink", modifier = Modifier.size(30.dp))
                Spacer(Modifier.height(22.dp))
                Text("Iniciar sesión", fontSize = 28.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.5).sp, color = Tinta)
                Text(
                    "Accede a tu panel de mentorías TechLink",
                    fontSize = 13.sp,
                    color = Plomo600,
                    modifier = Modifier.padding(top = 6.dp, bottom = 26.dp),
                )

                OutlinedButton(
                    onClick = ::iniciarConGoogle,
                    enabled = !estado.cargando,
                    shape = CircleShape,
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                    border = BorderStroke(1.dp, Plomo200),
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = Tinta),
                ) {
                    Image(painter = painterResource(R.drawable.ic_google), contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(Modifier.width(10.dp))
                    Text("Iniciar sesión con Google", fontWeight = FontWeight.Medium, fontSize = 14.sp)
                }

                if (BuildConfig.DEBUG) {
                    Row(Modifier.fillMaxWidth().padding(vertical = 18.dp), verticalAlignment = Alignment.CenterVertically) {
                        HorizontalDivider(Modifier.weight(1f), color = Plomo200)
                        Text("o", fontSize = 12.sp, color = Plomo600, modifier = Modifier.padding(horizontal = 14.dp))
                        HorizontalDivider(Modifier.weight(1f), color = Plomo200)
                    }

                    Etiqueta("Correo")
                    CampoRedondo(
                        valor = estado.correo,
                        alCambiar = viewModel::cambiarCorreo,
                        pista = "correo@dominio.com",
                        teclado = KeyboardType.Email,
                    )
                    Spacer(Modifier.height(14.dp))
                    Etiqueta("Contraseña")
                    CampoRedondo(
                        valor = estado.password,
                        alCambiar = viewModel::cambiarPassword,
                        pista = "Ingresa tu contraseña",
                        teclado = KeyboardType.Password,
                        oculto = !verClave,
                        accion = {
                            Text(
                                if (verClave) "Ocultar" else "Ver",
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                color = Plomo600,
                                modifier = Modifier.clickable { verClave = !verClave }.padding(12.dp),
                            )
                        },
                    )
                    Spacer(Modifier.height(22.dp))
                    Button(
                        onClick = viewModel::entrarConCorreo,
                        enabled = !estado.cargando,
                        shape = CircleShape,
                        modifier = Modifier.fillMaxWidth().height(54.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0B0B0C), contentColor = Color.White),
                    ) { Text("Iniciar sesión", fontWeight = FontWeight.Bold, fontSize = 14.sp) }
                }

                if (estado.cargando) {
                    Spacer(Modifier.height(20.dp))
                    CircularProgressIndicator(modifier = Modifier.align(Alignment.CenterHorizontally), color = Tinta, strokeWidth = 2.dp)
                }
                estado.error?.let {
                    Text(it, color = Color(0xFF0B0B0C), fontSize = 13.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(top = 16.dp))
                }
            }
        }
    }
}

@Composable
private fun Etiqueta(texto: String) {
    Text(texto, fontSize = 13.sp, fontWeight = FontWeight.Bold, color = Tinta, modifier = Modifier.padding(bottom = 8.dp))
}

// Campo de texto con borde fino y esquinas totalmente redondeadas, como los de la web.
@Composable
private fun CampoRedondo(
    valor: String,
    alCambiar: (String) -> Unit,
    pista: String,
    teclado: KeyboardType,
    oculto: Boolean = false,
    accion: (@Composable () -> Unit)? = null,
) {
    OutlinedTextField(
        value = valor,
        onValueChange = alCambiar,
        placeholder = { Text(pista, color = Plomo400, fontSize = 14.sp) },
        singleLine = true,
        shape = CircleShape,
        visualTransformation = if (oculto) PasswordVisualTransformation() else VisualTransformation.None,
        keyboardOptions = KeyboardOptions(keyboardType = teclado),
        trailingIcon = accion,
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = Tinta,
            unfocusedBorderColor = Plomo200,
            cursorColor = Tinta,
        ),
        modifier = Modifier.fillMaxWidth(),
    )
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
