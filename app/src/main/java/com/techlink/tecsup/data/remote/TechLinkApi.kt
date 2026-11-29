package com.techlink.tecsup.data.remote

import retrofit2.http.Body
import retrofit2.http.POST

// Todas las llamadas al servidor Spring Boot. Cada función de las siguientes historias se agrega aquí.
interface TechLinkApi {
    @POST("api/auth/login")
    suspend fun login(@Body datos: LoginRequest): LoginResponse

    @POST("api/auth/google")
    suspend fun loginConGoogle(@Body datos: GoogleLoginRequest): LoginResponse
}
