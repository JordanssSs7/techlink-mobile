package com.techlink.tecsup.data.local

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.techlink.tecsup.data.remote.UsuarioSesion
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

private val Context.almacen by preferencesDataStore(name = "sesion")

// La sesión iniciada (token y datos del usuario) guardada en el teléfono, para entrar directo la próxima vez (HU-31).
data class Sesion(val token: String, val usuario: UsuarioSesion)

class SesionStore(private val contexto: Context) {
    private val json = Json { ignoreUnknownKeys = true }
    private val claveToken = stringPreferencesKey("token")
    private val claveUsuario = stringPreferencesKey("usuario")
    private val claveUltimoAviso = intPreferencesKey("ultimo_aviso")

    /** La sesión guardada, o null si nadie ha iniciado sesión. Se actualiza sola al guardar o cerrar. */
    val sesion: Flow<Sesion?> = contexto.almacen.data.map { datos ->
        val token = datos[claveToken]
        val usuario = datos[claveUsuario]
        if (token == null || usuario == null) null
        else runCatching { Sesion(token, json.decodeFromString<UsuarioSesion>(usuario)) }.getOrNull()
    }

    suspend fun guardar(token: String, usuario: UsuarioSesion) {
        contexto.almacen.edit {
            it[claveToken] = token
            it[claveUsuario] = json.encodeToString(usuario)
        }
    }

    /** El id del último aviso que ya se mostró como notificación del sistema (null = todavía no se ha revisado nunca). */
    suspend fun ultimoAviso(): Int? = contexto.almacen.data.first()[claveUltimoAviso]

    suspend fun guardarUltimoAviso(id: Int) {
        contexto.almacen.edit { it[claveUltimoAviso] = id }
    }

    suspend fun borrar() {
        contexto.almacen.edit { it.clear() }
    }
}
