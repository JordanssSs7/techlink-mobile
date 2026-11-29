package com.techlink.tecsup.data.repository

import com.techlink.tecsup.data.remote.ApiFactory
import com.techlink.tecsup.data.remote.ErrorApi
import retrofit2.HttpException
import java.io.IOException

/** Un fallo con un mensaje listo para mostrarle a la persona. */
class MensajeError(mensaje: String) : Exception(mensaje)

// Hace una llamada al servidor y convierte cualquier fallo en un MensajeError con texto claro.
internal suspend fun <T> llamar(bloque: suspend () -> T): T =
    try {
        bloque()
    } catch (e: HttpException) {
        throw MensajeError(mensajeDeHttp(e))
    } catch (e: IOException) {
        throw MensajeError("No se pudo conectar con el servidor. Revisa tu conexión.")
    }

private fun mensajeDeHttp(e: HttpException): String {
    val texto = runCatching { e.response()?.errorBody()?.string() }.getOrNull()
    val deServidor = texto?.let {
        runCatching { ApiFactory.json.decodeFromString<ErrorApi>(it) }.getOrNull()?.let { api -> api.message ?: api.error }
    }
    return deServidor?.takeIf { it.isNotBlank() && it != "Bad Request" && it != "Conflict" } ?: when (e.code()) {
        400 -> "Los datos no son válidos."
        401 -> "Tu sesión venció. Vuelve a iniciar sesión."
        403 -> "No tienes permiso para hacer esto."
        404 -> "No se encontró lo que buscabas."
        409 -> "Ese horario ya no está disponible."
        429 -> "Demasiados intentos. Espera un momento."
        else -> "Algo salió mal (código ${e.code()})."
    }
}
