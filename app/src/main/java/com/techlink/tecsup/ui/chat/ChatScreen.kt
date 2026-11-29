package com.techlink.tecsup.ui.chat

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.techlink.tecsup.data.remote.MensajeSalaDto
import com.techlink.tecsup.data.repository.ChatRepository
import com.techlink.tecsup.data.repository.EventoChat
import com.techlink.tecsup.data.repository.MensajeError
import com.techlink.tecsup.data.repository.SalaChat
import com.techlink.tecsup.ui.common.BotonBorde
import com.techlink.tecsup.ui.common.BotonNegro
import com.techlink.tecsup.ui.common.Encabezado
import com.techlink.tecsup.ui.common.Opcion
import com.techlink.tecsup.ui.theme.Plomo100
import com.techlink.tecsup.ui.theme.Plomo200
import com.techlink.tecsup.ui.theme.Plomo600
import com.techlink.tecsup.ui.theme.Tinta
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class EstadoChat { CONECTANDO, EN_LINEA, SIN_CONEXION, NO_DISPONIBLE }

data class ChatUiState(
    val estado: EstadoChat = EstadoChat.CONECTANDO,
    val aviso: String? = null,
    val miId: Int = 0,
    val mensajes: List<MensajeSalaDto> = emptyList(),
    val texto: String = "",
    val esCodigo: Boolean = false,
    val lenguaje: String = "",
)

// HU-37: chat de la sesión en tiempo real, con texto y fragmentos de código. El historial se carga al entrar.
class ChatViewModel(private val repo: ChatRepository, private val idSesion: Int) : ViewModel() {
    private val _estado = MutableStateFlow(ChatUiState())
    val estado: StateFlow<ChatUiState> = _estado.asStateFlow()
    private var sala: SalaChat? = null

    init { conectar() }

    fun conectar() {
        sala?.cerrar()
        _estado.update { it.copy(estado = EstadoChat.CONECTANDO, aviso = null) }
        viewModelScope.launch {
            try {
                sala = repo.conectar(idSesion, ::alEvento)
            } catch (e: MensajeError) {
                // Fuera del horario de la sesión el servidor explica cuándo abre la sala.
                _estado.update { it.copy(estado = EstadoChat.NO_DISPONIBLE, aviso = e.message) }
            }
        }
    }

    // Lo llama la conexión desde otro hilo: el estado se actualiza de forma segura.
    private fun alEvento(e: EventoChat) {
        when (e) {
            is EventoChat.Bienvenida -> _estado.update { it.copy(estado = EstadoChat.EN_LINEA, miId = e.miId, mensajes = e.historial) }
            is EventoChat.Mensaje -> _estado.update { if (it.mensajes.any { m -> m.id == e.mensaje.id && m.id != 0L }) it else it.copy(mensajes = it.mensajes + e.mensaje) }
            is EventoChat.Error -> _estado.update { it.copy(aviso = e.texto) }
            EventoChat.Cerrado -> _estado.update { it.copy(estado = EstadoChat.SIN_CONEXION) }
        }
    }

    fun cambiarTexto(t: String) = _estado.update { it.copy(texto = t.take(2000), aviso = null) }
    fun alternarCodigo() = _estado.update { it.copy(esCodigo = !it.esCodigo) }
    fun cambiarLenguaje(l: String) = _estado.update { it.copy(lenguaje = l.take(20)) }

    fun enviar() {
        val e = _estado.value
        if (e.texto.isBlank()) return
        val enviado = if (e.esCodigo) sala?.enviarCodigo(e.lenguaje.trim().ifEmpty { "texto" }, e.texto) else sala?.enviarTexto(e.texto.trim())
        if (enviado == true) _estado.update { it.copy(texto = "") } else _estado.update { it.copy(aviso = "No se pudo enviar. Revisa tu conexión.") }
    }

    override fun onCleared() { sala?.cerrar() }
}

