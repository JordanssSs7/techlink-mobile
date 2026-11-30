package com.techlink.tecsup.ui.chat

import android.Manifest
import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FlipCameraAndroid
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Mic
import androidx.compose.material.icons.outlined.MicOff
import androidx.compose.material.icons.outlined.ScreenShare
import androidx.compose.material.icons.outlined.StopScreenShare
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.material.icons.outlined.VideocamOff
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.techlink.tecsup.data.llamada.EstadoLlamada
import com.techlink.tecsup.data.llamada.LlamadaWebRtc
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
import org.webrtc.EglBase
import org.webrtc.RendererCommon
import org.webrtc.SurfaceViewRenderer
import org.webrtc.VideoTrack

enum class EstadoChat { CONECTANDO, EN_LINEA, SIN_CONEXION, NO_DISPONIBLE }

data class ChatUiState(
    val estado: EstadoChat = EstadoChat.CONECTANDO,
    val aviso: String? = null,
    val miId: Int = 0,
    val mensajes: List<MensajeSalaDto> = emptyList(),
    val texto: String = "",
    val esCodigo: Boolean = false,
    val lenguaje: String = "javascript",
    val llamada: EstadoLlamada = EstadoLlamada(),
    val contextoEgl: EglBase.Context? = null,
)

// HU-37: sala de la sesión en tiempo real: videollamada con cámara y micrófono, y chat con texto y fragmentos de código.
// El historial del chat se carga al entrar. La videollamada es compatible con la de la web.
class ChatViewModel(private val repo: ChatRepository, private val idSesion: Int, private val contexto: Context) : ViewModel() {
    private val _estado = MutableStateFlow(ChatUiState())
    val estado: StateFlow<ChatUiState> = _estado.asStateFlow()
    private var sala: SalaChat? = null
    private var llamada: LlamadaWebRtc? = null

    init { conectar() }

    fun conectar() {
        sala?.cerrar()
        llamada?.cerrar()
        llamada = null
        _estado.update { it.copy(estado = EstadoChat.CONECTANDO, aviso = null, llamada = EstadoLlamada(), contextoEgl = null) }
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
            is EventoChat.Bienvenida -> {
                val nueva = LlamadaWebRtc(
                    contexto = contexto,
                    miId = e.miId,
                    ice = e.ice,
                    enviarSenal = { para, datos -> sala?.enviarSenal(para, datos) ?: false },
                    avisarEstado = { camara, microfono, pantalla, flujo -> sala?.enviarEstado(camara, microfono, pantalla, flujo) },
                    alCambiar = { l -> _estado.update { it.copy(llamada = l) } },
                )
                llamada = nueva
                nueva.alConocer(e.participantes.associate { it.id to it.nombre })
                e.participantes.forEach { nueva.alCambiarEstadoRemoto(it.id, it.pantalla, it.pantallaStream) }
                _estado.update { it.copy(estado = EstadoChat.EN_LINEA, miId = e.miId, mensajes = e.historial, contextoEgl = nueva.contextoEgl) }
            }
            is EventoChat.Mensaje -> _estado.update { if (it.mensajes.any { m -> m.id == e.mensaje.id && m.id != 0L }) it else it.copy(mensajes = it.mensajes + e.mensaje) }
            is EventoChat.Entra -> llamada?.alEntrar(e.participante.id, e.participante.nombre)
            is EventoChat.Estado -> llamada?.alCambiarEstadoRemoto(e.id, e.pantalla, e.pantallaStream)
            is EventoChat.Sale -> llamada?.alSalir(e.id)
            is EventoChat.Senal -> llamada?.alRecibirSenal(e.de, e.datos)
            is EventoChat.Error -> _estado.update { it.copy(aviso = e.texto) }
            EventoChat.Cerrado -> _estado.update { it.copy(estado = EstadoChat.SIN_CONEXION) }
        }
    }

    fun activarLlamada() = llamada?.encender()
    fun alternarMicrofono() = llamada?.alternarMicrofono()
    fun alternarCamara() = llamada?.alternarCamara()
    fun voltearCamara() = llamada?.voltearCamara()

    /** [permiso] es lo que devolvió el aviso de captura de pantalla de Android; el servicio en primer plano ya debe estar iniciado. */
    fun compartirPantalla(permiso: android.content.Intent, ancho: Int, alto: Int) {
        try {
            llamada?.compartirPantalla(permiso, ancho, alto)
        } catch (e: Exception) {
            contexto.stopService(android.content.Intent(contexto, com.techlink.tecsup.data.llamada.CapturaPantallaService::class.java))
            mostrarAviso("No se pudo compartir la pantalla.")
        }
    }

    fun dejarDeCompartir() {
        llamada?.dejarDeCompartir()
        contexto.stopService(android.content.Intent(contexto, com.techlink.tecsup.data.llamada.CapturaPantallaService::class.java))
    }
    fun mostrarAviso(m: String) = _estado.update { it.copy(aviso = m) }

    fun cambiarTexto(t: String) = _estado.update { it.copy(texto = t.take(2000), aviso = null) }
    fun elegirModo(codigo: Boolean) = _estado.update { it.copy(esCodigo = codigo) }
    fun elegirLenguaje(l: String) = _estado.update { it.copy(lenguaje = l) }

    fun enviar() {
        val e = _estado.value
        if (e.texto.isBlank()) return
        val enviado = if (e.esCodigo) sala?.enviarCodigo(e.lenguaje, e.texto) else sala?.enviarTexto(e.texto.trim())
        if (enviado == true) _estado.update { it.copy(texto = "") } else _estado.update { it.copy(aviso = "No se pudo enviar. Revisa tu conexión.") }
    }

    override fun onCleared() {
        sala?.cerrar()
        llamada?.cerrar()
        contexto.stopService(android.content.Intent(contexto, com.techlink.tecsup.data.llamada.CapturaPantallaService::class.java))
    }
}

