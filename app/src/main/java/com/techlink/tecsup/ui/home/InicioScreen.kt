package com.techlink.tecsup.ui.home

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.techlink.tecsup.R
import com.techlink.tecsup.data.remote.ProgresoDto
import com.techlink.tecsup.data.remote.SesionHistorialDto
import com.techlink.tecsup.data.remote.UsuarioSesion
import com.techlink.tecsup.data.repository.MetasRepository
import com.techlink.tecsup.data.repository.SesionesRepository
import com.techlink.tecsup.ui.common.EstadoChip
import com.techlink.tecsup.ui.common.fechaCorta
import com.techlink.tecsup.ui.common.hora
import com.techlink.tecsup.ui.theme.Plomo100
import com.techlink.tecsup.ui.theme.Plomo200
import com.techlink.tecsup.ui.theme.Plomo600
import com.techlink.tecsup.ui.theme.Tinta
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class InicioUiState(
    val proximas: List<SesionHistorialDto> = emptyList(),
    val recientes: List<SesionHistorialDto> = emptyList(),
    val pendientes: Int = 0,
    val progreso: ProgresoDto? = null,
)

// Lo que resume el inicio: próximas sesiones, solicitudes por responder (mentor) y el avance de las metas (estudiante).
class InicioViewModel(private val sesiones: SesionesRepository, private val metas: MetasRepository, private val esMentor: Boolean) : ViewModel() {
    private val _estado = MutableStateFlow(InicioUiState())
    val estado: StateFlow<InicioUiState> = _estado.asStateFlow()

    init {
        viewModelScope.launch {
            runCatching { sesiones.historial(null).datos }.onSuccess { todas ->
                val proximas = todas.filter { it.estado == "PROGRAMADA" }.sortedWith(compareBy({ it.fecha }, { it.horaInicio })).take(3)
                val recientes = todas.filter { it.estado == "COMPLETADA" }.sortedWith(compareByDescending<SesionHistorialDto> { it.fecha }.thenByDescending { it.horaInicio }).take(2)
                _estado.update { it.copy(proximas = proximas, recientes = recientes, pendientes = todas.count { s -> s.estado == "PENDIENTE" }) }
            }
        }
        if (!esMentor) {
            viewModelScope.launch {
                runCatching { metas.obtener().datos.semana }.onSuccess { p -> _estado.update { it.copy(progreso = p) } }
            }
        }
    }
}

