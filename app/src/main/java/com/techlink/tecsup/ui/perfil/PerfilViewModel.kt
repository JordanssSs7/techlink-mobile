package com.techlink.tecsup.ui.perfil

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.techlink.tecsup.data.remote.PerfilDto
import com.techlink.tecsup.data.remote.PerfilRequest
import com.techlink.tecsup.data.repository.MensajeError
import com.techlink.tecsup.data.repository.PerfilRepository
import com.techlink.tecsup.ui.common.Carga
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

// Lo que la pantalla de perfil muestra y lo que la persona está editando (HU-32).
data class PerfilUiState(
    val carga: Carga<PerfilDto> = Carga.Cargando,
    val descripcion: String = "",
    val ciclo: Int? = null,
    val intereses: List<String> = emptyList(),
    val nuevoInteres: String = "",
    val ocupado: Boolean = false,
    val aviso: String? = null,
    val error: String? = null,
)

class PerfilViewModel(private val repo: PerfilRepository) : ViewModel() {
    private val _estado = MutableStateFlow(PerfilUiState())
    val estado: StateFlow<PerfilUiState> = _estado.asStateFlow()

    init { cargar() }

    fun cargar() {
        _estado.update { it.copy(carga = Carga.Cargando) }
        viewModelScope.launch {
            try {
                aplicar(repo.obtener())
            } catch (e: MensajeError) {
                _estado.update { it.copy(carga = Carga.Error(e.message ?: "No se pudo cargar el perfil.")) }
            }
        }
    }

    private fun aplicar(p: PerfilDto) = _estado.update {
        it.copy(
            carga = Carga.Listo(p),
            descripcion = p.descripcion.orEmpty(),
            ciclo = p.ciclo,
            intereses = p.intereses,
            nuevoInteres = "",
        )
    }

    fun cambiarDescripcion(v: String) = _estado.update { it.copy(descripcion = v.take(300), aviso = null, error = null) }
    fun cambiarCiclo(v: Int) = _estado.update { it.copy(ciclo = v, aviso = null, error = null) }
    fun cambiarNuevoInteres(v: String) = _estado.update { it.copy(nuevoInteres = v.take(40), error = null) }

    fun agregarInteres() = _estado.update {
        val texto = it.nuevoInteres.trim()
        if (texto.isEmpty() || it.intereses.any { x -> x.equals(texto, ignoreCase = true) }) it.copy(nuevoInteres = "")
        else it.copy(intereses = it.intereses + texto, nuevoInteres = "", aviso = null)
    }

    fun quitarInteres(valor: String) = _estado.update { it.copy(intereses = it.intereses - valor, aviso = null) }

    fun guardar() {
        val actual = (_estado.value.carga as? Carga.Listo)?.datos ?: return
        val e = _estado.value
        ejecutar("Cambios guardados.") {
            repo.guardar(
                PerfilRequest(
                    descripcion = e.descripcion.trim().ifEmpty { null },
                    ciclo = e.ciclo,
                    intereses = e.intereses,
                    frase = actual.frase,
                    apodo = actual.apodo,
                ),
            )
        }
    }

    fun subirFoto(bytes: ByteArray, tipo: String) = ejecutar("Foto actualizada.") { repo.subirFoto(bytes, tipo) }
    fun quitarFoto() = ejecutar("Foto eliminada.") { repo.quitarFoto() }

    fun mostrarError(mensaje: String) = _estado.update { it.copy(error = mensaje, aviso = null) }

    private fun ejecutar(exito: String, accion: suspend () -> PerfilDto) {
        _estado.update { it.copy(ocupado = true, aviso = null, error = null) }
        viewModelScope.launch {
            try {
                val nuevo = accion()
                aplicar(nuevo)
                _estado.update { it.copy(ocupado = false, aviso = exito) }
            } catch (e: MensajeError) {
                _estado.update { it.copy(ocupado = false, error = e.message) }
            }
        }
    }
}
