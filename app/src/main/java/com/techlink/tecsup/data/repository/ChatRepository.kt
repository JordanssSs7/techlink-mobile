package com.techlink.tecsup.data.repository

import com.techlink.tecsup.BuildConfig
import com.techlink.tecsup.data.remote.ApiFactory
import com.techlink.tecsup.data.remote.MensajeSalaDto
import com.techlink.tecsup.data.remote.TechLinkApi
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import java.util.concurrent.TimeUnit

/** Lo que llega del chat de la sesión. */
sealed interface EventoChat {
    data class Bienvenida(val miId: Int, val historial: List<MensajeSalaDto>) : EventoChat
    data class Mensaje(val mensaje: MensajeSalaDto) : EventoChat
    data class Error(val texto: String) : EventoChat
    data object Cerrado : EventoChat
}

/** La conexión abierta al chat: sirve para enviar mensajes y para cerrar. */
class SalaChat internal constructor(private val socket: WebSocket) {
    @Volatile private var cerrando = false
    val estaCerrando get() = cerrando

    fun enviarTexto(texto: String): Boolean =
        socket.send(buildJsonObject { put("t", "chat"); put("contenido", texto) }.toString())

    fun enviarCodigo(lenguaje: String, codigo: String): Boolean =
        socket.send(buildJsonObject { put("t", "codigo"); put("lenguaje", lenguaje); put("contenido", codigo) }.toString())

    fun cerrar() {
        cerrando = true
        socket.close(1000, "salida")
    }
}

// HU-37: chat de la sesión en tiempo real (mismo servidor y mismo historial que la sala de la web). Se entra con un ticket
// de un solo uso, que solo se entrega dentro del horario de la sesión.
class ChatRepository(private val api: TechLinkApi, cliente: OkHttpClient) {
    // Una conexión que se queda abierta: sin límite de espera de lectura, con latidos para que no se corte.
    private val clienteSocket = cliente.newBuilder().readTimeout(0, TimeUnit.SECONDS).pingInterval(25, TimeUnit.SECONDS).build()

    suspend fun conectar(idSesion: Int, alEvento: (EventoChat) -> Unit): SalaChat {
        val ticket = llamar { api.ticketSala("sesion", idSesion) }.ticket
        val url = BuildConfig.API_URL.trimEnd('/').replaceFirst("http", "ws") + "/ws/sala?ticket=$ticket"
        lateinit var sala: SalaChat
        val socket = clienteSocket.newWebSocket(Request.Builder().url(url).build(), object : WebSocketListener() {
            override fun onMessage(webSocket: WebSocket, text: String) {
                val json = runCatching { ApiFactory.json.parseToJsonElement(text).jsonObject }.getOrNull() ?: return
                when (json["t"]?.jsonPrimitive?.content) {
                    "bienvenida" -> alEvento(EventoChat.Bienvenida(miId(json), historial(json)))
                    "mensaje" -> json["mensaje"]?.let {
                        runCatching { ApiFactory.json.decodeFromJsonElement(MensajeSalaDto.serializer(), it) }.getOrNull()?.let { m -> alEvento(EventoChat.Mensaje(m)) }
                    }
                    "error" -> alEvento(EventoChat.Error(json["mensaje"]?.jsonPrimitive?.content ?: "Error en el chat."))
                }
            }

            override fun onClosed(webSocket: WebSocket, code: Int, reason: String) {
                if (!sala.estaCerrando) alEvento(EventoChat.Cerrado)
            }

            override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) {
                if (!sala.estaCerrando) alEvento(EventoChat.Cerrado)
            }
        })
        sala = SalaChat(socket)
        return sala
    }

    private fun miId(json: JsonObject): Int = json["yo"]?.jsonObject?.get("id")?.jsonPrimitive?.int ?: 0

    private fun historial(json: JsonObject): List<MensajeSalaDto> =
        json["historial"]?.let { runCatching { ApiFactory.json.decodeFromJsonElement(ListSerializer(MensajeSalaDto.serializer()), it) }.getOrNull() }.orEmpty()
}
