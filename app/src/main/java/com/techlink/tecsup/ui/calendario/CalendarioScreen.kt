package com.techlink.tecsup.ui.calendario

import com.techlink.tecsup.ui.common.AlLatir
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.techlink.tecsup.data.remote.EventoCalendarioDto
import com.techlink.tecsup.data.repository.CalendarioRepository
import com.techlink.tecsup.data.repository.MensajeError
import com.techlink.tecsup.ui.common.BotonBorde
import com.techlink.tecsup.ui.common.Encabezado
import com.techlink.tecsup.ui.common.Etiqueta
import com.techlink.tecsup.ui.common.Tarjeta
import com.techlink.tecsup.ui.common.fechaLarga
import com.techlink.tecsup.ui.common.hora
import com.techlink.tecsup.ui.theme.Plomo400
import com.techlink.tecsup.ui.theme.Plomo600
import com.techlink.tecsup.ui.theme.Tinta
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.TextStyle
import java.util.Locale

data class CalendarioUiState(
    val mes: YearMonth = YearMonth.now(),
    val dia: LocalDate = LocalDate.now(),
    val eventos: List<EventoCalendarioDto> = emptyList(),
    val cargando: Boolean = true,
    val error: String? = null,
)

// Calendario de sesiones y charlas: un mes a la vez, con puntos en los días que tienen algo y la lista del día elegido.
class CalendarioViewModel(private val repo: CalendarioRepository) : ViewModel() {
    private val _estado = MutableStateFlow(CalendarioUiState())
    val estado: StateFlow<CalendarioUiState> = _estado.asStateFlow()

    init { cargar() }

    fun cambiarMes(delta: Long) {
        val nuevo = _estado.value.mes.plusMonths(delta)
        _estado.update { it.copy(mes = nuevo, dia = if (nuevo == YearMonth.now()) LocalDate.now() else nuevo.atDay(1)) }
        cargar()
    }

    fun elegirDia(d: LocalDate) = _estado.update { it.copy(dia = d) }

    fun refrescar() {
        val mes = _estado.value.mes
        viewModelScope.launch {
            runCatching { repo.eventos(mes.atDay(1).toString(), mes.atEndOfMonth().toString()) }
                .onSuccess { datos -> if (_estado.value.mes == mes) _estado.update { it.copy(eventos = datos) } }
        }
    }

    fun cargar() {
        val mes = _estado.value.mes
        _estado.update { it.copy(cargando = true, error = null) }
        viewModelScope.launch {
            try {
                val datos = repo.eventos(mes.atDay(1).toString(), mes.atEndOfMonth().toString())
                _estado.update { it.copy(eventos = datos, cargando = false) }
            } catch (e: MensajeError) {
                _estado.update { it.copy(cargando = false, error = e.message) }
            }
        }
    }
}

