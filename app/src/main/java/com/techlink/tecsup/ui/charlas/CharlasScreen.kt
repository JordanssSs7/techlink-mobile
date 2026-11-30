package com.techlink.tecsup.ui.charlas

import com.techlink.tecsup.ui.common.AlLatir
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.provider.CalendarContract
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.border
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import com.techlink.tecsup.data.remote.CharlaDto
import com.techlink.tecsup.data.remote.CharlasDto
import com.techlink.tecsup.data.repository.CharlasRepository
import com.techlink.tecsup.data.repository.MensajeError
import com.techlink.tecsup.ui.common.BotonBorde
import com.techlink.tecsup.ui.common.Carga
import com.techlink.tecsup.ui.common.CargandoCentro
import com.techlink.tecsup.ui.common.Encabezado
import com.techlink.tecsup.ui.common.ErrorConReintento
import com.techlink.tecsup.ui.common.Etiqueta
import com.techlink.tecsup.ui.common.Opcion
import com.techlink.tecsup.ui.common.Vacio
import com.techlink.tecsup.ui.common.fechaLarga
import com.techlink.tecsup.ui.common.hora
import com.techlink.tecsup.ui.theme.Plomo600
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

data class CharlasUiState(
    val pestana: Int = 0, // 0 = recomendadas, 1 = mis charlas
    val recomendadas: Carga<CharlasDto> = Carga.Cargando,
    val mias: Carga<List<CharlaDto>> = Carga.Cargando,
    val ocupado: Boolean = false,
    val aviso: String? = null,
    val error: String? = null,
)

// HU-41: charlas recomendadas, inscribirse y agregarlas al calendario del celular.
class CharlasViewModel(private val repo: CharlasRepository) : ViewModel() {
    private val _estado = MutableStateFlow(CharlasUiState())
    val estado: StateFlow<CharlasUiState> = _estado.asStateFlow()

    init { cargar() }

    fun elegirPestana(p: Int) = _estado.update { it.copy(pestana = p, aviso = null, error = null) }
    fun mostrarError(m: String) = _estado.update { it.copy(error = m, aviso = null) }

    fun cargar() {
        viewModelScope.launch {
            _estado.update { it.copy(recomendadas = if (it.recomendadas is Carga.Listo) it.recomendadas else Carga.Cargando) }
            try {
                _estado.update { it.copy(recomendadas = Carga.Listo(repo.recomendadas())) }
            } catch (e: MensajeError) {
                _estado.update { it.copy(recomendadas = Carga.Error(e.message ?: "No se pudieron cargar las charlas.")) }
            }
            try {
                _estado.update { it.copy(mias = Carga.Listo(repo.mias())) }
            } catch (e: MensajeError) {
                _estado.update { it.copy(mias = Carga.Error(e.message ?: "No se pudieron cargar tus charlas.")) }
            }
        }
    }

    fun inscribirse(c: CharlaDto) = accion("Quedaste inscrito en la charla.") { repo.inscribirse(c.id) }
    fun anular(c: CharlaDto) = accion("Anulaste tu inscripción.") { repo.anular(c.id) }

    private fun accion(exito: String, bloque: suspend () -> Unit) {
        _estado.update { it.copy(ocupado = true, aviso = null, error = null) }
        viewModelScope.launch {
            try {
                bloque()
                _estado.update { it.copy(ocupado = false, aviso = exito) }
                cargar()
            } catch (e: MensajeError) {
                _estado.update { it.copy(ocupado = false, error = e.message) }
            }
        }
    }
}

@Composable
fun CharlasScreen(viewModel: CharlasViewModel) {
    AlLatir(viewModel::cargar)
    val estado by viewModel.estado.collectAsState()
    val contexto = LocalContext.current

    fun alCalendario(c: CharlaDto) {
        if (!agregarAlCalendario(contexto, c)) viewModel.mostrarError("No encontré una app de calendario en tu celular.")
    }

    Column(Modifier.fillMaxSize()) {
        Column(Modifier.padding(horizontal = 20.dp)) { Encabezado("Charlas virtuales", "Recomendadas según tus intereses") }
        Row(Modifier.padding(horizontal = 20.dp, vertical = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Opcion("Recomendadas", estado.pestana == 0, { viewModel.elegirPestana(0) })
            Opcion("Mis charlas", estado.pestana == 1, { viewModel.elegirPestana(1) })
        }
        estado.aviso?.let { Text(it, fontSize = 13.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)) }
        estado.error?.let { Text(it, fontSize = 13.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)) }

        if (estado.pestana == 0) {
            when (val r = estado.recomendadas) {
                Carga.Cargando -> CargandoCentro()
                is Carga.Error -> ErrorConReintento(r.mensaje, viewModel::cargar)
                is Carga.Listo -> {
                    val todas = r.datos.recomendadas + r.datos.otras
                    if (todas.isEmpty()) Vacio("No hay charlas disponibles por ahora.")
                    else Lista(todas, estado.ocupado, viewModel, ::alCalendario)
                }
            }
        } else {
            when (val m = estado.mias) {
                Carga.Cargando -> CargandoCentro()
                is Carga.Error -> ErrorConReintento(m.mensaje, viewModel::cargar)
                is Carga.Listo -> if (m.datos.isEmpty()) Vacio("Todavía no te inscribiste a ninguna charla.") else Lista(m.datos, estado.ocupado, viewModel, ::alCalendario)
            }
        }
    }
}

