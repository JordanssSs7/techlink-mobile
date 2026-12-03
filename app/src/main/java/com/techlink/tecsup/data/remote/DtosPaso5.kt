package com.techlink.tecsup.data.remote

import kotlinx.serialization.Serializable

// ---------- Ser mentor y postular a más cursos (HU-03) ----------
@Serializable
data class PostulacionDto(
    val estado: String = "", // SIN_POSTULACION, EN_REVISION, APROBADA o RECHAZADA
    val id: Int? = null,
    val nombreArchivo: String? = null,
    val fechaEnvio: String? = null,
    val motivoRevision: String? = null,
    val puedePostular: Boolean = false,
    val mensaje: String? = null,
    val cursos: List<String> = emptyList(),
)

// ---------- Centro de ayuda (HU-30) ----------
@Serializable
data class PreguntaDto(val id: Int = 0, val pregunta: String = "", val respuesta: String = "")

@Serializable
data class TemaAyudaDto(val id: Int = 0, val nombre: String = "", val preguntas: List<PreguntaDto> = emptyList())

@Serializable
data class AyudaDto(val total: Int = 0, val temas: List<TemaAyudaDto> = emptyList(), val correoSoporte: String? = null)

// ---------- Calendario (HU-26) ----------
@Serializable
data class EventoCalendarioDto(
    val tipo: String = "", // SESION o CHARLA
    val id: Int = 0,
    val titulo: String = "",
    val detalle: String? = null,
    val fecha: String = "",
    val horaInicio: String = "",
    val horaFin: String = "",
    val enlace: String? = null,
)

// ---------- Metas que asigna el mentor ----------
@Serializable
data class EstudianteResumenDto(val idUsuario: Int, val nombre: String)

@Serializable
data class MetasMentorDto(val estudiantes: List<EstudianteResumenDto> = emptyList(), val metas: List<MetaDto> = emptyList())

@Serializable
data class NuevaMetaRequest(val titulo: String, val idCurso: Int? = null, val fechaEntrega: String? = null, val idUsuarioEstudiante: Int? = null)

// ---------- Perfil de mentor (HU-05) ----------
@Serializable
data class HorarioMentorDto(val id: Int? = null, val diaSemana: Int, val horaInicio: String, val horaFin: String, val activo: Boolean = true)

@Serializable
data class PerfilMentorDto(
    val especialidad: String? = null,
    val biografia: String? = null,
    val fortalezas: List<String> = emptyList(),
    val areas: List<String> = emptyList(),
    val cursos: List<CursoDto> = emptyList(),
    val disponibilidad: List<HorarioMentorDto> = emptyList(),
)

@Serializable
data class PerfilMentorRequest(
    val especialidad: String?,
    val biografia: String?,
    val fortalezas: List<String>,
    val areas: List<String>,
    val cursoIds: List<Int>,
    val disponibilidad: List<HorarioMentorDto>,
)

// ---------- Estadísticas del mentor (HU-28) y constancia (HU-27) ----------
@Serializable
data class ResumenEstadisticasDto(
    val horasTotales: Double = 0.0,
    val sesionesCompletadas: Int = 0,
    val promedio: Double? = null,
    val totalCalificaciones: Int = 0,
    val sesionesProximas: Int = 0,
)

@Serializable
data class MesEstadisticasDto(
    val mes: String = "",
    val sesiones: Int = 0,
    val horas: Double = 0.0,
    val promedio: Double? = null,
    val calificaciones: Int = 0,
)

@Serializable
data class EstadisticasDto(val resumen: ResumenEstadisticasDto = ResumenEstadisticasDto(), val meses: List<MesEstadisticasDto> = emptyList())

@Serializable
data class ConstanciaDto(
    val horasTotales: Double = 0.0,
    val sesionesCompletadas: Int = 0,
    val folio: String? = null,
    val elegible: Boolean = false,
    val estado: String = "",
    val puedeDescargar: Boolean = false,
    val horasMinimas: Double = 0.0,
    val cursoPrincipal: String? = null,
    val emitidaEn: String? = null,
)

// La constancia de otro mentor, tal como la ven los demás en su perfil (solo si ya fue emitida).
@Serializable
data class ConstanciaPublicaDto(
    val emitida: Boolean = false,
    val horas: Double = 0.0,
    val fechaEmision: String? = null,
    val cursoPrincipal: String? = null,
)

// ---------- Perfil de otra persona (se abre desde el foro) ----------
@Serializable
data class NotaPublicaDto(val curso: String = "", val nota: Int? = null, val fecha: String? = null)

@Serializable
data class PerfilSocialDto(
    val idUsuario: Int,
    val nombres: String = "",
    val apellidos: String = "",
    val apodo: String? = null,
    val rol: String = "",
    val frase: String? = null,
    val tieneFoto: Boolean = false,
    val siguiendo: Boolean = false,
    val meSigue: Boolean = false,
    val seguidores: Long = 0,
    val siguiendoTotal: Long = 0,
    val esYo: Boolean = false,
    val descripcion: String? = null,
    val intereses: List<String> = emptyList(),
    val idMentor: Int? = null,
    val notas: List<NotaPublicaDto> = emptyList(),
)

// ---------- Reacciones del foro ----------
@Serializable
data class ReaccionesDto(val conteos: Map<String, Int> = emptyMap(), val mia: String? = null)

@Serializable
data class SocialDto(val consulta: ReaccionesDto = ReaccionesDto(), val respuestas: Map<String, ReaccionesDto> = emptyMap(), val guardada: Boolean = false)

@Serializable
data class ReaccionRequest(val reaccion: String)
