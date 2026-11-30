package com.techlink.tecsup.ui.metas

import com.techlink.tecsup.ui.common.AlLatir
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.techlink.tecsup.data.remote.MetaDto
import com.techlink.tecsup.data.remote.MetasDto
import com.techlink.tecsup.data.remote.ProgresoDto
import com.techlink.tecsup.data.repository.MensajeError
import com.techlink.tecsup.data.repository.MetasRepository
import com.techlink.tecsup.ui.common.AvisoSinConexion
import com.techlink.tecsup.ui.common.Carga
import com.techlink.tecsup.ui.common.CargandoCentro
import com.techlink.tecsup.ui.common.Encabezado
import com.techlink.tecsup.ui.common.ErrorConReintento
import com.techlink.tecsup.ui.common.Tarjeta
import com.techlink.tecsup.ui.common.Vacio
import com.techlink.tecsup.ui.common.fechaCorta
import com.techlink.tecsup.ui.theme.Plomo100
import com.techlink.tecsup.ui.theme.Plomo600
import com.techlink.tecsup.ui.theme.Tinta
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class MetasUiState(val carga: Carga<MetasDto> = Carga.Cargando, val error: String? = null, val sinConexion: Boolean = false)

// HU-40: metas semanales y progreso. Marcar una meta actualiza la barra de inmediato, igual que en la web.
class MetasViewModel(private val repo: MetasRepository) : ViewModel() {
    private val _estado = MutableStateFlow(MetasUiState())
    val estado: StateFlow<MetasUiState> = _estado.asStateFlow()

    init { cargar() }

    fun cargar() {
        _estado.update { it.copy(carga = Carga.Cargando, error = null) }
        viewModelScope.launch {
            try {
                val r = repo.obtener()
                _estado.update { it.copy(carga = Carga.Listo(r.datos), sinConexion = r.desdeCache) }
            } catch (e: MensajeError) {
                _estado.update { it.copy(carga = Carga.Error(e.message ?: "No se pudieron cargar tus metas.")) }
            }
        }
    }

    fun refrescar() {
        viewModelScope.launch {
            runCatching { repo.obtener() }.onSuccess { r -> _estado.update { it.copy(carga = Carga.Listo(r.datos), sinConexion = r.desdeCache) } }
        }
    }

    fun alternar(meta: MetaDto) {
        viewModelScope.launch {
            try {
                val r = repo.marcar(meta.id, !meta.completada)
                _estado.update { e ->
                    val actual = (e.carga as? Carga.Listo)?.datos ?: return@update e
                    fun cambiar(l: List<MetaDto>) = l.map { if (it.id == r.meta.id) r.meta else it }
                    e.copy(carga = Carga.Listo(actual.copy(semana = r.progreso, metas = cambiar(actual.metas), atrasadas = cambiar(actual.atrasadas), proximas = cambiar(actual.proximas))), error = null)
                }
            } catch (e: MensajeError) {
                _estado.update { it.copy(error = e.message) }
            }
        }
    }
}

@Composable
fun MetasScreen(viewModel: MetasViewModel) {
    AlLatir(viewModel::refrescar)
    val estado by viewModel.estado.collectAsState()
    when (val c = estado.carga) {
        Carga.Cargando -> CargandoCentro()
        is Carga.Error -> ErrorConReintento(c.mensaje, viewModel::cargar)
        is Carga.Listo -> {
            val d = c.datos
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Encabezado("Metas", "Tu avance de la semana")
                if (estado.sinConexion) AvisoSinConexion()
                Progreso(d.semana)
                estado.error?.let { Text(it, fontSize = 13.sp, fontWeight = FontWeight.Medium) }
                if (d.atrasadas.isNotEmpty()) Grupo("Atrasadas", d.atrasadas, viewModel)
                Grupo("Esta semana", d.metas, viewModel, vacio = "No tienes metas para esta semana.")
                if (d.proximas.isNotEmpty()) Grupo("Próximas", d.proximas, viewModel)
            }
        }
    }
}

@Composable
private fun Progreso(p: ProgresoDto) {
    Tarjeta {
        Row(verticalAlignment = Alignment.Bottom) {
            Text("${p.porcentaje}%", fontSize = 34.sp, fontWeight = FontWeight.ExtraBold)
            Text("  ${p.completadas} de ${p.total} completadas", fontSize = 12.sp, color = Plomo600, modifier = Modifier.padding(bottom = 6.dp))
        }
        Box(Modifier.fillMaxWidth().padding(top = 10.dp).height(8.dp).clip(CircleShape).background(Plomo100)) {
            Box(Modifier.fillMaxWidth((p.porcentaje.coerceIn(0, 100)) / 100f).height(8.dp).clip(CircleShape).background(Tinta))
        }
    }
}

@Composable
private fun Grupo(titulo: String, metas: List<MetaDto>, viewModel: MetasViewModel, vacio: String? = null) {
    Text(titulo, fontWeight = FontWeight.Bold, fontSize = 13.sp)
    if (metas.isEmpty() && vacio != null) Vacio(vacio)
    metas.forEach { m ->
        Tarjeta {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(
                    checked = m.completada,
                    onCheckedChange = { viewModel.alternar(m) },
                    colors = CheckboxDefaults.colors(checkedColor = Tinta, checkmarkColor = androidx.compose.ui.graphics.Color.White),
                )
                Column(Modifier.padding(start = 4.dp)) {
                    Text(
                        m.titulo, fontWeight = FontWeight.Medium, fontSize = 14.sp,
                        textDecoration = if (m.completada) TextDecoration.LineThrough else null,
                        color = if (m.completada) Plomo600 else Tinta,
                    )
                    val detalle = listOfNotNull(m.curso, m.mentor?.let { "con $it" }, m.fechaEntrega?.let { "entrega ${fechaCorta(it)}" }).joinToString(" · ")
                    if (detalle.isNotBlank()) Text(detalle, fontSize = 11.sp, color = if (m.atrasada && !m.completada) Tinta else Plomo600, fontWeight = if (m.atrasada && !m.completada) FontWeight.Bold else FontWeight.Normal)
                }
            }
        }
    }
}
