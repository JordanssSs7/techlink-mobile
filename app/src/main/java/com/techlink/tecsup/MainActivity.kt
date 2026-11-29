package com.techlink.tecsup

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.techlink.tecsup.data.avisos.AvisosWorker
import com.techlink.tecsup.data.avisos.EXTRA_DESTINO
import com.techlink.tecsup.data.local.Sesion
import com.techlink.tecsup.ui.home.HomeScreen
import com.techlink.tecsup.ui.login.LoginScreen
import com.techlink.tecsup.ui.login.LoginViewModel
import com.techlink.tecsup.ui.theme.TechLinkTheme
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit

class MainActivity : ComponentActivity() {
    // A dónde abrir la app cuando se toca un aviso (por ejemplo, "sesiones").
    private var destino by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        destino = intent?.getStringExtra(EXTRA_DESTINO)
        programarRevisionDeAvisos()
        val contenedor = (application as TechLinkApp).contenedor
        setContent {
            TechLinkTheme {
                Raiz(contenedor, destino)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        destino = intent.getStringExtra(EXTRA_DESTINO)
    }

    // HU-39: aunque la app esté cerrada, cada 15 minutos (lo mínimo que permite Android) se buscan avisos nuevos.
    private fun programarRevisionDeAvisos() {
        val tarea = PeriodicWorkRequestBuilder<AvisosWorker>(15, TimeUnit.MINUTES)
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .build()
        WorkManager.getInstance(this).enqueueUniquePeriodicWork("avisos", ExistingPeriodicWorkPolicy.KEEP, tarea)
    }
}

// Decide qué pantalla mostrar según la sesión guardada: sin sesión, el inicio de sesión; con sesión, la pantalla de su rol.
@Composable
private fun Raiz(contenedor: AppContainer, destino: String?) {
    var cargada by remember { mutableStateOf(false) }
    var sesion by remember { mutableStateOf<Sesion?>(null) }
    val alcance = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        contenedor.auth.sesion.collect {
            sesion = it
            cargada = true
        }
    }

    when {
        !cargada -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
        sesion == null -> {
            val vm: LoginViewModel = viewModel(factory = LoginViewModel.Fabrica(contenedor.auth))
            LoginScreen(vm)
        }
        else -> HomeScreen(
            usuario = sesion!!.usuario,
            destinoInicial = destino,
            onCerrarSesion = { alcance.launch { contenedor.auth.cerrarSesion() } },
        )
    }
}
