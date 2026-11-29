package com.techlink.tecsup.ui.mentoria

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.techlink.tecsup.data.remote.CursoDto
import com.techlink.tecsup.data.remote.PostulacionDto
import com.techlink.tecsup.data.repository.MensajeError
import com.techlink.tecsup.data.repository.MentoresRepository
import com.techlink.tecsup.data.repository.PostulacionRepository
import com.techlink.tecsup.ui.common.BotonBorde
import com.techlink.tecsup.ui.common.BotonNegro
import com.techlink.tecsup.ui.common.Carga
import com.techlink.tecsup.ui.common.CargandoCentro
import com.techlink.tecsup.ui.common.Encabezado
import com.techlink.tecsup.ui.common.ErrorConReintento
import com.techlink.tecsup.ui.common.Etiqueta
import com.techlink.tecsup.ui.common.Opcion
import com.techlink.tecsup.ui.common.Tarjeta
import com.techlink.tecsup.ui.theme.Plomo200
import com.techlink.tecsup.ui.theme.Plomo600
import com.techlink.tecsup.ui.theme.Tinta
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val MAX_COMPROBANTE = 5 * 1024 * 1024
private val TIPOS_PERMITIDOS = setOf("application/pdf", "image/png", "image/jpeg")

class Comprobante(val bytes: ByteArray, val nombre: String, val tipo: String)

data class SerMentorUiState(
    val carga: Carga<PostulacionDto> = Carga.Cargando,
    val cursos: List<CursoDto> = emptyList(),
    val elegidos: Set<Int> = emptySet(),
    val comprobante: Comprobante? = null,
    val comentario: String = "",
    val enviando: Boolean = false,
    val error: String? = null,
)

// Un estudiante postula a ser mentor; un mentor postula a dictar más cursos. En los dos casos se adjunta el comprobante de
// cursos aprobados (PDF o imagen, hasta 5 MB) y un administrador lo revisa.
class SerMentorViewModel(
    private val repo: PostulacionRepository,
    private val mentores: MentoresRepository,
    private val esMentor: Boolean,
) : ViewModel() {
    private val _estado = MutableStateFlow(SerMentorUiState())
    val estado: StateFlow<SerMentorUiState> = _estado.asStateFlow()

    init {
        cargar()
        viewModelScope.launch { runCatching { mentores.cursos() }.onSuccess { c -> _estado.update { it.copy(cursos = c) } } }
    }

    fun cargar() {
        _estado.update { it.copy(carga = Carga.Cargando) }
        viewModelScope.launch {
            try {
                _estado.update { it.copy(carga = Carga.Listo(repo.estado(esMentor))) }
            } catch (e: MensajeError) {
                _estado.update { it.copy(carga = Carga.Error(e.message ?: "No se pudo cargar tu postulación.")) }
            }
        }
    }

    fun alternarCurso(id: Int) = _estado.update { it.copy(elegidos = if (id in it.elegidos) it.elegidos - id else it.elegidos + id, error = null) }
    fun cambiarComentario(t: String) = _estado.update { it.copy(comentario = t.take(500)) }
    fun elegirComprobante(c: Comprobante) = _estado.update { it.copy(comprobante = c, error = null) }
    fun mostrarError(m: String) = _estado.update { it.copy(error = m) }

    fun enviar() {
        val e = _estado.value
        val c = e.comprobante ?: return mostrarError("Adjunta tu comprobante de cursos aprobados.")
        if (e.elegidos.isEmpty()) return mostrarError("Elige al menos un curso.")
        _estado.update { it.copy(enviando = true, error = null) }
        viewModelScope.launch {
            try {
                val nueva = repo.enviar(esMentor, c.bytes, c.nombre, c.tipo, e.elegidos.toList(), e.comentario)
                _estado.update { it.copy(carga = Carga.Listo(nueva), enviando = false, comprobante = null, elegidos = emptySet(), comentario = "") }
            } catch (ex: MensajeError) {
                _estado.update { it.copy(enviando = false, error = ex.message) }
            }
        }
    }
}

