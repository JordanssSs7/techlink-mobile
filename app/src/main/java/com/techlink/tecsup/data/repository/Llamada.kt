package com.techlink.tecsup.data.repository

import com.techlink.tecsup.BuildConfig
import com.techlink.tecsup.data.remote.ApiFactory
import com.techlink.tecsup.data.remote.ErrorApi
import retrofit2.HttpException
import java.io.IOException

/** Un fallo con un mensaje listo para mostrarle a la persona. */
open class MensajeError(mensaje: String) : Exception(mensaje)

/** No hay internet (o el servidor no responde): es el caso en que se muestran los datos guardados en el celular. */
class SinConexion : MensajeError(
    "No se pudo conectar con el servidor. Revisa tu conexión." +
        // En desarrollo se muestra a qué dirección intentó llegar la app, para saber qué falla.
        if (BuildConfig.DEBUG) " (${BuildConfig.API_URL})" else "",
)

/** Datos listos para mostrar; desdeCache = true cuando vienen del celular porque no había internet. */
class Cacheado<T>(val datos: T, val desdeCache: Boolean)

// Hace una llamada al servidor y convierte cualquier fallo en un MensajeError con texto claro.
internal suspend fun <T> llamar(bloque: suspend () -> T): T =
    try {
        bloque()
    } catch (e: HttpException) {
        throw MensajeError(mensajeDeHttp(e))
    } catch (e: IOException) {
        throw SinConexion()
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
