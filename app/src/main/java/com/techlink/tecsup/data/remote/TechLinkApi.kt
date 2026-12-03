package com.techlink.tecsup.data.remote

import okhttp3.MultipartBody
import okhttp3.RequestBody
import retrofit2.http.Body
import retrofit2.http.DELETE
import retrofit2.http.GET
import retrofit2.http.Multipart
import retrofit2.http.PATCH
import retrofit2.http.POST
import retrofit2.http.PUT
import retrofit2.http.Part
import retrofit2.http.Path
import retrofit2.http.Query

// Todas las llamadas al servidor Spring Boot, agrupadas por historia de usuario.
interface TechLinkApi {
    // Conversaciones con LlamaLink guardadas en el servidor (las mismas de la web)
    @GET("api/agente/chats")
    suspend fun chatsAgente(): List<ChatGuardado>

    @PUT("api/agente/chats/{id}")
    suspend fun guardarChatAgente(@Path("id") id: String, @Body chat: ChatGuardado): retrofit2.Response<Unit>

    @DELETE("api/agente/chats/{id}")
    suspend fun borrarChatAgente(@Path("id") id: String): retrofit2.Response<Unit>

    // HU-39: celular registrado para recibir notificaciones push
    @POST("api/dispositivos")
    suspend fun registrarDispositivo(@Body datos: DispositivoRequest): retrofit2.Response<Unit>

    @retrofit2.http.HTTP(method = "DELETE", path = "api/dispositivos", hasBody = true)
    suspend fun quitarDispositivo(@Body datos: DispositivoRequest): retrofit2.Response<Unit>

    // HU-31: sesión
    @POST("api/auth/google")
    suspend fun loginConGoogle(@Body datos: GoogleLoginRequest): LoginResponse

    // HU-32: perfil
    @GET("api/perfil")
    suspend fun perfil(): PerfilDto

    @PUT("api/perfil")
    suspend fun guardarPerfil(@Body datos: PerfilRequest): PerfilDto

    @Multipart
    @POST("api/perfil/foto")
    suspend fun subirFoto(@Part foto: MultipartBody.Part): PerfilDto

    @DELETE("api/perfil/foto")
    suspend fun quitarFoto(): PerfilDto

    // Catálogo
    @GET("api/cursos")
    suspend fun cursos(): List<CursoDto>

    // HU-33: buscar mentores y recomendaciones de la IA
    @GET("api/mentores/buscar")
    suspend fun buscarMentores(
        @Query("cursoId") cursoId: Int? = null,
        @Query("dia") dia: Int? = null,
        @Query("desde") desde: String? = null,
        @Query("hasta") hasta: String? = null,
        @Query("calificacionMinima") calificacionMinima: Double? = null,
    ): BusquedaMentoresDto

    @POST("api/agente/chat")
    suspend fun chatAgente(@Body datos: ChatAgenteRequest): ChatAgenteDto

    // HU-34: perfil público del mentor
    @GET("api/mentores/{id}/perfil-publico")
    suspend fun perfilDeMentor(@Path("id") idMentor: Int): MentorPerfilDto

    // HU-35: agendar
    @GET("api/sesiones/disponibilidades/mentor/{id}")
    suspend fun disponibilidades(@Path("id") idMentor: Int): List<DisponibilidadDto>

    @POST("api/sesiones")
    suspend fun agendar(@Body datos: AgendarRequest): SesionDto

    // HU-36: historial, reprogramar y cancelar
    @GET("api/sesiones/historial")
    suspend fun historial(@Query("estado") estado: String? = null): List<SesionHistorialDto>

    @PATCH("api/sesiones/{id}/cancelar")
    suspend fun cancelar(@Path("id") id: Int): SesionDto

    @PATCH("api/sesiones/{id}/reprogramar")
    suspend fun reprogramar(@Path("id") id: Int, @Body datos: ReprogramarRequest): SesionDto

