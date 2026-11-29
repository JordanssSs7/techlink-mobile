package com.techlink.tecsup.ui.foro

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.techlink.tecsup.data.remote.ConsultaDetalleDto
import com.techlink.tecsup.data.remote.RespuestaDto
import com.techlink.tecsup.data.repository.ForoRepository
import com.techlink.tecsup.data.repository.MensajeError
import com.techlink.tecsup.ui.common.BotonBorde
import com.techlink.tecsup.ui.common.BotonNegro
import com.techlink.tecsup.ui.common.Carga
import com.techlink.tecsup.ui.common.CargandoCentro
import com.techlink.tecsup.ui.common.Encabezado
import com.techlink.tecsup.ui.common.ErrorConReintento
import com.techlink.tecsup.ui.common.Etiqueta
import com.techlink.tecsup.ui.common.EtiquetaDisponible
import com.techlink.tecsup.ui.common.FotoPerfil
import com.techlink.tecsup.ui.common.Tarjeta
import com.techlink.tecsup.ui.theme.Plomo200
import com.techlink.tecsup.ui.theme.Plomo600
import com.techlink.tecsup.ui.theme.Tinta
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class DetalleUiState(
    val carga: Carga<ConsultaDetalleDto> = Carga.Cargando,
    val texto: String = "",
    val respondiendoA: RespuestaDto? = null,
    val enviando: Boolean = false,
    val error: String? = null,
)

// HU-43: una consulta con sus respuestas. Se responde, se responde a una respuesta y quien preguntó marca la más útil.
class ForoDetalleViewModel(private val repo: ForoRepository, private val id: Int) : ViewModel() {
    private val _estado = MutableStateFlow(DetalleUiState())
    val estado: StateFlow<DetalleUiState> = _estado.asStateFlow()

    init { cargar() }

    fun cargar() {
        _estado.update { it.copy(carga = Carga.Cargando) }
        viewModelScope.launch {
            try {
                _estado.update { it.copy(carga = Carga.Listo(repo.consulta(id))) }
            } catch (e: MensajeError) {
                _estado.update { it.copy(carga = Carga.Error(e.message ?: "No se pudo cargar la consulta.")) }
            }
        }
    }

    fun cambiarTexto(t: String) = _estado.update { it.copy(texto = t.take(2000), error = null) }
    fun responderA(r: RespuestaDto?) = _estado.update { it.copy(respondiendoA = r) }

    fun enviar() {
        val e = _estado.value
        if (e.texto.isBlank()) return
        _estado.update { it.copy(enviando = true, error = null) }
        viewModelScope.launch {
            try {
                // En un hilo, siempre se responde a la respuesta principal.
                val padre = e.respondiendoA?.let { it.padreId ?: it.id }
                val nueva = repo.responder(id, e.texto, padre)
                _estado.update { it.copy(carga = Carga.Listo(nueva), texto = "", respondiendoA = null, enviando = false) }
            } catch (ex: MensajeError) {
                _estado.update { it.copy(enviando = false, error = ex.message) }
            }
        }
    }

    fun marcarUtil(r: RespuestaDto) {
        viewModelScope.launch {
            try {
                _estado.update { it.copy(carga = Carga.Listo(repo.marcarUtil(id, r.id)), error = null) }
            } catch (ex: MensajeError) {
                _estado.update { it.copy(error = ex.message) }
            }
        }
    }
}

@Composable
fun ForoDetalleScreen(viewModel: ForoDetalleViewModel, onVolver: () -> Unit) {
    val estado by viewModel.estado.collectAsState()
    when (val c = estado.carga) {
        Carga.Cargando -> CargandoCentro()
        is Carga.Error -> ErrorConReintento(c.mensaje, viewModel::cargar)
        is Carga.Listo -> {
            val consulta = c.datos
            val principales = consulta.respuestas.filter { it.padreId == null }
            Column(Modifier.fillMaxSize()) {
                Column(
                    Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Encabezado("Consulta", onVolver = onVolver)
                    Tarjeta {
                        Text(consulta.titulo, fontWeight = FontWeight.ExtraBold, fontSize = 17.sp)
                        FlowRow(Modifier.padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (!consulta.curso.isNullOrBlank()) Etiqueta(consulta.curso)
                            Etiqueta(consulta.autor.nombre + if (consulta.autor.rol == "MENTOR") " · Mentor" else "")
                        }
                        Text(consulta.contenido, fontSize = 14.sp)
                    }
                    Text("${consulta.respuestas.size} ${if (consulta.respuestas.size == 1) "respuesta" else "respuestas"}", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    principales.forEach { r ->
                        Respuesta(r, consulta.esMia, sangria = false, viewModel = viewModel)
                        consulta.respuestas.filter { it.padreId == r.id }.forEach { hija -> Respuesta(hija, consulta.esMia, sangria = true, viewModel = viewModel) }
                    }
                    estado.error?.let { Text(it, fontSize = 13.sp, fontWeight = FontWeight.Medium) }
                }

                Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 10.dp)) {
                    estado.respondiendoA?.let {
                        Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
                            Text("Respondiendo a ${it.autor.nombre}", fontSize = 11.sp, color = Plomo600, modifier = Modifier.weight(1f))
                            BotonBorde("Quitar", { viewModel.responderA(null) })
                        }
                    }
                    OutlinedTextField(
                        value = estado.texto,
                        onValueChange = viewModel::cambiarTexto,
                        placeholder = { Text("Escribe tu respuesta", fontSize = 13.sp, color = Plomo600) },
                        shape = CircleShape,
                        maxLines = 3,
                        colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Tinta, unfocusedBorderColor = Plomo200, cursorColor = Tinta),
                        modifier = Modifier.fillMaxWidth(),
                    )
                    BotonNegro(if (estado.enviando) "Enviando..." else "Responder", viewModel::enviar, Modifier.padding(top = 8.dp), habilitado = estado.texto.isNotBlank() && !estado.enviando)
                }
            }
        }
    }
}

@Composable
private fun Respuesta(r: RespuestaDto, esMiConsulta: Boolean, sangria: Boolean, viewModel: ForoDetalleViewModel) {
    Tarjeta(modifier = if (sangria) Modifier.padding(start = 20.dp) else Modifier) {
        Row(verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            FotoPerfil(r.autor.id ?: 0, true, null, r.autor.nombre.substringBefore(' '), r.autor.nombre.substringAfter(' ', ""), tam = 28.dp, esMentor = r.autor.rol == "MENTOR")
            Text("  " + r.autor.nombre + if (r.autor.rol == "MENTOR") " · Mentor" else "", fontWeight = FontWeight.Bold, fontSize = 12.sp, modifier = Modifier.weight(1f))
            EtiquetaDisponible(r.autor.id ?: 0, Modifier.padding(end = 6.dp))
            if (r.util) Etiqueta("Útil")
        }
        Text(r.contenido, fontSize = 14.sp, modifier = Modifier.padding(top = 4.dp))
        Row(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            BotonBorde("Responder", { viewModel.responderA(r) })
            if (esMiConsulta && !r.util && !sangria) BotonBorde("Marcar útil", { viewModel.marcarUtil(r) })
        }
    }
}
