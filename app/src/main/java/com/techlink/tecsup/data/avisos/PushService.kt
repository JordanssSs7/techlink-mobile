package com.techlink.tecsup.data.avisos

import com.google.firebase.messaging.FirebaseMessaging
import com.google.firebase.messaging.FirebaseMessagingService
import com.google.firebase.messaging.RemoteMessage
import com.techlink.tecsup.TechLinkApp
import com.techlink.tecsup.data.remote.DispositivoRequest
import com.techlink.tecsup.data.remote.NotificacionDto
import com.techlink.tecsup.data.remote.TechLinkApi
import com.techlink.tecsup.data.repository.llamar
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlin.coroutines.resume

// HU-39: notificaciones push de Firebase. El servidor envía un aviso al celular cada vez que se crea una notificación
// (sesión confirmada, reprogramada o cancelada, recordatorios de 24 horas y 1 hora...) y llega aunque la app esté cerrada.
// Tocar el aviso abre la sección que corresponde (las sesiones, en los avisos de sesión).
class PushService : FirebaseMessagingService() {
    private val alcance = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    // Firebase renovó el token de este celular: se vuelve a registrar en el servidor (si hay sesión iniciada).
    override fun onNewToken(token: String) {
        val contenedor = (applicationContext as TechLinkApp).contenedor
        alcance.launch {
            if (contenedor.asegurarSesion()) runCatching { Push.registrar(contenedor.api, token) }
        }
    }

    override fun onMessageReceived(mensaje: RemoteMessage) {
        val d = mensaje.data
        if (d.isEmpty()) return
        // Con el mismo id que el aviso local: si la app también lo detecta por su cuenta, se reemplaza y no se duplica.
        Avisos.mostrar(
            applicationContext,
            NotificacionDto(id = d["id"]?.toIntOrNull() ?: 0, tipo = d["tipo"].orEmpty(), titulo = d["titulo"].orEmpty(), mensaje = d["mensaje"].orEmpty()),
        )
    }
}

object Push {
    /** El token de Firebase de este celular, o null si no se pudo obtener (por ejemplo, sin Google Play Services). */
    suspend fun token(): String? = suspendCancellableCoroutine { c ->
        runCatching { FirebaseMessaging.getInstance().token.addOnCompleteListener { t -> if (c.isActive) c.resume(if (t.isSuccessful) t.result else null) } }
            .onFailure { if (c.isActive) c.resume(null) }
    }

    suspend fun registrar(api: TechLinkApi, token: String? = null) {
        val t = token ?: token() ?: return
        llamar { api.registrarDispositivo(DispositivoRequest(t)) }
    }

    /** Al cerrar sesión: el servidor deja de enviar avisos de esa cuenta a este celular. */
    suspend fun quitar(api: TechLinkApi) {
        val t = token() ?: return
        runCatching { llamar { api.quitarDispositivo(DispositivoRequest(t)) } }
        runCatching { FirebaseMessaging.getInstance().deleteToken() }
    }
}
