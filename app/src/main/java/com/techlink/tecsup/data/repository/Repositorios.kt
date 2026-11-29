package com.techlink.tecsup.data.repository

import com.techlink.tecsup.BuildConfig
import com.techlink.tecsup.data.remote.AgendarRequest
import com.techlink.tecsup.data.remote.CalificarRequest
import com.techlink.tecsup.data.remote.MarcarMetaRequest
import com.techlink.tecsup.data.remote.NuevaConsultaRequest
import com.techlink.tecsup.data.remote.NuevaRespuestaRequest
import com.techlink.tecsup.data.remote.PerfilRequest
import com.techlink.tecsup.data.remote.RecomendacionRequest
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
    suspend fun recomendar(datos: RecomendacionRequest) = llamar { api.recomendar(datos) }
    suspend fun perfil(idMentor: Int) = llamar { api.perfilDeMentor(idMentor) }
}

// HU-35, HU-36 y HU-38: agendar, reprogramar, cancelar y calificar sesiones.
class SesionesRepository(private val api: TechLinkApi) {
    suspend fun disponibilidades(idMentor: Int) = llamar { api.disponibilidades(idMentor) }
    suspend fun agendar(datos: AgendarRequest) = llamar { api.agendar(datos) }
    suspend fun reprogramar(id: Int, datos: ReprogramarRequest) = llamar { api.reprogramar(id, datos) }
    suspend fun cancelar(id: Int) = llamar { api.cancelar(id) }
    suspend fun historial(estado: String?) = llamar { api.historial(estado) }
    suspend fun calificar(id: Int, estrellas: Int, comentario: String?) =
        llamar { api.calificar(id, CalificarRequest(estrellas, comentario?.takeIf { it.isNotBlank() })) }
    suspend fun pendientesDeCalificar() = llamar { api.pendientesDeCalificar() }
    suspend fun aceptar(id: Int) { llamar { api.aceptarSolicitud(id) } }
    suspend fun rechazar(id: Int) { llamar { api.rechazarSolicitud(id) } }
}

// HU-40: metas semanales y su progreso.
class MetasRepository(private val api: TechLinkApi) {
    suspend fun obtener() = llamar { api.metas() }
    suspend fun marcar(id: Int, completada: Boolean) = llamar { api.marcarMeta(id, MarcarMetaRequest(completada)) }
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
