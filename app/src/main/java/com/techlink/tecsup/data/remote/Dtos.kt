package com.techlink.tecsup.data.remote

import kotlinx.serialization.Serializable

// Los datos que viajan entre la app y Spring Boot (los mismos que usa la web). Fechas y horas viajan como texto:
// fecha "2026-11-29", hora "15:30:00".

// ---------- Perfil (HU-32) ----------
@Serializable
data class PerfilDto(
    val id: Int,
    val nombres: String,
    val apellidos: String,
    val correoInstitucional: String,
    val rol: String,
    val descripcion: String? = null,
    val ciclo: Int? = null,
    val intereses: List<String> = emptyList(),
    val tieneFoto: Boolean = false,
    val fotoActualizada: String? = null,
    val frase: String? = null,
    val apodo: String? = null,
)

@Serializable
data class PerfilRequest(
    val descripcion: String?,
    val ciclo: Int?,
    val intereses: List<String>,
    val frase: String? = null,
    val apodo: String? = null,
)

@Serializable
data class CursoDto(val id: Int, val nombre: String)

// ---------- Mentores (HU-33, HU-34) ----------
@Serializable
data class InsigniaDto(val codigo: String = "", val nombre: String = "", val descripcion: String = "")

@Serializable
data class MentorItemDto(
    val idMentor: Int,
    val idUsuario: Int,
    val nombres: String,
    val apellidos: String,
    val especialidad: String? = null,
    val promedio: Double? = null,
    val totalCalificaciones: Int? = null,
    val horasDictadas: Double? = null,
    val cursos: List<String> = emptyList(),
    val insignias: List<InsigniaDto> = emptyList(),
    val tieneFoto: Boolean = false,
)

@Serializable
data class SugerenciaDto(val quitar: String = "", val texto: String = "", val resultados: Int = 0)

@Serializable
data class BusquedaMentoresDto(
    val mentores: List<MentorItemDto> = emptyList(),
    val total: Int = 0,
    val mensaje: String? = null,
    val sugerencias: List<SugerenciaDto> = emptyList(),
)

@Serializable
data class ComentarioDto(val estrellas: Int? = null, val comentario: String? = null, val estudiante: String? = null, val fecha: String? = null)

@Serializable
data class MentorPerfilDto(
    val idMentor: Int,
    val idUsuario: Int,
    val nombres: String,
    val apellidos: String,
    val especialidad: String? = null,
    val descripcion: String? = null,
    val biografia: String? = null,
    val cursos: List<String> = emptyList(),
    val fortalezas: List<String> = emptyList(),
    val areas: List<String> = emptyList(),
    val promedio: Double? = null,
    val totalCalificaciones: Int? = null,
    val horasDictadas: Double? = null,
    val sesionesCompletadas: Int? = null,
    val insignias: List<InsigniaDto> = emptyList(),
    val comentarios: List<ComentarioDto> = emptyList(),
    val tieneFoto: Boolean = false,
    val frase: String? = null,
)

// ---------- Recomendación con IA (HU-33) ----------
@Serializable
data class HorarioDto(val diaSemana: Int, val horaInicio: String, val horaFin: String)

@Serializable
data class MentorRecomendadoDto(
    val idMentor: Int,
    val nombres: String,
    val apellidos: String,
    val especialidad: String? = null,
    val porcentaje: Int = 0,
    val cursosEnComun: List<String> = emptyList(),
    val fortalezas: List<String> = emptyList(),
    val areas: List<String> = emptyList(),
    val horariosEnComun: List<HorarioDto> = emptyList(),
    val razon: String? = null,
)

@Serializable
data class RecomendacionDto(
    val generadoConIa: Boolean = false,
    val mensaje: String? = null,
    val mentores: List<MentorRecomendadoDto> = emptyList(),
)

// ---------- Sesiones (HU-35, HU-36, HU-38) ----------
@Serializable
data class DisponibilidadDto(val idDisponibilidad: Int, val diaSemana: Int, val horaInicio: String, val horaFin: String)

@Serializable
data class AgendarRequest(
    val mentorId: Int,
    val disponibilidadId: Int,
    val fecha: String,
    val horaInicio: String,
    val horaFin: String,
    val cursoId: Int? = null,
)

@Serializable
data class ReprogramarRequest(val disponibilidadId: Int, val fecha: String, val horaInicio: String, val horaFin: String)

@Serializable
data class SesionDto(
    val id: Int,
    val mentorId: Int? = null,
    val fecha: String = "",
    val horaInicio: String = "",
    val horaFin: String = "",
    val estado: String = "",
    val enlaceReunion: String? = null,
)

@Serializable
data class SesionHistorialDto(
    val id: Int,
    val fecha: String,
    val horaInicio: String,
    val horaFin: String,
    val estado: String,
    val mentorId: Int? = null,
    val curso: String? = null,
    val contraparte: String = "",
    val enlaceReunion: String? = null,
    val estrellas: Int? = null,
    val comentario: String? = null,
    val nota: String? = null,
    val puedeCalificar: Boolean = false,
    val puedeModificar: Boolean = false,
    val recursos: Int = 0,
)

@Serializable
data class CalificarRequest(val estrellas: Int, val comentario: String? = null)

@Serializable
data class NotaEstudianteRequest(val nota: Int, val comentario: String? = null)

@Serializable
data class CalificacionDto(val estrellas: Int? = null, val comentario: String? = null)

@Serializable
data class PendienteCalificacionDto(
    val id: Int,
    val fecha: String,
    val horaInicio: String,
    val horaFin: String,
    val curso: String? = null,
    val contraparte: String = "",
)

// ---------- Chat con LlamaLink, el agente de IA (HU-33) ----------
@Serializable
data class MensajeAgenteDto(val rol: String, val texto: String) // rol: "usuario" o "agente"

@Serializable
data class ChatAgenteRequest(val mensajes: List<MensajeAgenteDto>)

@Serializable
data class ChatAgenteDto(
    val respuesta: String = "",
    val generadoConIa: Boolean = false,
    val recomendacion: RecomendacionDto? = null,
)

// ---------- Conversaciones guardadas con LlamaLink ----------
@Serializable
data class MensajeChat(val rol: String, val texto: String, val error: Boolean = false, val recomendacion: RecomendacionDto? = null, val conIa: Boolean? = null)

@Serializable
data class ChatGuardado(val id: String, val titulo: String, val actualizado: Long, val mensajes: List<MensajeChat>, val fijado: Boolean = false)
