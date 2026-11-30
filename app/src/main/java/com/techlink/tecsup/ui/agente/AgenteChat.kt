package com.techlink.tecsup.ui.agente

import androidx.compose.runtime.getValue

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import com.techlink.tecsup.data.repository.ChatsAgenteRepository
import com.techlink.tecsup.data.remote.MensajeChat
import com.techlink.tecsup.data.remote.ChatGuardado
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.material3.TextButton
import androidx.compose.material3.AlertDialog
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.techlink.tecsup.R
import com.techlink.tecsup.data.remote.MensajeAgenteDto
import com.techlink.tecsup.data.remote.MentorRecomendadoDto
import com.techlink.tecsup.data.repository.MensajeError
import com.techlink.tecsup.data.repository.MentoresRepository
import com.techlink.tecsup.ui.common.BotonBorde
import com.techlink.tecsup.ui.common.BotonNegro
import com.techlink.tecsup.ui.common.DIAS_SEMANA
import com.techlink.tecsup.ui.common.Etiqueta
import com.techlink.tecsup.ui.common.hora
import com.techlink.tecsup.ui.theme.Plomo100
import com.techlink.tecsup.ui.theme.Plomo200
import com.techlink.tecsup.ui.theme.Plomo400
import com.techlink.tecsup.ui.theme.Plomo600
import com.techlink.tecsup.ui.theme.Tinta
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private const val MAX_MENSAJES = 12 // los que se mandan al agente en cada turno
private val SUGERENCIAS = listOf("Voy mal en Base de Datos", "Tengo libres los lunes por la mañana", "¿Cómo funciona TechLink?")

data class AgenteUiState(
    val chats: List<ChatGuardado> = emptyList(),
    val activoId: String? = null, // null = conversación nueva, todavía sin mensajes
    val texto: String = "",
    val enviando: Boolean = false,
    val verLista: Boolean = false,
    val busqueda: String = "",
) {
    val mensajes: List<MensajeChat> get() = chats.firstOrNull { it.id == activoId }?.mensajes.orEmpty()
}

