package com.techlink.tecsup.ui.sesiones

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.techlink.tecsup.data.remote.PendienteCalificacionDto
import com.techlink.tecsup.data.remote.SesionHistorialDto
import com.techlink.tecsup.data.repository.MensajeError
import com.techlink.tecsup.data.repository.SesionesRepository
import com.techlink.tecsup.ui.common.Carga
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SesionesUiState(
    val filtro: String? = null, // null = todas
    val lista: Carga<List<SesionHistorialDto>> = Carga.Cargando,
    val ocupado: Boolean = false,
    val aviso: String? = null,
    val error: String? = null,
    val porCancelar: SesionHistorialDto? = null,
    val porCalificar: SesionHistorialDto? = null,
    val sinConexion: Boolean = false,
)

// HU-36: historial de sesiones con reprogramar y cancelar. HU-38: calificar la sesión. El mentor también acepta o rechaza solicitudes.
class SesionesViewModel(private val repo: SesionesRepository) : ViewModel() {
    private val _estado = MutableStateFlow(SesionesUiState())
    val estado: StateFlow<SesionesUiState> = _estado.asStateFlow()

    init { cargar() }

    fun elegirFiltro(f: String?) { _estado.update { it.copy(filtro = f) }; cargar() }

    fun cargar() {
        _estado.update { it.copy(lista = if (it.lista is Carga.Listo) it.lista else Carga.Cargando) }
        viewModelScope.launch {
            try {
                val r = repo.historial(_estado.value.filtro)
                _estado.update { it.copy(lista = Carga.Listo(r.datos), sinConexion = r.desdeCache) }
            } catch (e: MensajeError) {
                _estado.update { it.copy(lista = Carga.Error(e.message ?: "No se pudo cargar tus sesiones.")) }
            }
        }
    }

    fun pedirCancelar(s: SesionHistorialDto?) = _estado.update { it.copy(porCancelar = s) }
    fun pedirCalificar(s: SesionHistorialDto?) = _estado.update { it.copy(porCalificar = s) }
    fun descartarMensajes() = _estado.update { it.copy(aviso = null, error = null) }

    fun confirmarCancelar() {
        val s = _estado.value.porCancelar ?: return
        accion("Sesión cancelada.") { repo.cancelar(s.id) }
    }

    fun aceptar(s: SesionHistorialDto) = accion("Sesión aceptada.") { repo.aceptar(s.id) }
    fun rechazar(s: SesionHistorialDto) = accion("Solicitud rechazada.") { repo.rechazar(s.id) }

    fun calificar(estrellas: Int, comentario: String) {
        val s = _estado.value.porCalificar ?: return
        accion("Gracias por tu calificación.") { repo.calificar(s.id, estrellas, comentario) }
    }

    private fun accion(exito: String, bloque: suspend () -> Unit) {
        _estado.update { it.copy(ocupado = true, aviso = null, error = null, porCancelar = null, porCalificar = null) }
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

// HU-38: sesiones terminadas que el estudiante todavía no calificó (se le pide al entrar).
class PendientesViewModel(private val repo: SesionesRepository) : ViewModel() {
    private val _pendiente = MutableStateFlow<PendienteCalificacionDto?>(null)
    val pendiente: StateFlow<PendienteCalificacionDto?> = _pendiente.asStateFlow()
    private var omitidas = emptySet<Int>()

    init { cargar() }

    fun cargar() {
        viewModelScope.launch {
            runCatching { repo.pendientesDeCalificar() }.onSuccess { lista ->
                _pendiente.value = lista.firstOrNull { it.id !in omitidas }
            }
        }
    }

    fun ahoraNo() {
        _pendiente.value?.let { omitidas = omitidas + it.id }
        _pendiente.value = null
    }

    fun calificar(estrellas: Int, comentario: String, alTerminar: () -> Unit) {
        val p = _pendiente.value ?: return
        viewModelScope.launch {
            runCatching { repo.calificar(p.id, estrellas, comentario) }.onSuccess {
                _pendiente.value = null
                alTerminar()
                cargar()
            }
        }
    }
}
