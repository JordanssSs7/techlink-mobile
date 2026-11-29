package com.techlink.tecsup.data.remote

import com.jakewharton.retrofit2.converter.kotlinx.serialization.asConverterFactory
import com.techlink.tecsup.BuildConfig
import kotlinx.serialization.json.Json
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import java.util.concurrent.TimeUnit

/** El cliente HTTP (también lo usa la carga de fotos) y la API de Retrofit que sale de él. */
class Conexion(val cliente: OkHttpClient, val api: TechLinkApi)

// Arma el cliente de Retrofit. El token de la sesión se agrega solo a cada petición (como authFetch en la web).
object ApiFactory {
    val json = Json { ignoreUnknownKeys = true; explicitNulls = false }

    fun crear(token: () -> String?, alExpirar: () -> Unit = {}): Conexion {
        val autenticacion = Interceptor { cadena ->
            val peticion = cadena.request().newBuilder().apply {
                token()?.let { header("Authorization", "Bearer $it") }
            }.build()
            val respuesta = cadena.proceed(peticion)
            // 401 en cualquier pantalla (menos al iniciar sesión): el token ya no sirve, hay que entrar de nuevo.
            if (respuesta.code == 401 && !peticion.url.encodedPath.startsWith("/api/auth/")) alExpirar()
            respuesta
        }
        val cliente = OkHttpClient.Builder()
            .addInterceptor(autenticacion)
            .addInterceptor(HttpLoggingInterceptor().apply {
                level = if (BuildConfig.DEBUG) HttpLoggingInterceptor.Level.BASIC else HttpLoggingInterceptor.Level.NONE
            })
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .build()
        val api = Retrofit.Builder()
            .baseUrl(BuildConfig.API_URL.trimEnd('/') + "/")
            .client(cliente)
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
            .create(TechLinkApi::class.java)
        return Conexion(cliente, api)
    }
}