// HU-33: conversación con LlamaLink, el agente de IA. Le cuentas en qué cursos necesitas ayuda y cuándo tienes tiempo,
// y te recomienda mentores. Las conversaciones se guardan en el celular: se pueden buscar, renombrar y eliminar.
class AgenteViewModel(
    private val repo: MentoresRepository,
    private val guardadas: ChatsAgenteRepository,
    private val usuarioId: Int,
) : ViewModel() {
    private val _estado = MutableStateFlow(AgenteUiState())
    val estado: StateFlow<AgenteUiState> = _estado.asStateFlow()

    // Lo último que ya está en el servidor, por conversación (para enviar solo lo que cambió).
    private val enviadas = mutableMapOf<String, String>()
    private var sincronizado = false
    private fun firma(c: ChatGuardado) = "${c.actualizado}|${c.titulo}|${c.fijado}|${c.mensajes.size}"

    init {
        viewModelScope.launch {
            _estado.update { it.copy(chats = guardadas.cargar(usuarioId)) }
            sincronizar()
        }
    }

    // Al abrir: se traen las conversaciones del servidor (las mismas de la web). La primera vez se conserva y se sube lo que
    // ya había en el celular; después manda el servidor.
    private suspend fun sincronizar() {
        val remotas = guardadas.delServidor() ?: return
        val primeraVez = !guardadas.yaSincronizado(usuarioId)
        val inicio = System.currentTimeMillis() - 60_000
        remotas.forEach { enviadas[it.id] = firma(it) }
        _estado.update { e ->
            val mapa = remotas.associateBy { it.id }.toMutableMap()
            e.chats.forEach { c ->
                val r = mapa[c.id]
                if (if (r == null) (primeraVez || c.actualizado >= inicio) else (primeraVez && c.actualizado > r.actualizado)) mapa[c.id] = c
            }
            e.copy(chats = mapa.values.sortedByDescending { it.actualizado }.take(50))
        }
        guardadas.marcarSincronizado(usuarioId)
        sincronizado = true
        persistir()
    }

    private fun persistir() {
        val lista = _estado.value.chats
        viewModelScope.launch {
            guardadas.guardar(usuarioId, lista)
            if (!sincronizado) return@launch
            lista.forEach { c ->
                val f = firma(c)
                if (enviadas[c.id] != f) {
                    enviadas[c.id] = f
                    if (!guardadas.subir(c)) enviadas.remove(c.id)
                }
            }
            enviadas.keys.filter { id -> lista.none { it.id == id } }.forEach { id ->
                enviadas.remove(id)
                guardadas.borrarEnServidor(id)
            }
        }
    }

    private fun cambiarChat(id: String, cambio: (ChatGuardado) -> ChatGuardado) {
        _estado.update { e -> e.copy(chats = e.chats.map { if (it.id == id) cambio(it) else it }.sortedByDescending { it.actualizado }) }
        persistir()
    }

    fun cambiarTexto(t: String) = _estado.update { it.copy(texto = t.take(500)) }
    fun nuevaConversacion() = _estado.update { it.copy(activoId = null, verLista = false, texto = "") }
    fun alternarLista() = _estado.update { it.copy(verLista = !it.verLista, busqueda = "") }
    fun buscar(t: String) = _estado.update { it.copy(busqueda = t) }
    fun abrir(id: String) = _estado.update { it.copy(activoId = id, verLista = false) }

    fun renombrar(id: String, titulo: String) {
        if (titulo.isBlank()) return
        cambiarChat(id) { it.copy(titulo = titulo.trim().take(60)) }
    }

    fun eliminar(id: String) {
        _estado.update { e -> e.copy(chats = e.chats.filter { it.id != id }, activoId = if (e.activoId == id) null else e.activoId) }
        persistir()
    }

    fun enviar(texto: String = _estado.value.texto) {
        val limpio = texto.trim()
        if (limpio.isEmpty() || _estado.value.enviando) return
        // Si es una conversación nueva, se crea con las primeras palabras como título.
        var id = _estado.value.activoId
        if (id == null) {
            id = java.util.UUID.randomUUID().toString()
            val nuevo = ChatGuardado(id, limpio.take(40), System.currentTimeMillis(), emptyList())
            _estado.update { it.copy(chats = listOf(nuevo) + it.chats, activoId = id) }
        }
        val chatId = id
        cambiarChat(chatId) { it.copy(mensajes = it.mensajes + MensajeChat("usuario", limpio), actualizado = System.currentTimeMillis()) }
        _estado.update { it.copy(texto = "", enviando = true) }
        viewModelScope.launch {
            val respuesta = try {
                // Se manda lo más reciente de la conversación (sin los mensajes de error).
                val previos = _estado.value.chats.firstOrNull { it.id == chatId }?.mensajes.orEmpty()
                val historial = previos.filter { !it.error }.takeLast(MAX_MENSAJES).map { MensajeAgenteDto(it.rol, it.texto) }
                val r = repo.chatear(historial)
                MensajeChat("agente", r.respuesta, recomendacion = r.recomendacion)
            } catch (e: MensajeError) {
                MensajeChat("agente", e.message ?: "No pude responder ahora. Intenta de nuevo.", error = true)
            }
            cambiarChat(chatId) { it.copy(mensajes = it.mensajes + respuesta, actualizado = System.currentTimeMillis()) }
            _estado.update { it.copy(enviando = false) }
        }
    }
}

/** El botón redondo de LlamaLink que flota sobre las pantallas del estudiante (igual que en la web). */
@Composable
fun BotonLlama(onClick: () -> Unit, modifier: Modifier = Modifier) {
    Box(
        modifier
            .shadow(10.dp, CircleShape)
            .size(62.dp)
            .clip(CircleShape)
            .background(Tinta)
            .border(3.dp, Color.White, CircleShape)
            .clickable(onClick = onClick),
    ) {
        Image(painterResource(R.drawable.llama_avatar), contentDescription = "Abrir LlamaLink", contentScale = ContentScale.Crop, modifier = Modifier.size(62.dp))
    }
}

