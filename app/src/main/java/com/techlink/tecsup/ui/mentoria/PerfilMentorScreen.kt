package com.techlink.tecsup.ui.mentoria

import androidx.compose.foundation.layout.Arrangement
import com.techlink.tecsup.ui.common.hora12
import com.techlink.tecsup.ui.common.CampoCompacto
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.techlink.tecsup.data.remote.HorarioMentorDto
import com.techlink.tecsup.data.remote.PerfilMentorDto
import com.techlink.tecsup.data.remote.PerfilMentorRequest
import com.techlink.tecsup.data.repository.MensajeError
import com.techlink.tecsup.data.repository.PerfilMentorRepository
import com.techlink.tecsup.ui.common.BotonBorde
import com.techlink.tecsup.ui.common.BotonNegro
import com.techlink.tecsup.ui.common.Carga
import com.techlink.tecsup.ui.common.CargandoCentro
import com.techlink.tecsup.ui.common.DIAS_SEMANA
import com.techlink.tecsup.ui.common.Encabezado
import com.techlink.tecsup.ui.common.ErrorConReintento
import com.techlink.tecsup.ui.common.Etiqueta
import com.techlink.tecsup.ui.common.Opcion
import com.techlink.tecsup.ui.common.Tarjeta
import com.techlink.tecsup.ui.common.hora
import com.techlink.tecsup.ui.theme.Plomo200
import com.techlink.tecsup.ui.theme.Plomo400
import com.techlink.tecsup.ui.theme.Plomo600
import com.techlink.tecsup.ui.theme.Tinta
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class PerfilMentorUiState(
    val carga: Carga<PerfilMentorDto> = Carga.Cargando,
    val especialidad: String = "",
    val biografia: String = "",
    val fortalezas: List<String> = emptyList(),
    val areas: List<String> = emptyList(),
    val horarios: List<HorarioMentorDto> = emptyList(),
    val guardando: Boolean = false,
    val aviso: String? = null,
    val error: String? = null,
)

// "Mis datos" del mentor (HU-05): especialidad, fortalezas, áreas, cursos aprobados y la disponibilidad con la que la IA lo recomienda.
class PerfilMentorViewModel(private val repo: PerfilMentorRepository) : ViewModel() {
    private val _estado = MutableStateFlow(PerfilMentorUiState())
    val estado: StateFlow<PerfilMentorUiState> = _estado.asStateFlow()

    init { cargar() }

    fun cargar() {
        _estado.update { it.copy(carga = Carga.Cargando) }
        viewModelScope.launch {
            try {
                aplicar(repo.obtener())
            } catch (e: MensajeError) {
                _estado.update { it.copy(carga = Carga.Error(e.message ?: "No se pudo cargar tu perfil de mentor.")) }
            }
        }
    }

    private fun aplicar(p: PerfilMentorDto) = _estado.update {
        it.copy(carga = Carga.Listo(p), especialidad = p.especialidad.orEmpty(), biografia = p.biografia.orEmpty(), fortalezas = p.fortalezas, areas = p.areas, horarios = p.disponibilidad)
    }

    fun cambiarEspecialidad(v: String) = _estado.update { it.copy(especialidad = v.take(150), aviso = null) }
    fun cambiarBiografia(v: String) = _estado.update { it.copy(biografia = v.take(2000), aviso = null) }
    fun agregarFortaleza(v: String) = _estado.update { if (v.length < 2 || v in it.fortalezas) it else it.copy(fortalezas = it.fortalezas + v.trim(), aviso = null) }
    fun quitarFortaleza(v: String) = _estado.update { it.copy(fortalezas = it.fortalezas - v, aviso = null) }
    fun agregarArea(v: String) = _estado.update { if (v.length < 2 || v in it.areas) it else it.copy(areas = it.areas + v.trim(), aviso = null) }
    fun quitarArea(v: String) = _estado.update { it.copy(areas = it.areas - v, aviso = null) }
    fun agregarHorario(h: HorarioMentorDto) = _estado.update { it.copy(horarios = it.horarios + h, aviso = null) }
    fun quitarHorario(i: Int) = _estado.update { it.copy(horarios = it.horarios.filterIndexed { n, _ -> n != i }, aviso = null) }
    fun alternarHorario(i: Int) = _estado.update { it.copy(horarios = it.horarios.mapIndexed { n, h -> if (n == i) h.copy(activo = !h.activo) else h }, aviso = null) }

