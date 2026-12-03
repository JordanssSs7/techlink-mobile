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
import com.techlink.tecsup.data.remote.PerfilDto
import com.techlink.tecsup.data.remote.NuevaConsultaRequest
import com.techlink.tecsup.data.remote.NuevoCodigoRequest
import com.techlink.tecsup.data.remote.NuevoEnlaceRequest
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
    // Mi perfil más reciente. Lo leen la barra de arriba y el menú lateral, así mi foto se actualiza en cuanto la cambio.
    private val _mio = kotlinx.coroutines.flow.MutableStateFlow<PerfilDto?>(null)
    val mio: kotlinx.coroutines.flow.StateFlow<PerfilDto?> = _mio

    private suspend fun recordar(llamada: suspend () -> PerfilDto): PerfilDto = llamar { llamada() }.also { _mio.value = it }

    suspend fun obtener() = recordar { api.perfil() }
    suspend fun guardar(datos: PerfilRequest) = recordar { api.guardarPerfil(datos) }
    suspend fun quitarFoto() = recordar { api.quitarFoto() }
    suspend fun subirFoto(bytes: ByteArray, tipo: String) = recordar {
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
    suspend fun pendientesDeNotaEstudiante() = llamar { api.pendientesDeNotaEstudiante() }
    suspend fun calificarEstudiante(id: Int, nota: Int, comentario: String?) {
        llamar { api.calificarEstudiante(id, com.techlink.tecsup.data.remote.NotaEstudianteRequest(nota, comentario?.takeIf { it.isNotBlank() })) }
    }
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
    suspend fun social(id: Int) = llamar { api.socialDeConsulta(id) }
    suspend fun reaccionarConsulta(id: Int, reaccion: String) = llamar { api.reaccionarConsulta(id, com.techlink.tecsup.data.remote.ReaccionRequest(reaccion)) }
    suspend fun reaccionarRespuesta(id: Int, reaccion: String) = llamar { api.reaccionarRespuesta(id, com.techlink.tecsup.data.remote.ReaccionRequest(reaccion)) }
}

// HU-44: recursos compartidos por el mentor. Los archivos se descargan con el mismo cliente que lleva el token.
class RecursosRepository(private val api: TechLinkApi, private val cliente: OkHttpClient, private val carpeta: File) {
    suspend fun lista(idSesion: Int) = llamar { api.recursos(idSesion) }

    // El mentor comparte recursos con sus estudiantes (archivo hasta 10 MB, enlace o fragmento de código).
    suspend fun compartirEnlace(idSesion: Int, titulo: String, descripcion: String, url: String) =
        llamar { api.compartirEnlace(idSesion, NuevoEnlaceRequest(titulo.trim(), descripcion.trim().ifEmpty { null }, url.trim())) }

    suspend fun compartirCodigo(idSesion: Int, titulo: String, lenguaje: String, codigo: String) =
        llamar { api.compartirCodigo(idSesion, NuevoCodigoRequest(titulo.trim(), null, lenguaje.trim().ifEmpty { "texto" }, codigo)) }

    suspend fun compartirArchivo(idSesion: Int, bytes: ByteArray, nombre: String, tipo: String, titulo: String) = llamar {
        val cuerpo = bytes.toRequestBody(tipo.toMediaType())
        api.compartirArchivo(
            idSesion,
            MultipartBody.Part.createFormData("archivo", nombre, cuerpo),
            titulo.trim().ifEmpty { nombre }.toRequestBody("text/plain".toMediaType()),
        )
    }

    suspend fun eliminar(id: Int) { llamar { api.eliminarRecurso(id) } }

    /** Baja cualquier archivo del servidor (por ejemplo la constancia en PDF) a la carpeta temporal y lo devuelve listo para abrir. */
    suspend fun descargarRuta(ruta: String, nombre: String): File = withContext(Dispatchers.IO) {
        try {
            carpeta.mkdirs()
            val destino = File(carpeta, nombre)
            val peticion = Request.Builder().url("${BuildConfig.API_URL.trimEnd('/')}/$ruta").build()
            cliente.newCall(peticion).execute().use { respuesta ->
                if (!respuesta.isSuccessful) throw MensajeError("No se pudo descargar el archivo (código ${respuesta.code}).")
                destino.outputStream().use { salida -> (respuesta.body ?: throw MensajeError("El archivo llegó vacío.")).byteStream().copyTo(salida) }
            }
            destino
        } catch (e: IOException) {
            throw SinConexion()
        }
    }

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

// Ser mentor (estudiante) y postular a más cursos (mentor): estado de la postulación y envío del comprobante.
class PostulacionRepository(private val api: TechLinkApi) {
    suspend fun estado(esMentor: Boolean) = llamar { if (esMentor) api.miPostulacionDeMentor() else api.miPostulacion() }

