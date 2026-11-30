package com.techlink.tecsup.ui.foro

import com.techlink.tecsup.ui.common.AlLatir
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.techlink.tecsup.data.remote.ConsultaResumenDto
import com.techlink.tecsup.data.remote.CursoDto
import com.techlink.tecsup.data.repository.ForoRepository
import com.techlink.tecsup.data.repository.MensajeError
import com.techlink.tecsup.data.repository.MentoresRepository
import com.techlink.tecsup.ui.common.BotonNegro
import com.techlink.tecsup.ui.common.Carga
import com.techlink.tecsup.ui.common.CargandoCentro
import com.techlink.tecsup.ui.common.Encabezado
import com.techlink.tecsup.ui.common.ErrorConReintento
import com.techlink.tecsup.ui.common.Etiqueta
import com.techlink.tecsup.ui.common.EtiquetaDisponible
import com.techlink.tecsup.ui.common.FotoPerfil
import com.techlink.tecsup.ui.common.Opcion
import com.techlink.tecsup.ui.common.Tarjeta
import com.techlink.tecsup.ui.common.Vacio
import com.techlink.tecsup.ui.theme.Plomo200
import com.techlink.tecsup.ui.theme.Plomo600
import com.techlink.tecsup.ui.theme.Tinta
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class ForoUiState(
    val cursos: List<CursoDto> = emptyList(),
    val cursoId: Int? = null,
    val texto: String = "",
    val lista: Carga<List<ConsultaResumenDto>> = Carga.Cargando,
    val publicando: Boolean = false,
    val errorPublicar: String? = null,
    val publicadaId: Int? = null,
)

// HU-43: consultas del foro por curso (la lista y publicar una nueva).
class ForoViewModel(private val foro: ForoRepository, private val mentores: MentoresRepository) : ViewModel() {
    private val _estado = MutableStateFlow(ForoUiState())
    val estado: StateFlow<ForoUiState> = _estado.asStateFlow()

    init {
        viewModelScope.launch { runCatching { mentores.cursos() }.onSuccess { c -> _estado.update { it.copy(cursos = c) } } }
        cargar()
    }

    fun elegirCurso(id: Int?) { _estado.update { it.copy(cursoId = id) }; cargar() }
    fun cambiarTexto(t: String) = _estado.update { it.copy(texto = t) }

    fun cargar() {
        val e = _estado.value
        _estado.update { it.copy(lista = if (it.lista is Carga.Listo) it.lista else Carga.Cargando) }
        viewModelScope.launch {
            try {
                _estado.update { it.copy(lista = Carga.Listo(foro.consultas(e.cursoId, e.texto))) }
            } catch (ex: MensajeError) {
                _estado.update { it.copy(lista = Carga.Error(ex.message ?: "No se pudo cargar el foro.")) }
            }
        }
    }

    fun publicar(cursoId: Int, titulo: String, contenido: String) {
        _estado.update { it.copy(publicando = true, errorPublicar = null) }
        viewModelScope.launch {
            try {
                val c = foro.publicar(cursoId, titulo, contenido)
                _estado.update { it.copy(publicando = false, publicadaId = c.id) }
                cargar()
            } catch (ex: MensajeError) {
                _estado.update { it.copy(publicando = false, errorPublicar = ex.message) }
            }
        }
    }

    fun limpiarPublicada() = _estado.update { it.copy(publicadaId = null, errorPublicar = null) }
}

