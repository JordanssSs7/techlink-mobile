package com.techlink.tecsup.data.remote

import com.jakewharton.retrofit2.converter.kotlinx.serialization.asConverterFactory
import com.techlink.tecsup.BuildConfig
import kotlinx.serialization.json.Json
import okhttp3.Interceptor
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import java.io.IOException
import java.util.concurrent.TimeUnit

/** El cliente HTTP (también lo usa la carga de fotos) y la API de Retrofit que sale de él. */
class Conexion(val cliente: OkHttpClient, val api: TechLinkApi)

// Arma el cliente de Retrofit. El token de la sesión se agrega solo a cada petición (como authFetch en la web).
object ApiFactory {
    val json = Json { ignoreUnknownKeys = true; explicitNulls = false }

    private val principal: HttpUrl? = BuildConfig.API_URL.toHttpUrlOrNull()
    private val respaldo: HttpUrl? = BuildConfig.API_URL_RESPALDO.takeIf { it.isNotBlank() }?.toHttpUrlOrNull()
    @Volatile private var usandoRespaldo = false

    // Si no se puede llegar al servidor por la dirección principal (por ejemplo, el puente USB "localhost" se cayó), se prueba la
    // dirección de la laptop por Wi-Fi, y se recuerda la que funcionó. También cubre las fotos y las conexiones en tiempo real.
    private val conRespaldo = Interceptor { cadena ->
        val original = cadena.request()
        val base = principal
        val alterna = respaldo
        if (base == null || alterna == null || original.url.host != base.host || original.url.port != base.port) {
            return@Interceptor cadena.proceed(original)
        }
        val orden = if (usandoRespaldo) listOf(alterna, base) else listOf(base, alterna)
        var fallo: IOException? = null
        for (destino in orden) {
            try {
                val peticion = original.newBuilder()
                    .url(original.url.newBuilder().scheme(destino.scheme).host(destino.host).port(destino.port).build())
                    .build()
                val respuesta = cadena.proceed(peticion)
                usandoRespaldo = destino === alterna
                return@Interceptor respuesta
            } catch (e: IOException) {
                fallo = e
            }
        }
        throw fallo ?: IOException("No se pudo conectar con el servidor.")
    }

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
            .addInterceptor(conRespaldo)
            .addInterceptor(autenticacion)
            .addInterceptor(HttpLoggingInterceptor().apply {
                level = if (BuildConfig.DEBUG) HttpLoggingInterceptor.Level.BASIC else HttpLoggingInterceptor.Level.NONE
            })
            .connectTimeout(6, TimeUnit.SECONDS)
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
