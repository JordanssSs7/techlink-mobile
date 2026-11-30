package com.techlink.tecsup.ui.sesiones

import com.techlink.tecsup.ui.common.AlLatir
import androidx.compose.foundation.clickable
import com.techlink.tecsup.ui.common.EstadoChip
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.techlink.tecsup.data.remote.SesionHistorialDto
import com.techlink.tecsup.ui.common.AvisoSinConexion
import com.techlink.tecsup.ui.common.BotonBorde
import com.techlink.tecsup.ui.common.Carga
import com.techlink.tecsup.ui.common.CargandoCentro
import com.techlink.tecsup.ui.common.Encabezado
import com.techlink.tecsup.ui.common.ErrorConReintento
import com.techlink.tecsup.ui.common.Estrellas
import com.techlink.tecsup.ui.common.Opcion
import com.techlink.tecsup.ui.common.Vacio
import com.techlink.tecsup.ui.common.fechaCorta
import com.techlink.tecsup.ui.common.hora
import com.techlink.tecsup.ui.theme.Plomo200
import com.techlink.tecsup.ui.theme.Plomo600
import com.techlink.tecsup.ui.theme.Tinta

// HU-36 y HU-38: mis sesiones, con reprogramar, cancelar y calificar.
@Composable
fun SesionesScreen(
    viewModel: SesionesViewModel,
    esMentor: Boolean,
    onReprogramar: (idMentor: Int, idSesion: Int) -> Unit,
    onAgendarOtra: (idMentor: Int, curso: String?) -> Unit,
    onRecursos: (idSesion: Int) -> Unit,
    onChat: (idSesion: Int) -> Unit,
) {
    AlLatir(viewModel::cargar)
    val estado by viewModel.estado.collectAsState()

    Column(Modifier.fillMaxSize()) {
        Column(Modifier.padding(horizontal = 20.dp)) {
            Encabezado("Mis sesiones", if (esMentor) "Tus mentorías" else "Tu historial de mentorías")
        }
        androidx.compose.foundation.lazy.LazyRow(contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            item { Opcion("Todas", estado.filtro == null, { viewModel.elegirFiltro(null) }) }
            item { Opcion("Programadas", estado.filtro == "PROGRAMADA", { viewModel.elegirFiltro("PROGRAMADA") }) }
            item { Opcion("Completadas", estado.filtro == "COMPLETADA", { viewModel.elegirFiltro("COMPLETADA") }) }
            item { Opcion("Canceladas", estado.filtro == "CANCELADA", { viewModel.elegirFiltro("CANCELADA") }) }
        }
        if (estado.sinConexion) AvisoSinConexion()
        estado.aviso?.let { Text(it, fontSize = 13.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)) }
        // Un error (por ejemplo, "ya pasaron más de 5 minutos") sale en una ventana para que no pase desapercibido.
        estado.error?.let { mensaje ->
            androidx.compose.material3.AlertDialog(
                onDismissRequest = viewModel::descartarMensajes,
                title = { Text("No se pudo completar", fontSize = 16.sp) },
                text = { Text(mensaje, fontSize = 13.sp) },
                confirmButton = { androidx.compose.material3.TextButton(onClick = viewModel::descartarMensajes) { Text("Entendido", color = Tinta, fontWeight = FontWeight.Bold) } },
            )
        }

        when (val l = estado.lista) {
            Carga.Cargando -> CargandoCentro()
            is Carga.Error -> ErrorConReintento(l.mensaje, viewModel::cargar)
            is Carga.Listo -> {
                if (l.datos.isEmpty()) {
                    Vacio("No tienes sesiones${if (estado.filtro != null) " con ese estado" else " todavía"}.")
                } else {
                    LazyColumn(
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(l.datos, key = { it.id }) { s -> TarjetaSesion(s, esMentor, estado.ocupado, viewModel, onReprogramar, onAgendarOtra, onRecursos, onChat) }
                    }
                }
            }
        }
    }

    estado.porCancelar?.let { s ->
        AlertDialog(
            onDismissRequest = { viewModel.pedirCancelar(null) },
            title = { Text("¿Cancelar la sesión?") },
            text = { Text("${fechaCorta(s.fecha)} · ${hora(s.horaInicio)} con ${s.contraparte}. Se avisará a la otra persona.") },
            confirmButton = { TextButton(onClick = viewModel::confirmarCancelar) { Text("Sí, cancelar", color = Tinta, fontWeight = FontWeight.Bold) } },
            dismissButton = { TextButton(onClick = { viewModel.pedirCancelar(null) }) { Text("Volver", color = Plomo600) } },
        )
    }
    estado.porCalificar?.let { s ->
        CalificarDialog(
            titulo = "Califica a ${s.contraparte}",
            onCancelar = { viewModel.pedirCalificar(null) },
            onEnviar = viewModel::calificar,
        )
    }
}

