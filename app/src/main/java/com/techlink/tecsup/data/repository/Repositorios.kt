package com.techlink.tecsup.data.repository

import com.techlink.tecsup.BuildConfig
import com.techlink.tecsup.data.local.CacheLocal
import com.techlink.tecsup.data.remote.AgendarRequest
import com.techlink.tecsup.data.remote.ApiFactory
import com.techlink.tecsup.data.remote.MetaActualizadaDto
import com.techlink.tecsup.data.remote.MetaDto
import com.techlink.tecsup.data.remote.MetasDto
import com.techlink.tecsup.data.remote.SesionHistorialDto
import kotlinx.serialization.builtins.ListSerializer
import com.techlink.tecsup.data.remote.CalificarRequest
import com.techlink.tecsup.data.remote.MarcarMetaRequest
import com.techlink.tecsup.data.remote.NuevaConsultaRequest
import com.techlink.tecsup.data.remote.NuevaRespuestaRequest
import com.techlink.tecsup.data.remote.PerfilRequest
import com.techlink.tecsup.data.remote.ChatAgenteRequest
import com.techlink.tecsup.data.remote.MensajeAgenteDto
import com.techlink.tecsup.data.remote.ReprogramarRequest
import com.techlink.tecsup.data.remote.TechLinkApi
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.File
import java.io.IOException

// HU-32: ver y editar el perfil, cambiar o quitar la foto.
class PerfilRepository(private val api: TechLinkApi) {
    suspend fun obtener() = llamar { api.perfil() }
    suspend fun guardar(datos: PerfilRequest) = llamar { api.guardarPerfil(datos) }
    suspend fun quitarFoto() = llamar { api.quitarFoto() }
    suspend fun subirFoto(bytes: ByteArray, tipo: String) = llamar {
        val cuerpo = bytes.toRequestBody(tipo.toMediaType())
        api.subirFoto(MultipartBody.Part.createFormData("foto", "foto", cuerpo))
    }
}

// HU-33 y HU-34: buscar mentores, recomendaciones de la IA y perfil público.
class MentoresRepository(private val api: TechLinkApi) {
    suspend fun cursos() = llamar { api.cursos() }
    suspend fun buscar(cursoId: Int?, calificacionMinima: Double?) =
        llamar { api.buscarMentores(cursoId = cursoId, calificacionMinima = calificacionMinima) }
    suspend fun chatear(mensajes: List<MensajeAgenteDto>) = llamar { api.chatAgente(ChatAgenteRequest(mensajes)) }
    suspend fun perfil(idMentor: Int) = llamar { api.perfilDeMentor(idMentor) }
}

// HU-35, HU-36 y HU-38: agendar, reprogramar, cancelar y calificar sesiones.
class SesionesRepository(private val api: TechLinkApi, private val cache: CacheLocal) {
    suspend fun disponibilidades(idMentor: Int) = llamar { api.disponibilidades(idMentor) }
    suspend fun agendar(datos: AgendarRequest) = llamar { api.agendar(datos) }
    suspend fun reprogramar(id: Int, datos: ReprogramarRequest) = llamar { api.reprogramar(id, datos) }
    suspend fun cancelar(id: Int) = llamar { api.cancelar(id) }

    // HU-42: sin internet se muestra la última lista guardada en el celular.
    suspend fun historial(estado: String?): Cacheado<List<SesionHistorialDto>> {
        val clave = "historial:${estado ?: "todas"}"
        val serializador = ListSerializer(SesionHistorialDto.serializer())
        return try {
            val datos = llamar { api.historial(estado) }
            cache.guardar(clave, ApiFactory.json.encodeToString(serializador, datos))
            Cacheado(datos, false)
        } catch (e: SinConexion) {
            val json = cache.leer(clave) ?: throw e
            Cacheado(ApiFactory.json.decodeFromString(serializador, json), true)
        }
    }
    suspend fun calificar(id: Int, estrellas: Int, comentario: String?) =
        llamar { api.calificar(id, CalificarRequest(estrellas, comentario?.takeIf { it.isNotBlank() })) }
    suspend fun pendientesDeCalificar() = llamar { api.pendientesDeCalificar() }
    suspend fun aceptar(id: Int) { llamar { api.aceptarSolicitud(id) } }
    suspend fun rechazar(id: Int) { llamar { api.rechazarSolicitud(id) } }
}

// HU-40: metas semanales y su progreso. HU-42: sin internet se ven las últimas metas guardadas y lo que se marque queda
// pendiente: se envía al servidor apenas vuelve la conexión.
class MetasRepository(private val api: TechLinkApi, private val cache: CacheLocal) {
    private val serializador = MetasDto.serializer()

