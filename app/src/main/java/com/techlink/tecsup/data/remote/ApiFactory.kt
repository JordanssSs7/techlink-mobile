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

// Arma el cliente de Retrofit. El token de la sesión se agrega solo a cada petición (como authFetch en la web).
object ApiFactory {
    val json = Json { ignoreUnknownKeys = true; explicitNulls = false }

    fun crear(token: () -> String?): TechLinkApi {
        val autenticacion = Interceptor { cadena ->
            val peticion = cadena.request().newBuilder().apply {
                token()?.let { header("Authorization", "Bearer $it") }
            }.build()
            cadena.proceed(peticion)
        }
        val cliente = OkHttpClient.Builder()
            .addInterceptor(autenticacion)
            .addInterceptor(HttpLoggingInterceptor().apply {
                level = if (BuildConfig.DEBUG) HttpLoggingInterceptor.Level.BASIC else HttpLoggingInterceptor.Level.NONE
            })
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .build()
        return Retrofit.Builder()
            .baseUrl(BuildConfig.API_URL.trimEnd('/') + "/")
            .client(cliente)
            .addConverterFactory(json.asConverterFactory("application/json".toMediaType()))
            .build()
            .create(TechLinkApi::class.java)
    }
}