@Composable
private fun TarjetaSesion(
    s: SesionHistorialDto,
    esMentor: Boolean,
    ocupado: Boolean,
    viewModel: SesionesViewModel,
    onReprogramar: (Int, Int) -> Unit,
    onAgendarOtra: (Int, String?) -> Unit,
    onRecursos: (Int) -> Unit,
    onChat: (Int) -> Unit,
) {
    val abrir = LocalUriHandler.current
    val forma = androidx.compose.foundation.shape.RoundedCornerShape(16.dp)
    Column(Modifier.fillMaxWidth().clip(forma).background(androidx.compose.ui.graphics.Color.White).border(1.dp, Plomo200, forma).padding(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            // Bloque de fecha, como en el inicio
            val partes = fechaCorta(s.fecha).split(" ")
            Column(
                Modifier.clip(androidx.compose.foundation.shape.RoundedCornerShape(12.dp)).background(Tinta).padding(horizontal = 10.dp, vertical = 6.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(partes.getOrElse(1) { "" }, color = androidx.compose.ui.graphics.Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
                Text(partes.getOrElse(2) { "" }, color = androidx.compose.ui.graphics.Color(0xFFB8B8C0), fontSize = 9.sp)
            }
            Column(Modifier.padding(start = 12.dp).weight(1f)) {
                Text(s.contraparte, fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                Text("${hora(s.horaInicio)} - ${hora(s.horaFin)}", fontSize = 11.sp, color = Plomo600, maxLines = 1)
                // El curso va en su propia línea y completo (antes se cortaba junto al horario)
                if (!s.curso.isNullOrBlank()) Text(s.curso, fontSize = 11.sp, fontWeight = FontWeight.Medium, maxLines = 2)
                if (s.estrellas != null) Estrellas(s.estrellas, tam = 11)
            }
            EstadoChip(s.estado)
        }

        val reunion = !s.enlaceReunion.isNullOrBlank() && s.estado == "PROGRAMADA"
        val conRecursos = (esMentor && (s.estado == "PROGRAMADA" || s.estado == "COMPLETADA")) || (!esMentor && s.recursos > 0)
        val hayAcciones = reunion || conRecursos || s.estado == "PROGRAMADA" || (esMentor && s.estado == "PENDIENTE") ||
            (!esMentor && (s.puedeModificar || s.puedeCalificar || (s.mentorId != null && s.estado == "COMPLETADA")))
        if (hayAcciones) {
            FlowRow(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                // La reunión es la sala de la propia app (videollamada y chat). El enlace del navegador apunta a la web y no sirve desde el celular.
                if (s.estado == "PROGRAMADA") BotonBorde("Entrar a la sala", { onChat(s.id) }, habilitado = !ocupado)
                if (esMentor && s.estado == "PENDIENTE") {
                    BotonBorde("Aceptar", { viewModel.aceptar(s) }, habilitado = !ocupado)
                    BotonBorde("Rechazar", { viewModel.rechazar(s) }, habilitado = !ocupado, peligro = true)
                }
                if (conRecursos) BotonBorde(if (esMentor) "Recursos" else "Recursos (${s.recursos})", { onRecursos(s.id) })
                if (!esMentor && s.puedeModificar && s.mentorId != null) BotonBorde("Reprogramar", { onReprogramar(s.mentorId, s.id) }, habilitado = !ocupado)
                // Otra sesión con el mismo mentor y el mismo curso (solo el estudiante agenda).
                if (!esMentor && s.mentorId != null && (s.estado == "COMPLETADA" || s.estado == "PROGRAMADA")) BotonBorde("Agendar otra", { onAgendarOtra(s.mentorId, s.curso) }, habilitado = !ocupado)
                if (!esMentor && s.puedeModificar) BotonBorde("Cancelar", { viewModel.pedirCancelar(s) }, habilitado = !ocupado, peligro = true)
                if (!esMentor && s.puedeCalificar) BotonBorde("Calificar", { viewModel.pedirCalificar(s) }, habilitado = !ocupado)
            }
        }
    }
}

/** HU-38: ventana para calificar de 1 a 5 estrellas con un comentario opcional. */
@Composable
fun CalificarDialog(titulo: String, onCancelar: () -> Unit, onEnviar: (Int, String) -> Unit) {
    var estrellas by remember { mutableIntStateOf(0) }
    var comentario by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onCancelar,
        title = { Text(titulo, fontSize = 18.sp) },
        text = {
            Column {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    (1..5).forEach { n ->
                        Text(
                            if (n <= estrellas) "★" else "☆",
                            fontSize = 34.sp,
                            color = androidx.compose.ui.graphics.Color(0xFFF5A524),
                            modifier = Modifier.clickable { estrellas = n },
                        )
                    }
                }
                OutlinedTextField(
                    value = comentario,
                    onValueChange = { comentario = it.take(500) },
                    placeholder = { Text("Comentario (opcional)", fontSize = 13.sp, color = Plomo600) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Text),
                    minLines = 2,
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Tinta, unfocusedBorderColor = Plomo200, cursorColor = Tinta),
                    modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                )
            }
        },
        confirmButton = {
            TextButton(onClick = { onEnviar(estrellas, comentario) }, enabled = estrellas > 0) {
                Text("Enviar", color = if (estrellas > 0) Tinta else Plomo600, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = { TextButton(onClick = onCancelar) { Text("Ahora no", color = Plomo600) } },
    )
}
