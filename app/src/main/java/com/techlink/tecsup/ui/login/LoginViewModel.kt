package com.techlink.tecsup.ui.login

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.techlink.tecsup.data.repository.AuthRepository
import com.techlink.tecsup.data.repository.MensajeError
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

// Todo lo que la pantalla de inicio de sesión necesita mostrar.
data class LoginUiState(
    val correo: String = "",
    val password: String = "",
    val cargando: Boolean = false,
    val error: String? = null,
)

// ViewModel de la pantalla de inicio de sesión: guarda el estado y llama al repositorio. No conoce Compose.
class LoginViewModel(private val auth: AuthRepository) : ViewModel() {
    private val _estado = MutableStateFlow(LoginUiState())
    val estado: StateFlow<LoginUiState> = _estado.asStateFlow()

    fun cambiarCorreo(valor: String) = _estado.update { it.copy(correo = valor, error = null) }
    fun cambiarPassword(valor: String) = _estado.update { it.copy(password = valor, error = null) }
    fun mostrarError(mensaje: String) = _estado.update { it.copy(error = mensaje, cargando = false) }

    fun entrarConCorreo() {
        val e = _estado.value
        if (e.correo.isBlank() || e.password.isBlank()) {
            mostrarError("Escribe tu correo y tu contraseña.")
            return
        }
        ejecutar { auth.iniciarConCorreo(e.correo, e.password) }
    }

    fun entrarConGoogle(idToken: String) = ejecutar { auth.iniciarConGoogle(idToken) }

    // Al entrar bien, la sesión guardada cambia y la navegación pasa sola a la pantalla principal.
    private fun ejecutar(accion: suspend () -> Unit) {
        _estado.update { it.copy(cargando = true, error = null) }
        viewModelScope.launch {
            try {
                accion()
                _estado.update { it.copy(cargando = false) }
            } catch (e: MensajeError) {
                mostrarError(e.message ?: "No se pudo iniciar sesión.")
            }
        }
    }

    class Fabrica(private val auth: AuthRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = LoginViewModel(auth) as T
    }
}
