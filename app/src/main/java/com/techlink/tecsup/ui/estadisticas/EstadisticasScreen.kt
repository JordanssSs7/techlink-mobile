package com.techlink.tecsup.ui.estadisticas

import com.techlink.tecsup.ui.common.AlLatir
import android.content.Intent
import androidx.compose.foundation.Canvas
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
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.techlink.tecsup.data.remote.ConstanciaDto
import com.techlink.tecsup.data.remote.EstadisticasDto
import com.techlink.tecsup.data.repository.EstadisticasRepository
import com.techlink.tecsup.data.repository.MensajeError
import com.techlink.tecsup.ui.common.BotonNegro
import com.techlink.tecsup.ui.common.Carga
import com.techlink.tecsup.ui.common.CargandoCentro
import com.techlink.tecsup.ui.common.Encabezado
import com.techlink.tecsup.ui.common.ErrorConReintento
import com.techlink.tecsup.ui.common.Etiqueta
import com.techlink.tecsup.ui.common.Opcion
import com.techlink.tecsup.ui.common.Tarjeta
import com.techlink.tecsup.ui.theme.Plomo100
import com.techlink.tecsup.ui.theme.Plomo600
import com.techlink.tecsup.ui.theme.Tinta
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File
import java.util.Locale

data class EstadisticasUiState(
    val carga: Carga<EstadisticasDto> = Carga.Cargando,
    val constancia: ConstanciaDto? = null,
    val meses: Int = 6,
    val descargando: Boolean = false,
    val archivo: File? = null,
    val error: String? = null,
)

// HU-28: estadísticas del mentor (horas, sesiones, calificación por mes). HU-27: estado de la constancia de mentoría.
class EstadisticasViewModel(private val repo: EstadisticasRepository) : ViewModel() {
    private val _estado = MutableStateFlow(EstadisticasUiState())
    val estado: StateFlow<EstadisticasUiState> = _estado.asStateFlow()

    init { cargar() }

    fun elegirMeses(m: Int) { _estado.update { it.copy(meses = m) }; cargar() }

    fun cargar() {
        _estado.update { it.copy(carga = if (it.carga is Carga.Listo) it.carga else Carga.Cargando, error = null) }
        viewModelScope.launch {
            try {
                val datos = repo.estadisticas(_estado.value.meses)
                _estado.update { it.copy(carga = Carga.Listo(datos)) }
            } catch (e: MensajeError) {
                _estado.update { it.copy(carga = Carga.Error(e.message ?: "No se pudieron cargar tus estadísticas.")) }
            }
            runCatching { repo.constancia() }.onSuccess { c -> _estado.update { it.copy(constancia = c) } }
        }
    }

    fun descargarConstancia() {
        _estado.update { it.copy(descargando = true, error = null) }
        viewModelScope.launch {
            try {
                val f = repo.descargarConstancia()
                _estado.update { it.copy(descargando = false, archivo = f) }
            } catch (e: MensajeError) {
                _estado.update { it.copy(descargando = false, error = e.message) }
            }
        }
    }

    fun archivoAbierto() = _estado.update { it.copy(archivo = null) }
}

