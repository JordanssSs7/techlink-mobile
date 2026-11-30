package com.techlink.tecsup.ui.agendar

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.techlink.tecsup.ui.common.hora12
import kotlinx.coroutines.delay
import androidx.compose.runtime.setValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.techlink.tecsup.ui.common.BotonNegro
import com.techlink.tecsup.ui.common.Carga
import com.techlink.tecsup.ui.common.CargandoCentro
import com.techlink.tecsup.ui.common.Encabezado
import com.techlink.tecsup.ui.common.ErrorConReintento
import com.techlink.tecsup.ui.common.Opcion
import com.techlink.tecsup.ui.common.Tarjeta
import com.techlink.tecsup.ui.common.Vacio
import com.techlink.tecsup.ui.common.fechaCorta
import com.techlink.tecsup.ui.common.fechaLarga
import com.techlink.tecsup.ui.common.hora
import com.techlink.tecsup.ui.theme.Plomo600
import com.techlink.tecsup.ui.theme.Tinta
import java.time.LocalDate
import java.time.LocalTime

// HU-35: elegir día, hora y curso para agendar. HU-36: el mismo flujo sirve para reprogramar una sesión.
@Composable
fun AgendarScreen(viewModel: AgendarViewModel, onVolver: () -> Unit, onVerSesiones: () -> Unit) {
    val estado by viewModel.estado.collectAsState()
    val reprogramando = viewModel.reprogramarId != null
    val confirmada = estado.confirmada

    if (confirmada != null) {
        Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
            Text(if (confirmada.estado == "PENDIENTE") "Solicitud enviada" else if (reprogramando) "Sesión reprogramada" else "Sesión confirmada", fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
            Text(
                "${fechaLarga(confirmada.fecha)}\n${hora(confirmada.horaInicio)} - ${hora(confirmada.horaFin)}",
                color = Plomo600, modifier = Modifier.padding(vertical = 12.dp),
            )
            if (confirmada.estado == "PENDIENTE") Text("El mentor la confirmará pronto y te avisaremos.", fontSize = 12.sp, color = Plomo600)
            val enlace = confirmada.enlaceReunion
            if (!enlace.isNullOrBlank()) {
                val abrir = LocalUriHandler.current
                Text("Enlace de la reunión", fontSize = 12.sp, color = Plomo600, modifier = Modifier.padding(top = 8.dp))
                Text(enlace, fontSize = 13.sp, fontWeight = FontWeight.Medium, modifier = Modifier.clickable { runCatching { abrir.openUri(enlace) } }.padding(vertical = 6.dp))
            }
            BotonNegro("Ver mis sesiones", onVerSesiones, Modifier.padding(top = 24.dp))
        }
        return
    }

    Column(Modifier.fillMaxSize()) {
        Column(Modifier.padding(horizontal = 20.dp)) {
            Encabezado(if (reprogramando) "Reprogramar sesión" else "Agendar sesión", onVolver = onVolver)
        }
        when (val c = estado.carga) {
            Carga.Cargando -> CargandoCentro()
            is Carga.Error -> ErrorConReintento(c.mensaje, viewModel::cargar)
            is Carga.Listo -> {
                if (c.datos.isEmpty()) {
                    Vacio("El mentor todavía no tiene días disponibles.")
                } else {
                    Contenido(viewModel, estado, c.datos, reprogramando)
                }
            }
        }
    }
}

