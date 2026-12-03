package com.techlink.tecsup.ui.common

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color as ColorAndroid
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Verified
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.FileProvider
import com.techlink.tecsup.ui.theme.Marino
import com.techlink.tecsup.ui.theme.Plomo600
import com.techlink.tecsup.ui.theme.Tinta
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

// Datos que muestra la tarjeta, iguales para la constancia propia y para la de otro mentor.
private data class ResumenConstancia(val horas: Double, val curso: String?, val fecha: String?)

/**
 * HU-27: la constancia de mentoría en un perfil. Solo aparece si un administrador ya la emitió.
 *  - Con [idMentor]: la de otro mentor (su perfil público o el del foro). Se puede VER completa, pero no descargar.
 *  - Con [propia] = true: la del mentor que inició sesión (Mi perfil). Además puede descargarla.
 * La vista completa usa el visor de PDF de la propia app (no otra app), así los demás no tienen un botón para guardarla.
 */
@Composable
fun ConstanciaPerfil(idMentor: Int? = null, propia: Boolean = false) {
    val repo = contenedor().estadisticas
    val contexto = LocalContext.current
    val alcance = rememberCoroutineScope()
    var resumen by remember(idMentor, propia) { mutableStateOf<ResumenConstancia?>(null) }
    var vista by remember { mutableStateOf<File?>(null) }
    var ocupado by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(idMentor, propia) {
        resumen = runCatching {
            if (propia) {
                repo.constancia().takeIf { it.puedeDescargar }?.let { ResumenConstancia(it.horasTotales, it.cursoPrincipal, it.emitidaEn) }
            } else if (idMentor != null) {
                repo.constanciaDeMentor(idMentor).takeIf { it.emitida }?.let { ResumenConstancia(it.horas, it.cursoPrincipal, it.fechaEmision) }
            } else null
        }.getOrNull() // sin constancia emitida (o sin conexión) la tarjeta simplemente no aparece
    }

    val r = resumen ?: return

    fun verCompleta() {
        error = null
        ocupado = true
        alcance.launch {
            runCatching { if (propia) repo.verConstanciaPropia() else repo.verConstanciaDeMentor(idMentor!!) }
                .onSuccess { vista = it }
                .onFailure { error = it.message ?: "No se pudo abrir la constancia." }
            ocupado = false
        }
    }

    // Solo el dueño: baja el PDF y lo abre con el lector del celular, desde donde lo guarda o lo comparte.
    fun descargar() {
        error = null
        ocupado = true
        alcance.launch {
            runCatching { repo.descargarConstancia() }
                .onSuccess { f ->
                    val uri = FileProvider.getUriForFile(contexto, "${contexto.packageName}.archivos", f)
                    runCatching {
                        contexto.startActivity(
                            Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/pdf")
                                .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                        )
                    }.onFailure { error = "No hay una app para abrir PDF en este celular." }
                }
                .onFailure { error = it.message ?: "No se pudo descargar la constancia." }
            ocupado = false
        }
    }

    Tarjeta {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(46.dp).clip(CircleShape).background(Marino), contentAlignment = Alignment.Center) {
                Icon(Icons.Outlined.Verified, contentDescription = null, tint = Color.White, modifier = Modifier.size(26.dp))
            }
            Column(Modifier.padding(start = 12.dp)) {
                Text("Constancia de mentoría", fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
                Text("Mentor certificado por TechLink", fontSize = 12.sp, color = Plomo600)
            }
        }
        FlowRow(
            Modifier.padding(top = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Etiqueta("${horasTexto(r.horas)} dictadas")
            r.curso?.takeIf { it.isNotBlank() }?.let { Etiqueta(it) }
            r.fecha?.let { Etiqueta("Emitida el ${fechaEmision(it)}") }
        }
        BotonNegro(if (ocupado) "Abriendo..." else "Ver certificado completo", ::verCompleta, Modifier.fillMaxWidth().padding(top = 12.dp), habilitado = !ocupado)
        if (propia) BotonBorde("Descargar PDF", ::descargar, Modifier.fillMaxWidth().padding(top = 8.dp), habilitado = !ocupado)
        error?.let { Text(it, fontSize = 12.sp, color = Tinta, fontWeight = FontWeight.Medium, modifier = Modifier.padding(top = 8.dp)) }
    }

    vista?.let { archivo ->
        VisorPdf(archivo) {
            vista = null
            if (!propia) archivo.delete() // la constancia ajena no se queda guardada en el celular
        }
    }
}

