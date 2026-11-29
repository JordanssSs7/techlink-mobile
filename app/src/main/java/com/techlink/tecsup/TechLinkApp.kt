package com.techlink.tecsup

import android.app.Application
import com.techlink.tecsup.data.local.SesionStore
import com.techlink.tecsup.data.remote.ApiFactory
import com.techlink.tecsup.data.repository.AuthRepository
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
    val api = ApiFactory.crear { token }
    val auth = AuthRepository(api, almacen)

    init {
        alcance.launch { almacen.sesion.collect { token = it?.token } }
    }
}

class TechLinkApp : Application() {
    lateinit var contenedor: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        contenedor = AppContainer(this)
    }
}