@Composable
fun ForoScreen(viewModel: ForoViewModel, onAbrir: (Int) -> Unit) {
    AlLatir(viewModel::cargar)
    val estado by viewModel.estado.collectAsState()
    var nueva by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize()) {
        Column(Modifier.padding(horizontal = 20.dp)) {
            Encabezado("Foro", "Resuelve dudas sin agendar una sesión")
            OutlinedTextField(
                value = estado.texto,
                onValueChange = viewModel::cambiarTexto,
                placeholder = { Text("Buscar consultas", color = Plomo600, fontSize = 13.sp) },
                singleLine = true,
                shape = CircleShape,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { viewModel.cargar() }),
                colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Tinta, unfocusedBorderColor = Plomo200, cursorColor = Tinta),
                modifier = Modifier.fillMaxWidth().padding(top = 8.dp),
            )
        }
        LazyRow(
            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 20.dp, vertical = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            item { Opcion("Todos", estado.cursoId == null, { viewModel.elegirCurso(null) }) }
            items(estado.cursos, key = { it.id }) { c -> Opcion(c.nombre, estado.cursoId == c.id, { viewModel.elegirCurso(c.id) }) }
        }
        Column(Modifier.padding(horizontal = 20.dp)) { BotonNegro("Nueva consulta", { nueva = true }) }

        when (val l = estado.lista) {
            Carga.Cargando -> CargandoCentro()
            is Carga.Error -> ErrorConReintento(l.mensaje, viewModel::cargar)
            is Carga.Listo -> {
                if (l.datos.isEmpty()) Vacio("Todavía no hay consultas. Sé la primera persona en preguntar.")
                else LazyColumn(contentPadding = androidx.compose.foundation.layout.PaddingValues(20.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(l.datos, key = { it.id }) { c ->
                        Tarjeta(onClick = { onAbrir(c.id) }) {
                            Text(c.titulo, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                            if (!c.extracto.isNullOrBlank()) Text(c.extracto, fontSize = 12.sp, color = Plomo600, maxLines = 2, modifier = Modifier.padding(top = 4.dp))
                            FlowRow(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                if (!c.curso.isNullOrBlank()) Etiqueta(c.curso)
                                Etiqueta("${c.respuestas} ${if (c.respuestas == 1) "respuesta" else "respuestas"}")
                                if (c.resuelta) Etiqueta("Resuelta")
                            }
                            Row(Modifier.padding(top = 8.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                                FotoPerfil(c.autor.id ?: 0, true, null, c.autor.nombre.substringBefore(' '), c.autor.nombre.substringAfter(' ', ""), tam = 26.dp, esMentor = c.autor.rol == "MENTOR")
                                Text("  ${c.autor.nombre}", fontSize = 11.sp, color = Plomo600)
                                EtiquetaDisponible(c.autor.id ?: 0, Modifier.padding(start = 6.dp))
                            }
                        }
                    }
                }
            }
        }
    }

    // Al publicar bien, se abre la consulta nueva.
    estado.publicadaId?.let { id ->
        nueva = false
        viewModel.limpiarPublicada()
        onAbrir(id)
    }

    if (nueva) {
        NuevaConsultaDialog(estado, onCerrar = { nueva = false; viewModel.limpiarPublicada() }, onPublicar = viewModel::publicar)
    }
}

@Composable
private fun NuevaConsultaDialog(estado: ForoUiState, onCerrar: () -> Unit, onPublicar: (Int, String, String) -> Unit) {
    var cursoId by remember { mutableStateOf<Int?>(estado.cursoId) }
    var titulo by remember { mutableStateOf("") }
    var contenido by remember { mutableStateOf("") }
    val completo = cursoId != null && titulo.isNotBlank() && contenido.isNotBlank()
    val colores = OutlinedTextFieldDefaults.colors(focusedBorderColor = Tinta, unfocusedBorderColor = Plomo200, cursorColor = Tinta)

    AlertDialog(
        onDismissRequest = onCerrar,
        title = { Text("Nueva consulta", fontSize = 18.sp) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Curso", fontSize = 12.sp, color = Plomo600)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    estado.cursos.forEach { c -> Opcion(c.nombre, cursoId == c.id, { cursoId = c.id }) }
                }
                OutlinedTextField(titulo, { titulo = it.take(150) }, placeholder = { Text("Título", fontSize = 13.sp) }, singleLine = true, colors = colores, modifier = Modifier.fillMaxWidth())
                OutlinedTextField(contenido, { contenido = it.take(2000) }, placeholder = { Text("Cuéntanos tu duda", fontSize = 13.sp) }, minLines = 3, colors = colores, modifier = Modifier.fillMaxWidth())
                estado.errorPublicar?.let { Text(it, fontSize = 12.sp, fontWeight = FontWeight.Medium) }
            }
        },
        confirmButton = {
            TextButton(onClick = { onPublicar(cursoId!!, titulo, contenido) }, enabled = completo && !estado.publicando) {
                Text(if (estado.publicando) "Publicando..." else "Publicar", color = if (completo) Tinta else Plomo600, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = { TextButton(onClick = onCerrar) { Text("Cancelar", color = Plomo600) } },
    )
}