@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
fun ChatScreen(viewModel: ChatViewModel, onVolver: () -> Unit) {
    val estado by viewModel.estado.collectAsState()
    val lista = rememberLazyListState()

    LaunchedEffect(estado.mensajes.size) {
        if (estado.mensajes.isNotEmpty()) runCatching { lista.scrollToItem(estado.mensajes.size - 1) }
    }

    Column(Modifier.fillMaxSize().imePadding()) {
        Column(Modifier.padding(horizontal = 16.dp)) {
            Encabezado("Sala de la sesión", when (estado.estado) {
                EstadoChat.CONECTANDO -> "Conectando..."
                EstadoChat.EN_LINEA -> "En línea"
                EstadoChat.SIN_CONEXION -> "Sin conexión"
                EstadoChat.NO_DISPONIBLE -> "No disponible"
            }, onVolver = onVolver)
        }

        when (estado.estado) {
            EstadoChat.NO_DISPONIBLE -> Column(Modifier.fillMaxSize().padding(32.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                Text(estado.aviso ?: "La sala de esta sesión no está disponible ahora.", color = Plomo600)
                BotonBorde("Reintentar", viewModel::conectar, Modifier.padding(top = 16.dp))
            }
            else -> {
                // El chat no comparte pantalla con el video: se abre con el icono de chat y se cierra con la X.
                var chatAbierto by remember { mutableStateOf(false) }
                var vistos by remember { mutableStateOf<Int?>(null) }
                LaunchedEffect(estado.estado, chatAbierto, estado.mensajes.size) {
                    if (estado.estado == EstadoChat.EN_LINEA && (vistos == null || chatAbierto)) vistos = estado.mensajes.size
                }
                val sinLeer = if (chatAbierto) 0 else (estado.mensajes.size - (vistos ?: estado.mensajes.size)).coerceAtLeast(0)

                if (estado.estado == EstadoChat.EN_LINEA) SeccionLlamada(estado, viewModel, sinLeer) { chatAbierto = true }
                if (estado.estado == EstadoChat.SIN_CONEXION) {
                    Row(Modifier.padding(horizontal = 16.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("Se cortó la conexión.", fontSize = 12.sp, color = Plomo600, modifier = Modifier.weight(1f))
                        BotonBorde("Reconectar", viewModel::conectar)
                    }
                }
                estado.aviso?.let { Text(it, fontSize = 12.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) }

                if (chatAbierto) {
                    androidx.compose.material3.ModalBottomSheet(
                        onDismissRequest = { chatAbierto = false },
                        sheetState = androidx.compose.material3.rememberModalBottomSheetState(skipPartiallyExpanded = true),
                        containerColor = Color.White,
                    ) { PanelChat(estado, viewModel, lista) { chatAbierto = false } }
                }
            }
        }
    }
}

// El chat de la sala: mensajes y caja para escribir (mensaje o código). Se abre desde el icono de chat y se cierra con la X.
@Composable
private fun PanelChat(estado: ChatUiState, viewModel: ChatViewModel, lista: androidx.compose.foundation.lazy.LazyListState, onCerrar: () -> Unit) {
    Column(Modifier.fillMaxWidth().fillMaxSize().imePadding()) {
        Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Chat", fontWeight = FontWeight.ExtraBold, fontSize = 18.sp, modifier = Modifier.weight(1f))
            Box(Modifier.size(44.dp).clip(CircleShape).clickable(onClick = onCerrar), contentAlignment = Alignment.Center) {
                Icon(Icons.Outlined.Close, contentDescription = "Cerrar el chat", tint = Tinta)
            }
        }
        LazyColumn(Modifier.weight(1f).padding(horizontal = 16.dp), state = lista, verticalArrangement = Arrangement.spacedBy(8.dp), contentPadding = androidx.compose.foundation.layout.PaddingValues(vertical = 8.dp)) {
            if (estado.mensajes.isEmpty()) item { Text("Todavía no hay mensajes. Escribe el primero.", fontSize = 12.sp, color = Plomo600) }
            items(estado.mensajes, key = { it.id.takeIf { id -> id != 0L } ?: it.hashCode().toLong() }) { m -> Burbuja(m, m.autorId == estado.miId) }
        }
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp)) {
            // Se elige qué se envía: un mensaje o un fragmento de código (con su lenguaje, igual que en la web).
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                Opcion("Mensaje", !estado.esCodigo, { viewModel.elegirModo(false) })
                Opcion("Código", estado.esCodigo, { viewModel.elegirModo(true) })
            }
            if (estado.esCodigo) {
                androidx.compose.foundation.lazy.LazyRow(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(LENGUAJES_SALA) { (valor, nombre) -> Opcion(nombre, estado.lenguaje == valor, { viewModel.elegirLenguaje(valor) }) }
                }
            }
            OutlinedTextField(
                value = estado.texto, onValueChange = viewModel::cambiarTexto,
                placeholder = { Text(if (estado.esCodigo) "Pega o escribe tu código" else "Escribe un mensaje", fontSize = 13.sp, color = Plomo600) },
                shape = RoundedCornerShape(if (estado.esCodigo) 16.dp else 24.dp),
                minLines = if (estado.esCodigo) 3 else 1, maxLines = if (estado.esCodigo) 6 else 4, colors = camposTinta(),
                textStyle = androidx.compose.ui.text.TextStyle(fontFamily = if (estado.esCodigo) FontFamily.Monospace else null, fontSize = if (estado.esCodigo) 12.sp else 14.sp),
                modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
            )
            BotonNegro("Enviar", viewModel::enviar, Modifier.padding(top = 8.dp, bottom = 8.dp), habilitado = estado.estado == EstadoChat.EN_LINEA && estado.texto.isNotBlank())
        }
    }
}

