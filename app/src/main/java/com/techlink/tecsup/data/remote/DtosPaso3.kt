package com.techlink.tecsup.data.remote

import kotlinx.serialization.Serializable

// ---------- Metas semanales (HU-40) ----------
@Serializable
data class ProgresoDto(
    val desde: String = "",
    val hasta: String = "",
    val total: Int = 0,
    val completadas: Int = 0,
    val porcentaje: Int = 0,
)

@Serializable
data class MetaDto(
    val id: Int,
    val titulo: String,
    val curso: String? = null,
    val mentor: String? = null,
    val estudiante: String? = null,
    val fechaEntrega: String? = null,
    val completada: Boolean = false,
    val atrasada: Boolean = false,
    val propia: Boolean = false,
)

@Serializable
data class MetasDto(
    val semana: ProgresoDto = ProgresoDto(),
    val metas: List<MetaDto> = emptyList(),
    val atrasadas: List<MetaDto> = emptyList(),
    val proximas: List<MetaDto> = emptyList(),
)

@Serializable
data class MarcarMetaRequest(val completada: Boolean)

@Serializable
data class MetaActualizadaDto(val meta: MetaDto, val progreso: ProgresoDto = ProgresoDto())

// ---------- Charlas virtuales (HU-41) ----------
@Serializable
data class CharlaDto(
    val id: Int,
    val nombre: String,
    val tematica: String? = null,
    val descripcion: String? = null,
    val curso: String? = null,
    val fecha: String = "",
    val horaInicio: String = "",
    val horaFin: String = "",
    val enlace: String? = null,
    val razon: String? = null,
    val inscrito: Boolean = false,
    val vigente: Boolean = true,
    val imagen: String? = null, // foto de la charla que sube el administrador (llega como imagen en texto)
)

@Serializable
data class CharlasDto(
    val recomendadas: List<CharlaDto> = emptyList(),
    val otras: List<CharlaDto> = emptyList(),
    val perfilCompleto: Boolean = true,
)

// ---------- Foro de consultas (HU-43) ----------
@Serializable
data class AutorDto(val id: Int? = null, val nombre: String = "", val rol: String? = null)

@Serializable
data class ConsultaResumenDto(
    val id: Int,
    val titulo: String,
    val extracto: String? = null,
    val cursoId: Int? = null,
    val curso: String? = null,
    val autor: AutorDto = AutorDto(),
    val fecha: String? = null,
    val respuestas: Int = 0,
    val resuelta: Boolean = false,
)

@Serializable
data class RespuestaDto(
    val id: Int,
    val contenido: String,
    val autor: AutorDto = AutorDto(),
    val fecha: String? = null,
    val util: Boolean = false,
    val esMia: Boolean = false,
    val padreId: Int? = null,
    val editada: Boolean = false,
)

@Serializable
data class ConsultaDetalleDto(
    val id: Int,
    val titulo: String,
    val contenido: String,
    val cursoId: Int? = null,
    val curso: String? = null,
    val autor: AutorDto = AutorDto(),
    val fecha: String? = null,
    val esMia: Boolean = false,
    val respuestas: List<RespuestaDto> = emptyList(),
    val editada: Boolean = false,
)

@Serializable
data class NuevaConsultaRequest(val cursoId: Int, val titulo: String, val contenido: String)

@Serializable
data class NuevaRespuestaRequest(val contenido: String, val respuestaPadreId: Int? = null)

// ---------- Recursos de una sesión (HU-44) ----------
@Serializable
data class RecursoDto(
    val id: Int,
    val tipo: String, // ARCHIVO, ENLACE o CODIGO
    val titulo: String? = null,
    val descripcion: String? = null,
    val url: String? = null,
    val codigo: String? = null,
    val lenguaje: String? = null,
    val nombreArchivo: String? = null,
    val tipoContenido: String? = null,
    val tamanoBytes: Int? = null,
    val fecha: String? = null,
    val puedeEliminar: Boolean = false,
)

// Lo que el mentor comparte en una sesión (HU-18 de la web).
@Serializable
data class NuevoEnlaceRequest(val titulo: String, val descripcion: String? = null, val url: String)

@Serializable
data class NuevoCodigoRequest(val titulo: String, val descripcion: String? = null, val lenguaje: String, val codigo: String)
