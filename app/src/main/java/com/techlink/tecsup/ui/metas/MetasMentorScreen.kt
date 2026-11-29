package com.techlink.tecsup.ui.metas

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.techlink.tecsup.data.remote.CursoDto
import com.techlink.tecsup.data.remote.MetaDto
import com.techlink.tecsup.data.remote.MetasMentorDto
import com.techlink.tecsup.data.remote.NuevaMetaRequest
import com.techlink.tecsup.data.repository.MensajeError
import com.techlink.tecsup.data.repository.MentoresRepository
import com.techlink.tecsup.data.repository.MetasMentorRepository
import com.techlink.tecsup.ui.common.BotonBorde
import com.techlink.tecsup.ui.common.BotonNegro
import com.techlink.tecsup.ui.common.Carga
import com.techlink.tecsup.ui.common.CargandoCentro
import com.techlink.tecsup.ui.common.Encabezado
import com.techlink.tecsup.ui.common.ErrorConReintento
import com.techlink.tecsup.ui.common.Etiqueta
import com.techlink.tecsup.ui.common.Opcion
import com.techlink.tecsup.ui.common.Tarjeta
import com.techlink.tecsup.ui.common.Vacio
import com.techlink.tecsup.ui.common.fechaCorta
import com.techlink.tecsup.ui.theme.Plomo200
import com.techlink.tecsup.ui.theme.Plomo600
import com.techlink.tecsup.ui.theme.Tinta
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneOffset

data class MetasMentorUiState(
    val carga: Carga<MetasMentorDto> = Carga.Cargando,
    val cursos: List<CursoDto> = emptyList(),
    val guardando: Boolean = false,
    val error: String? = null,
    val aviso: String? = null,
)

// Metas semanales que el mentor le pone a sus estudiantes (los que ya tuvieron una sesión con él).
class MetasMentorViewModel(private val repo: MetasMentorRepository, private val mentores: MentoresRepository) : ViewModel() {
    private val _estado = MutableStateFlow(MetasMentorUiState())
    val estado: StateFlow<MetasMentorUiState> = _estado.asStateFlow()

    init {
        cargar()
        viewModelScope.launch { runCatching { mentores.cursos() }.onSuccess { c -> _estado.update { it.copy(cursos = c) } } }
    }

    fun cargar() {
        _estado.update { it.copy(carga = if (it.carga is Carga.Listo) it.carga else Carga.Cargando) }
        viewModelScope.launch {
            try {
                _estado.update { it.copy(carga = Carga.Listo(repo.obtener())) }
            } catch (e: MensajeError) {
                _estado.update { it.copy(carga = Carga.Error(e.message ?: "No se pudieron cargar las metas.")) }
            }
        }
    }

    fun crear(titulo: String, idEstudiante: Int, idCurso: Int?, fecha: String?, alTerminar: () -> Unit) {
        _estado.update { it.copy(guardando = true, error = null, aviso = null) }
        viewModelScope.launch {
            try {
                repo.crear(NuevaMetaRequest(titulo.trim(), idCurso, fecha, idEstudiante))
                _estado.update { it.copy(guardando = false, aviso = "Meta creada.") }
                alTerminar()
                cargar()
            } catch (e: MensajeError) {
                _estado.update { it.copy(guardando = false, error = e.message) }
            }
        }
    }

    fun quitar(m: MetaDto) {
        viewModelScope.launch {
            try { repo.quitar(m.id); cargar() } catch (e: MensajeError) { _estado.update { it.copy(error = e.message) } }
        }
    }
}

