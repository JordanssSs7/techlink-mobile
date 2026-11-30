package com.techlink.tecsup.data.remote

import kotlinx.serialization.Serializable

// Lo que se envía y se recibe en /api/auth (los mismos datos que usa la web).

@Serializable
data class GoogleLoginRequest(val idToken: String)

@Serializable
data class UsuarioSesion(
    val id: Int,
    val nombres: String,
    val apellidos: String,
    val correoInstitucional: String,
    val rol: String, // ESTUDIANTE, MENTOR o ADMIN
    val ciclo: Int? = null,
)

@Serializable
data class LoginResponse(val token: String, val expiraEnSegundos: Long = 0, val usuario: UsuarioSesion)

// Los errores del servidor llegan como {"status":400,"error":"mensaje"}.
@Serializable
data class ErrorApi(val error: String? = null, val message: String? = null)

@Serializable
data class DispositivoRequest(val token: String, val plataforma: String = "ANDROID")
