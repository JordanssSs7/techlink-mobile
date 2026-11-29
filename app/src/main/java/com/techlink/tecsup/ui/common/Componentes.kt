package com.techlink.tecsup.ui.common

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import coil3.compose.SubcomposeAsyncImage
import com.techlink.tecsup.AppContainer
import com.techlink.tecsup.BuildConfig
import com.techlink.tecsup.TechLinkApp
import com.techlink.tecsup.ui.theme.Plomo100
import com.techlink.tecsup.ui.theme.Plomo200
import com.techlink.tecsup.ui.theme.Plomo400
import com.techlink.tecsup.ui.theme.Plomo600
import com.techlink.tecsup.ui.theme.Tinta
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

// ---------- Acceso a las dependencias y a los ViewModel ----------

@Composable
fun contenedor(): AppContainer = (LocalContext.current.applicationContext as TechLinkApp).contenedor

/** Crea (o recupera) el ViewModel de una pantalla. "clave" distingue pantallas iguales con datos distintos. */
@Composable
inline fun <reified VM : ViewModel> vm(clave: String? = null, crossinline crear: () -> VM): VM =
    viewModel(key = clave, factory = viewModelFactory { initializer { crear() } })

// ---------- Estado de una carga ----------

sealed interface Carga<out T> {
    data object Cargando : Carga<Nothing>
    data class Error(val mensaje: String) : Carga<Nothing>
    data class Listo<T>(val datos: T) : Carga<T>
}

// ---------- Fechas y horas ----------

private val ES = Locale.forLanguageTag("es-PE")

/** "2026-11-29" -> "Dom 29 nov". */
fun fechaCorta(iso: String): String = runCatching {
    LocalDate.parse(iso).format(DateTimeFormatter.ofPattern("EEE d MMM", ES)).replaceFirstChar { it.uppercase() }.replace(".", "")
}.getOrDefault(iso)

/** "2026-11-29" -> "Domingo 29 de noviembre". */
fun fechaLarga(iso: String): String = runCatching {
    LocalDate.parse(iso).format(DateTimeFormatter.ofPattern("EEEE d 'de' MMMM", ES)).replaceFirstChar { it.uppercase() }
}.getOrDefault(iso)

/** "15:30:00" -> "15:30". */
fun hora(h: String): String = h.take(5)

val DIAS_SEMANA = listOf("Lun", "Mar", "Mié", "Jue", "Vie", "Sáb", "Dom")

// ---------- Piezas visuales (mismo estilo de la web) ----------

@Composable
fun Encabezado(titulo: String, subtitulo: String? = null, onVolver: (() -> Unit)? = null) {
    Row(Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        if (onVolver != null) {
            IconButton(onClick = onVolver) { Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = "Volver") }
        }
        Column {
            Text(titulo, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, color = Tinta, letterSpacing = (-0.5).sp)
            if (subtitulo != null) Text(subtitulo, fontSize = 12.sp, color = Plomo600)
        }
    }
}

@Composable
fun Tarjeta(modifier: Modifier = Modifier, onClick: (() -> Unit)? = null, contenido: @Composable () -> Unit) {
    val forma = RoundedCornerShape(18.dp)
    val colores = CardDefaults.cardColors(containerColor = Color.White)
    val borde = BorderStroke(1.dp, Plomo200)
    if (onClick != null) {
        Card(onClick = onClick, modifier = modifier.fillMaxWidth(), shape = forma, colors = colores, border = borde) {
            Column(Modifier.padding(16.dp)) { contenido() }
        }
    } else {
        Card(modifier = modifier.fillMaxWidth(), shape = forma, colors = colores, border = borde) {
            Column(Modifier.padding(16.dp)) { contenido() }
        }
    }
}

@Composable
fun BotonNegro(texto: String, onClick: () -> Unit, modifier: Modifier = Modifier, habilitado: Boolean = true) {
    Button(
        onClick = onClick,
        enabled = habilitado,
        shape = CircleShape,
        modifier = modifier.fillMaxWidth().height(50.dp),
        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0B0B0C), contentColor = Color.White, disabledContainerColor = Plomo400, disabledContentColor = Color.White),
    ) { Text(texto, fontWeight = FontWeight.Bold, fontSize = 14.sp) }
}