@Composable
fun SerMentorScreen(viewModel: SerMentorViewModel, esMentor: Boolean) {
    val estado by viewModel.estado.collectAsState()
    val contexto = LocalContext.current

    val elegir = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        val resolver = contexto.contentResolver
        val tipo = resolver.getType(uri) ?: ""
        val bytes = runCatching { resolver.openInputStream(uri)?.use { it.readBytes() } }.getOrNull()
        val nombre = resolver.query(uri, null, null, null, null)?.use { c ->
            val i = c.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
            if (c.moveToFirst() && i >= 0) c.getString(i) else null
        } ?: "comprobante"
        when {
            bytes == null -> viewModel.mostrarError("No se pudo leer el archivo.")
            tipo !in TIPOS_PERMITIDOS -> viewModel.mostrarError("El comprobante debe ser un PDF o una imagen (PNG o JPG).")
            bytes.size > MAX_COMPROBANTE -> viewModel.mostrarError("El comprobante no puede pesar más de 5 MB.")
            else -> viewModel.elegirComprobante(Comprobante(bytes, nombre, tipo))
        }
    }

    when (val c = estado.carga) {
        Carga.Cargando -> CargandoCentro()
        is Carga.Error -> ErrorConReintento(c.mensaje, viewModel::cargar)
        is Carga.Listo -> {
            val p = c.datos
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Encabezado(if (esMentor) "Postular a más cursos" else "Ser mentor", if (esMentor) "Amplía los cursos que dictas" else "Comparte lo que sabes con otros estudiantes")

                // Estado de la postulación
                if (p.estado == "EN_REVISION" || p.estado == "APROBADA" || p.estado == "RECHAZADA") {
                    Tarjeta {
                        Etiqueta(when (p.estado) { "EN_REVISION" -> "En revisión"; "APROBADA" -> "Aprobada"; else -> "Rechazada" })
                        Text(
                            when (p.estado) {
                                "EN_REVISION" -> "Recibimos tu postulación y tu comprobante. Un administrador la está evaluando; te avisaremos el resultado."
                                "APROBADA" -> if (esMentor) "Tu postulación fue aprobada: ya puedes dictar esos cursos." else "¡Felicitaciones! Tu postulación fue aprobada. Cierra sesión y vuelve a entrar para ver tu cuenta de mentor."
                                else -> "Tu postulación no fue aprobada. Puedes corregir tu comprobante y postular de nuevo."
                            },
                            fontSize = 13.sp, modifier = Modifier.padding(top = 8.dp),
                        )
                        if (!p.motivoRevision.isNullOrBlank()) Text("Motivo: ${p.motivoRevision}", fontSize = 12.sp, color = Plomo600, modifier = Modifier.padding(top = 6.dp))
                        if (!p.nombreArchivo.isNullOrBlank()) Text("Comprobante: ${p.nombreArchivo}", fontSize = 11.sp, color = Plomo600, modifier = Modifier.padding(top = 6.dp))
                        if (p.cursos.isNotEmpty()) {
                            FlowRow(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                p.cursos.forEach { Etiqueta(it) }
                            }
                        }
                    }
                }

                if (p.puedePostular) {
                    Tarjeta {
                        Text("Cómo postular", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        Text("1. Elige los cursos que dominas.\n2. Adjunta tu comprobante de cursos aprobados (PDF o imagen, máximo 5 MB).\n3. Envía tu postulación.", fontSize = 12.sp, color = Plomo600, modifier = Modifier.padding(top = 6.dp))
                    }
                    Tarjeta {
                        Text("Cursos que dominas", fontWeight = FontWeight.Bold, fontSize = 13.sp, modifier = Modifier.padding(bottom = 8.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            estado.cursos.forEach { cu -> Opcion(cu.nombre, cu.id in estado.elegidos, { viewModel.alternarCurso(cu.id) }) }
                        }
                    }
                    Tarjeta {
                        Text("Comprobante", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                        val cmp = estado.comprobante
                        Text(
                            if (cmp == null) "Aún no adjuntaste ningún archivo." else "${cmp.nombre} · ${cmp.bytes.size / 1024} KB",
                            fontSize = 12.sp, color = Plomo600, modifier = Modifier.padding(vertical = 6.dp),
                        )
                        BotonBorde(if (cmp == null) "Adjuntar archivo" else "Cambiar archivo", { elegir.launch("*/*") })
                        OutlinedTextField(
                            value = estado.comentario, onValueChange = viewModel::cambiarComentario,
                            placeholder = { Text("Comentario (opcional)", fontSize = 13.sp, color = Plomo600) }, minLines = 2,
                            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Tinta, unfocusedBorderColor = Plomo200, cursorColor = Tinta),
                            modifier = Modifier.fillMaxWidth().padding(top = 10.dp),
                        )
                    }
                    estado.error?.let { Text(it, fontSize = 13.sp, fontWeight = FontWeight.Medium) }
                    BotonNegro(if (estado.enviando) "Enviando..." else "Enviar postulación", viewModel::enviar, habilitado = !estado.enviando)
                } else if (!p.mensaje.isNullOrBlank() && p.estado != "EN_REVISION") {
                    Tarjeta { Text(p.mensaje, fontSize = 13.sp) }
                }
            }
        }
    }
}