@Composable
private fun Contenido(viewModel: AgendarViewModel, estado: AgendarUiState, dias: List<DiaDisponible>, reprogramando: Boolean) {
    val dia = dias.firstOrNull { it.fecha == estado.fecha }
    val franja = dia?.franjas?.firstOrNull { it.idDisponibilidad == estado.franjaId }

    // La hora actual se renueva cada 20 segundos: una hora que ya pasó deja de ofrecerse y, si estaba elegida, se quita.
    var ahoraMin by remember { mutableIntStateOf(LocalTime.now().let { it.hour * 60 + it.minute }) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(20_000)
            ahoraMin = LocalTime.now().let { it.hour * 60 + it.minute }
        }
    }
    val esHoy = dia?.fecha == LocalDate.now().toString()
    LaunchedEffect(ahoraMin, estado.inicio, esHoy) {
        if (esHoy && estado.inicio != null && estado.inicio < ahoraMin + 1) viewModel.elegirInicio(null)
    }
    var otraHora by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Titulo("1. Elige el día")
        LazyRow(contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(dias, key = { it.fecha }) { d ->
                val elegido = d.fecha == estado.fecha
                Column(
                    Modifier.width(74.dp).clip(RoundedCornerShape(16.dp))
                        .background(if (elegido) Tinta else Color.White)
                        .clickable { viewModel.elegirDia(d) }
                        .padding(vertical = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    val partes = fechaCorta(d.fecha).split(" ")
                    val color = if (elegido) Color.White else Tinta
                    Text(partes.getOrElse(0) { "" }, fontSize = 11.sp, color = if (elegido) Color.White else Plomo600)
                    Text(partes.getOrElse(1) { "" }, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, color = color)
                    Text(partes.getOrElse(2) { "" }, fontSize = 11.sp, color = if (elegido) Color.White else Plomo600)
                }
            }
        }

        if (dia != null && franja != null) {
            Column(Modifier.padding(horizontal = 20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                if (dia.franjas.size > 1) {
                    Text("Franja", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        dia.franjas.forEach { f ->
                            Opcion("${hora(f.horaInicio)} - ${hora(f.horaFin)}", f.idDisponibilidad == estado.franjaId, { viewModel.elegirFranja(f.idDisponibilidad) })
                        }
                    }
                }

                Text("2. Hora de inicio", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                val desde = aMinutos(franja.horaInicio)
                val hasta = aMinutos(franja.horaFin)
                // Primera hora posible: el inicio de la franja o, si es hoy, el minuto siguiente al actual. La sesión dura al menos 30 min.
                val minInicio = maxOf(desde, if (esHoy) ahoraMin + 1 else 0)
                val maxInicio = hasta - 30
                val inicios = (desde until hasta step 30).filter { it >= minInicio && it <= maxInicio }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    inicios.forEach { m -> Opcion(hora12(deMinutos(m)), m == estado.inicio, { viewModel.elegirInicio(m) }) }
                    // Una hora escrita a mano (12:20, 2:15...) que no está en la lista de arriba
                    if (estado.inicio != null && estado.inicio !in inicios) Opcion(hora12(deMinutos(estado.inicio)), true, { otraHora = true })
                    if (minInicio <= maxInicio) Opcion("Otra hora", false, { otraHora = true })
                }
                if (minInicio > maxInicio) Text("Ya no queda tiempo disponible hoy en esta franja. Elige otro día.", fontSize = 12.sp, color = Plomo600)
                if (otraHora) {
                    DialogoHoraInicio(minInicio, maxInicio, estado.inicio ?: minInicio, { otraHora = false }) { viewModel.elegirInicio(it); otraHora = false }
                }

                if (estado.inicio != null) {
                    Text("3. Duración", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    val posibles = listOf(30, 60, 90, 120, 180, 240).filter { estado.inicio + it <= hasta }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        posibles.forEach { d -> Opcion(if (d < 60) "$d min" else if (d % 60 == 0) "${d / 60} h" else "${d / 60} h 30", d == estado.duracion, { viewModel.elegirDuracion(d) }) }
                    }
                }

                if (!reprogramando && estado.cursos.isNotEmpty()) {
                    Text("Curso a reforzar (opcional)", fontWeight = FontWeight.Bold, fontSize = 13.sp)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        estado.cursos.forEach { c -> Opcion(c.nombre, estado.cursoId == c.id, { viewModel.elegirCurso(if (estado.cursoId == c.id) null else c.id) }) }
                    }
                }

                if (estado.inicio != null) {
                    val fin = (estado.inicio + estado.duracion).coerceAtMost(hasta)
                    Tarjeta {
                        Text("Resumen", fontSize = 11.sp, color = Plomo600)
                        Text(fechaLarga(dia.fecha), fontWeight = FontWeight.Bold)
                        Text("${hora(deMinutos(estado.inicio))} - ${hora(deMinutos(fin))}", fontSize = 13.sp, color = Plomo600)
                    }
                }
                estado.error?.let { Text(it, fontSize = 13.sp, fontWeight = FontWeight.Medium) }
                BotonNegro(
                    if (estado.enviando) "Enviando..." else if (reprogramando) "Confirmar nuevo horario" else "Confirmar sesión",
                    viewModel::confirmar,
                    habilitado = !estado.enviando && estado.inicio != null,
                )
            }
        }
    }
}

@Composable
private fun Titulo(texto: String) {
    Text(texto, fontWeight = FontWeight.Bold, fontSize = 13.sp, modifier = Modifier.padding(horizontal = 20.dp))
}


// Cualquier hora y minuto (12:20, 2:15...) con a. m. / p. m., dentro de lo que el mentor atiende y después de la hora actual.
@OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)
@Composable
private fun DialogoHoraInicio(minimo: Int, maximo: Int, inicial: Int, onCerrar: () -> Unit, onElegir: (Int) -> Unit) {
    val estado = androidx.compose.material3.rememberTimePickerState(initialHour = inicial / 60, initialMinute = inicial % 60, is24Hour = false)
    val elegida = estado.hour * 60 + estado.minute
    val valida = elegida in minimo..maximo
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onCerrar,
        title = { Text("Hora de inicio", fontSize = 16.sp) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                androidx.compose.material3.TimeInput(
                    state = estado,
                    colors = androidx.compose.material3.TimePickerDefaults.colors(
                        timeSelectorSelectedContainerColor = Tinta, timeSelectorSelectedContentColor = Color.White,
                        periodSelectorSelectedContainerColor = Tinta, periodSelectorSelectedContentColor = Color.White,
                    ),
                )
                if (!valida) Text("Elige una hora entre ${hora12(deMinutos(minimo))} y ${hora12(deMinutos(maximo))}.", fontSize = 11.sp, color = Plomo600)
            }
        },
        confirmButton = {
            androidx.compose.material3.TextButton(onClick = { onElegir(elegida) }, enabled = valida) {
                Text("Aceptar", color = if (valida) Tinta else Plomo600, fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = { androidx.compose.material3.TextButton(onClick = onCerrar) { Text("Cancelar", color = Plomo600) } },
    )
}
