package com.techlink.tecsup.data.remote

import okhttp3.MultipartBody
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
    // HU-31: sesión
    @POST("api/auth/login")
    suspend fun login(@Body datos: LoginRequest): LoginResponse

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

    @POST("api/agente/recomendaciones")
    suspend fun recomendar(@Body datos: RecomendacionRequest): RecomendacionDto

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

    @GET("api/sesiones/pendientes-calificacion")
    suspend fun pendientesDeCalificar(): List<PendienteCalificacionDto>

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

    // HU-44: recursos que comparte el mentor en una sesión
    @GET("api/sesiones/{id}/recursos")
    suspend fun recursos(@Path("id") idSesion: Int): List<RecursoDto>
}
