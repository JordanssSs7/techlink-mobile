package com.techlink.tecsup.ui.mentores

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.techlink.tecsup.ui.common.BotonNegro
import com.techlink.tecsup.ui.common.Carga
import com.techlink.tecsup.ui.common.CargandoCentro
import com.techlink.tecsup.ui.common.Encabezado
import com.techlink.tecsup.ui.common.ErrorConReintento
import com.techlink.tecsup.ui.common.Estrellas
import com.techlink.tecsup.ui.common.Etiqueta
import com.techlink.tecsup.ui.common.EtiquetaDisponible
import com.techlink.tecsup.ui.common.FotoPerfil
import com.techlink.tecsup.ui.common.Tarjeta
import com.techlink.tecsup.ui.theme.Plomo600
import java.util.Locale

// HU-34: perfil y reputación de un mentor, con el botón para agendar directamente.
@Composable
fun MentorPerfilScreen(viewModel: MentorPerfilViewModel, onVolver: () -> Unit, onAgendar: (Int) -> Unit) {
    val estado by viewModel.estado.collectAsState()
    when (val e = estado) {
        Carga.Cargando -> CargandoCentro()
        is Carga.Error -> ErrorConReintento(e.mensaje, viewModel::cargar)
        is Carga.Listo -> {
            val m = e.datos
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Encabezado("Mentor", onVolver = onVolver)

                Tarjeta {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        FotoPerfil(m.idUsuario, m.tieneFoto, null, m.nombres, m.apellidos, tam = 72.dp, esMentor = true)
                        Column(Modifier.padding(start = 16.dp)) {
                            Text("${m.nombres} ${m.apellidos}", fontWeight = FontWeight.Bold, fontSize = 17.sp)
                            EtiquetaDisponible(m.idUsuario, Modifier.padding(top = 2.dp))
                            if (!m.especialidad.isNullOrBlank()) Text(m.especialidad, fontSize = 12.sp, color = Plomo600)
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(top = 4.dp)) {
                                Estrellas(Math.round(m.promedio ?: 0.0).toInt())
                                Text(
                                    if (m.promedio == null) " Sin calificaciones" else " ${String.format(Locale.US, "%.1f", m.promedio)} (${m.totalCalificaciones ?: 0})",
                                    fontSize = 12.sp, color = Plomo600,
                                )
                            }
                        }
                    }
                    Row(Modifier.fillMaxWidth().padding(top = 14.dp), horizontalArrangement = Arrangement.SpaceEvenly) {
                        Dato("${m.sesionesCompletadas ?: 0}", "sesiones")
                        Dato(String.format(Locale.US, "%.0f", m.horasDictadas ?: 0.0), "horas")
                        Dato("${m.cursos.size}", "cursos")
                    }
                }

                val presentacion = m.descripcion?.takeIf { it.isNotBlank() } ?: m.biografia?.takeIf { it.isNotBlank() }
                if (presentacion != null) Tarjeta { Text(presentacion, fontSize = 13.sp) }

                // HU-27: su constancia, si ya fue emitida (se puede ver completa, no descargar).
                com.techlink.tecsup.ui.common.ConstanciaPerfil(idMentor = m.idMentor)

                if (m.insignias.isNotEmpty()) {
                    Tarjeta {
                        Text("Insignias", fontWeight = FontWeight.Bold, fontSize = 13.sp, modifier = Modifier.padding(bottom = 8.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            m.insignias.forEach { Etiqueta(it.nombre) }
                        }
                    }
                }

                if (m.cursos.isNotEmpty() || m.fortalezas.isNotEmpty()) {
                    Tarjeta {
                        if (m.cursos.isNotEmpty()) {
                            Text("Cursos que domina", fontWeight = FontWeight.Bold, fontSize = 13.sp, modifier = Modifier.padding(bottom = 8.dp))
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                m.cursos.forEach { Etiqueta(it) }
                            }
                        }
                        if (m.fortalezas.isNotEmpty()) {
                            Text("Fortalezas", fontWeight = FontWeight.Bold, fontSize = 13.sp, modifier = Modifier.padding(top = 14.dp, bottom = 8.dp))
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                m.fortalezas.forEach { Etiqueta(it) }
                            }
                        }
                    }
                }

                Tarjeta {
                    Text("Comentarios recientes", fontWeight = FontWeight.Bold, fontSize = 13.sp, modifier = Modifier.padding(bottom = 8.dp))
                    if (m.comentarios.isEmpty()) {
                        Text("Todavía no tiene comentarios.", fontSize = 12.sp, color = Plomo600)
                    }
                    m.comentarios.forEach { c ->
                        Column(Modifier.padding(bottom = 10.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Estrellas(c.estrellas ?: 0, tam = 12)
                                Text("  ${c.estudiante.orEmpty()}", fontSize = 11.sp, color = Plomo600)
                            }
                            if (!c.comentario.isNullOrBlank()) Text(c.comentario, fontSize = 13.sp)
                        }
                    }
                }

                BotonNegro("Agendar una sesión", { onAgendar(m.idMentor) })
            }
        }
    }
}

@Composable
private fun Dato(valor: String, etiqueta: String) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(valor, fontWeight = FontWeight.ExtraBold, fontSize = 20.sp)
        Text(etiqueta, fontSize = 11.sp, color = Plomo600)
    }
}
