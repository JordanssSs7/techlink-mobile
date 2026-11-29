package com.techlink.tecsup.ui.mentores

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.techlink.tecsup.data.remote.BusquedaMentoresDto
import com.techlink.tecsup.data.remote.CursoDto
import com.techlink.tecsup.data.remote.MentorPerfilDto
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