    // El mentor acepta o rechaza una solicitud de sesión
    @PUT("api/sesiones/{id}/aceptar")
    suspend fun aceptarSolicitud(@Path("id") id: Int): retrofit2.Response<Unit>

    @PUT("api/sesiones/{id}/rechazar")
    suspend fun rechazarSolicitud(@Path("id") id: Int): retrofit2.Response<Unit>

    // HU-38: calificar
    @POST("api/sesiones/{id}/calificacion")
    suspend fun calificar(@Path("id") id: Int, @Body datos: CalificarRequest): CalificacionDto

    // Estudiante: sesiones terminadas que aún no calificó a su mentor (la app se lo exige)
    @GET("api/sesiones/pendientes-calificacion-mentor")
    suspend fun pendientesDeCalificar(): List<PendienteCalificacionDto>

    // Mentor: sesiones terminadas a las que aún no le puso nota al estudiante (la app se lo exige)
    @GET("api/sesiones/pendientes-calificacion")
    suspend fun pendientesDeNotaEstudiante(): List<PendienteCalificacionDto>

    @POST("api/sesiones/{id}/calificacion-estudiante")
    suspend fun calificarEstudiante(@Path("id") id: Int, @Body datos: NotaEstudianteRequest): retrofit2.Response<Unit>

    // HU-40: metas semanales
    @GET("api/metas")
    suspend fun metas(): MetasDto

    @PATCH("api/metas/{id}")
    suspend fun marcarMeta(@Path("id") id: Int, @Body datos: MarcarMetaRequest): MetaActualizadaDto

    // HU-41: charlas virtuales
    @GET("api/charlas/recomendadas")
    suspend fun charlasRecomendadas(): CharlasDto

    @GET("api/charlas/mias")
    suspend fun misCharlas(): List<CharlaDto>

    @POST("api/charlas/{id}/inscripcion")
    suspend fun inscribirse(@Path("id") id: Int): CharlaDto

    @DELETE("api/charlas/{id}/inscripcion")
    suspend fun anularInscripcion(@Path("id") id: Int): retrofit2.Response<Unit>

    // HU-43: foro de consultas
    @GET("api/foro/consultas")
    suspend fun consultas(@Query("cursoId") cursoId: Int? = null, @Query("q") texto: String? = null): List<ConsultaResumenDto>

    @GET("api/foro/consultas/{id}")
    suspend fun consulta(@Path("id") id: Int): ConsultaDetalleDto

    @POST("api/foro/consultas")
    suspend fun publicarConsulta(@Body datos: NuevaConsultaRequest): ConsultaDetalleDto

    @POST("api/foro/consultas/{id}/respuestas")
    suspend fun responder(@Path("id") id: Int, @Body datos: NuevaRespuestaRequest): ConsultaDetalleDto

    @PATCH("api/foro/consultas/{id}/respuestas/{idRespuesta}/util")
    suspend fun marcarUtil(@Path("id") id: Int, @Path("idRespuesta") idRespuesta: Int): ConsultaDetalleDto

    // HU-39: avisos y conexión en tiempo real
    @GET("api/notificaciones")
    suspend fun notificaciones(
        @Query("soloNoLeidas") soloNoLeidas: Boolean = true,
        @Query("limite") limite: Int = 10,
    ): NotificacionesDto

    @POST("api/eventos/ticket")
    suspend fun ticketEventos(): TicketDto

    // HU-37: entrada al chat de la sesión
    @POST("api/salas/{tipo}/{id}/ticket")
    suspend fun ticketSala(@Path("tipo") tipo: String, @Path("id") id: Int): TicketDto

    // Perfil de otra persona y reacciones del foro
    @GET("api/usuarios/{id}/perfil-social")
    suspend fun perfilSocial(@Path("id") id: Int): PerfilSocialDto

    @POST("api/usuarios/{id}/seguir")
    suspend fun seguir(@Path("id") id: Int): retrofit2.Response<Unit>

