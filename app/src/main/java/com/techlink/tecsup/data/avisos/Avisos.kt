package com.techlink.tecsup.data.avisos

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.techlink.tecsup.BuildConfig
import com.techlink.tecsup.MainActivity
import com.techlink.tecsup.R
import com.techlink.tecsup.TechLinkApp
import com.techlink.tecsup.data.local.SesionStore
import com.techlink.tecsup.data.remote.NotificacionDto
import com.techlink.tecsup.data.remote.TechLinkApi
import com.techlink.tecsup.data.repository.llamar
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import okhttp3.WebSocket
import okhttp3.WebSocketListener
import java.util.concurrent.TimeUnit

private const val CANAL = "avisos"

/** Dónde abre la app al tocar el aviso. */
const val EXTRA_DESTINO = "destino"

// HU-39: avisos del sistema. Muestra como notificación del teléfono los avisos nuevos de TechLink (sesión confirmada,
// reprogramada, cancelada, recordatorio 1 hora antes). Tocar el aviso abre "Mis sesiones".
object Avisos {
    fun puedeAvisar(contexto: Context): Boolean =
        Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(contexto, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

    private fun crearCanal(contexto: Context) {
        val gestor = contexto.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        if (gestor.getNotificationChannel(CANAL) == null) {
            gestor.createNotificationChannel(NotificationChannel(CANAL, "Avisos de TechLink", NotificationManager.IMPORTANCE_HIGH).apply {
                description = "Confirmaciones, cambios y recordatorios de tus sesiones"
            })
        }
    }

    @SuppressLint("MissingPermission") // se comprueba en puedeAvisar()
    fun mostrar(contexto: Context, aviso: NotificacionDto) {
        if (!puedeAvisar(contexto)) return
        crearCanal(contexto)
        val destino = if (aviso.tipo == "SESION" || aviso.tipo == "RECORDATORIO") "sesiones" else "inicio"
        val abrir = PendingIntent.getActivity(
            contexto, aviso.id,
            Intent(contexto, MainActivity::class.java).putExtra(EXTRA_DESTINO, destino).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )
        val notificacion = NotificationCompat.Builder(contexto, CANAL)
            .setSmallIcon(R.drawable.logo_techlink)
            .setContentTitle(aviso.titulo.ifBlank { "TechLink" })
            .setContentText(aviso.mensaje)
            .setStyle(NotificationCompat.BigTextStyle().bigText(aviso.mensaje))
            .setContentIntent(abrir)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .build()
        NotificationManagerCompat.from(contexto).notify(aviso.id, notificacion)
    }
}

// Pregunta al servidor por avisos nuevos y los muestra. La primera vez solo toma nota de los que ya existen.
class AvisosRepository(private val api: TechLinkApi, private val almacen: SesionStore, private val contexto: Context) {
    suspend fun revisar() {
        val respuesta = runCatching { llamar { api.notificaciones() } }.getOrNull() ?: return
        val ultimo = almacen.ultimoAviso()
        val maximo = respuesta.notificaciones.maxOfOrNull { it.id } ?: (ultimo ?: 0)
        if (ultimo == null) {
            almacen.guardarUltimoAviso(maximo)
            return
        }
        respuesta.notificaciones.filter { it.id > ultimo && !it.leida }.sortedBy { it.id }.forEach { Avisos.mostrar(contexto, it) }
        if (maximo > ultimo) almacen.guardarUltimoAviso(maximo)
    }
}

// Con la app abierta, el servidor avisa al instante (conexión en tiempo real /ws/eventos) y se revisan los avisos al momento.
class EventosEnVivo(
    private val cliente: OkHttpClient,
    private val api: TechLinkApi,
    private val alcance: CoroutineScope,
    private val alAvisar: suspend () -> Unit,
) {
    private var tarea: Job? = null

    // Cada aviso del servidor hace latir las pantallas al instante (además del pulso periódico).
    val avisosEnVivo = kotlinx.coroutines.flow.MutableSharedFlow<Unit>(extraBufferCapacity = 4)

    // Alguien cambió o quitó su foto (llega el id de esa persona): el servidor ya lo difunde a todos, igual que a la web.
    val fotosEnVivo = kotlinx.coroutines.flow.MutableSharedFlow<Int>(extraBufferCapacity = 8)

    // Alguien guardó algo (en la web o en otra app): el servidor avisa a todos los conectados {"t":"cambio","r":"foro"} para que las pantallas se pongan al día.
    val cambiosEnVivo = kotlinx.coroutines.flow.MutableSharedFlow<Unit>(extraBufferCapacity = 16)

    // Quién tiene la aplicación abierta ahora mismo (se actualiza en vivo): sirve para el punto verde "activo".
    private val _enLinea = MutableStateFlow<Set<Int>>(emptySet())
    val enLinea: StateFlow<Set<Int>> = _enLinea.asStateFlow()

    fun iniciar() {
        if (tarea?.isActive == true) return
        tarea = alcance.launch {
            val socket = cliente.newBuilder().readTimeout(0, TimeUnit.SECONDS).pingInterval(25, TimeUnit.SECONDS).build()
            while (isActive) {
                try {
                    val ticket = llamar { api.ticketEventos() }.ticket
                    val cierre = CompletableDeferred<Unit>()
                    val url = BuildConfig.API_URL.trimEnd('/').replaceFirst("http", "ws") + "/ws/eventos?ticket=$ticket"
                    val ws = socket.newWebSocket(Request.Builder().url(url).build(), object : WebSocketListener() {
                        override fun onMessage(webSocket: WebSocket, text: String) {
                            val json = runCatching { Json.parseToJsonElement(text).jsonObject }.getOrNull() ?: return
                            when (json["t"]?.jsonPrimitive?.content) {
                                "notificacion" -> alcance.launch { alAvisar(); avisosEnVivo.tryEmit(Unit) }
                                "cambio" -> cambiosEnVivo.tryEmit(Unit)
                                "foto" -> json["id"]?.jsonPrimitive?.intOrNull?.let { fotosEnVivo.tryEmit(it) }
                                "presencia-inicial" -> _enLinea.value = json["enLinea"]?.jsonArray?.mapNotNull { it.jsonPrimitive.intOrNull }?.toSet().orEmpty()
                                "presencia" -> {
                                    val id = json["id"]?.jsonPrimitive?.intOrNull ?: return
                                    val conectado = json["enLinea"]?.jsonPrimitive?.booleanOrNull ?: false
                                    _enLinea.update { if (conectado) it + id else it - id }
                                }
                            }
                        }
                        override fun onClosed(webSocket: WebSocket, code: Int, reason: String) { cierre.complete(Unit) }
                        override fun onFailure(webSocket: WebSocket, t: Throwable, response: Response?) { cierre.complete(Unit) }
                    })
                    try { cierre.await() } finally { ws.cancel(); _enLinea.value = emptySet() }
                } catch (e: Exception) {
                    if (e is kotlinx.coroutines.CancellationException) throw e
                }
                delay(5000) // reintenta sola si se cae la conexión
            }
        }
    }

    fun detener() { tarea?.cancel(); tarea = null }
}

// Cada 15 minutos (el mínimo que permite Android) revisa los avisos aunque la app esté cerrada.
class AvisosWorker(contexto: Context, parametros: WorkerParameters) : CoroutineWorker(contexto, parametros) {
    override suspend fun doWork(): Result {
        val contenedor = (applicationContext as TechLinkApp).contenedor
        if (!contenedor.asegurarSesion()) return Result.success()
        contenedor.avisos.revisar()
        return Result.success()
    }
}