@Composable
fun MetasMentorScreen(viewModel: MetasMentorViewModel) {
    val estado by viewModel.estado.collectAsState()
    var nueva by remember { mutableStateOf(false) }

    when (val c = estado.carga) {
        Carga.Cargando -> CargandoCentro()
        is Carga.Error -> ErrorConReintento(c.mensaje, viewModel::cargar)
        is Carga.Listo -> {
            LazyColumn(contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 16.dp, end = 16.dp, bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                item { Encabezado("Metas", "Lo que les pides a tus estudiantes") }
                item { BotonNegro("Nueva meta", { nueva = true }, habilitado = c.datos.estudiantes.isNotEmpty()) }
                if (c.datos.estudiantes.isEmpty()) item { Vacio("Todavía no tienes estudiantes. Cuando tengas una sesión con alguien, podrás ponerle metas.") }
                estado.aviso?.let { item { Text(it, fontSize = 13.sp, fontWeight = FontWeight.Medium) } }
                estado.error?.let { item { Text(it, fontSize = 13.sp, fontWeight = FontWeight.Medium) } }
                if (c.datos.metas.isEmpty() && c.datos.estudiantes.isNotEmpty()) item { Vacio("No has puesto metas todavía.") }
                items(c.datos.metas, key = { it.id }) { m ->
                    Tarjeta {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Column(Modifier.weight(1f)) {
                                Text(m.titulo, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                                Text(listOfNotNull(m.estudiante, m.curso, m.fechaEntrega?.let { "entrega ${fechaCorta(it)}" }).joinToString(" · "), fontSize = 11.sp, color = Plomo600)
                            }
                            Etiqueta(if (m.completada) "Cumplida" else if (m.atrasada) "Atrasada" else "Pendiente")
                        }
                        BotonBorde("Quitar", { viewModel.quitar(m) }, Modifier.padding(top = 8.dp), peligro = true)
                    }
                }
            }
            if (nueva) {
                DialogoNuevaMeta(c.datos, estado, onCerrar = { nueva = false }) { t, e, cu, f -> viewModel.crear(t, e, cu, f) { nueva = false } }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DialogoNuevaMeta(
    datos: MetasMentorDto,
    estado: MetasMentorUiState,
    onCerrar: () -> Unit,
    onCrear: (titulo: String, idEstudiante: Int, idCurso: Int?, fecha: String?) -> Unit,
) {
    var titulo by remember { mutableStateOf("") }
    var estudiante by remember { mutableStateOf<Int?>(datos.estudiantes.singleOrNull()?.idUsuario) }
    var curso by remember { mutableStateOf<Int?>(null) }
    var fecha by remember { mutableStateOf<String?>(null) }
    var eligiendoFecha by remember { mutableStateOf(false) }
    val completo = titulo.isNotBlank() && estudiante != null

    AlertDialog(
        onDismissRequest = onCerrar,
        title = { Text("Nueva meta", fontSize = 18.sp) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(titulo, { titulo = it.take(150) }, placeholder = { Text("¿Qué debe lograr?", fontSize = 13.sp) }, singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Tinta, unfocusedBorderColor = Plomo200, cursorColor = Tinta))
                Text("Estudiante", fontSize = 12.sp, color = Plomo600)
                datos.estudiantes.forEach { e ->
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        RadioButton(selected = estudiante == e.idUsuario, onClick = { estudiante = e.idUsuario }, colors = RadioButtonDefaults.colors(selectedColor = Tinta))
                        Text(e.nombre, fontSize = 13.sp)
                    }
                }
                Text("Curso (opcional)", fontSize = 12.sp, color = Plomo600)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    estado.cursos.forEach { cu -> Opcion(cu.nombre, curso == cu.id, { curso = if (curso == cu.id) null else cu.id }) }
                }
                BotonBorde(fecha?.let { "Entrega: ${fechaCorta(it)}" } ?: "Elegir fecha de entrega", { eligiendoFecha = true })
                estado.error?.let { Text(it, fontSize = 12.sp, fontWeight = FontWeight.Medium) }
            }
        },
        confirmButton = {
            TextButton(onClick = { onCrear(titulo, estudiante!!, curso, fecha) }, enabled = completo && !estado.guardando) {
                Text(if (estado.guardando) "Guardando..." else "Crear", color = if (completo) Tinta else Plomo600, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = { TextButton(onClick = onCerrar) { Text("Cancelar", color = Plomo600) } },
    )

    if (eligiendoFecha) {
        val pickerState = rememberDatePickerState()
        DatePickerDialog(
            onDismissRequest = { eligiendoFecha = false },
            confirmButton = {
                TextButton(onClick = {
                    pickerState.selectedDateMillis?.let { fecha = Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate().toString() }
                    eligiendoFecha = false
                }) { Text("Listo", color = Tinta, fontWeight = FontWeight.Bold) }
            },
            dismissButton = { TextButton(onClick = { eligiendoFecha = false }) { Text("Cancelar", color = Plomo600) } },
        ) { DatePicker(state = pickerState) }
    }
}