@Composable
private fun Lista(charlas: List<CharlaDto>, ocupado: Boolean, viewModel: CharlasViewModel, alCalendario: (CharlaDto) -> Unit) {
    val forma = androidx.compose.foundation.shape.RoundedCornerShape(16.dp)
    LazyColumn(contentPadding = androidx.compose.foundation.layout.PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        items(charlas, key = { it.id }) { c ->
            Column(Modifier.fillMaxWidth().clip(forma).background(androidx.compose.ui.graphics.Color.White).border(1.dp, com.techlink.tecsup.ui.theme.Plomo200, forma)) {
                // Foto de la charla, la que sube el administrador (igual que en la web)
                if (!c.imagen.isNullOrBlank()) {
                    coil3.compose.SubcomposeAsyncImage(
                        model = c.imagen, contentDescription = null, contentScale = androidx.compose.ui.layout.ContentScale.Crop,
                        modifier = Modifier.fillMaxWidth().height(120.dp), error = {}, loading = {},
                    )
                }
                Column(Modifier.padding(12.dp)) {
                    Text(c.nombre, fontWeight = FontWeight.Bold, fontSize = 14.sp)
                    if (!c.tematica.isNullOrBlank()) Text(c.tematica, fontSize = 11.sp, color = Plomo600)
                    Text("${fechaLarga(c.fecha)} · ${hora(c.horaInicio)} - ${hora(c.horaFin)}", fontSize = 12.sp, modifier = Modifier.padding(top = 6.dp))
                    FlowRow(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        if (!c.curso.isNullOrBlank()) Etiqueta(c.curso)
                        if (c.inscrito) Etiqueta("Inscrito")
                        if (terminada(c)) Etiqueta("Finalizada")
                    }
                    if (!c.razon.isNullOrBlank()) Text(c.razon, fontSize = 11.sp, color = Plomo600, modifier = Modifier.padding(top = 6.dp))
                    FlowRow(Modifier.padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        // Una charla que ya terminó no se puede anular ni tomar: solo antes de que acabe.
                        val fin = terminada(c)
                        if (c.inscrito && !fin) BotonBorde("Anular inscripción", { viewModel.anular(c) }, habilitado = !ocupado, peligro = true)
                        else if (!c.inscrito && c.vigente && !fin) BotonBorde("Inscribirme", { viewModel.inscribirse(c) }, habilitado = !ocupado)
                        if (!fin) BotonBorde("Al calendario", { alCalendario(c) })
                    }
                }
            }
        }
    }
}

/** La charla terminó cuando ya pasó su hora de fin (se compara con el reloj del celular). */
private fun terminada(c: CharlaDto): Boolean = try {
    LocalDateTime.of(LocalDate.parse(c.fecha), LocalTime.parse(c.horaFin)).isBefore(LocalDateTime.now())
} catch (e: Exception) { false }

// Abre el calendario del celular con la charla lista para guardar (no necesita permisos). Devuelve false si no hay app de calendario.
private fun agregarAlCalendario(contexto: Context, c: CharlaDto): Boolean = try {
    val zona = ZoneId.systemDefault()
    fun millis(hora: String) = LocalDateTime.of(LocalDate.parse(c.fecha), LocalTime.parse(hora)).atZone(zona).toInstant().toEpochMilli()
    val detalle = listOfNotNull(c.tematica, c.descripcion, c.enlace?.let { "Enlace: $it" }).joinToString("\n")
    contexto.startActivity(
        Intent(Intent.ACTION_INSERT).apply {
            data = CalendarContract.Events.CONTENT_URI
            putExtra(CalendarContract.Events.TITLE, c.nombre)
            putExtra(CalendarContract.Events.DESCRIPTION, detalle)
            c.enlace?.let { putExtra(CalendarContract.Events.EVENT_LOCATION, it) }
            putExtra(CalendarContract.EXTRA_EVENT_BEGIN_TIME, millis(c.horaInicio))
            putExtra(CalendarContract.EXTRA_EVENT_END_TIME, millis(c.horaFin))
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        },
    )
    true
} catch (e: ActivityNotFoundException) {
    false
} catch (e: RuntimeException) {
    false
}
