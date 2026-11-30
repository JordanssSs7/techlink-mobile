package com.techlink.tecsup.ui.sesiones

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.techlink.tecsup.data.remote.PendienteCalificacionDto
import com.techlink.tecsup.data.repository.MensajeError
import com.techlink.tecsup.data.repository.SesionesRepository
import com.techlink.tecsup.ui.common.Opcion
import com.techlink.tecsup.ui.common.fechaLarga
import com.techlink.tecsup.ui.theme.Plomo200
import com.techlink.tecsup.ui.theme.Plomo600
import com.techlink.tecsup.ui.theme.Tinta
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class CalificacionObligatoriaUiState(
    val pendientes: List<PendienteCalificacionDto> = emptyList(),
    val enviando: Boolean = false,
    val error: String? = null,
)

// Cuando una sesión termina, calificar es obligatorio (igual que en la web): el estudiante califica a su mentor con estrellas y el mentor
// le pone una nota de 1 a 20 al estudiante. Mientras falte alguna, esta ventana no se puede cerrar; si hay varias, se piden una por una.
class CalificacionObligatoriaViewModel(private val repo: SesionesRepository, private val esMentor: Boolean) : ViewModel() {
    private val _estado = MutableStateFlow(CalificacionObligatoriaUiState())
    val estado: StateFlow<CalificacionObligatoriaUiState> = _estado.asStateFlow()

    init { cargar() }

    /** Pregunta al servidor qué sesiones terminadas siguen sin calificar (de la más antigua a la más nueva). */
    fun cargar() {
        if (_estado.value.enviando) return
        viewModelScope.launch {
            runCatching { if (esMentor) repo.pendientesDeNotaEstudiante() else repo.pendientesDeCalificar() }
                .onSuccess { lista -> _estado.update { it.copy(pendientes = lista) } }
        }
    }

    fun enviar(valor: Int, comentario: String) {
        val actual = _estado.value.pendientes.firstOrNull() ?: return
        _estado.update { it.copy(enviando = true, error = null) }
        viewModelScope.launch {
            try {
                if (esMentor) repo.calificarEstudiante(actual.id, valor, comentario) else repo.calificar(actual.id, valor, comentario)
                _estado.update { e -> e.copy(enviando = false, pendientes = e.pendientes.filter { it.id != actual.id }) }
            } catch (ex: MensajeError) {
                // Si ya estaba calificada (por ejemplo desde la web), la lista se actualiza y deja de pedirla.
                _estado.update { it.copy(enviando = false, error = ex.message) }
                cargar()
            }
        }
    }
}

@Composable
fun CalificacionObligatoria(viewModel: CalificacionObligatoriaViewModel, esMentor: Boolean) {
    val estado by viewModel.estado.collectAsState()
    val actual = estado.pendientes.firstOrNull() ?: return
    var valor by remember(actual.id) { mutableIntStateOf(0) }
    var comentario by remember(actual.id) { mutableStateOf("") }

    AlertDialog(
        // No se puede cerrar: ni tocando fuera ni con el botón de atrás.
        onDismissRequest = {},
        properties = DialogProperties(dismissOnBackPress = false, dismissOnClickOutside = false),
        title = {
            Column {
                Text(
                    if (estado.pendientes.size == 1) "Te falta 1 ${if (esMentor) "nota" else "calificación"}" else "Te faltan ${estado.pendientes.size} ${if (esMentor) "notas" else "calificaciones"}",
                    fontSize = 11.sp, color = Plomo600,
                )
                Text(if (esMentor) "Pon la nota a tu estudiante" else "Califica a tu mentor", fontSize = 18.sp, modifier = Modifier.padding(top = 4.dp))
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    (if (esMentor) "Tu sesión terminó. Antes de seguir, pon una nota de 1 a 20 a " else "Tu sesión terminó. Antes de seguir, cuéntanos cómo te fue con ") +
                        "${actual.contraparte} en ${actual.curso ?: "la mentoría"} · ${fechaLarga(actual.fecha)}.",
                    fontSize = 12.sp, color = Plomo600,
                )
                if (esMentor) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        (1..20).forEach { n -> Opcion("$n", valor == n, { valor = n }) }
                    }
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        (1..5).forEach { n ->
                            Text(if (n <= valor) "★" else "☆", fontSize = 34.sp, color = Color(0xFFF5A524), modifier = Modifier.clickable { valor = n })
                        }
                    }
                }
                OutlinedTextField(
                    value = comentario, onValueChange = { comentario = it.take(500) },
                    placeholder = { Text("Comentario (opcional)", fontSize = 13.sp, color = Plomo600) },
                    minLines = 2,
                    colors = OutlinedTextFieldDefaults.colors(focusedBorderColor = Tinta, unfocusedBorderColor = Plomo200, cursorColor = Tinta),
                    modifier = Modifier.fillMaxWidth(),
                )
                estado.error?.let { Text(it, fontSize = 12.sp, fontWeight = FontWeight.Medium) }
            }
        },
        confirmButton = {
            TextButton(onClick = { viewModel.enviar(valor, comentario) }, enabled = valor > 0 && !estado.enviando) {
                Text(
                    if (estado.enviando) "Guardando..." else if (esMentor) "Guardar nota" else "Enviar calificación",
                    color = if (valor > 0 && !estado.enviando) Tinta else Plomo600, fontWeight = FontWeight.Bold,
                )
            }
        },
    )
}