// Inicio: portada con la imagen de TechLink, cuatro accesos rápidos (el resto en "Más") y un resumen de lo que viene.
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InicioScreen(
    viewModel: InicioViewModel,
    usuario: UsuarioSesion,
    esMentor: Boolean,
    abrirAgente: () -> Unit,
    irA: (Seccion) -> Unit,
) {
    val estado by viewModel.estado.collectAsState()
    var masAbierto by remember { mutableStateOf(false) }
    val todos = if (esMentor) {
        listOf(Seccion.Sesiones, Seccion.Charlas, Seccion.Foro, Seccion.Metas, Seccion.Calendario, Seccion.Estadisticas, Seccion.MisDatos, Seccion.Ayuda)
    } else {
        listOf(Seccion.Mentores, Seccion.Sesiones, Seccion.Metas, Seccion.Charlas, Seccion.Foro, Seccion.Calendario, Seccion.SerMentor, Seccion.Ayuda)
    }
    val principales = todos.take(4)
    val otros = todos.drop(4)

    LazyColumn(contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 2.dp, bottom = 16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // Portada
        item {
            Box(Modifier.fillMaxWidth().height(170.dp).clip(RoundedCornerShape(24.dp)).background(Tinta)) {
                Image(
                    painterResource(if (esMentor) R.drawable.mentor_mentoria else R.drawable.inicio_escritorio),
                    contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.matchParentSize(),
                )
                Box(Modifier.matchParentSize().background(Brush.horizontalGradient(0f to Color(0xF2000020), 0.7f to Color(0xB3000020), 1f to Color(0x33000020))))
                Column(Modifier.padding(20.dp).fillMaxWidth(0.75f), verticalArrangement = Arrangement.Center) {
                    Text("Hola, ${usuario.nombres.substringBefore(' ')}", color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 22.sp)
                    Text(
                        if (esMentor) "Guía a quienes empiezan y haz crecer la comunidad." else "Conecta, aprende y avanza con un mentor.",
                        color = Color(0xFFE4E4EE), fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp, bottom = 12.dp),
                    )
                    Box(
                        Modifier.clip(CircleShape).background(Color.White).clickable { if (esMentor) irA(Seccion.Sesiones) else abrirAgente() }
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                    ) { Text(if (esMentor) "Ver mis sesiones" else "Hablar con LlamaLink", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = Tinta) }
                }
            }
        }

        // Accesos rápidos: cuatro y "Más"
        item {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                principales.forEach { s -> Acceso(s.titulo) { irA(s) } }
                Acceso("Más", icono = null) { masAbierto = true }
            }
        }

        // Mentor: solicitudes por responder
        if (esMentor && estado.pendientes > 0) {
            item {
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Tinta).clickable { irA(Seccion.Sesiones) }.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("${estado.pendientes}", color = Color.White, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold)
                    Column(Modifier.padding(start = 12.dp)) {
                        Text(if (estado.pendientes == 1) "Solicitud por responder" else "Solicitudes por responder", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Text("Toca para aceptarlas o rechazarlas", color = Color(0xFFB8B8C0), fontSize = 11.sp)
                    }
                }
            }
        }

        // Estudiante: avance de metas
        estado.progreso?.takeIf { it.total > 0 }?.let { p ->
            item {
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Color.White).clickable { irA(Seccion.Metas) }.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.Bottom) {
                        Text("${p.porcentaje}%", fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
                        Text("  de tus metas de la semana", fontSize = 12.sp, color = Plomo600, modifier = Modifier.padding(bottom = 3.dp))
                    }
                    Box(Modifier.fillMaxWidth().padding(top = 8.dp).height(7.dp).clip(CircleShape).background(Plomo100)) {
                        Box(Modifier.fillMaxWidth(p.porcentaje.coerceIn(0, 100) / 100f).height(7.dp).clip(CircleShape).background(Tinta))
                    }
                    Text("${p.completadas} de ${p.total} completadas", fontSize = 11.sp, color = Plomo600, modifier = Modifier.padding(top = 6.dp))
                }
            }
        }

        // Próximas sesiones (o las últimas, si todavía no hay ninguna programada)
        val lista = estado.proximas.ifEmpty { estado.recientes }
        item {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(if (estado.proximas.isNotEmpty() || estado.recientes.isEmpty()) "Próximas sesiones" else "Tus últimas sesiones", fontWeight = FontWeight.ExtraBold, fontSize = 15.sp, modifier = Modifier.weight(1f))
                Text("Ver todas", fontSize = 12.sp, fontWeight = FontWeight.Bold, modifier = Modifier.clickable { irA(Seccion.Sesiones) })
            }
        }
        if (lista.isEmpty()) {
            item {
                Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Color.White).padding(16.dp)) {
                    Text(
                        if (esMentor) "No tienes sesiones programadas." else "Aún no tienes sesiones. Busca un mentor y agenda la primera.",
                        fontSize = 12.sp, color = Plomo600,
                    )
                }
            }
        } else {
            item {
                Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Color.White)) {
                    lista.forEachIndexed { i, s ->
                        if (i > 0) HorizontalDivider(color = Plomo200, modifier = Modifier.padding(horizontal = 14.dp))
                        Row(Modifier.fillMaxWidth().clickable { irA(Seccion.Sesiones) }.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                            val partes = fechaCorta(s.fecha).split(" ")
                            Column(Modifier.clip(RoundedCornerShape(12.dp)).background(Tinta).padding(horizontal = 10.dp, vertical = 6.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(partes.getOrElse(1) { "" }, color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
                                Text(partes.getOrElse(2) { "" }, color = Color(0xFFB8B8C0), fontSize = 9.sp)
                            }
                            Column(Modifier.padding(start = 12.dp).weight(1f)) {
                                Text(s.contraparte, fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1)
                                Text("${hora(s.horaInicio)} - ${hora(s.horaFin)}" + (s.curso?.let { " · $it" } ?: ""), fontSize = 11.sp, color = Plomo600, maxLines = 1)
                            }
                            EstadoChip(s.estado)
                        }
                    }
                }
            }
        }
    }

    // "Más": el resto de las secciones, en una ventana que sube desde abajo
    if (masAbierto) {
        ModalBottomSheet(onDismissRequest = { masAbierto = false }, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true), containerColor = Color.White) {
            Column(Modifier.padding(horizontal = 20.dp).padding(bottom = 28.dp)) {
                Text("Más secciones", fontWeight = FontWeight.ExtraBold, fontSize = 16.sp, modifier = Modifier.padding(bottom = 14.dp))
                otros.chunked(4).forEach { fila ->
                    Row(Modifier.fillMaxWidth().padding(bottom = 12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        fila.forEach { s -> Acceso(s.titulo, s.icono) { masAbierto = false; irA(s) } }
                        repeat(4 - fila.size) { Box(Modifier.size(64.dp)) }
                    }
                }
            }
        }
    }
}

// Un acceso rápido: círculo con su icono y el nombre debajo.
@Composable
private fun Acceso(texto: String, icono: androidx.compose.ui.graphics.vector.ImageVector? = null, onClick: () -> Unit) {
    val seccion = Seccion.entries.firstOrNull { it.titulo == texto }
    Column(Modifier.clickable(onClick = onClick).padding(2.dp).size(width = 64.dp, height = 82.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(Modifier.size(54.dp).clip(CircleShape).background(Color.White), contentAlignment = Alignment.Center) {
            Icon(icono ?: seccion?.icono ?: Icons.Outlined.MoreHoriz, contentDescription = texto, tint = Tinta, modifier = Modifier.size(24.dp))
        }
        Text(texto, fontSize = 11.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(top = 6.dp), maxLines = 1)
    }
}
