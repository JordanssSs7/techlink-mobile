package com.techlink.tecsup

import android.app.Application
import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import com.techlink.tecsup.data.avisos.AvisosRepository
import com.techlink.tecsup.data.avisos.EventosEnVivo
import com.techlink.tecsup.data.local.CacheLocal
import com.techlink.tecsup.data.local.SesionStore
import com.techlink.tecsup.data.remote.ApiFactory
import com.techlink.tecsup.data.repository.AuthRepository
import com.techlink.tecsup.data.repository.AyudaRepository
import com.techlink.tecsup.data.repository.CalendarioRepository
import com.techlink.tecsup.data.repository.EstadisticasRepository
import com.techlink.tecsup.data.repository.MetasMentorRepository
import com.techlink.tecsup.data.repository.PerfilMentorRepository
import com.techlink.tecsup.data.repository.PostulacionRepository
import com.techlink.tecsup.data.repository.CharlasRepository
import com.techlink.tecsup.data.repository.ChatRepository
import com.techlink.tecsup.data.repository.ForoRepository
import com.techlink.tecsup.data.repository.MentoresRepository
import com.techlink.tecsup.data.repository.MetasRepository
import com.techlink.tecsup.data.repository.PerfilRepository
import com.techlink.tecsup.data.repository.RecursosRepository
import com.techlink.tecsup.data.repository.SesionesRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

// Contenedor sencillo de dependencias: aquí se crean una sola vez las piezas que comparten las pantallas.
class AppContainer(private val app: Application) {
    val contexto: Context get() = app

    private val almacen = SesionStore(app)
    private val cache = CacheLocal(app)
    private val alcance = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    // El token en memoria, para que el interceptor lo lea sin esperar al disco.
    @Volatile private var token: String? = null
    private val conexion = ApiFactory.crear({ token }, { alcance.launch { almacen.borrar(); cache.borrarTodo() } })

    /** Para las pocas llamadas que se hacen fuera de un repositorio (registro del celular para las notificaciones push). */
    val api get() = conexion.api

    val cliente = conexion.cliente
    val auth = AuthRepository(conexion.api, almacen, cache)
    val perfil = PerfilRepository(conexion.api)
    val mentores = MentoresRepository(conexion.api)
    val sesiones = SesionesRepository(conexion.api, cache)
    val metas = MetasRepository(conexion.api, cache)
    val charlas = CharlasRepository(conexion.api)
    val foro = ForoRepository(conexion.api)
    val recursos = RecursosRepository(conexion.api, conexion.cliente, java.io.File(app.cacheDir, "recursos"))
    val chat = ChatRepository(conexion.api, conexion.cliente)
    val postulacion = PostulacionRepository(conexion.api)
    val usuarios = com.techlink.tecsup.data.repository.UsuariosRepository(conexion.api)
    val chatsAgente = com.techlink.tecsup.data.repository.ChatsAgenteRepository(cache, conexion.api)
    val ayuda = AyudaRepository(conexion.api)
    val calendario = CalendarioRepository(conexion.api)
    val metasMentor = MetasMentorRepository(conexion.api)
    val perfilMentor = PerfilMentorRepository(conexion.api)
    val estadisticas = EstadisticasRepository(conexion.api, recursos)
    val avisos = AvisosRepository(conexion.api, almacen, app)
    val eventos = EventosEnVivo(conexion.cliente, conexion.api, alcance) { avisos.revisar() }

    init {
        alcance.launch { almacen.sesion.collect { token = it?.token } }
        sincronizarAlVolverInternet()
    }

    /** Carga el token guardado (la tarea de avisos en segundo plano puede correr antes de que la app lo haya leído). */
    suspend fun asegurarSesion(): Boolean {
        val sesion = almacen.sesion.first() ?: return false
        token = sesion.token
        return true
    }

    // HU-42: apenas vuelve internet, se envían al servidor los cambios hechos sin conexión.
    private fun sincronizarAlVolverInternet() {
        val gestor = app.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        gestor.registerDefaultNetworkCallback(object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                alcance.launch { runCatching { metas.sincronizar() } }
            }
        })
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
