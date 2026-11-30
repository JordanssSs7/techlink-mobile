package com.techlink.tecsup.ui.common

import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.widthIn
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
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.res.painterResource
import com.techlink.tecsup.R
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
    val forma = RoundedCornerShape(16.dp)
    val colores = CardDefaults.cardColors(containerColor = Color.White)
    val borde = BorderStroke(1.dp, Plomo200)
    if (onClick != null) {
        Card(onClick = onClick, modifier = modifier.fillMaxWidth(), shape = forma, colors = colores, border = borde) {
            Column(Modifier.padding(14.dp)) { contenido() }
        }
    } else {
        Card(modifier = modifier.fillMaxWidth(), shape = forma, colors = colores, border = borde) {
            Column(Modifier.padding(14.dp)) { contenido() }
        }
    }
}

@Composable
fun BotonNegro(texto: String, onClick: () -> Unit, modifier: Modifier = Modifier, habilitado: Boolean = true) {
    Button(
        onClick = onClick,
        enabled = habilitado,
        shape = CircleShape,
        modifier = modifier.fillMaxWidth().height(46.dp),
        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0B0B0C), contentColor = Color.White, disabledContainerColor = Plomo400, disabledContentColor = Color.White),
    ) { Text(texto, fontWeight = FontWeight.Bold, fontSize = 14.sp) }
}

@Composable
fun BotonBorde(texto: String, onClick: () -> Unit, modifier: Modifier = Modifier, habilitado: Boolean = true, peligro: Boolean = false) {
    OutlinedButton(
        onClick = onClick,
        enabled = habilitado,
        shape = CircleShape,
        modifier = modifier.height(36.dp),
        border = BorderStroke(1.dp, if (peligro) Color(0xFFB91C1C) else Plomo200),
        contentPadding = PaddingValues(horizontal = 14.dp),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = if (peligro) Color(0xFFB91C1C) else Tinta),
    ) { Text(texto, fontWeight = FontWeight.Medium, fontSize = 12.sp, maxLines = 1) }
}

