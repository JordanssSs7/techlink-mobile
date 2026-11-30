package com.techlink.tecsup.data.repository

import com.techlink.tecsup.BuildConfig
import com.techlink.tecsup.data.remote.ApiFactory
import com.techlink.tecsup.data.remote.MensajeSalaDto
import com.techlink.tecsup.data.remote.ServidorIceDto
import com.techlink.tecsup.data.remote.TechLinkApi
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import java.util.concurrent.TimeUnit

/** Una persona que está en la sala. */
data class ParticipanteSala(val id: Int, val nombre: String, val rol: String, val pantalla: Boolean = false, val pantallaStream: String? = null)

/** Lo que llega de la sala de la sesión: chat y señales de la videollamada. */
sealed interface EventoChat {
    data class Bienvenida(val miId: Int, val historial: List<MensajeSalaDto>, val participantes: List<ParticipanteSala>, val ice: List<ServidorIceDto>) : EventoChat
    data class Mensaje(val mensaje: MensajeSalaDto) : EventoChat
    data class Entra(val participante: ParticipanteSala) : EventoChat
    data class Sale(val id: Int) : EventoChat
    data class Senal(val de: Int, val datos: JsonObject) : EventoChat
    /** Otra persona cambió su estado: si comparte pantalla, en cuál flujo viaja. */
    data class Estado(val id: Int, val pantalla: Boolean, val pantallaStream: String?) : EventoChat
    data class Error(val texto: String) : EventoChat
    data object Cerrado : EventoChat
}

/** La conexión abierta a la sala: sirve para chatear, enviar señales de la videollamada y cerrar. */
class SalaChat internal constructor(private val socket: WebSocket) {
    @Volatile private var cerrando = false
    val estaCerrando get() = cerrando

    fun enviarTexto(texto: String): Boolean =
        socket.send(buildJsonObject { put("t", "chat"); put("contenido", texto) }.toString())

    fun enviarCodigo(lenguaje: String, codigo: String): Boolean =
        socket.send(buildJsonObject { put("t", "codigo"); put("lenguaje", lenguaje); put("contenido", codigo) }.toString())

    /** Una señal de la videollamada para una persona de la sala (el servidor solo la reenvía). */
    fun enviarSenal(para: Int, datos: JsonObject): Boolean =
        socket.send(buildJsonObject { put("t", "senal"); put("para", para); put("datos", datos) }.toString())

    /** Avisa a los demás si tengo la cámara y el micrófono encendidos. */
    fun enviarEstado(camara: Boolean, microfono: Boolean, pantalla: Boolean, pantallaStream: String?): Boolean =
        socket.send(buildJsonObject {
            put("t", "estado"); put("camara", camara); put("microfono", microfono)
            put("pantalla", pantalla); put("pantallaStream", pantallaStream ?: "")
        }.toString())

    fun cerrar() {
        cerrando = true
        socket.close(1000, "salida")
    }
}

// HU-37: sala de la sesión en tiempo real (mismo servidor y mismo historial que la sala de la web). Se entra con un ticket
// de un solo uso, que solo se entrega dentro del horario de la sesión. Por la misma conexión viajan el chat y las señales
// de la videollamada.
class ChatRepository(private val api: TechLinkApi, cliente: OkHttpClient) {
    // Una conexión que se queda abierta: sin límite de espera de lectura, con latidos para que no se corte.
    private val clienteSocket = cliente.newBuilder().readTimeout(0, TimeUnit.SECONDS).pingInterval(25, TimeUnit.SECONDS).build()

    suspend fun conectar(idSesion: Int, alEvento: (EventoChat) -> Unit): SalaChat {
        val entrada = llamar { api.ticketSala("sesion", idSesion) }
        val url = BuildConfig.API_URL.trimEnd('/').replaceFirst("http", "ws") + "/ws/sala?ticket=${entrada.ticket}"
        lateinit var sala: SalaChat
        val socket = clienteSocket.newWebSocket(Request.Builder().url(url).build(), object : WebSocketListener() {
            override fun onMessage(webSocket: WebSocket, text: String) {
                val json = runCatching { ApiFactory.json.parseToJsonElement(text).jsonObject }.getOrNull() ?: return
                when (json["t"]?.jsonPrimitive?.content) {
                    "bienvenida" -> alEvento(EventoChat.Bienvenida(miId(json), historial(json), participantes(json["participantes"]), entrada.ice))
                    "mensaje" -> json["mensaje"]?.let {
                        runCatching { ApiFactory.json.decodeFromJsonElement(MensajeSalaDto.serializer(), it) }.getOrNull()?.let { m -> alEvento(EventoChat.Mensaje(m)) }
                    }
                    "entra" -> participante(json["participante"])?.let { alEvento(EventoChat.Entra(it)) }
                    "sale" -> json["id"]?.jsonPrimitive?.int?.let { alEvento(EventoChat.Sale(it)) }
                    "senal" -> {
                        val de = json["de"]?.jsonPrimitive?.int
                        val datos = json["datos"] as? JsonObject
                        if (de != null && datos != null) alEvento(EventoChat.Senal(de, datos))
                    }
                    "estado" -> {
                        val id = json["id"]?.jsonPrimitive?.int
                        val e = json["estado"] as? JsonObject
                        if (id != null && e != null) {
                            alEvento(EventoChat.Estado(id, e["pantalla"]?.jsonPrimitive?.content == "true", e["pantallaStream"]?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() }))
                        }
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

    private fun participante(e: kotlinx.serialization.json.JsonElement?): ParticipanteSala? {
        val o = e as? JsonObject ?: return null
        val id = o["id"]?.jsonPrimitive?.int ?: return null
        val estado = o["estado"] as? JsonObject
        return ParticipanteSala(
            id, o["nombre"]?.jsonPrimitive?.content ?: "", o["rol"]?.jsonPrimitive?.content ?: "",
            pantalla = estado?.get("pantalla")?.jsonPrimitive?.content == "true",
            pantallaStream = estado?.get("pantallaStream")?.jsonPrimitive?.contentOrNull?.takeIf { it.isNotBlank() },
        )
    }

    private fun participantes(e: kotlinx.serialization.json.JsonElement?): List<ParticipanteSala> =
        runCatching { e?.jsonArray?.mapNotNull { participante(it) } }.getOrNull().orEmpty()
}
