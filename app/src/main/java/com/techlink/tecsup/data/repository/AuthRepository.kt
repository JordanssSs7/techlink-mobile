package com.techlink.tecsup.data.repository

import com.techlink.tecsup.data.local.CacheLocal
import com.techlink.tecsup.data.local.Sesion
import com.techlink.tecsup.data.local.SesionStore
import com.techlink.tecsup.data.remote.GoogleLoginRequest
import com.techlink.tecsup.data.remote.LoginRequest
import com.techlink.tecsup.data.remote.LoginResponse
import com.techlink.tecsup.data.remote.TechLinkApi
import kotlinx.coroutines.flow.Flow

// Inicio y cierre de sesión (HU-31). La pantalla nunca habla con Retrofit: pasa siempre por aquí.
class AuthRepository(private val api: TechLinkApi, private val almacen: SesionStore, private val cache: CacheLocal) {
    val sesion: Flow<Sesion?> = almacen.sesion

    suspend fun iniciarConCorreo(correo: String, password: String) =
        entrar { api.login(LoginRequest(correo.trim(), password)) }

    suspend fun iniciarConGoogle(idToken: String) =
        entrar { api.loginConGoogle(GoogleLoginRequest(idToken)) }

    suspend fun cerrarSesion() {
        almacen.borrar()
        cache.borrarTodo()
    }

    private suspend fun entrar(llamada: suspend () -> LoginResponse) {
        val respuesta = llamar { llamada() }
        almacen.guardar(respuesta.token, respuesta.usuario)
    }
}