@Composable
fun CalendarioScreen(viewModel: CalendarioViewModel) {
    AlLatir(viewModel::refrescar)
    val estado by viewModel.estado.collectAsState()
    val abrir = LocalUriHandler.current
    val porDia = estado.eventos.groupBy { it.fecha }
    val delDia = (porDia[estado.dia.toString()] ?: emptyList()).sortedBy { it.horaInicio }

    LazyColumn(contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 16.dp, end = 16.dp, bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        item { Encabezado("Calendario", "Tus sesiones y charlas") }
        item {
            Tarjeta {
                // Mes y flechas
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("‹", fontSize = 26.sp, modifier = Modifier.clickable { viewModel.cambiarMes(-1) }.padding(horizontal = 12.dp))
                    Text(
                        estado.mes.month.getDisplayName(TextStyle.FULL, Locale.forLanguageTag("es-PE")).replaceFirstChar { it.uppercase() } + " " + estado.mes.year,
                        fontWeight = FontWeight.ExtraBold, fontSize = 16.sp, textAlign = TextAlign.Center, modifier = Modifier.weight(1f),
                    )
                    Text("›", fontSize = 26.sp, modifier = Modifier.clickable { viewModel.cambiarMes(1) }.padding(horizontal = 12.dp))
                }
                Row(Modifier.fillMaxWidth().padding(top = 8.dp)) {
                    listOf("L", "M", "M", "J", "V", "S", "D").forEach { Text(it, Modifier.weight(1f), textAlign = TextAlign.Center, fontSize = 11.sp, color = Plomo600, fontWeight = FontWeight.Bold) }
                }
                // Cuadrícula del mes
                val primero = estado.mes.atDay(1)
                val huecos = primero.dayOfWeek.value - 1
                val total = huecos + estado.mes.lengthOfMonth()
                val filas = (total + 6) / 7
                for (f in 0 until filas) {
                    Row(Modifier.fillMaxWidth().padding(top = 4.dp)) {
                        for (c in 0 until 7) {
                            val n = f * 7 + c - huecos + 1
                            if (n < 1 || n > estado.mes.lengthOfMonth()) {
                                Box(Modifier.weight(1f).height(44.dp))
                            } else {
                                val fecha = estado.mes.atDay(n)
                                val elegido = fecha == estado.dia
                                val hoy = fecha == LocalDate.now()
                                val lista = porDia[fecha.toString()].orEmpty()
                                Column(Modifier.weight(1f).height(44.dp).clickable { viewModel.elegirDia(fecha) }, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                                    Box(
                                        Modifier.size(30.dp).clip(CircleShape).background(if (elegido) Tinta else Color.Transparent),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text("$n", fontSize = 13.sp, fontWeight = if (hoy || elegido) FontWeight.ExtraBold else FontWeight.Normal, color = if (elegido) Color.White else Tinta)
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.height(6.dp)) {
                                        if (lista.any { it.tipo == "SESION" }) Box(Modifier.size(5.dp).clip(CircleShape).background(Tinta))
                                        if (lista.any { it.tipo == "CHARLA" }) Box(Modifier.size(5.dp).clip(CircleShape).background(Plomo400))
                                    }
                                }
                            }
                        }
                    }
                }
                Row(Modifier.padding(top = 10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.size(7.dp).clip(CircleShape).background(Tinta)); Text("  Sesión     ", fontSize = 11.sp, color = Plomo600)
                    Box(Modifier.size(7.dp).clip(CircleShape).background(Plomo400)); Text("  Charla", fontSize = 11.sp, color = Plomo600)
                }
            }
        }
        estado.error?.let { item { Text(it, fontSize = 13.sp, fontWeight = FontWeight.Medium) } }
        item { Text(fechaLarga(estado.dia.toString()), fontWeight = FontWeight.ExtraBold, fontSize = 14.sp, modifier = Modifier.padding(top = 4.dp)) }
        if (delDia.isEmpty()) {
            item { Text(if (estado.cargando) "Cargando..." else "No tienes nada este día.", fontSize = 12.sp, color = Plomo600) }
        }
        items(delDia, key = { it.tipo + it.id }) { e ->
            Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(Color.White).padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.width(4.dp).height(44.dp).clip(CircleShape).background(if (e.tipo == "SESION") Tinta else Plomo400))
                Column(Modifier.padding(start = 12.dp).weight(1f)) {
                    Text(e.titulo, fontWeight = FontWeight.Bold, fontSize = 14.sp, maxLines = 2)
                    Text("${hora(e.horaInicio)} - ${hora(e.horaFin)}" + (e.detalle?.let { " · $it" } ?: ""), fontSize = 11.sp, color = Plomo600, maxLines = 1)
                }
                Etiqueta(if (e.tipo == "SESION") "Sesión" else "Charla")
                if (!e.enlace.isNullOrBlank() && e.tipo == "CHARLA") BotonBorde("Abrir", { runCatching { abrir.openUri(e.enlace) } }, Modifier.padding(start = 8.dp))
            }
        }
    }
}

