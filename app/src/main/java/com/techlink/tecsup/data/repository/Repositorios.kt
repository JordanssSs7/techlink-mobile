package com.techlink.tecsup.data.repository

import com.techlink.tecsup.data.remote.AgendarRequest
import com.techlink.tecsup.data.remote.CalificarRequest
import com.techlink.tecsup.data.remote.PerfilRequest
import com.techlink.tecsup.data.remote.RecomendacionRequest
import com.techlink.tecsup.data.remote.ReprogramarRequest
import com.techlink.tecsup.data.remote.TechLinkApi
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody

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
