package com.techlink.tecsup.ui.agente

import androidx.compose.runtime.getValue

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import com.techlink.tecsup.data.remote.RecomendacionDto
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

/** Un mensaje de la conversación. rol: "usuario" o "agente". */
data class MensajeChat(val rol: String, val texto: String, val error: Boolean = false, val recomendacion: RecomendacionDto? = null)

data class AgenteUiState(
    val mensajes: List<MensajeChat> = emptyList(),
    val texto: String = "",
    val enviando: Boolean = false,
)

// HU-33: conversación con LlamaLink, el agente de IA. Le cuentas en qué cursos necesitas ayuda y cuándo tienes tiempo,
// y te recomienda mentores. La conversación se conserva mientras la app esté abierta.
class AgenteViewModel(private val repo: MentoresRepository) : ViewModel() {
    private val _estado = MutableStateFlow(AgenteUiState())
    val estado: StateFlow<AgenteUiState> = _estado.asStateFlow()

    fun cambiarTexto(t: String) = _estado.update { it.copy(texto = t.take(500)) }
    fun nuevaConversacion() = _estado.update { AgenteUiState() }

    fun enviar(texto: String = _estado.value.texto) {
        val limpio = texto.trim()
        if (limpio.isEmpty() || _estado.value.enviando) return
        val nuevos = _estado.value.mensajes + MensajeChat("usuario", limpio)
        _estado.update { it.copy(mensajes = nuevos, texto = "", enviando = true) }
        viewModelScope.launch {
            val respuesta = try {
                // Se manda lo más reciente de la conversación (sin los mensajes de error).
                val historial = nuevos.filter { !it.error }.takeLast(MAX_MENSAJES).map { MensajeAgenteDto(it.rol, it.texto) }
                val r = repo.chatear(historial)
                MensajeChat("agente", r.respuesta, recomendacion = r.recomendacion)
            } catch (e: MensajeError) {
                MensajeChat("agente", e.message ?: "No pude responder ahora. Intenta de nuevo.", error = true)
            }
            _estado.update { it.copy(mensajes = it.mensajes + respuesta, enviando = false) }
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
                    Text(if (estado.mensajes.isEmpty()) "Nueva conversación" else "Tu asistente de mentorías", fontSize = 11.sp, color = Plomo600)
                }
                if (estado.mensajes.isNotEmpty()) BotonBorde("Nueva", viewModel::nuevaConversacion)
            }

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
