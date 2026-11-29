package com.techlink.tecsup

import android.app.Application
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import com.techlink.tecsup.data.local.SesionStore
import com.techlink.tecsup.data.remote.ApiFactory
import com.techlink.tecsup.data.repository.AuthRepository
import com.techlink.tecsup.data.repository.CharlasRepository
import com.techlink.tecsup.data.repository.ForoRepository
import com.techlink.tecsup.data.repository.MentoresRepository
import com.techlink.tecsup.data.repository.MetasRepository
import com.techlink.tecsup.data.repository.RecursosRepository
import com.techlink.tecsup.data.repository.PerfilRepository
import com.techlink.tecsup.data.repository.SesionesRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

// Contenedor sencillo de dependencias: aquí se crean una sola vez las piezas que comparten las pantallas.
class AppContainer(app: Application) {
    private val almacen = SesionStore(app)
    private val alcance = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    // El token en memoria, para que el interceptor lo lea sin esperar al disco.
    @Volatile private var token: String? = null
    private val conexion = ApiFactory.crear({ token }, { alcance.launch { almacen.borrar() } })

    val cliente = conexion.cliente
    val auth = AuthRepository(conexion.api, almacen)
    val perfil = PerfilRepository(conexion.api)
    val mentores = MentoresRepository(conexion.api)
    val sesiones = SesionesRepository(conexion.api)
    val metas = MetasRepository(conexion.api)
    val charlas = CharlasRepository(conexion.api)
    val foro = ForoRepository(conexion.api)
    val recursos = RecursosRepository(conexion.api, conexion.cliente, java.io.File(app.cacheDir, "recursos"))

    init {
        alcance.launch { almacen.sesion.collect { token = it?.token } }
    }
}

// Las fotos de perfil se piden con el mismo cliente que lleva el token de la sesión.
class TechLinkApp : Application(), SingletonImageLoader.Factory {
    lateinit var contenedor: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        contenedor = AppContainer(this)
    }

    override fun newImageLoader(context: PlatformContext): ImageLoader =
        ImageLoader.Builder(context)
            .components { add(OkHttpNetworkFetcherFactory(callFactory = { contenedor.cliente })) }
            .build()
}