/** La ventana del chat, que sube desde abajo. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AgenteChatPanel(
    viewModel: AgenteViewModel,
    nombre: String,
    onCerrar: () -> Unit,
    onVerMentor: (Int) -> Unit,
    onAgendar: (Int) -> Unit,
) {
    val estado by viewModel.estado.collectAsState()
    val lista = rememberLazyListState()

    LaunchedEffect(estado.mensajes.size, estado.enviando) {
        val ultimo = estado.mensajes.size + (if (estado.enviando) 1 else 0) - 1
        if (ultimo >= 0) lista.animateScrollToItem(ultimo)
    }

    ModalBottomSheet(
        onDismissRequest = onCerrar,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = Color(0xFFF6F6F7),
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
    ) {
        Column(Modifier.fillMaxHeight(0.92f).imePadding()) {
            // Cabecera
            Row(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Image(painterResource(R.drawable.llama_avatar), contentDescription = null, modifier = Modifier.size(40.dp).clip(CircleShape).background(Tinta))
                Column(Modifier.padding(start = 12.dp).weight(1f)) {
                    Text("LlamaLink", fontWeight = FontWeight.ExtraBold, fontSize = 17.sp)
                    Text(if (estado.verLista) "Tus conversaciones" else if (estado.mensajes.isEmpty()) "Nueva conversación" else (estado.chats.firstOrNull { it.id == estado.activoId }?.titulo ?: "Tu asistente de mentorías"), fontSize = 11.sp, color = Plomo600, maxLines = 1)
                }
                BotonBorde(if (estado.verLista) "Volver" else "Chats", viewModel::alternarLista)
                BotonBorde("Nueva", viewModel::nuevaConversacion, Modifier.padding(start = 6.dp))
            }
            if (estado.verLista) {
                ListaDeChats(estado, viewModel, Modifier.weight(1f))
            } else {

            // Mensajes
            LazyColumn(
                Modifier.weight(1f).padding(horizontal = 16.dp),
                state = lista,
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(vertical = 8.dp),
            ) {
                if (estado.mensajes.isEmpty()) {
                    item { Bienvenida(nombre, viewModel::enviar) }
                }
                itemsIndexed(estado.mensajes) { _, m -> Mensaje(m, onVerMentor, onAgendar) }
                if (estado.enviando) item { Escribiendo() }
            }

            // Escribir
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedTextField(
                    value = estado.texto,
                    onValueChange = viewModel::cambiarTexto,
                    placeholder = { Text("Escribe un mensaje...", fontSize = 14.sp, color = Plomo400) },
                    shape = CircleShape,
                    maxLines = 3,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(onSend = { viewModel.enviar() }),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Tinta, unfocusedBorderColor = Plomo200, cursorColor = Tinta,
                        focusedContainerColor = Color.White, unfocusedContainerColor = Color.White,
                    ),
                    modifier = Modifier.weight(1f),
                )
                Box(
                    Modifier.padding(start = 8.dp).size(50.dp).clip(CircleShape)
                        .background(if (estado.texto.isBlank() || estado.enviando) Plomo400 else Tinta)
                        .clickable(enabled = estado.texto.isNotBlank() && !estado.enviando) { viewModel.enviar() },
                    contentAlignment = Alignment.Center,
                ) { Text("↑", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold) }
            }
            }
        }
    }
}

@Composable
private fun Bienvenida(nombre: String, alElegir: (String) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(top = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Text("¡Hola${if (nombre.isNotBlank()) ", $nombre" else ""}! Soy LlamaLink", fontWeight = FontWeight.ExtraBold, fontSize = 20.sp)
        Text(
            "Cuéntame en qué cursos necesitas ayuda y cuándo tienes tiempo libre, y te busco al mejor mentor.",
            fontSize = 13.sp, color = Plomo600, textAlign = androidx.compose.ui.text.style.TextAlign.Center,
            modifier = Modifier.padding(top = 8.dp, bottom = 16.dp),
        )
        Column(verticalArrangement = Arrangement.spacedBy(8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            SUGERENCIAS.forEach { s ->
                Box(
                    Modifier.clip(CircleShape).background(Color.White).border(1.dp, Plomo200, CircleShape).clickable { alElegir(s) }
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                ) { Text(s, fontSize = 13.sp, fontWeight = FontWeight.Medium) }
            }
        }
    }
}

@Composable
private fun Mensaje(m: MensajeChat, onVerMentor: (Int) -> Unit, onAgendar: (Int) -> Unit) {
    if (m.rol == "usuario") {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            Box(Modifier.widthIn(max = 300.dp).clip(RoundedCornerShape(18.dp, 18.dp, 4.dp, 18.dp)).background(Tinta).padding(horizontal = 14.dp, vertical = 10.dp)) {
                Text(m.texto, color = Color.White, fontSize = 14.sp)
            }
        }
    } else {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
            Image(
                painterResource(if (m.error) R.drawable.llama_duda else R.drawable.llama_avatar), contentDescription = null,
                modifier = Modifier.size(30.dp).clip(CircleShape).background(Tinta),
            )
            Column(Modifier.padding(start = 8.dp).fillMaxWidth(0.88f)) {
                Box(Modifier.clip(RoundedCornerShape(18.dp, 18.dp, 18.dp, 4.dp)).background(Color.White).border(1.dp, Plomo200, RoundedCornerShape(18.dp, 18.dp, 18.dp, 4.dp)).padding(horizontal = 14.dp, vertical = 10.dp)) {
                    Text(m.texto, fontSize = 14.sp, fontWeight = if (m.error) FontWeight.Medium else FontWeight.Normal)
                }
                m.recomendacion?.mentores?.takeIf { it.isNotEmpty() }?.let { mentores ->
                    Column(Modifier.padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        mentores.forEachIndexed { i, mt -> TarjetaMentor(i + 1, mt, onVerMentor, onAgendar) }
                        Text(if (m.recomendacion.generadoConIa) "Recomendado por la IA" else "Cálculo base (sin IA)", fontSize = 10.sp, color = Plomo600)
                    }
                }
            }
        }
    }
}

@Composable
private fun TarjetaMentor(puesto: Int, m: MentorRecomendadoDto, onVerMentor: (Int) -> Unit, onAgendar: (Int) -> Unit) {
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Color.White).border(BorderStroke(1.dp, Plomo200), RoundedCornerShape(16.dp)).padding(14.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("#$puesto  ${m.nombres} ${m.apellidos}", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                if (!m.especialidad.isNullOrBlank()) Text(m.especialidad, fontSize = 11.sp, color = Plomo600)
            }
            Text("${m.porcentaje}%", fontWeight = FontWeight.ExtraBold, fontSize = 20.sp)
        }
        if (m.cursosEnComun.isNotEmpty()) {
            FlowRow(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                m.cursosEnComun.forEach { Etiqueta(it) }
            }
        }
        if (m.horariosEnComun.isNotEmpty()) {
            Text(
                "Coinciden: " + m.horariosEnComun.take(3).joinToString(" · ") { "${DIAS_SEMANA.getOrElse(it.diaSemana - 1) { "" }} ${hora(it.horaInicio)}-${hora(it.horaFin)}" },
                fontSize = 11.sp, color = Plomo600, modifier = Modifier.padding(top = 6.dp),
            )
        }
        if (!m.razon.isNullOrBlank()) Text(m.razon, fontSize = 12.sp, color = Plomo600, modifier = Modifier.padding(top = 6.dp))
        Row(Modifier.padding(top = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            BotonBorde("Ver perfil", { onVerMentor(m.idMentor) })
            BotonNegro("Agendar", { onAgendar(m.idMentor) }, Modifier.weight(1f))
        }
    }
}

@Composable
private fun Escribiendo() {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Image(painterResource(R.drawable.llama_escribiendo), contentDescription = null, modifier = Modifier.size(30.dp).clip(CircleShape).background(Tinta))
        Box(Modifier.padding(start = 8.dp).clip(RoundedCornerShape(18.dp)).background(Plomo100).padding(horizontal = 16.dp, vertical = 10.dp)) {
            Text("Escribiendo...", fontSize = 13.sp, color = Plomo600)
        }
    }
}

// Lista de conversaciones guardadas: buscar, abrir, renombrar y eliminar.
@Composable
private fun ListaDeChats(estado: AgenteUiState, viewModel: AgenteViewModel, modifier: Modifier = Modifier) {
    var renombrando by remember { mutableStateOf<ChatGuardado?>(null) }
    var borrando by remember { mutableStateOf<ChatGuardado?>(null) }
    val visibles = estado.chats.filter { estado.busqueda.isBlank() || it.titulo.contains(estado.busqueda, ignoreCase = true) || it.mensajes.any { m -> m.texto.contains(estado.busqueda, ignoreCase = true) } }

    Column(modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        OutlinedTextField(
            value = estado.busqueda, onValueChange = viewModel::buscar,
            placeholder = { Text("Buscar chats", fontSize = 13.sp, color = Plomo400) }, singleLine = true, shape = CircleShape,
            colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Tinta, unfocusedBorderColor = Plomo200, cursorColor = Tinta, focusedContainerColor = Color.White, unfocusedContainerColor = Color.White),
            modifier = Modifier.fillMaxWidth(),
        )
        if (visibles.isEmpty()) {
            Text(if (estado.chats.isEmpty()) "Todavía no tienes conversaciones." else "No encontré chats con ese texto.", fontSize = 12.sp, color = Plomo600, modifier = Modifier.padding(top = 16.dp))
        }
        LazyColumn(Modifier.weight(1f).padding(top = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            items(visibles, key = { it.id }) { c ->
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Color.White).border(1.dp, Plomo200, RoundedCornerShape(14.dp)).clickable { viewModel.abrir(c.id) }.padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(Modifier.weight(1f)) {
                        Text(c.titulo, fontWeight = FontWeight.Bold, fontSize = 13.sp, maxLines = 1)
                        Text("${c.mensajes.size} mensajes", fontSize = 10.sp, color = Plomo600)
                    }
                    BotonBorde("Editar", { renombrando = c })
                    BotonBorde("Borrar", { borrando = c }, Modifier.padding(start = 6.dp), peligro = true)
                }
            }
        }
    }

    renombrando?.let { c ->
        var nombre by remember(c.id) { mutableStateOf(c.titulo) }
        AlertDialog(
            onDismissRequest = { renombrando = null },
            title = { Text("Renombrar chat", fontSize = 18.sp) },
            text = { OutlinedTextField(nombre, { nombre = it.take(60) }, singleLine = true, colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Tinta, unfocusedBorderColor = Plomo200, cursorColor = Tinta)) },
            confirmButton = { TextButton(onClick = { viewModel.renombrar(c.id, nombre); renombrando = null }, enabled = nombre.isNotBlank()) { Text("Guardar", color = Tinta, fontWeight = FontWeight.Bold) } },
            dismissButton = { TextButton(onClick = { renombrando = null }) { Text("Cancelar", color = Plomo600) } },
        )
    }
    borrando?.let { c ->
        AlertDialog(
            onDismissRequest = { borrando = null },
            title = { Text("¿Borrar este chat?") },
            text = { Text("\"${c.titulo}\" se eliminará de tu celular.") },
            confirmButton = { TextButton(onClick = { viewModel.eliminar(c.id); borrando = null }) { Text("Borrar", color = Tinta, fontWeight = FontWeight.Bold) } },
            dismissButton = { TextButton(onClick = { borrando = null }) { Text("Volver", color = Plomo600) } },
        )
    }
}
