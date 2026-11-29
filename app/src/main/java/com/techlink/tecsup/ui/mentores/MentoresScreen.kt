package com.techlink.tecsup.ui.mentores

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.techlink.tecsup.data.remote.MentorItemDto
import com.techlink.tecsup.data.remote.MentorRecomendadoDto
import com.techlink.tecsup.ui.common.BotonBorde
import com.techlink.tecsup.ui.common.BotonNegro
import com.techlink.tecsup.ui.common.Carga
import com.techlink.tecsup.ui.common.CargandoCentro
import com.techlink.tecsup.ui.common.DIAS_SEMANA
import com.techlink.tecsup.ui.common.Encabezado
import com.techlink.tecsup.ui.common.ErrorConReintento
import com.techlink.tecsup.ui.common.Estrellas
import com.techlink.tecsup.ui.common.Etiqueta
import com.techlink.tecsup.ui.common.FotoPerfil
import com.techlink.tecsup.ui.common.Opcion
import com.techlink.tecsup.ui.common.Tarjeta
import com.techlink.tecsup.ui.common.Vacio
import com.techlink.tecsup.ui.common.hora
import com.techlink.tecsup.ui.theme.Plomo200
import com.techlink.tecsup.ui.theme.Plomo600
import com.techlink.tecsup.ui.theme.Tinta
import java.util.Locale

private fun nota(v: Double?) = if (v == null) "Sin calificaciones" else String.format(Locale.US, "%.1f", v)