    suspend fun obtener(): Cacheado<MetasDto> {
        sincronizar()
        return try {
            val datos = llamar { api.metas() }
            cache.guardar("metas", ApiFactory.json.encodeToString(serializador, datos))
            Cacheado(datos, false)
        } catch (e: SinConexion) {
            val json = cache.leer("metas") ?: throw e
            Cacheado(ApiFactory.json.decodeFromString(serializador, json), true)
        }
    }

    suspend fun marcar(id: Int, completada: Boolean): MetaActualizadaDto =
        try {
            llamar { api.marcarMeta(id, MarcarMetaRequest(completada)) }
        } catch (e: SinConexion) {
            // Sin internet: se anota el cambio, se refleja en lo guardado y se enviará después.
            val json = cache.leer("metas") ?: throw e
            cache.agregarPendiente("meta", "$id:$completada")
            val actual = ApiFactory.json.decodeFromString(serializador, json)
            fun cambiar(l: List<MetaDto>) = l.map { if (it.id == id) it.copy(completada = completada) else it }
            val metas = cambiar(actual.metas)
            val terminadas = metas.count { it.completada }
            val progreso = actual.semana.copy(
                total = metas.size,
                completadas = terminadas,
                porcentaje = if (metas.isEmpty()) 0 else terminadas * 100 / metas.size,
            )
            val nuevo = actual.copy(semana = progreso, metas = metas, atrasadas = cambiar(actual.atrasadas), proximas = cambiar(actual.proximas))
            cache.guardar("metas", ApiFactory.json.encodeToString(serializador, nuevo))
            val meta = (nuevo.metas + nuevo.atrasadas + nuevo.proximas).first { it.id == id }
            MetaActualizadaDto(meta, progreso)
        }

    /** Envía al servidor los cambios hechos sin internet. Se detiene si todavía no hay conexión. */
    suspend fun sincronizar() {
        for (c in cache.pendientes("meta")) {
            val (id, completada) = c.dato.split(":").let { it[0].toInt() to it[1].toBoolean() }
            try {
                llamar { api.marcarMeta(id, MarcarMetaRequest(completada)) }
                cache.quitarPendiente(c.id)
            } catch (e: SinConexion) {
                return
            } catch (e: MensajeError) {
                cache.quitarPendiente(c.id) // la meta ya no existe o no se puede cambiar: se descarta
            }
        }
    }
}

// HU-41: charlas virtuales recomendadas, mis inscripciones.
class CharlasRepository(private val api: TechLinkApi) {
    suspend fun recomendadas() = llamar { api.charlasRecomendadas() }
    suspend fun mias() = llamar { api.misCharlas() }
    suspend fun inscribirse(id: Int) = llamar { api.inscribirse(id) }
    suspend fun anular(id: Int) { llamar { api.anularInscripcion(id) } }
}

// HU-43: foro de consultas por curso.
class ForoRepository(private val api: TechLinkApi) {
    suspend fun consultas(cursoId: Int?, texto: String?) = llamar { api.consultas(cursoId, texto?.takeIf { it.isNotBlank() }) }
    suspend fun consulta(id: Int) = llamar { api.consulta(id) }
    suspend fun publicar(cursoId: Int, titulo: String, contenido: String) =
        llamar { api.publicarConsulta(NuevaConsultaRequest(cursoId, titulo.trim(), contenido.trim())) }
    suspend fun responder(id: Int, contenido: String, padreId: Int?) =
        llamar { api.responder(id, NuevaRespuestaRequest(contenido.trim(), padreId)) }
    suspend fun marcarUtil(id: Int, idRespuesta: Int) = llamar { api.marcarUtil(id, idRespuesta) }
}

// HU-44: recursos compartidos por el mentor. Los archivos se descargan con el mismo cliente que lleva el token.
class RecursosRepository(private val api: TechLinkApi, private val cliente: OkHttpClient, private val carpeta: File) {
    suspend fun lista(idSesion: Int) = llamar { api.recursos(idSesion) }

    /** Baja el archivo a la carpeta temporal de la app y devuelve el archivo listo para abrir. */
    suspend fun descargar(idRecurso: Int, nombre: String): File = withContext(Dispatchers.IO) {
        try {
            carpeta.mkdirs()
            val destino = File(carpeta, "$idRecurso-" + nombre.replace(Regex("[^A-Za-z0-9._-]"), "_"))
            val peticion = Request.Builder().url("${BuildConfig.API_URL.trimEnd('/')}/api/recursos/$idRecurso/archivo").build()
            cliente.newCall(peticion).execute().use { respuesta ->
                if (!respuesta.isSuccessful) throw MensajeError("No se pudo descargar el archivo (código ${respuesta.code}).")
                destino.outputStream().use { salida -> (respuesta.body ?: throw MensajeError("El archivo llegó vacío.")).byteStream().copyTo(salida) }
            }
            destino
        } catch (e: IOException) {
            throw MensajeError("No se pudo descargar el archivo. Revisa tu conexión.")
        }
    }
}