// Videollamada: al principio solo se ofrece activarla (pide permiso de cámara y micrófono); activa, muestra a la otra persona
// en grande, tu cámara en pequeño y los controles.
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
private fun SeccionLlamada(estado: ChatUiState, viewModel: ChatViewModel, sinLeer: Int, abrirChat: () -> Unit) {
    val llamada = estado.llamada
    val permisos = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { r ->
        if (r[Manifest.permission.RECORD_AUDIO] == true || r[Manifest.permission.CAMERA] == true) viewModel.activarLlamada()
        else viewModel.mostrarAviso("Para la videollamada necesitas permitir la cámara y el micrófono.")
    }

    val contexto = androidx.compose.ui.platform.LocalContext.current
    val alcance = androidx.compose.runtime.rememberCoroutineScope()
    val captura = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        val datos = r.data
        if (r.resultCode == android.app.Activity.RESULT_OK && datos != null) {
            // Android pide el servicio en primer plano antes de capturar la pantalla.
            contexto.startForegroundService(android.content.Intent(contexto, com.techlink.tecsup.data.llamada.CapturaPantallaService::class.java))
            alcance.launch {
                kotlinx.coroutines.delay(400)
                val m = contexto.resources.displayMetrics
                viewModel.compartirPantalla(datos, (m.widthPixels * 0.6f).toInt() / 2 * 2, (m.heightPixels * 0.6f).toInt() / 2 * 2)
            }
        }
    }
    val compartir = {
        val manager = contexto.getSystemService(android.media.projection.MediaProjectionManager::class.java)
        captura.launch(manager.createScreenCaptureIntent())
    }

    if (!llamada.activa) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp).clip(RoundedCornerShape(16.dp)).background(Color.White).padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(Modifier.weight(1f)) {
                Text("Videollamada", fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
                Text(
                    if (llamada.participantes.isEmpty()) "Activa tu cámara y micrófono para hablar cuando entre la otra persona." else "${llamada.participantes.values.joinToString()} está en la sala.",
                    fontSize = 11.sp, color = Plomo600,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                BotonCircular(Icons.Outlined.ChatBubbleOutline, "Chat", true, abrirChat, sinLeer)
                BotonBorde("Activar", { permisos.launch(arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)) })
            }
        }
        return
    }

    val horizontal = androidx.compose.ui.platform.LocalConfiguration.current.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
    if (horizontal) {
        // De lado: el video ocupa el alto disponible y los botones van a la derecha, de dos en dos.
        Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Box(Modifier.weight(1f).height(200.dp).clip(RoundedCornerShape(18.dp)).background(Tinta)) {
            val remoto = llamada.remotos.values.firstOrNull()
            val pantalla = llamada.pantallaRemota
            if (pantalla != null && estado.contextoEgl != null) {
                // La pantalla compartida va en grande y entera (para leer el código); la cámara de quien la comparte, en pequeño.
                VistaVideo(pantalla, estado.contextoEgl, espejo = false, Modifier.fillMaxSize(), entera = true)
                Text(
                    "${llamada.quienComparte?.let { llamada.participantes[it] } ?: "La otra persona"} comparte su pantalla",
                    color = Color.White, fontSize = 11.sp,
                    modifier = Modifier.align(Alignment.TopStart).padding(10.dp).clip(RoundedCornerShape(50)).background(Color(0x99000000)).padding(horizontal = 10.dp, vertical = 4.dp),
                )
            } else if (remoto != null && estado.contextoEgl != null) {
                VistaVideo(remoto, estado.contextoEgl, espejo = false, Modifier.fillMaxSize())
            } else {
                Text(
                    if (llamada.participantes.isEmpty()) "Esperando a la otra persona..." else "Conectando con ${llamada.participantes.values.first()}...",
                    color = Color.White, fontSize = 13.sp, modifier = Modifier.align(Alignment.Center),
                )
            }
            if (llamada.local != null && estado.contextoEgl != null) {
                Box(Modifier.align(Alignment.BottomEnd).padding(10.dp).width(86.dp).height(116.dp).clip(RoundedCornerShape(12.dp)).background(Color.Black)) {
                    VistaVideo(llamada.local, estado.contextoEgl, espejo = true, Modifier.fillMaxSize())
                }
            }
        }
            FlowRow(Modifier.width(104.dp), maxItemsInEachRow = 2, horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            BotonCircular(if (llamada.microfono) Icons.Outlined.Mic else Icons.Outlined.MicOff, "Micrófono", llamada.microfono, viewModel::alternarMicrofono)
            BotonCircular(if (llamada.camara) Icons.Outlined.Videocam else Icons.Outlined.VideocamOff, "Cámara", llamada.camara, viewModel::alternarCamara)
            BotonCircular(Icons.Outlined.FlipCameraAndroid, "Voltear cámara", true, viewModel::voltearCamara)
            BotonCircular(Icons.Outlined.ChatBubbleOutline, "Chat", true, abrirChat, sinLeer)
            BotonCircular(
                if (llamada.compartiendo) Icons.Outlined.StopScreenShare else Icons.Outlined.ScreenShare,
                if (llamada.compartiendo) "Dejar de compartir pantalla" else "Compartir pantalla",
                !llamada.compartiendo,
                onClick = { if (llamada.compartiendo) viewModel.dejarDeCompartir() else compartir() },
            )
        }
        }
        if (llamada.compartiendo) Text("Estás compartiendo tu pantalla. Tu cámara se pausa mientras compartes y vuelve sola al terminar.", fontSize = 11.sp, color = Plomo600, modifier = Modifier.padding(horizontal = 16.dp))
        return
    }

    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
        Box(Modifier.fillMaxWidth().aspectRatio(4f / 3f).clip(RoundedCornerShape(18.dp)).background(Tinta)) {
            val remoto = llamada.remotos.values.firstOrNull()
            val pantalla = llamada.pantallaRemota
            if (pantalla != null && estado.contextoEgl != null) {
                // La pantalla compartida va en grande y entera (para leer el código); la cámara de quien la comparte, en pequeño.
                VistaVideo(pantalla, estado.contextoEgl, espejo = false, Modifier.fillMaxSize(), entera = true)
                Text(
                    "${llamada.quienComparte?.let { llamada.participantes[it] } ?: "La otra persona"} comparte su pantalla",
                    color = Color.White, fontSize = 11.sp,
                    modifier = Modifier.align(Alignment.TopStart).padding(10.dp).clip(RoundedCornerShape(50)).background(Color(0x99000000)).padding(horizontal = 10.dp, vertical = 4.dp),
                )
            } else if (remoto != null && estado.contextoEgl != null) {
                VistaVideo(remoto, estado.contextoEgl, espejo = false, Modifier.fillMaxSize())
            } else {
                Text(
                    if (llamada.participantes.isEmpty()) "Esperando a la otra persona..." else "Conectando con ${llamada.participantes.values.first()}...",
                    color = Color.White, fontSize = 13.sp, modifier = Modifier.align(Alignment.Center),
                )
            }
            if (llamada.local != null && estado.contextoEgl != null) {
                Box(Modifier.align(Alignment.BottomEnd).padding(10.dp).width(86.dp).height(116.dp).clip(RoundedCornerShape(12.dp)).background(Color.Black)) {
                    VistaVideo(llamada.local, estado.contextoEgl, espejo = true, Modifier.fillMaxSize())
                }
            }
        }
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(12.dp, Alignment.CenterHorizontally)) {
            BotonCircular(if (llamada.microfono) Icons.Outlined.Mic else Icons.Outlined.MicOff, "Micrófono", llamada.microfono, viewModel::alternarMicrofono)
            BotonCircular(if (llamada.camara) Icons.Outlined.Videocam else Icons.Outlined.VideocamOff, "Cámara", llamada.camara, viewModel::alternarCamara)
            BotonCircular(Icons.Outlined.FlipCameraAndroid, "Voltear cámara", true, viewModel::voltearCamara)
            BotonCircular(Icons.Outlined.ChatBubbleOutline, "Chat", true, abrirChat, sinLeer)
            BotonCircular(
                if (llamada.compartiendo) Icons.Outlined.StopScreenShare else Icons.Outlined.ScreenShare,
                if (llamada.compartiendo) "Dejar de compartir pantalla" else "Compartir pantalla",
                !llamada.compartiendo,
                onClick = { if (llamada.compartiendo) viewModel.dejarDeCompartir() else compartir() },
            )
        }
        if (llamada.compartiendo) Text("Estás compartiendo tu pantalla. Tu cámara se pausa mientras compartes y vuelve sola al terminar.", fontSize = 11.sp, color = Plomo600, modifier = Modifier.padding(top = 6.dp))
    }
}

