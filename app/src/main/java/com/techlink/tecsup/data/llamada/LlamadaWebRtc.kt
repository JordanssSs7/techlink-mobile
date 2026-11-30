package com.techlink.tecsup.data.llamada

import android.content.Context
import android.content.Intent
import android.media.projection.MediaProjection
import android.media.AudioManager
import com.techlink.tecsup.data.remote.ServidorIceDto
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import org.webrtc.AudioSource
import org.webrtc.AudioTrack
import org.webrtc.Camera2Enumerator
import org.webrtc.CameraVideoCapturer
import org.webrtc.DefaultVideoDecoderFactory
import org.webrtc.EglBase
import org.webrtc.IceCandidate
import org.webrtc.MediaConstraints
import org.webrtc.MediaStream
import org.webrtc.PeerConnection
import org.webrtc.PeerConnectionFactory
import org.webrtc.RtpReceiver
import org.webrtc.RtpSender
import org.webrtc.ScreenCapturerAndroid
import org.webrtc.SdpObserver
import org.webrtc.SessionDescription
import org.webrtc.SurfaceTextureHelper
import org.webrtc.VideoSource
import org.webrtc.VideoTrack
import java.util.concurrent.ConcurrentHashMap
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

/** Lo que la pantalla necesita saber de la videollamada. */
data class EstadoLlamada(
    val activa: Boolean = false, // ya se encendieron la cámara y el micrófono
    val camara: Boolean = false,
    val microfono: Boolean = false,
    val local: VideoTrack? = null,
    val remotos: Map<Int, VideoTrack> = emptyMap(),
    val participantes: Map<Int, String> = emptyMap(), // id -> nombre, de quienes están en la sala
    val pantallaRemota: VideoTrack? = null, // la pantalla que otra persona está compartiendo
    val quienComparte: Int? = null,
    val compartiendo: Boolean = false, // yo estoy compartiendo mi pantalla
)

