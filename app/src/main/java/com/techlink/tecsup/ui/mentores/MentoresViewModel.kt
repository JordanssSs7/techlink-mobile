package com.techlink.tecsup.ui.mentores

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.techlink.tecsup.data.remote.BusquedaMentoresDto
import com.techlink.tecsup.data.remote.CursoDto
import com.techlink.tecsup.data.remote.HorarioDto
import com.techlink.tecsup.data.remote.MentorPerfilDto
import com.techlink.tecsup.data.remote.RecomendacionDto
import com.techlink.tecsup.data.remote.RecomendacionRequest
import com.techlink.tecsup.data.repository.MensajeError
import com.techlink.tecsup.data.repository.MentoresRepository
import com.techlink.tecsup.ui.common.Carga
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

// ---------- HU-33: buscar mentores con filtros ----------
data class MentoresUiState(
    val cursos: List<CursoDto> = emptyList(),
    val cursoId: Int? = null,
    val calificacionMinima: Double? = null,
    val resultado: Carga<BusquedaMentoresDto> = Carga.Cargando,
)

class MentoresViewModel(private val repo: MentoresRepository) : ViewModel() {
    private val _estado = MutableStateFlow(MentoresUiState())
    val estado: StateFlow<MentoresUiState> = _estado.asStateFlow()

    init {
        viewModelScope.launch { runCatching { repo.cursos() }.onSuccess { c -> _estado.update { it.copy(cursos = c) } } }
        buscar()
    }

    fun elegirCurso(id: Int?) { _estado.update { it.copy(cursoId = id) }; buscar() }
    fun elegirCalificacion(v: Double?) { _estado.update { it.copy(calificacionMinima = v) }; buscar() }
    fun quitarFiltros() { _estado.update { it.copy(cursoId = null, calificacionMinima = null) }; buscar() }

    fun buscar() {
        val e = _estado.value
        _estado.update { it.copy(resultado = Carga.Cargando) }
        viewModelScope.launch {
            try {
                val r = repo.buscar(e.cursoId, e.calificacionMinima)
                _estado.update { it.copy(resultado = Carga.Listo(r)) }
            } catch (ex: MensajeError) {
                _estado.update { it.copy(resultado = Carga.Error(ex.message ?: "No se pudo buscar.")) }
            }
        }
    }
}

// ---------- HU-33: recomendaciones de la IA ----------
/** Franjas del día que se pueden marcar como tiempo libre. */
enum class Franja(val texto: String, val inicio: String, val fin: String) {
    MANANA("Mañana (8-12)", "08:00:00", "12:00:00"),
    TARDE("Tarde (12-18)", "12:00:00", "18:00:00"),
    NOCHE("Noche (18-22)", "18:00:00", "22:00:00"),
}

data class AsistenteUiState(
    val cursos: List<CursoDto> = emptyList(),
    val elegidos: Set<Int> = emptySet(),
    val dias: Set<Int> = emptySet(),
    val franjas: Set<Franja> = emptySet(),
    val nota: String = "",
    val buscando: Boolean = false,
    val error: String? = null,
    val resultado: RecomendacionDto? = null,
)

class AsistenteViewModel(private val repo: MentoresRepository) : ViewModel() {
    private val _estado = MutableStateFlow(AsistenteUiState())
    val estado: StateFlow<AsistenteUiState> = _estado.asStateFlow()

    init {
        viewModelScope.launch { runCatching { repo.cursos() }.onSuccess { c -> _estado.update { it.copy(cursos = c) } } }
    }

    fun alternarCurso(id: Int) = _estado.update {
        val nuevo = when {
            id in it.elegidos -> it.elegidos - id
            it.elegidos.size < 5 -> it.elegidos + id
            else -> it.elegidos
        }
        it.copy(elegidos = nuevo, error = null)
    }

    fun alternarDia(d: Int) = _estado.update { it.copy(dias = if (d in it.dias) it.dias - d else it.dias + d, error = null) }
    fun alternarFranja(f: Franja) = _estado.update { it.copy(franjas = if (f in it.franjas) it.franjas - f else it.franjas + f, error = null) }
    fun cambiarNota(v: String) = _estado.update { it.copy(nota = v.take(500)) }
    fun reiniciar() = _estado.update { it.copy(resultado = null) }

    fun recomendar() {
        val e = _estado.value
        if (e.elegidos.isEmpty()) return _estado.update { it.copy(error = "Elige al menos un curso (hasta 5).") }
        if (e.dias.isEmpty() || e.franjas.isEmpty()) return _estado.update { it.copy(error = "Marca los días y las franjas en que tienes tiempo libre.") }
        val horarios = e.dias.sorted().flatMap { d -> e.franjas.sortedBy { it.ordinal }.map { HorarioDto(d, it.inicio, it.fin) } }
        _estado.update { it.copy(buscando = true, error = null) }
        viewModelScope.launch {
            try {
                val r = repo.recomendar(RecomendacionRequest(e.elegidos.toList(), horarios, e.nota.trim().ifEmpty { null }))
                _estado.update { it.copy(buscando = false, resultado = r) }
            } catch (ex: MensajeError) {
                _estado.update { it.copy(buscando = false, error = ex.message) }
            }
        }
    }
}

// ---------- HU-34: perfil público del mentor ----------
class MentorPerfilViewModel(private val repo: MentoresRepository, private val idMentor: Int) : ViewModel() {
    private val _estado = MutableStateFlow<Carga<MentorPerfilDto>>(Carga.Cargando)
    val estado: StateFlow<Carga<MentorPerfilDto>> = _estado.asStateFlow()

    init { cargar() }

    fun cargar() {
        _estado.value = Carga.Cargando
        viewModelScope.launch {
            _estado.value = try {
                Carga.Listo(repo.perfil(idMentor))
            } catch (e: MensajeError) {
                Carga.Error(e.message ?: "No se pudo cargar el perfil del mentor.")
            }
        }
    }
}