@Composable
private fun BotonCircular(icono: androidx.compose.ui.graphics.vector.ImageVector, descripcion: String, activo: Boolean, onClick: () -> Unit, globo: Int = 0) {
    Box {
        Box(
            Modifier.size(46.dp).clip(CircleShape).background(if (activo) Color.White else Color(0xFFFEE2E2)).clickable(onClick = onClick),
            contentAlignment = Alignment.Center,
        ) { Icon(icono, contentDescription = descripcion, tint = if (activo) Tinta else Color(0xFF991B1B), modifier = Modifier.size(22.dp)) }
        if (globo > 0) {
            Box(Modifier.align(Alignment.TopEnd).size(18.dp).clip(CircleShape).background(Tinta), contentAlignment = Alignment.Center) {
                Text(if (globo > 9) "9+" else "$globo", color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold)
            }
        }
    }
}

// Muestra un video de WebRTC en pantalla.
@Composable
private fun VistaVideo(pista: VideoTrack?, egl: EglBase.Context, espejo: Boolean, modifier: Modifier, entera: Boolean = false) {
    var vista by remember { mutableStateOf<SurfaceViewRenderer?>(null) }
    AndroidView(
        factory = { ctx ->
            SurfaceViewRenderer(ctx).apply {
                init(egl, null)
                setScalingType(if (entera) RendererCommon.ScalingType.SCALE_ASPECT_FIT else RendererCommon.ScalingType.SCALE_ASPECT_FILL)
                setEnableHardwareScaler(true)
                setMirror(espejo)
                vista = this
            }
        },
        modifier = modifier,
    )
    DisposableEffect(pista, vista) {
        val v = vista
        if (pista != null && v != null) pista.addSink(v)
        onDispose { if (pista != null && v != null) runCatching { pista.removeSink(v) } }
    }
    DisposableEffect(Unit) { onDispose { vista?.release() } }
}