    suspend fun enviar(esMentor: Boolean, bytes: ByteArray, nombre: String, tipo: String, cursoIds: List<Int>, comentario: String) = llamar {
        val partes = buildList {
            add(MultipartBody.Part.createFormData("archivo", nombre, bytes.toRequestBody(tipo.toMediaType())))
            cursoIds.forEach { add(MultipartBody.Part.createFormData("cursoIds", it.toString())) }
            if (comentario.isNotBlank()) add(MultipartBody.Part.createFormData("comentario", comentario.trim()))
        }
        if (esMentor) api.postularMasCursos(partes) else api.postular(partes)
    }
}

// Centro de ayuda, calendario, metas del mentor, perfil de mentor y estadísticas.
class AyudaRepository(private val api: TechLinkApi) {
    suspend fun buscar(texto: String?) = llamar { api.ayuda(texto?.takeIf { it.isNotBlank() }) }
}

class CalendarioRepository(private val api: TechLinkApi) {
    suspend fun eventos(desde: String, hasta: String) = llamar { api.calendario(desde, hasta) }
}

class MetasMentorRepository(private val api: TechLinkApi) {
    suspend fun obtener() = llamar { api.metasDelMentor() }
    suspend fun crear(datos: com.techlink.tecsup.data.remote.NuevaMetaRequest) = llamar { api.crearMeta(datos) }
    suspend fun quitar(id: Int) { llamar { api.quitarMeta(id) } }
}

class PerfilMentorRepository(private val api: TechLinkApi) {
    suspend fun obtener() = llamar { api.perfilDeMentorPropio() }
    suspend fun guardar(datos: com.techlink.tecsup.data.remote.PerfilMentorRequest) = llamar { api.guardarPerfilDeMentor(datos) }
}

class EstadisticasRepository(private val api: TechLinkApi, private val descargas: RecursosRepository) {
    suspend fun estadisticas(meses: Int) = llamar { api.estadisticas(meses) }
    suspend fun constancia() = llamar { api.constancia() }
    suspend fun descargarConstancia() = descargas.descargarRuta("api/mentor/constancia/pdf?descargar=true", "constancia-techlink.pdf")

    // HU-27: para VER la constancia dentro de la app (la propia o la de otro mentor). La de otro mentor solo se puede ver:
    // el servidor la entrega siempre "en pantalla" y la app la muestra en su propio visor, sin opción de guardarla.
    suspend fun constanciaDeMentor(idMentor: Int) = llamar { api.constanciaDeMentor(idMentor) }
    suspend fun verConstanciaPropia() = descargas.descargarRuta("api/mentor/constancia/pdf", "constancia-vista.pdf")
    suspend fun verConstanciaDeMentor(idMentor: Int) = descargas.descargarRuta("api/mentores/$idMentor/constancia/pdf", "constancia-mentor-$idMentor.pdf")
}

// Las conversaciones con LlamaLink se guardan en el celular, una lista por usuario (como en la web, que las guarda en el navegador).
class ChatsAgenteRepository(private val cache: CacheLocal, private val api: TechLinkApi) {
    private val serializador = kotlinx.serialization.builtins.ListSerializer(com.techlink.tecsup.data.remote.ChatGuardado.serializer())

    suspend fun cargar(usuarioId: Int): List<com.techlink.tecsup.data.remote.ChatGuardado> =
        cache.leer("chats:$usuarioId")?.let { runCatching { ApiFactory.json.decodeFromString(serializador, it) }.getOrNull() }.orEmpty()

    suspend fun guardar(usuarioId: Int, lista: List<com.techlink.tecsup.data.remote.ChatGuardado>) =
        cache.guardar("chats:$usuarioId", ApiFactory.json.encodeToString(serializador, lista.take(50)))

    // Servidor: las mismas conversaciones que en la web. Si no hay conexión, se sigue con las guardadas en el celular.
    suspend fun delServidor(): List<com.techlink.tecsup.data.remote.ChatGuardado>? = runCatching { llamar { api.chatsAgente() } }.getOrNull()
    suspend fun subir(chat: com.techlink.tecsup.data.remote.ChatGuardado): Boolean = runCatching { llamar { api.guardarChatAgente(chat.id, chat) } }.isSuccess
    suspend fun borrarEnServidor(id: String): Boolean = runCatching { llamar { api.borrarChatAgente(id) } }.isSuccess
    suspend fun yaSincronizado(usuarioId: Int) = cache.leer("chatsSync:$usuarioId") == "1"
    suspend fun marcarSincronizado(usuarioId: Int) = cache.guardar("chatsSync:$usuarioId", "1")
}

// Perfil de otra persona (desde el foro): ver sus datos y seguirla o dejar de seguirla.
class UsuariosRepository(private val api: TechLinkApi) {
    suspend fun perfil(id: Int) = llamar { api.perfilSocial(id) }
    suspend fun seguir(id: Int) { llamar { api.seguir(id) } }
    suspend fun dejarDeSeguir(id: Int) { llamar { api.dejarDeSeguir(id) } }
}