    fun guardar() {
        val actual = (_estado.value.carga as? Carga.Listo)?.datos ?: return
        val e = _estado.value
        _estado.update { it.copy(guardando = true, aviso = null, error = null) }
        viewModelScope.launch {
            try {
                val nuevo = repo.guardar(
                    PerfilMentorRequest(
                        especialidad = e.especialidad.trim().ifEmpty { null },
                        biografia = e.biografia.trim().ifEmpty { null },
                        fortalezas = e.fortalezas,
                        areas = e.areas,
                        cursoIds = actual.cursos.map { it.id },
                        disponibilidad = e.horarios.map { HorarioMentorDto(null, it.diaSemana, it.horaInicio, it.horaFin, it.activo) },
                    ),
                )
                aplicar(nuevo)
                _estado.update { it.copy(guardando = false, aviso = "Cambios guardados.") }
            } catch (ex: MensajeError) {
                _estado.update { it.copy(guardando = false, error = ex.message) }
            }
        }
    }
}

@Composable
fun PerfilMentorScreen(viewModel: PerfilMentorViewModel, onPostular: () -> Unit) {
    val estado by viewModel.estado.collectAsState()
    var nuevoHorario by remember { mutableStateOf(false) }

    when (val c = estado.carga) {
        Carga.Cargando -> CargandoCentro()
        is Carga.Error -> ErrorConReintento(c.mensaje, viewModel::cargar)
        is Carga.Listo -> Column(
            Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Encabezado("Mis datos", "Lo que ven los estudiantes de ti")

            Tarjeta {
                Text("Especialidad", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                CampoCompacto(estado.especialidad, viewModel::cambiarEspecialidad, "Ej.: Desarrollo web con React", Modifier.padding(top = 6.dp))
                Text("Biografía", fontWeight = FontWeight.Bold, fontSize = 13.sp, modifier = Modifier.padding(top = 10.dp))
                CampoCompacto(estado.biografia, viewModel::cambiarBiografia, "Cuenta tu experiencia", Modifier.padding(top = 6.dp), minLineas = 2, maxLineas = 4)
            }

            Tarjeta {
                Lista("Fortalezas técnicas", "Ej.: React, SQL", estado.fortalezas, viewModel::agregarFortaleza, viewModel::quitarFortaleza)
                HorizontalDivider(Modifier.padding(vertical = 12.dp), color = Plomo200)
                Lista("Áreas de conocimiento", "Ej.: Backend, IA", estado.areas, viewModel::agregarArea, viewModel::quitarArea)
            }

            Tarjeta {
                Text("Cursos que dictas", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                Text("Son los cursos que te aprobaron al postular.", fontSize = 11.sp, color = Plomo600, modifier = Modifier.padding(top = 2.dp, bottom = 8.dp))
                if (c.datos.cursos.isEmpty()) Text("Aún no tienes cursos aprobados.", fontSize = 12.sp, color = Plomo600)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) { c.datos.cursos.forEach { Etiqueta(it.nombre) } }
                BotonBorde("Postular a más cursos", onPostular, Modifier.padding(top = 12.dp))
            }

            Tarjeta {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("Disponibilidad", fontWeight = FontWeight.Bold, fontSize = 13.sp, modifier = Modifier.weight(1f))
                    BotonBorde("Agregar", { nuevoHorario = true })
                }
                Text("Con estos horarios te recomienda la IA y te agendan.", fontSize = 11.sp, color = Plomo600, modifier = Modifier.padding(top = 2.dp, bottom = 6.dp))
                if (estado.horarios.isEmpty()) Text("Todavía no tienes horarios.", fontSize = 12.sp, color = Plomo600)
                estado.horarios.forEachIndexed { i, h ->
                    if (i > 0) HorizontalDivider(color = Plomo200)
                    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(DIAS_SEMANA.getOrElse(h.diaSemana - 1) { "" }, fontWeight = FontWeight.Bold, fontSize = 13.sp)
                            Text("${hora12(h.horaInicio)} - ${hora12(h.horaFin)}", fontSize = 12.sp, color = Plomo600)
                        }
                        Switch(checked = h.activo, onCheckedChange = { viewModel.alternarHorario(i) }, colors = SwitchDefaults.colors(checkedTrackColor = Tinta))
                        TextButton(onClick = { viewModel.quitarHorario(i) }) { Text("Quitar", color = Color(0xFFB91C1C), fontSize = 12.sp) }
                    }
                }
            }

            estado.aviso?.let { Text(it, fontSize = 13.sp, fontWeight = FontWeight.Medium) }
            estado.error?.let { Text(it, fontSize = 13.sp, fontWeight = FontWeight.Medium) }
            BotonNegro(if (estado.guardando) "Guardando..." else "Guardar cambios", viewModel::guardar, habilitado = !estado.guardando)
        }
    }

    if (nuevoHorario) DialogoHorario(onCerrar = { nuevoHorario = false }) { viewModel.agregarHorario(it); nuevoHorario = false }
}