/** Opción que se puede elegir (curso, día, etc.). Elegida = fondo negro. */
@Composable
fun Opcion(texto: String, elegida: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(if (elegida) Tinta else Color(0xFFF1F1F4))
            .border(1.dp, if (elegida) Tinta else Plomo200, CircleShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(texto, fontSize = 12.sp, fontWeight = FontWeight.Medium, color = if (elegida) Color.White else Tinta, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.widthIn(max = 230.dp))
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

/** Quién está en línea ahora (ids de usuario). Lo entrega la pantalla principal y lo leen todos los avatares. */
val LocalEnLinea = compositionLocalOf { emptySet<Int>() }

/** Versión de las fotos de los demás: cambia cada cierto tiempo y al volver a la app, para que Coil no las deje viejas. */
val LocalVersionFotos = compositionLocalOf { "0" }

/**
 * Foto de perfil, igual que en la web. Sin foto (o mientras carga) se ven las iniciales sobre fondo negro.
 *  - esMentor: el aro dorado de TechLink rodea la foto de los mentores acreditados.
 *  - mostrarEstado: punto verde si esa persona tiene la aplicación abierta ahora mismo.
 */
@Composable
fun FotoPerfil(
    idUsuario: Int,
    tieneFoto: Boolean,
    version: String?,
    nombres: String,
    apellidos: String,
    tam: Dp = 44.dp,
    esMentor: Boolean = false,
    mostrarEstado: Boolean = true,
) {
    val iniciales = "${nombres.firstOrNull() ?: ""}${apellidos.firstOrNull() ?: ""}".uppercase()
    val letras: @Composable () -> Unit = {
        Box(Modifier.size(tam).background(Tinta), contentAlignment = Alignment.Center) {
            Text(iniciales, color = Color.White, fontWeight = FontWeight.Bold, fontSize = (tam.value * 0.36f).sp)
        }
    }
    val marco = if (esMentor) tam * 1.1f else tam
    val enLinea = mostrarEstado && idUsuario in LocalEnLinea.current
    Box(Modifier.size(marco), contentAlignment = Alignment.Center) {
        Box(Modifier.size(tam).clip(CircleShape)) {
            if (tieneFoto) {
                val url = "${BuildConfig.API_URL.trimEnd('/')}/api/usuarios/$idUsuario/foto" + "?v=${version ?: LocalVersionFotos.current}"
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
        if (esMentor) {
            Image(painterResource(R.drawable.insignia_mentor), contentDescription = "Mentor acreditado", modifier = Modifier.size(marco))
        }
        if (enLinea) {
            val punto = maxOf(10.dp, tam * 0.24f)
            Box(
                Modifier.align(Alignment.BottomEnd).size(punto).clip(CircleShape).background(Color.White).padding(2.dp).clip(CircleShape).background(Color(0xFF22C55E)),
            )
        }
    }
}

/** La etiqueta verde "Disponible" de quien tiene la aplicación abierta (igual que en la web). */
@Composable
fun EtiquetaDisponible(idUsuario: Int, modifier: Modifier = Modifier) {
    if (idUsuario !in LocalEnLinea.current) return
    Row(modifier.clip(CircleShape).background(Color(0xFFDCFCE7)).padding(horizontal = 8.dp, vertical = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.size(7.dp).clip(CircleShape).background(Color(0xFF22C55E)))
        Text("  Disponible", fontSize = 11.sp, fontWeight = FontWeight.Bold, color = Color(0xFF14532D))
    }
}

/** Estado de una sesión con color: programada en negro, completada en verde, cancelada en rojo, pendiente en ámbar. */
@Composable
fun EstadoChip(estado: String) {
    val (texto, fondo, color) = when (estado) {
        "PROGRAMADA" -> Triple("Programada", Tinta, Color.White)
        "COMPLETADA" -> Triple("Completada", Color(0xFFDCFCE7), Color(0xFF14532D))
        "CANCELADA" -> Triple("Cancelada", Color(0xFFFEE2E2), Color(0xFF991B1B))
        "PENDIENTE" -> Triple("Pendiente", Color(0xFFFEF3C7), Color(0xFF92400E))
        else -> Triple(estado.lowercase().replaceFirstChar { it.uppercase() }, Plomo100, Plomo600)
    }
    Box(Modifier.clip(CircleShape).background(fondo).padding(horizontal = 9.dp, vertical = 3.dp)) {
        Text(texto, fontSize = 10.sp, fontWeight = FontWeight.Bold, color = color)
    }
}

/** "13:20:00" -> "1:20 p. m." (como en la web). */
fun hora12(h: String): String {
    val hh = h.substring(0, 2).toIntOrNull() ?: return h
    val mm = h.substring(3, 5)
    return "${if (hh % 12 == 0) 12 else hh % 12}:$mm ${if (hh < 12) "a. m." else "p. m."}"
}

/** Campo de texto bajo y redondeado (el de Material mide 56 dp de alto, demasiado para formularios largos). */
@Composable
fun CampoCompacto(
    valor: String,
    alCambiar: (String) -> Unit,
    pista: String,
    modifier: Modifier = Modifier,
    minLineas: Int = 1,
    maxLineas: Int = 1,
) {
    val forma = RoundedCornerShape(12.dp)
    androidx.compose.foundation.text.BasicTextField(
        value = valor,
        onValueChange = alCambiar,
        textStyle = androidx.compose.ui.text.TextStyle(fontFamily = com.techlink.tecsup.ui.theme.JetBrainsMono, fontSize = 13.sp, color = Tinta),
        singleLine = maxLineas == 1,
        minLines = minLineas,
        maxLines = maxLineas,
        cursorBrush = androidx.compose.ui.graphics.SolidColor(Tinta),
        modifier = modifier.fillMaxWidth(),
        decorationBox = { campo ->
            Box(Modifier.fillMaxWidth().clip(forma).background(Color.White).border(1.dp, Plomo200, forma).padding(horizontal = 12.dp, vertical = 9.dp)) {
                if (valor.isEmpty()) Text(pista, color = Plomo400, fontSize = 13.sp)
                campo()
            }
        },
    )
}


/** Se incrementa cada pocos segundos y cuando el servidor avisa de algo: las pantallas lo usan para ponerse al día. */
val LocalPulso = compositionLocalOf { 0 }

/** Vuelve a pedir los datos de la pantalla cada vez que late el pulso (no la primera vez: ya se cargó al abrirla). */
@Composable
fun AlLatir(accion: () -> Unit) {
    val pulso = LocalPulso.current
    val actual = androidx.compose.runtime.rememberUpdatedState(accion)
    var primera by remember { mutableStateOf(true) }
    LaunchedEffect(pulso) { if (primera) primera = false else actual.value() }
}