    @DELETE("api/usuarios/{id}/seguir")
    suspend fun dejarDeSeguir(@Path("id") id: Int): retrofit2.Response<Unit>

    @GET("api/foro/consultas/{id}/social")
    suspend fun socialDeConsulta(@Path("id") id: Int): SocialDto

    @PUT("api/foro/consultas/{id}/reaccion")
    suspend fun reaccionarConsulta(@Path("id") id: Int, @Body datos: ReaccionRequest): ReaccionesDto

    @PUT("api/foro/respuestas/{id}/reaccion")
    suspend fun reaccionarRespuesta(@Path("id") id: Int, @Body datos: ReaccionRequest): ReaccionesDto

    // Ser mentor: estado de la postulación y envío del comprobante
    @GET("api/postulaciones/mia")
    suspend fun miPostulacion(): PostulacionDto

    @Multipart
    @POST("api/postulaciones")
    suspend fun postular(@Part partes: List<MultipartBody.Part>): PostulacionDto

    @GET("api/mentor/postulaciones/mia")
    suspend fun miPostulacionDeMentor(): PostulacionDto

    @Multipart
    @POST("api/mentor/postulaciones")
    suspend fun postularMasCursos(@Part partes: List<MultipartBody.Part>): PostulacionDto

    // Centro de ayuda
    @GET("api/ayuda")
    suspend fun ayuda(@Query("q") texto: String? = null): AyudaDto

    // Calendario de sesiones y charlas
    @GET("api/calendario")
    suspend fun calendario(@Query("desde") desde: String, @Query("hasta") hasta: String): List<EventoCalendarioDto>

    // Metas que el mentor asigna a sus estudiantes
    @GET("api/metas/mentor")
    suspend fun metasDelMentor(): MetasMentorDto

    @POST("api/metas")
    suspend fun crearMeta(@Body datos: NuevaMetaRequest): MetaDto

    @DELETE("api/metas/{id}")
    suspend fun quitarMeta(@Path("id") id: Int): retrofit2.Response<Unit>

    // Perfil de mentor
    @GET("api/mentor/perfil")
    suspend fun perfilDeMentorPropio(): PerfilMentorDto

    @PUT("api/mentor/perfil")
    suspend fun guardarPerfilDeMentor(@Body datos: PerfilMentorRequest): PerfilMentorDto

    // Estadísticas del mentor
    @GET("api/mentor/estadisticas")
    suspend fun estadisticas(@Query("meses") meses: Int = 6): EstadisticasDto

    @GET("api/mentor/constancia")
    suspend fun constancia(): ConstanciaDto

    // HU-27: la constancia de un mentor para mostrarla en su perfil (cualquier usuario con sesión).
    @GET("api/mentores/{id}/constancia")
    suspend fun constanciaDeMentor(@Path("id") idMentor: Int): ConstanciaPublicaDto

    // HU-44: recursos que comparte el mentor en una sesión
    @GET("api/sesiones/{id}/recursos")
    suspend fun recursos(@Path("id") idSesion: Int): List<RecursoDto>

    @POST("api/sesiones/{id}/recursos/enlace")
    suspend fun compartirEnlace(@Path("id") idSesion: Int, @Body datos: NuevoEnlaceRequest): RecursoDto

    @POST("api/sesiones/{id}/recursos/codigo")
    suspend fun compartirCodigo(@Path("id") idSesion: Int, @Body datos: NuevoCodigoRequest): RecursoDto

    @Multipart
    @POST("api/sesiones/{id}/recursos/archivo")
    suspend fun compartirArchivo(
        @Path("id") idSesion: Int,
        @Part archivo: MultipartBody.Part,
        @Part("titulo") titulo: RequestBody,
    ): RecursoDto

    @DELETE("api/recursos/{id}")
    suspend fun eliminarRecurso(@Path("id") id: Int): retrofit2.Response<Unit>
}
