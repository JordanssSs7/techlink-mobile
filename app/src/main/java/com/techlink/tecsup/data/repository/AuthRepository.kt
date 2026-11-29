package com.techlink.tecsup.data.repository

import com.techlink.tecsup.data.local.Sesion
import com.techlink.tecsup.data.local.SesionStore
import com.techlink.tecsup.data.remote.ApiFactory
import com.techlink.tecsup.data.remote.ErrorApi
import com.techlink.tecsup.data.remote.GoogleLoginRequest
import com.techlink.tecsup.data.remote.LoginRequest
import com.techlink.tecsup.data.remote.LoginResponse
import com.techlink.tecsup.data.remote.TechLinkApi
import kotlinx.coroutines.flow.Flow
import retrofit2.HttpException
import java.io.IOException

/** Un fallo con un mensaje listo para mostrarle a la persona. */
class MensajeError(mensaje: String) : Exception(mensaje)

// Inicio y cierre de sesión (HU-31). La pantalla nunca habla con Retrofit: pasa siempre por aquí.
class AuthRepository(private val api: TechLinkApi, private val almacen: SesionStore) {
    val sesion: Flow<Sesion?> = almacen.sesion

    suspend fun iniciarConCorreo(correo: String, password: String) =
        entrar { api.login(LoginRequest(correo.trim(), password)) }

    suspend fun iniciarConGoogle(idToken: String) =
        entrar { api.loginConGoogle(GoogleLoginRequest(idToken)) }

    suspend fun cerrarSesion() = almacen.borrar()

    private suspend fun entrar(llamada: suspend () -> LoginResponse) {
        try {
            val respuesta = llamada()
            almacen.guardar(respuesta.token, respuesta.usuario)
        } catch (e: HttpException) {
            throw MensajeError(mensajeDe(e))
        } catch (e: IOException) {
            throw MensajeError("No se pudo conectar con el servidor. Revisa tu conexión.")
        }
    }

    private fun mensajeDe(e: HttpException): String {
        val texto = runCatching { e.response()?.errorBody()?.string() }.getOrNull()
        val deServidor = texto?.let { runCatching { ApiFactory.json.decodeFromString<ErrorApi>(it).error }.getOrNull() }
        return deServidor ?: when (e.code()) {
            401 -> "Correo o contraseña incorrectos."
            429 -> "Demasiados intentos. Espera un momento."
            else -> "No se pudo iniciar sesión (código ${e.code()})."
        }
    }
}
