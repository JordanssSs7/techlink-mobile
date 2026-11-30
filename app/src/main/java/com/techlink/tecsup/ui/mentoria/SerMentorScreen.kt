package com.techlink.tecsup.ui.mentoria

import com.techlink.tecsup.ui.common.AlLatir
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import com.techlink.tecsup.ui.common.CampoCompacto
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.clickable
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.clip
import androidx.compose.ui.Alignment
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.border
import androidx.compose.foundation.background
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

    fun refrescar() {
        viewModelScope.launch {
            runCatching { repo.estado(esMentor) }.onSuccess { p -> _estado.update { it.copy(carga = Carga.Listo(p)) } }
        }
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
    fun limpiar() = _estado.update { it.copy(elegidos = emptySet(), comprobante = null, comentario = "", error = null) }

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
fun SerMentorScreen(viewModel: SerMentorViewModel, esMentor: Boolean, onCancelar: () -> Unit = {}) {
    AlLatir(viewModel::refrescar)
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
                    GuiaPostular()
                    SelectorCursos(estado.cursos, estado.elegidos, viewModel::alternarCurso)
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
                    BotonBorde("Cancelar postulación", { viewModel.limpiar(); onCancelar() }, habilitado = !estado.enviando)
                } else if (!p.mensaje.isNullOrBlank() && p.estado != "EN_REVISION") {
                    Tarjeta { Text(p.mensaje, fontSize = 13.sp) }
                }
            }
        }
    }
}


private const val URL_SISTEMA = "https://sis.tecsup.edu.pe/Alumnos/Login"

// La guía "¿Cómo postular?" de la web, en versión corta para el celular: cuatro pasos y un aviso.
@Composable
private fun GuiaPostular() {
    val negrita = SpanStyle(fontWeight = FontWeight.Bold, color = Tinta)
    Tarjeta {
        Text("¿Cómo postular?", fontWeight = FontWeight.ExtraBold, fontSize = 14.sp, modifier = Modifier.padding(bottom = 10.dp))

        Paso(1, "Entra a tu cuenta de alumno", false, buildAnnotatedString {
            withLink(LinkAnnotation.Url(URL_SISTEMA, TextLinkStyles(SpanStyle(color = Tinta, textDecoration = TextDecoration.Underline, fontWeight = FontWeight.Medium)))) { append("sis.tecsup.edu.pe") }
            append(" con tu usuario de Tecsup.")
        })
        Paso(2, "Abre «Concentración de calificaciones»", false, buildAnnotatedString {
            append("En ")
            withStyle(negrita) { append("Consultas") }
            append(".")
        })
        Paso(3, "Toma la captura o descarga el PDF", false, buildAnnotatedString {
            append("Del curso que quieres enseñar. Nota final de ")
            withStyle(negrita) { append("17 o más") }
            append(".")
        })
        Paso(4, "Súbelo y envía", true, buildAnnotatedString {
            append("Imagen (JPG o PNG) o PDF, y pulsa «Enviar postulación».")
        })

        // Aviso importante, con la franja ámbar de la web
        Row(
            Modifier.fillMaxWidth().padding(top = 10.dp).height(IntrinsicSize.Min).clip(RoundedCornerShape(10.dp)).background(Color(0xFFF5F6FA)),
        ) {
            Box(Modifier.width(3.dp).fillMaxHeight().background(Color(0xFFD9A441)))
            Text(
                buildAnnotatedString {
                    withStyle(negrita) { append("Importante: ") }
                    append("la captura debe mostrar tu nombre, el período y la nota, sin editar.")
                },
                fontSize = 11.sp, color = Plomo600, modifier = Modifier.padding(10.dp),
            )
        }
    }
}

// Un paso numerado, con la línea que lo une al siguiente.
@Composable
private fun Paso(numero: Int, titulo: String, ultimo: Boolean, descripcion: AnnotatedString) {
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
        Column(Modifier.fillMaxHeight(), horizontalAlignment = Alignment.CenterHorizontally) {
            Box(Modifier.size(24.dp).border(1.5.dp, Tinta, CircleShape), contentAlignment = Alignment.Center) {
                Text("$numero", fontSize = 11.sp, fontWeight = FontWeight.Bold)
            }
            if (!ultimo) Box(Modifier.width(1.dp).weight(1f).background(Plomo200))
        }
        Column(Modifier.padding(start = 10.dp, bottom = if (ultimo) 0.dp else 10.dp)) {
            Text(titulo, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            Text(descripcion, fontSize = 11.sp, color = Plomo600, modifier = Modifier.padding(top = 2.dp))
        }
    }
}


// Elegir cursos sin ocupar la pantalla: lo elegido arriba como etiquetas, un buscador y una lista corta que se desplaza.
@Composable
private fun SelectorCursos(cursos: List<CursoDto>, elegidos: Set<Int>, alternar: (Int) -> Unit) {
    var buscar by remember { mutableStateOf("") }
    val visibles = cursos.filter { buscar.isBlank() || it.nombre.contains(buscar.trim(), ignoreCase = true) }
    Tarjeta {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text("Cursos que dominas", fontWeight = FontWeight.Bold, fontSize = 13.sp, modifier = Modifier.weight(1f))
            Text(if (elegidos.isEmpty()) "Ninguno" else "${elegidos.size} elegidos", fontSize = 11.sp, color = Plomo600)
        }
        if (elegidos.isNotEmpty()) {
            FlowRow(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                cursos.filter { it.id in elegidos }.forEach { cu -> Opcion(cu.nombre + "  ✕", true, { alternar(cu.id) }) }
            }
        }
        CampoCompacto(buscar, { buscar = it }, "Buscar curso", Modifier.padding(top = 10.dp))
        Column(
            Modifier.fillMaxWidth().padding(top = 8.dp).heightIn(max = 190.dp).clip(RoundedCornerShape(12.dp)).border(1.dp, Plomo200, RoundedCornerShape(12.dp))
                .verticalScroll(rememberScrollState()),
        ) {
            if (visibles.isEmpty()) Text("Ningún curso coincide.", fontSize = 12.sp, color = Plomo600, modifier = Modifier.padding(12.dp))
            visibles.forEach { cu ->
                val marcado = cu.id in elegidos
                Row(
                    Modifier.fillMaxWidth().clickable { alternar(cu.id) }.padding(horizontal = 10.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    androidx.compose.material3.Checkbox(
                        checked = marcado, onCheckedChange = { alternar(cu.id) },
                        colors = androidx.compose.material3.CheckboxDefaults.colors(checkedColor = Tinta),
                    )
                    Text(cu.nombre, fontSize = 12.sp, fontWeight = if (marcado) FontWeight.Bold else FontWeight.Normal, modifier = Modifier.padding(start = 2.dp))
                }
            }
        }
    }
}