// Videollamada nativa (WebRTC) para la sala de una sesión. Usa las mismas señales que la web (oferta, respuesta y candidatos
// ICE por la conexión de la sala), así que una persona en el celular y otra en la web se ven y se oyen entre sí.
// Cada pareja de personas negocia su conexión con el patrón "perfect negotiation": si las dos ofrecen a la vez, cede la de id mayor.
class LlamadaWebRtc(
    private val contexto: Context,
    private val miId: Int,
    private val ice: List<ServidorIceDto>,
    private val enviarSenal: (para: Int, datos: JsonObject) -> Boolean,
    private val avisarEstado: (camara: Boolean, microfono: Boolean, pantalla: Boolean, pantallaStream: String?) -> Unit,
    private val alCambiar: (EstadoLlamada) -> Unit,
) {
    private class Par(val id: Int, val cede: Boolean) {
        lateinit var pc: PeerConnection
        @Volatile var haciendoOferta = false
        @Volatile var ignorarOferta = false
        @Volatile var remotoListo = false
        val candidatosEnEspera = mutableListOf<IceCandidate>()
        @Volatile var emisorPantalla: RtpSender? = null
    }

    private val alcance = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val egl: EglBase = EglBase.create()
    val contextoEgl: EglBase.Context get() = egl.eglBaseContext
    private val fabrica: PeerConnectionFactory
    private val pares = ConcurrentHashMap<Int, Par>()
    private val audioManager = contexto.getSystemService(Context.AUDIO_SERVICE) as AudioManager

    private var fuenteVideo: VideoSource? = null
    private var capturador: CameraVideoCapturer? = null
    private var ayudanteTextura: SurfaceTextureHelper? = null
    private var fuenteAudio: AudioSource? = null
    private var estado = EstadoLlamada()

    // Pantalla compartida: la mía (captura de Android) y las de los demás. Igual que en la web, la pantalla viaja como una pista
    // de video aparte, en su propio flujo, y el estado de cada persona dice cuál flujo es la pantalla.
    private var capturadorPantalla: ScreenCapturerAndroid? = null
    private var fuentePantalla: VideoSource? = null
    private var ayudantePantalla: SurfaceTextureHelper? = null
    private var pistaPantalla: VideoTrack? = null
    // Cada vez que se comparte se usa un flujo con nombre nuevo, igual que la web: si se repitiera el nombre, quien recibe reutilizaría
    // el flujo anterior (ya vacío) y la pantalla se vería congelada en la segunda vez.
    private var idFlujoPantalla = ""
    private var camaraPausadaPorPantalla = false // la cámara se pausa mientras se comparte la pantalla (un solo video a la vez)
    private val pistasRemotas = ConcurrentHashMap<Int, MutableMap<String, VideoTrack>>() // persona -> flujo -> video
    private val pantallasRemotas = ConcurrentHashMap<Int, String>() // persona -> flujo que es su pantalla ahora
    private val flujosDePantalla = java.util.Collections.newSetFromMap(ConcurrentHashMap<String, Boolean>()) // todos los que fueron pantalla

    private fun avisar() = avisarEstado(estado.camara, estado.microfono, estado.compartiendo, if (estado.compartiendo) idFlujoPantalla else null)

    init {
        PeerConnectionFactory.initialize(PeerConnectionFactory.InitializationOptions.builder(contexto.applicationContext).createInitializationOptions())
        fabrica = PeerConnectionFactory.builder()
            // Codificación por software: la del chip del celular se congela o sale en negro cuando se envían la cámara y la pantalla a la vez.
            .setVideoEncoderFactory(org.webrtc.SoftwareVideoEncoderFactory())
            .setVideoDecoderFactory(DefaultVideoDecoderFactory(egl.eglBaseContext))
            .createPeerConnectionFactory()
    }

    private fun publicar(nuevo: EstadoLlamada) {
        estado = nuevo
        alCambiar(nuevo)
    }

    // ---------- Quién está en la sala ----------

    /** Al entrar a la sala: se prepara la conexión con cada persona que ya estaba. */
    fun alConocer(participantes: Map<Int, String>) {
        participantes.keys.forEach { if (it != miId) parDe(it) }
        publicar(estado.copy(participantes = participantes.filterKeys { it != miId }))
    }

    fun alEntrar(id: Int, nombre: String) {
        if (id == miId) return
        parDe(id)
        publicar(estado.copy(participantes = estado.participantes + (id to nombre)))
    }

    fun alSalir(id: Int) {
        pares.remove(id)?.pc?.close()
        pistasRemotas.remove(id)
        pantallasRemotas.remove(id)
        publicar(estado.copy(participantes = estado.participantes - id))
        recalcular()
    }

    // ---------- Cámara y micrófono propios ----------

    /** Enciende la cámara y el micrófono y los envía a todas las personas de la sala. Requiere los permisos ya concedidos. */
    fun encender() {
        if (estado.activa) return
        audioManager.mode = AudioManager.MODE_IN_COMMUNICATION
        audioManager.isSpeakerphoneOn = true

        val audio = fabrica.createAudioSource(MediaConstraints())
        fuenteAudio = audio
        val pistaAudio = fabrica.createAudioTrack("audio-local", audio).apply { setEnabled(true) }

        var pistaVideo: VideoTrack? = null
        val enumerador = Camera2Enumerator(contexto)
        val nombreCamara = enumerador.deviceNames.firstOrNull { enumerador.isFrontFacing(it) } ?: enumerador.deviceNames.firstOrNull()
        if (nombreCamara != null) {
            val fuente = fabrica.createVideoSource(false)
            fuenteVideo = fuente
            val ayudante = SurfaceTextureHelper.create("captura-camara", egl.eglBaseContext)
            ayudanteTextura = ayudante
            val camara = enumerador.createCapturer(nombreCamara, null)
            camara.initialize(ayudante, contexto.applicationContext, fuente.capturerObserver)
            camara.startCapture(640, 480, 20)
            capturador = camara
            pistaVideo = fabrica.createVideoTrack("video-local", fuente).apply { setEnabled(true) }
        }

        // Las pistas se agregan a cada conexión; eso dispara la negociación con cada persona.
        pares.values.forEach { par ->
            par.pc.addTrack(pistaAudio, listOf("flujo-local"))
            if (pistaVideo != null) par.pc.addTrack(pistaVideo, listOf("flujo-local"))
        }
        pistasLocales = pistaAudio to pistaVideo
        publicar(estado.copy(activa = true, camara = pistaVideo != null, microfono = true, local = pistaVideo))
        avisar()
    }

    private var pistasLocales: Pair<AudioTrack, VideoTrack?>? = null

    fun alternarMicrofono() {
        val (audio, _) = pistasLocales ?: return
        val nuevo = !estado.microfono
        audio.setEnabled(nuevo)
        publicar(estado.copy(microfono = nuevo))
        avisar()
    }

    fun alternarCamara() {
        val (_, video) = pistasLocales ?: return
        if (video == null || estado.compartiendo) return // mientras se comparte la pantalla, la cámara queda en pausa
        val nuevo = !estado.camara
        video.setEnabled(nuevo)
        publicar(estado.copy(camara = nuevo))
        avisar()
    }

    fun voltearCamara() {
        capturador?.switchCamera(null)
    }

    // ---------- Pantalla compartida ----------

    /** Llega el estado de otra persona (cámara, micrófono y si comparte pantalla, con el flujo que la lleva). */
    fun alCambiarEstadoRemoto(id: Int, pantalla: Boolean, flujoPantalla: String?) {
        if (id == miId) return
        if (pantalla && !flujoPantalla.isNullOrBlank()) {
            pantallasRemotas[id] = flujoPantalla
            flujosDePantalla.add(flujoPantalla)
        } else {
            pantallasRemotas.remove(id)
        }
        recalcular()
    }

    // Reparte los videos que llegan: la pantalla compartida por un lado y las cámaras por otro.
    private fun recalcular() {
        val camaras = mutableMapOf<Int, VideoTrack>()
        var pantalla: Pair<Int, VideoTrack>? = null
        pistasRemotas.forEach { (id, flujos) ->
            val actual = pantallasRemotas[id]
            flujos.forEach { (flujo, pista) ->
                when {
                    flujo == actual -> pantalla = id to pista
                    flujo in flujosDePantalla -> Unit // una pantalla que ya dejó de compartirse
                    else -> camaras[id] = pista
                }
            }
        }
        publicar(estado.copy(remotos = camaras, pantallaRemota = pantalla?.second, quienComparte = pantalla?.first))
    }

    /** Empieza a compartir mi pantalla con todas las personas de la sala. [permiso] es el resultado del aviso de captura de Android. */
    fun compartirPantalla(permiso: Intent, ancho: Int, alto: Int) {
        if (estado.compartiendo) return
        idFlujoPantalla = "pantalla-" + System.currentTimeMillis()
        val fuente = fabrica.createVideoSource(true)
        val ayudante = SurfaceTextureHelper.create("captura-pantalla", egl.eglBaseContext)
        val capturador = ScreenCapturerAndroid(permiso, object : MediaProjection.Callback() {
            // El sistema (o el botón de la notificación) detuvo la captura.
            override fun onStop() { alcance.launch { dejarDeCompartir() } }
        })
        capturador.initialize(ayudante, contexto.applicationContext, fuente.capturerObserver)
        capturador.startCapture(ancho, alto, 10)
        val pista = fabrica.createVideoTrack("pantalla-" + System.currentTimeMillis(), fuente).apply { setEnabled(true) }
        capturadorPantalla = capturador
        fuentePantalla = fuente
        ayudantePantalla = ayudante
        pistaPantalla = pista
        pares.values.forEach { par -> par.emisorPantalla = par.pc.addTrack(pista, listOf(idFlujoPantalla)) }
        // Enviar cámara y pantalla a la vez satura al celular (la pantalla se congela): mientras se comparte, solo sale la pantalla.
        if (estado.camara) {
            camaraPausadaPorPantalla = true
            pistasLocales?.second?.setEnabled(false)
            runCatching { this.capturador?.stopCapture() }
            publicar(estado.copy(compartiendo = true, camara = false))
        } else {
            publicar(estado.copy(compartiendo = true))
        }
        avisar()
    }

    fun dejarDeCompartir() {
        if (pistaPantalla == null) return
        pares.values.forEach { par ->
            par.emisorPantalla?.let { runCatching { par.pc.removeTrack(it) } }
            par.emisorPantalla = null
        }
        runCatching { capturadorPantalla?.stopCapture() }
        capturadorPantalla?.dispose()
        fuentePantalla?.dispose()
        ayudantePantalla?.dispose()
        capturadorPantalla = null; fuentePantalla = null; ayudantePantalla = null; pistaPantalla = null
        if (camaraPausadaPorPantalla) {
            // Al terminar de compartir, la cámara vuelve sola.
            camaraPausadaPorPantalla = false
            runCatching { this.capturador?.startCapture(640, 480, 20) }
            pistasLocales?.second?.setEnabled(true)
            publicar(estado.copy(compartiendo = false, camara = true))
        } else {
            publicar(estado.copy(compartiendo = false))
        }
        avisar()
    }

    // ---------- Señales que llegan por la sala ----------

    fun alRecibirSenal(de: Int, datos: JsonObject) {
        if (de == miId) return
        alcance.launch { runCatching { procesar(de, datos) } }
    }

    private suspend fun procesar(de: Int, datos: JsonObject) {
        val par = parDe(de)
        val descripcion = datos["description"]?.takeIf { it !is kotlinx.serialization.json.JsonNull }?.jsonObject
        if (descripcion != null) {
            val tipo = descripcion["type"]?.jsonPrimitive?.content ?: return
            val sdp = descripcion["sdp"]?.jsonPrimitive?.content ?: return
            val colision = tipo == "offer" && (par.haciendoOferta || par.pc.signalingState() != PeerConnection.SignalingState.STABLE)
            par.ignorarOferta = !par.cede && colision
            if (par.ignorarOferta) return
            par.pc.fijarRemota(SessionDescription(if (tipo == "offer") SessionDescription.Type.OFFER else SessionDescription.Type.ANSWER, sdp))
            par.remotoListo = true
            synchronized(par.candidatosEnEspera) { par.candidatosEnEspera.forEach { par.pc.addIceCandidate(it) }; par.candidatosEnEspera.clear() }
            if (tipo == "offer") {
                val respuesta = par.pc.crearRespuesta()
                par.pc.fijarLocal(respuesta)
                enviarSenal(de, descripcionJson(respuesta))
            }
            return
        }
        val c = datos["candidate"]?.takeIf { it !is kotlinx.serialization.json.JsonNull }?.jsonObject ?: return
        val texto = c["candidate"]?.jsonPrimitive?.content?.takeIf { it.isNotBlank() } ?: return
        val candidato = IceCandidate(c["sdpMid"]?.jsonPrimitive?.content, c["sdpMLineIndex"]?.jsonPrimitive?.intOrNull ?: 0, texto)
        if (par.remotoListo) par.pc.addIceCandidate(candidato) else synchronized(par.candidatosEnEspera) { par.candidatosEnEspera.add(candidato) }
    }

    // ---------- Conexión con cada persona ----------

    private fun parDe(id: Int): Par = pares.getOrPut(id) {
        val par = Par(id, cede = miId > id)
        val servidores = ice.map { s ->
            PeerConnection.IceServer.builder(s.urls).apply {
                s.username?.let { setUsername(it) }
                s.credential?.let { setPassword(it) }
            }.createIceServer()
        }
        val config = PeerConnection.RTCConfiguration(servidores).apply { sdpSemantics = PeerConnection.SdpSemantics.UNIFIED_PLAN }
        par.pc = fabrica.createPeerConnection(config, observador(par)) ?: error("No se pudo crear la conexión")
        // Si ya tengo cámara y micrófono encendidos, se los envío a quien acaba de llegar.
        pistasLocales?.let { (audio, video) ->
            par.pc.addTrack(audio, listOf("flujo-local"))
            video?.let { par.pc.addTrack(it, listOf("flujo-local")) }
        }
        pistaPantalla?.let { par.emisorPantalla = par.pc.addTrack(it, listOf(idFlujoPantalla)) }
        par
    }

    private fun observador(par: Par) = object : PeerConnection.Observer {
        override fun onIceCandidate(c: IceCandidate) {
            enviarSenal(par.id, buildJsonObject {
                put("candidate", buildJsonObject {
                    put("candidate", c.sdp)
                    put("sdpMid", c.sdpMid ?: "")
                    put("sdpMLineIndex", c.sdpMLineIndex)
                })
            })
        }

        override fun onRenegotiationNeeded() {
            alcance.launch {
                try {
                    par.haciendoOferta = true
                    val oferta = par.pc.crearOferta()
                    par.pc.fijarLocal(oferta)
                    enviarSenal(par.id, descripcionJson(oferta))
                } catch (e: Exception) {
                    // Se vuelve a intentar con el siguiente cambio.
                } finally {
                    par.haciendoOferta = false
                }
            }
        }

        override fun onAddTrack(receptor: RtpReceiver, flujos: Array<out MediaStream>) {
            val pista = receptor.track()
            if (pista is VideoTrack) {
                val flujo = flujos.firstOrNull()?.id ?: pista.id()
                pistasRemotas.getOrPut(par.id) { ConcurrentHashMap() }[flujo] = pista
                recalcular()
            }
        }

        override fun onConnectionChange(nuevo: PeerConnection.PeerConnectionState) {
            if (nuevo == PeerConnection.PeerConnectionState.FAILED) par.pc.restartIce()
        }

        override fun onSignalingChange(s: PeerConnection.SignalingState) {}
        override fun onIceConnectionChange(s: PeerConnection.IceConnectionState) {}
        override fun onIceConnectionReceivingChange(b: Boolean) {}
        override fun onIceGatheringChange(s: PeerConnection.IceGatheringState) {}
        override fun onIceCandidatesRemoved(c: Array<out IceCandidate>) {}
        override fun onAddStream(f: MediaStream) {}
        override fun onRemoveStream(f: MediaStream) {}
        override fun onDataChannel(c: org.webrtc.DataChannel) {}
    }

    private fun descripcionJson(d: SessionDescription): JsonObject = buildJsonObject {
        put("description", buildJsonObject {
            put("type", if (d.type == SessionDescription.Type.OFFER) "offer" else "answer")
            put("sdp", d.description)
        })
    }

    // ---------- Pequeños adaptadores para usar las llamadas de WebRTC con corrutinas ----------

    private open class ObservadorSdp : SdpObserver {
        override fun onCreateSuccess(d: SessionDescription) {}
        override fun onSetSuccess() {}
        override fun onCreateFailure(e: String?) {}
        override fun onSetFailure(e: String?) {}
    }

    private suspend fun PeerConnection.crearOferta(): SessionDescription = suspendCancellableCoroutine { c ->
        createOffer(object : ObservadorSdp() {
            override fun onCreateSuccess(d: SessionDescription) = c.resume(d)
            override fun onCreateFailure(e: String?) = c.resumeWithException(IllegalStateException(e ?: "oferta"))
        }, MediaConstraints())
    }

    private suspend fun PeerConnection.crearRespuesta(): SessionDescription = suspendCancellableCoroutine { c ->
        createAnswer(object : ObservadorSdp() {
            override fun onCreateSuccess(d: SessionDescription) = c.resume(d)
            override fun onCreateFailure(e: String?) = c.resumeWithException(IllegalStateException(e ?: "respuesta"))
        }, MediaConstraints())
    }

    private suspend fun PeerConnection.fijarLocal(d: SessionDescription) = suspendCancellableCoroutine<Unit> { c ->
        setLocalDescription(object : ObservadorSdp() {
            override fun onSetSuccess() = c.resume(Unit)
            override fun onSetFailure(e: String?) = c.resumeWithException(IllegalStateException(e ?: "local"))
        }, d)
    }

    private suspend fun PeerConnection.fijarRemota(d: SessionDescription) = suspendCancellableCoroutine<Unit> { c ->
        setRemoteDescription(object : ObservadorSdp() {
            override fun onSetSuccess() = c.resume(Unit)
            override fun onSetFailure(e: String?) = c.resumeWithException(IllegalStateException(e ?: "remota"))
        }, d)
    }

    // ---------- Salir ----------

    fun cerrar() {
        dejarDeCompartir()
        alcance.cancel()
        pares.values.forEach { runCatching { it.pc.close() } }
        pares.clear()
        runCatching { capturador?.stopCapture() }
        capturador?.dispose()
        fuenteVideo?.dispose()
        ayudanteTextura?.dispose()
        fuenteAudio?.dispose()
        audioManager.mode = AudioManager.MODE_NORMAL
        audioManager.isSpeakerphoneOn = false
        fabrica.dispose()
        egl.release()
    }

}