@Composable
fun EstadisticasScreen(viewModel: EstadisticasViewModel) {
    AlLatir(viewModel::cargar)
    val estado by viewModel.estado.collectAsState()
    val contexto = LocalContext.current

    LaunchedEffect(estado.archivo) {
        val f = estado.archivo ?: return@LaunchedEffect
        val uri = FileProvider.getUriForFile(contexto, "${contexto.packageName}.archivos", f)
        runCatching {
            contexto.startActivity(Intent(Intent.ACTION_VIEW).setDataAndType(uri, "application/pdf").addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK))
        }
        viewModel.archivoAbierto()
    }

    when (val c = estado.carga) {
        Carga.Cargando -> CargandoCentro()
        is Carga.Error -> ErrorConReintento(c.mensaje, viewModel::cargar)
        is Carga.Listo -> {
            val r = c.datos.resumen
            Column(
                Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Encabezado("Estadísticas", "Tu desempeño como mentor")

                // Cifras
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Cifra("Horas", String.format(Locale.US, "%.1f", r.horasTotales), Modifier.weight(1f))
                    Cifra("Sesiones", "${r.sesionesCompletadas}", Modifier.weight(1f))
                }
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Cifra("Calificación", r.promedio?.let { String.format(Locale.US, "%.1f ★", it) } ?: "—", Modifier.weight(1f), detalle = "${r.totalCalificaciones} calificaciones")
                    Cifra("Próximas", "${r.sesionesProximas}", Modifier.weight(1f))
                }

                // Período
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text("Últimos", fontSize = 12.sp, color = Plomo600)
                    listOf(3, 6, 12).forEach { Opcion("$it meses", estado.meses == it, { viewModel.elegirMeses(it) }) }
                }

                // Horas por mes
                Tarjeta {
                    Text("Horas por mes", fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
                    Barras(c.datos.meses.map { it.mes.takeLast(5) to it.horas.toFloat() }, Modifier.padding(top = 10.dp), formato = { String.format(Locale.US, "%.1f", it) })
                }
                Tarjeta {
                    Text("Calificación por mes", fontWeight = FontWeight.ExtraBold, fontSize = 14.sp)
                    Barras(c.datos.meses.map { it.mes.takeLast(5) to (it.promedio?.toFloat() ?: 0f) }, Modifier.padding(top = 10.dp), maximo = 5f, formato = { if (it == 0f) "—" else String.format(Locale.US, "%.1f", it) })
                }

                estado.constancia?.let { cons ->
                    Tarjeta {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Constancia de mentoría", fontWeight = FontWeight.ExtraBold, fontSize = 14.sp, modifier = Modifier.weight(1f))
                            Etiqueta(if (cons.puedeDescargar) "Emitida" else if (cons.elegible) "Por emitir" else "En progreso")
                        }
                        val meta = cons.horasMinimas.coerceAtLeast(1.0)
                        val avance = (cons.horasTotales / meta).toFloat().coerceIn(0f, 1f)
                        Box(Modifier.fillMaxWidth().padding(top = 10.dp).height(8.dp).clip(CircleShape).background(Plomo100)) {
                            Box(Modifier.fillMaxWidth(avance).height(8.dp).clip(CircleShape).background(Tinta))
                        }
                        Text(
                            String.format(Locale.US, "%.1f de %.0f horas para tu constancia", cons.horasTotales, cons.horasMinimas),
                            fontSize = 11.sp, color = Plomo600, modifier = Modifier.padding(top = 6.dp, bottom = 10.dp),
                        )
                        if (cons.puedeDescargar) BotonNegro(if (estado.descargando) "Descargando..." else "Descargar constancia (PDF)", viewModel::descargarConstancia, habilitado = !estado.descargando)
                        else Text("Cuando completes las horas, un administrador emitirá tu constancia.", fontSize = 11.sp, color = Plomo600)
                        estado.error?.let { Text(it, fontSize = 12.sp, fontWeight = FontWeight.Medium, modifier = Modifier.padding(top = 6.dp)) }
                    }
                }
            }
        }
    }
}

@Composable
private fun Cifra(titulo: String, valor: String, modifier: Modifier, detalle: String? = null) {
    Column(modifier.clip(androidx.compose.foundation.shape.RoundedCornerShape(18.dp)).background(Color.White).padding(14.dp)) {
        Text(titulo, fontSize = 11.sp, color = Plomo600)
        Text(valor, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold)
        if (detalle != null) Text(detalle, fontSize = 10.sp, color = Plomo600)
    }
}

// Gráfico de barras sencillo (sin librerías): una barra por mes con su valor encima.
@Composable
private fun Barras(datos: List<Pair<String, Float>>, modifier: Modifier = Modifier, maximo: Float? = null, formato: (Float) -> String) {
    if (datos.isEmpty()) {
        Text("Todavía no hay datos.", fontSize = 12.sp, color = Plomo600, modifier = modifier)
        return
    }
    val tope = maximo ?: (datos.maxOf { it.second }.takeIf { it > 0f } ?: 1f)
    Row(modifier.fillMaxWidth().height(130.dp), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.Bottom) {
        datos.forEach { (mes, valor) ->
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Bottom) {
                Text(formato(valor), fontSize = 9.sp, color = Plomo600)
                Canvas(Modifier.fillMaxWidth(0.55f).height(80.dp)) {
                    val alto = size.height * (valor / tope).coerceIn(0f, 1f)
                    drawRoundRect(Color(0xFFECECEF), Offset.Zero, size, CornerRadius(8f, 8f))
                    if (alto > 0f) drawRoundRect(Color(0xFF1D1D1B), Offset(0f, size.height - alto), Size(size.width, alto), CornerRadius(8f, 8f))
                }
                Text(mes, fontSize = 9.sp, color = Plomo600, modifier = Modifier.padding(top = 4.dp))
            }
        }
    }
}
