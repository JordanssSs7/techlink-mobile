package com.techlink.tecsup.ui.agendar

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.techlink.tecsup.data.remote.AgendarRequest
import com.techlink.tecsup.data.remote.CursoDto
import com.techlink.tecsup.data.remote.DisponibilidadDto
import com.techlink.tecsup.data.remote.ReprogramarRequest
import com.techlink.tecsup.data.remote.SesionDto
import com.techlink.tecsup.data.repository.MensajeError
import com.techlink.tecsup.data.repository.MentoresRepository
import com.techlink.tecsup.data.repository.SesionesRepository
import com.techlink.tecsup.ui.common.Carga
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime

/** Un día en que el mentor atiende, con sus franjas de horario. */
data class DiaDisponible(val fecha: String, val franjas: List<DisponibilidadDto>)

data class AgendarUiState(
    val carga: Carga<List<DiaDisponible>> = Carga.Cargando,
    val cursos: List<CursoDto> = emptyList(),
    val cursoId: Int? = null,
    val fecha: String? = null,
    val franjaId: Int? = null,
    val inicio: Int? = null, // minutos desde la medianoche
    val duracion: Int = 60,
    val enviando: Boolean = false,
    val error: String? = null,
    val confirmada: SesionDto? = null,
)

internal fun aMinutos(hora: String): Int = hora.substring(0, 2).toInt() * 60 + hora.substring(3, 5).toInt()
internal fun deMinutos(m: Int): String = "%02d:%02d:00".format(m / 60, m % 60)

// HU-35: agendar una sesión (día, hora, curso). HU-36: con reprogramarId, mueve esa sesión a otro horario del mismo mentor.
class AgendarViewModel(
    private val sesiones: SesionesRepository,
    private val mentores: MentoresRepository,
    private val idMentor: Int,
    val reprogramarId: Int?,
    // El curso por el que el estudiante buscó al mentor (si filtró); solo ese se ofrece al agendar.
    private val cursoBuscado: Int? = null,
    // Lo mismo, pero por nombre: al agendar otra sesión desde el historial solo se conoce el nombre del curso de la sesión anterior.
    private val cursoNombre: String? = null,
) : ViewModel() {
    private val _estado = MutableStateFlow(AgendarUiState())
    val estado: StateFlow<AgendarUiState> = _estado.asStateFlow()

    init {
        cargar()
        if (reprogramarId == null) {
            viewModelScope.launch {
                // Solo los cursos que dicta este mentor y, si el estudiante buscó por un curso, únicamente ese.
                val catalogo = runCatching { mentores.cursos() }.getOrNull() ?: return@launch
                val delMentor = runCatching { mentores.perfil(idMentor).cursos }.getOrNull()
                var lista = if (delMentor != null) catalogo.filter { it.nombre in delMentor } else catalogo
                if (cursoBuscado != null && lista.any { it.id == cursoBuscado }) lista = lista.filter { it.id == cursoBuscado }
                else if (cursoNombre != null && lista.any { it.nombre == cursoNombre }) lista = lista.filter { it.nombre == cursoNombre }
                _estado.update { it.copy(cursos = lista, cursoId = lista.singleOrNull()?.id) }
            }
        }
    }

    fun cargar() {
        _estado.update { it.copy(carga = Carga.Cargando) }
        viewModelScope.launch {
            try {
                _estado.update { it.copy(carga = Carga.Listo(proximosDias(sesiones.disponibilidades(idMentor)))) }
            } catch (e: MensajeError) {
                _estado.update { it.copy(carga = Carga.Error(e.message ?: "No se pudieron consultar los horarios.")) }
            }
        }
    }

    // Los próximos 120 días en que el mentor atiende. Hoy cuenta solo si todavía queda alguna franja por delante.
    private fun proximosDias(lista: List<DisponibilidadDto>): List<DiaDisponible> {
        val hoy = LocalDate.now()
        val ahora = LocalTime.now().let { it.hour * 60 + it.minute }
        return (0L..120L).mapNotNull { i ->
            val fecha = hoy.plusDays(i)
            val franjas = lista.filter { it.diaSemana == fecha.dayOfWeek.value && (i > 0 || aMinutos(it.horaFin) - 30 > ahora) }
            if (franjas.isEmpty()) null else DiaDisponible(fecha.toString(), franjas)
        }
    }

    fun elegirDia(dia: DiaDisponible) = _estado.update {
        it.copy(fecha = dia.fecha, franjaId = dia.franjas.first().idDisponibilidad, inicio = null, error = null)
    }

    fun elegirFranja(id: Int) = _estado.update { it.copy(franjaId = id, inicio = null, error = null) }
    fun elegirInicio(m: Int?) = _estado.update { it.copy(inicio = m, error = null) }
    fun elegirDuracion(m: Int) = _estado.update { it.copy(duracion = m, error = null) }
    fun elegirCurso(id: Int?) = _estado.update { it.copy(cursoId = id) }

    fun confirmar() {
        val e = _estado.value
        val fecha = e.fecha ?: return _estado.update { it.copy(error = "Elige el día de la sesión.") }
        val franja = e.franjaId ?: return
        val inicio = e.inicio ?: return _estado.update { it.copy(error = "Elige la hora de inicio.") }
        _estado.update { it.copy(enviando = true, error = null) }
        viewModelScope.launch {
            try {
                val horaInicio = deMinutos(inicio)
                val horaFin = deMinutos(inicio + e.duracion)
                val sesion = if (reprogramarId != null) {
                    sesiones.reprogramar(reprogramarId, ReprogramarRequest(franja, fecha, horaInicio, horaFin))
                } else {
                    sesiones.agendar(AgendarRequest(idMentor, franja, fecha, horaInicio, horaFin, e.cursoId))
                }
                _estado.update { it.copy(enviando = false, confirmada = sesion) }
            } catch (ex: MensajeError) {
                _estado.update { it.copy(enviando = false, error = ex.message) }
            }
        }
    }
}