/** Visor de PDF a pantalla completa dentro de la app: se amplía pellizcando y se vuelve al tamaño normal con doble toque. */
@Composable
private fun VisorPdf(archivo: File, onCerrar: () -> Unit) {
    val anchoPantalla = LocalContext.current.resources.displayMetrics.widthPixels
    var paginas by remember(archivo) { mutableStateOf<List<ImageBitmap>?>(null) }
    var fallo by remember(archivo) { mutableStateOf(false) }

    LaunchedEffect(archivo) {
        val resultado = withContext(Dispatchers.IO) { runCatching { dibujarPaginas(archivo, anchoPantalla) }.getOrNull() }
        if (resultado.isNullOrEmpty()) fallo = true else paginas = resultado
    }

    Dialog(onDismissRequest = onCerrar, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        Column(Modifier.fillMaxSize().background(Color(0xFF111114))) {
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text("Constancia de mentoría", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 15.sp, modifier = Modifier.weight(1f))
                TextButton(onClick = onCerrar) { Text("Cerrar", color = Color.White, fontWeight = FontWeight.Bold) }
            }
            Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                val lista = paginas
                when {
                    fallo -> Text("No se pudo mostrar la constancia.", color = Color.White, fontSize = 13.sp)
                    lista == null -> CircularProgressIndicator(color = Color.White)
                    else -> PaginasConZoom(lista)
                }
            }
            Text(
                "Pellizca para ampliar · doble toque para volver",
                color = Color(0xFFB9BDCB), fontSize = 11.sp,
                modifier = Modifier.fillMaxWidth().padding(bottom = 14.dp),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            )
        }
    }
}

@Composable
private fun PaginasConZoom(paginas: List<ImageBitmap>) {
    var escala by remember { mutableFloatStateOf(1f) }
    var desplazamiento by remember { mutableStateOf(Offset.Zero) }
    Column(
        Modifier
            .fillMaxSize()
            .pointerInput(Unit) {
                detectTransformGestures { _, mover, zoom, _ ->
                    escala = (escala * zoom).coerceIn(1f, 5f)
                    desplazamiento = if (escala == 1f) Offset.Zero else desplazamiento + mover
                }
            }
            .pointerInput(Unit) { detectTapGestures(onDoubleTap = { escala = 1f; desplazamiento = Offset.Zero }) }
            .graphicsLayer(scaleX = escala, scaleY = escala, translationX = desplazamiento.x, translationY = desplazamiento.y),
        verticalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterVertically),
    ) {
        paginas.forEach { p ->
            Image(p, contentDescription = "Constancia de mentoría", modifier = Modifier.fillMaxWidth().padding(horizontal = 8.dp))
        }
    }
}

// Dibuja cada página del PDF como imagen (el doble del ancho de la pantalla, para que se lea bien al ampliar).
private fun dibujarPaginas(archivo: File, anchoPantalla: Int): List<ImageBitmap> {
    val ancho = (anchoPantalla * 2).coerceIn(1200, 2600)
    ParcelFileDescriptor.open(archivo, ParcelFileDescriptor.MODE_READ_ONLY).use { descriptor ->
        PdfRenderer(descriptor).use { lector ->
            return (0 until lector.pageCount).map { i ->
                lector.openPage(i).use { pagina ->
                    val alto = (ancho.toFloat() * pagina.height / pagina.width).toInt()
                    val imagen = Bitmap.createBitmap(ancho, alto, Bitmap.Config.ARGB_8888)
                    imagen.eraseColor(ColorAndroid.WHITE)
                    pagina.render(imagen, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    imagen.asImageBitmap()
                }
            }
        }
    }
}

private fun horasTexto(h: Double): String =
    if (h % 1.0 == 0.0) "${h.toInt()} h" else String.format(Locale.US, "%.1f h", h).replace('.', ',')

private fun fechaEmision(iso: String): String = runCatching {
    LocalDate.parse(iso.take(10)).format(DateTimeFormatter.ofPattern("d MMM yyyy", Locale.forLanguageTag("es-PE"))).replace(".", "")
}.getOrDefault(iso.take(10))