// ---------- HU-33: buscar mentores con filtros ----------
@Composable
fun MentoresScreen(viewModel: MentoresViewModel, onAbrirMentor: (Int) -> Unit) {
    val estado by viewModel.estado.collectAsState()

    Column(Modifier.fillMaxSize()) {
        Column(Modifier.padding(horizontal = 20.dp)) {
            Encabezado("Mentores", "Busca por curso y calificación")
            Text("Curso", fontSize = 12.sp, color = Plomo600, modifier = Modifier.padding(top = 8.dp, bottom = 6.dp))
        }
        LazyRow(contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            item { Opcion("Todos", estado.cursoId == null, { viewModel.elegirCurso(null) }) }
            items(estado.cursos, key = { it.id }) { c -> Opcion(c.nombre, estado.cursoId == c.id, { viewModel.elegirCurso(c.id) }) }
        }
        Text("Calificación mínima", fontSize = 12.sp, color = Plomo600, modifier = Modifier.padding(start = 20.dp, top = 10.dp, bottom = 6.dp))
        Row(Modifier.padding(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Opcion("Todas", estado.calificacionMinima == null, { viewModel.elegirCalificacion(null) })
            Opcion("3+ ★", estado.calificacionMinima == 3.0, { viewModel.elegirCalificacion(3.0) })
            Opcion("4+ ★", estado.calificacionMinima == 4.0, { viewModel.elegirCalificacion(4.0) })
            Opcion("4.5+ ★", estado.calificacionMinima == 4.5, { viewModel.elegirCalificacion(4.5) })
        }

        when (val r = estado.resultado) {
            Carga.Cargando -> CargandoCentro()
            is Carga.Error -> ErrorConReintento(r.mensaje, viewModel::buscar)
            is Carga.Listo -> {
                if (r.datos.mentores.isEmpty()) {
                    Column(Modifier.padding(20.dp)) {
                        Vacio(r.datos.mensaje ?: "No hay mentores con esos filtros.")
                        if (r.datos.sugerencias.isNotEmpty()) {
                            Text("Prueba ampliando la búsqueda:", fontSize = 12.sp, color = Plomo600, modifier = Modifier.padding(bottom = 8.dp))
                            r.datos.sugerencias.forEach { s ->
                                BotonBorde("${s.texto} (${s.resultados})", {
                                    when (s.quitar) {
                                        "curso" -> viewModel.elegirCurso(null)
                                        "calificacion" -> viewModel.elegirCalificacion(null)
                                        else -> viewModel.quitarFiltros()
                                    }
                                }, Modifier.fillMaxWidth().padding(bottom = 6.dp))
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(20.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        item { Text("${r.datos.total} ${if (r.datos.total == 1) "mentor" else "mentores"}", fontSize = 12.sp, color = Plomo600) }
                        items(r.datos.mentores, key = { it.idMentor }) { m -> TarjetaMentor(m) { onAbrirMentor(m.idMentor) } }
                    }
                }
            }
        }
    }
}

@Composable
private fun TarjetaMentor(m: MentorItemDto, onClick: () -> Unit) {
    Tarjeta(onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            FotoPerfil(m.idUsuario, m.tieneFoto, null, m.nombres, m.apellidos, tam = 52.dp)
            Column(Modifier.padding(start = 14.dp).weight(1f)) {
                Text("${m.nombres} ${m.apellidos}", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                if (!m.especialidad.isNullOrBlank()) Text(m.especialidad, fontSize = 12.sp, color = Plomo600)
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
                    Estrellas(Math.round(m.promedio ?: 0.0).toInt())
                    Text(" ${nota(m.promedio)}", fontSize = 12.sp, color = Plomo600)
                }
            }
        }
        if (m.cursos.isNotEmpty()) {
            FlowRow(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                m.cursos.take(3).forEach { Etiqueta(it) }
                if (m.cursos.size > 3) Etiqueta("+${m.cursos.size - 3}")
            }
        }
    }
}

// ---------- HU-33: recomendaciones de la IA (LlamaLink) ----------
@Composable
fun AsistenteScreen(viewModel: AsistenteViewModel, onAbrirMentor: (Int) -> Unit) {
    val estado by viewModel.estado.collectAsState()
    val resultado = estado.resultado

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Encabezado("LlamaLink", "Te busco al mejor mentor")

        if (resultado == null) {
            Tarjeta {
                Text("¿En qué cursos necesitas ayuda?", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Text("Elige hasta 5 (${estado.elegidos.size}/5)", fontSize = 11.sp, color = Plomo600, modifier = Modifier.padding(bottom = 8.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    estado.cursos.forEach { c -> Opcion(c.nombre, c.id in estado.elegidos, { viewModel.alternarCurso(c.id) }) }
                }
            }
            Tarjeta {
                Text("¿Cuándo tienes tiempo libre?", fontWeight = FontWeight.Bold, fontSize = 13.sp, modifier = Modifier.padding(bottom = 8.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    DIAS_SEMANA.forEachIndexed { i, d -> Opcion(d, (i + 1) in estado.dias, { viewModel.alternarDia(i + 1) }) }
                }
                FlowRow(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Franja.entries.forEach { f -> Opcion(f.texto, f in estado.franjas, { viewModel.alternarFranja(f) }) }
                }
            }
            Tarjeta {
                Text("Algo más que quieras contarme (opcional)", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                OutlinedTextField(
                    value = estado.nota,
                    onValueChange = viewModel::cambiarNota,
                    minLines = 2,
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Tinta, unfocusedBorderColor = Plomo200, cursorColor = Tinta),
                    modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
                )
            }
            estado.error?.let { Text(it, fontSize = 13.sp, fontWeight = FontWeight.Medium) }
            BotonNegro(if (estado.buscando) "Buscando..." else "Buscar mentores", viewModel::recomendar, habilitado = !estado.buscando)
        } else {
            resultado.mensaje?.let { Text(it, fontSize = 13.sp, color = Plomo600) }
            if (resultado.mentores.isEmpty()) Vacio("No encontré mentores que coincidan. Prueba con otros horarios o cursos.")
            resultado.mentores.forEachIndexed { i, m -> TarjetaRecomendado(i + 1, m) { onAbrirMentor(m.idMentor) } }
            BotonBorde("Nueva búsqueda", viewModel::reiniciar, Modifier.fillMaxWidth())
        }
    }
}

@Composable
private fun TarjetaRecomendado(puesto: Int, m: MentorRecomendadoDto, onClick: () -> Unit) {
    Tarjeta(onClick = onClick) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("#$puesto  ${m.nombres} ${m.apellidos}", fontWeight = FontWeight.Bold, fontSize = 15.sp)
                if (!m.especialidad.isNullOrBlank()) Text(m.especialidad, fontSize = 12.sp, color = Plomo600)
            }
            Text("${m.porcentaje}%", fontWeight = FontWeight.ExtraBold, fontSize = 22.sp)
        }
        if (m.cursosEnComun.isNotEmpty()) {
            FlowRow(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                m.cursosEnComun.forEach { Etiqueta(it) }
            }
        }
        if (m.horariosEnComun.isNotEmpty()) {
            Text(
                "Coinciden: " + m.horariosEnComun.take(3).joinToString(" · ") { "${DIAS_SEMANA.getOrElse(it.diaSemana - 1) { "" }} ${hora(it.horaInicio)}-${hora(it.horaFin)}" },
                fontSize = 11.sp, color = Plomo600, modifier = Modifier.padding(top = 8.dp),
            )
        }
        if (!m.razon.isNullOrBlank()) Text(m.razon, fontSize = 12.sp, color = Plomo600, modifier = Modifier.padding(top = 8.dp))
    }
}
