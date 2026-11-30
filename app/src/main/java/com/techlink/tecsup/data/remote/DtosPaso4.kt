package com.techlink.tecsup.data.remote

import kotlinx.serialization.Serializable

// ---------- Avisos del sistema (HU-39) ----------
@Serializable
data class NotificacionDto(
    val id: Int,
    val tipo: String = "",
    val titulo: String = "",
    val mensaje: String = "",
    val leida: Boolean = false,
    val fecha: String? = null,
    val enlace: String? = null,
)

@Serializable
data class NotificacionesDto(val noLeidas: Long = 0, val notificaciones: List<NotificacionDto> = emptyList())

// Entrada de un solo uso para las conexiones en tiempo real (avisos y chat de la sesión).
@Serializable
data class TicketDto(val ticket: String, val ice: List<ServidorIceDto> = emptyList())

// Servidores que ayudan a conectar la videollamada entre dos celulares (STUN y, si hace falta, TURN).
@Serializable
data class ServidorIceDto(val urls: List<String> = emptyList(), val username: String? = null, val credential: String? = null)

// ---------- Chat de la sesión (HU-37) ----------
@Serializable
data class MensajeSalaDto(
    val id: Long = 0,
    val autorId: Int = 0,
    val autor: String = "",
    val tipo: String = "TEXTO", // TEXTO o CODIGO
    val lenguaje: String? = null,
    val contenido: String = "",
    val fecha: String? = null,
)