@Composable
private fun Burbuja(m: MensajeSalaDto, mio: Boolean) {
    Column(Modifier.fillMaxWidth(), horizontalAlignment = if (mio) Alignment.End else Alignment.Start) {
        if (!mio) Text(m.autor, fontSize = 11.sp, color = Plomo600, modifier = Modifier.padding(start = 4.dp, bottom = 2.dp))
        val fondo = if (mio) Tinta else Color(0xFFF1F1F4)
        val color = if (mio) Color.White else Tinta
        if (m.tipo == "CODIGO") {
            Column(Modifier.clip(RoundedCornerShape(14.dp)).background(Plomo100).padding(12.dp)) {
                if (!m.lenguaje.isNullOrBlank()) Text(LENGUAJES_SALA.firstOrNull { it.first == m.lenguaje }?.second ?: m.lenguaje, fontSize = 10.sp, color = Plomo600)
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


// Los mismos lenguajes que ofrece la sala de la web (y que acepta el servidor: cualquier otro se guardaría como texto).
private val LENGUAJES_SALA = listOf(
    "javascript" to "JavaScript", "java" to "Java", "python" to "Python", "sql" to "SQL", "html" to "HTML", "css" to "CSS",
    "typescript" to "TypeScript", "kotlin" to "Kotlin", "c" to "C", "cpp" to "C++", "csharp" to "C#", "php" to "PHP",
    "json" to "JSON", "bash" to "Bash", "xml" to "XML", "go" to "Go", "texto" to "Texto plano",
)