@Composable
private fun Lista(titulo: String, pista: String, valores: List<String>, agregar: (String) -> Unit, quitar: (String) -> Unit) {
    var texto by remember { mutableStateOf("") }
    Text(titulo, fontWeight = FontWeight.Bold, fontSize = 13.sp)
    FlowRow(Modifier.padding(vertical = if (valores.isEmpty()) 0.dp else 8.dp).padding(top = if (valores.isEmpty()) 6.dp else 0.dp, bottom = if (valores.isEmpty()) 6.dp else 0.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        valores.forEach { v -> Opcion("$v  ✕", true, { quitar(v) }) }
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        CampoCompacto(texto, { texto = it.take(100) }, pista, Modifier.weight(1f))
        BotonBorde("Agregar", { agregar(texto.trim()); texto = "" }, Modifier.padding(start = 8.dp))
    }
}

@Composable
private fun DialogoHorario(onCerrar: () -> Unit, onAgregar: (HorarioMentorDto) -> Unit) {
    var dia by remember { mutableStateOf(1) }
    var inicio by remember { mutableStateOf("08:00") }
    var fin by remember { mutableStateOf("10:00") }
    var editando by remember { mutableStateOf<String?>(null) } // "inicio" o "fin"
    val valido = inicio < fin
    AlertDialog(
        onDismissRequest = onCerrar,
        title = { Text("Nuevo horario", fontSize = 18.sp) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    DIAS_SEMANA.forEachIndexed { i, d -> Opcion(d, dia == i + 1, { dia = i + 1 }) }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text("Desde", fontSize = 11.sp, color = Plomo600)
                        BotonBorde(hora12(inicio), { editando = "inicio" })
                    }
                    Column(Modifier.weight(1f)) {
                        Text("Hasta", fontSize = 11.sp, color = Plomo600)
                        BotonBorde(hora12(fin), { editando = "fin" })
                    }
                }
                if (!valido) Text("La hora de fin debe ser después de la de inicio.", fontSize = 11.sp, color = Plomo600)
            }
        },
        confirmButton = { TextButton(onClick = { onAgregar(HorarioMentorDto(null, dia, "$inicio:00", "$fin:00", true)) }, enabled = valido) { Text("Agregar", color = if (valido) Tinta else Plomo400, fontWeight = FontWeight.Bold) } },
        dismissButton = { TextButton(onClick = onCerrar) { Text("Cancelar", color = Plomo600) } },
    )

    editando?.let { cual ->
        DialogoHora(
            titulo = if (cual == "inicio") "Hora de inicio" else "Hora de fin",
            inicial = if (cual == "inicio") inicio else fin,
            onCerrar = { editando = null },
        ) { h -> if (cual == "inicio") inicio = h else fin = h; editando = null }
    }
}

// Cualquier hora y minuto (13:20, 13:15...) con a. m. / p. m., con el selector de Material 3.
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun DialogoHora(titulo: String, inicial: String, onCerrar: () -> Unit, onElegir: (String) -> Unit) {
    val estado = androidx.compose.material3.rememberTimePickerState(
        initialHour = inicial.substring(0, 2).toIntOrNull() ?: 8,
        initialMinute = inicial.substring(3, 5).toIntOrNull() ?: 0,
        is24Hour = false,
    )
    AlertDialog(
        onDismissRequest = onCerrar,
        title = { Text(titulo, fontSize = 16.sp) },
        text = {
            androidx.compose.material3.TimeInput(
                state = estado,
                colors = androidx.compose.material3.TimePickerDefaults.colors(
                    timeSelectorSelectedContainerColor = Tinta, timeSelectorSelectedContentColor = Color.White,
                    periodSelectorSelectedContainerColor = Tinta, periodSelectorSelectedContentColor = Color.White,
                ),
            )
        },
        confirmButton = { TextButton(onClick = { onElegir("%02d:%02d".format(estado.hour, estado.minute)) }) { Text("Aceptar", color = Tinta, fontWeight = FontWeight.Bold) } },
        dismissButton = { TextButton(onClick = onCerrar) { Text("Cancelar", color = Plomo600) } },
    )
}