@Composable
fun BotonBorde(texto: String, onClick: () -> Unit, modifier: Modifier = Modifier, habilitado: Boolean = true, peligro: Boolean = false) {
    OutlinedButton(
        onClick = onClick,
        enabled = habilitado,
        shape = CircleShape,
        modifier = modifier.height(44.dp),
        border = BorderStroke(1.dp, if (peligro) Color(0xFFB91C1C) else Plomo200),
        contentPadding = PaddingValues(horizontal = 18.dp),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = if (peligro) Color(0xFFB91C1C) else Tinta),
    ) { Text(texto, fontWeight = FontWeight.Medium, fontSize = 13.sp) }
}

/** Opción que se puede elegir (curso, día, etc.). Elegida = fondo negro. */
@Composable
fun Opcion(texto: String, elegida: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(if (elegida) Tinta else Color.White)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 9.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(texto, fontSize = 12.sp, fontWeight = FontWeight.Medium, color = if (elegida) Color.White else Tinta)
    }
}

/** Etiqueta pequeña, sin acción (cursos, insignias...). */
@Composable
fun Etiqueta(texto: String, modifier: Modifier = Modifier) {
    Box(modifier.clip(CircleShape).background(Plomo100).padding(horizontal = 10.dp, vertical = 4.dp)) {
        Text(texto, fontSize = 11.sp, color = Plomo600)
    }
}

@Composable
fun Estrellas(valor: Int, modifier: Modifier = Modifier, tam: Int = 14) {
    Text(
        text = "★".repeat(valor.coerceIn(0, 5)) + "☆".repeat(5 - valor.coerceIn(0, 5)),
        color = Color(0xFFF5A524),
        fontSize = tam.sp,
        modifier = modifier,
    )
}

@Composable
fun CargandoCentro(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = Tinta, strokeWidth = 2.dp) }
}

@Composable
fun ErrorConReintento(mensaje: String, onReintentar: () -> Unit, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxSize().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
        Text(mensaje, textAlign = TextAlign.Center, color = Plomo600)
        BotonBorde("Reintentar", onReintentar, Modifier.padding(top = 16.dp))
    }
}

@Composable
fun Vacio(mensaje: String, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().padding(vertical = 40.dp, horizontal = 24.dp), contentAlignment = Alignment.Center) {
        Text(mensaje, color = Plomo600, textAlign = TextAlign.Center, fontSize = 13.sp)
    }
}

/** HU-42: franja que avisa que lo que se ve es lo último guardado en el celular. */
@Composable
fun AvisoSinConexion(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxWidth().background(Plomo100).padding(horizontal = 20.dp, vertical = 8.dp)) {
        Text("Sin conexión · mostrando lo último guardado en tu celular", fontSize = 11.sp, color = Plomo600)
    }
}

/** Foto de perfil. Si la persona no tiene foto (o aún carga), se ven sus iniciales sobre fondo negro. */
@Composable
fun FotoPerfil(idUsuario: Int, tieneFoto: Boolean, version: String?, nombres: String, apellidos: String, tam: Dp = 44.dp) {
    val iniciales = "${nombres.firstOrNull() ?: ""}${apellidos.firstOrNull() ?: ""}".uppercase()
    val letras: @Composable () -> Unit = {
        Box(Modifier.size(tam).background(Tinta), contentAlignment = Alignment.Center) {
            Text(iniciales, color = Color.White, fontWeight = FontWeight.Bold, fontSize = (tam.value * 0.36f).sp)
        }
    }
    Box(Modifier.size(tam).clip(CircleShape)) {
        if (tieneFoto) {
            val url = "${BuildConfig.API_URL.trimEnd('/')}/api/usuarios/$idUsuario/foto" + (version?.let { "?v=$it" } ?: "")
            SubcomposeAsyncImage(
                model = url,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.size(tam),
                loading = { letras() },
                error = { letras() },
            )
        } else {
            letras()
        }
    }
}