@Composable
fun ChatScreen(viewModel: ChatViewModel, onVolver: () -> Unit) {
    val estado by viewModel.estado.collectAsState()
    val lista = rememberLazyListState()

    LaunchedEffect(estado.mensajes.size) {
        if (estado.mensajes.isNotEmpty()) lista.animateScrollToItem(estado.mensajes.size - 1)
    }

    Column(Modifier.fillMaxSize().imePadding()) {
        Column(Modifier.padding(horizontal = 20.dp)) {
            Encabezado("Chat de la sesión", when (estado.estado) {
                EstadoChat.CONECTANDO -> "Conectando..."
                EstadoChat.EN_LINEA -> "En línea"
                EstadoChat.SIN_CONEXION -> "Sin conexión"
                EstadoChat.NO_DISPONIBLE -> "No disponible"
            }, onVolver = onVolver)
        }

        when (estado.estado) {
            EstadoChat.NO_DISPONIBLE -> Column(Modifier.fillMaxSize().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                Text(estado.aviso ?: "El chat de esta sesión no está disponible ahora.", color = Plomo600)
                BotonBorde("Reintentar", viewModel::conectar, Modifier.padding(top = 16.dp))
            }
            else -> {
                LazyColumn(Modifier.weight(1f).padding(horizontal = 16.dp), state = lista, verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = androidx.compose.foundation.layout.PaddingValues(vertical = 8.dp)) {
                    if (estado.mensajes.isEmpty() && estado.estado == EstadoChat.EN_LINEA) {
                        item { Text("Todavía no hay mensajes. Escribe el primero.", fontSize = 12.sp, color = Plomo600) }
                    }
                    items(estado.mensajes, key = { it.id.takeIf { id -> id != 0L } ?: it.hashCode().toLong() }) { m -> Burbuja(m, m.autorId == estado.miId) }
                }
                if (estado.estado == EstadoChat.SIN_CONEXION) {
                    Row(Modifier.padding(horizontal = 20.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("Se cortó la conexión.", fontSize = 12.sp, color = Plomo600, modifier = Modifier.weight(1f))
                        BotonBorde("Reconectar", viewModel::conectar)
                    }
                }
                estado.aviso?.let { Text(it, fontSize = 12.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)) }
                Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Opcion("Código", estado.esCodigo, viewModel::alternarCodigo)
                        if (estado.esCodigo) {
                            OutlinedTextField(
                                value = estado.lenguaje, onValueChange = viewModel::cambiarLenguaje,
                                placeholder = { Text("lenguaje (java, js...)", fontSize = 12.sp, color = Plomo600) },
                                singleLine = true, shape = CircleShape, colors = camposTinta(), modifier = Modifier.weight(1f),
                            )
                        }
                    }
                    OutlinedTextField(
                        value = estado.texto, onValueChange = viewModel::cambiarTexto,
                        placeholder = { Text(if (estado.esCodigo) "Pega tu código" else "Escribe un mensaje", fontSize = 13.sp, color = Plomo600) },
                        shape = RoundedCornerShape(24.dp), maxLines = 5, colors = camposTinta(),
                        textStyle = androidx.compose.ui.text.TextStyle(fontFamily = if (estado.esCodigo) FontFamily.Monospace else null, fontSize = 14.sp),
                        modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                    )
                    BotonNegro("Enviar", viewModel::enviar, Modifier.padding(top = 8.dp), habilitado = estado.estado == EstadoChat.EN_LINEA && estado.texto.isNotBlank())
                }
            }
        }
    }
}

@Composable
private fun Burbuja(m: MensajeSalaDto, mio: Boolean) {
    Column(Modifier.fillMaxWidth(), horizontalAlignment = if (mio) Alignment.End else Alignment.Start) {
        if (!mio) Text(m.autor, fontSize = 11.sp, color = Plomo600, modifier = Modifier.padding(start = 4.dp, bottom = 2.dp))
        val fondo = if (mio) Tinta else Color.White
        val color = if (mio) Color.White else Tinta
        if (m.tipo == "CODIGO") {
            Column(Modifier.clip(RoundedCornerShape(14.dp)).background(Plomo100).padding(12.dp)) {
                if (!m.lenguaje.isNullOrBlank()) Text(m.lenguaje, fontSize = 10.sp, color = Plomo600)
                Text(m.contenido, fontFamily = FontFamily.Monospace, fontSize = 12.sp, color = Tinta)
            }
        } else {
            Box(Modifier.clip(RoundedCornerShape(16.dp)).background(fondo).padding(horizontal = 14.dp, vertical = 9.dp)) {
                Text(m.contenido, fontSize = 14.sp, color = color)
            }
        }
    }
}

@Composable
private fun camposTinta() = OutlinedTextFieldDefaults.colors(focusedBorderColor = Tinta, unfocusedBorderColor = Plomo200, cursorColor = Tinta)
