package com.techlink.tecsup.ui.home

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.techlink.tecsup.data.avisos.Avisos
import com.techlink.tecsup.data.remote.UsuarioSesion
import com.techlink.tecsup.ui.agendar.AgendarScreen
import com.techlink.tecsup.ui.agendar.AgendarViewModel
import com.techlink.tecsup.ui.agente.AgenteChatPanel
import com.techlink.tecsup.ui.agente.AgenteViewModel
import com.techlink.tecsup.ui.agente.BotonLlama
import com.techlink.tecsup.ui.charlas.CharlasScreen
import com.techlink.tecsup.ui.charlas.CharlasViewModel
import com.techlink.tecsup.ui.chat.ChatScreen
import com.techlink.tecsup.ui.chat.ChatViewModel
import com.techlink.tecsup.ui.ayuda.AyudaScreen
import com.techlink.tecsup.ui.ayuda.AyudaViewModel
import com.techlink.tecsup.ui.calendario.CalendarioScreen
import com.techlink.tecsup.ui.calendario.CalendarioViewModel
import com.techlink.tecsup.ui.common.LocalEnLinea
import com.techlink.tecsup.ui.estadisticas.EstadisticasScreen
import com.techlink.tecsup.ui.estadisticas.EstadisticasViewModel
import com.techlink.tecsup.ui.mentoria.PerfilMentorScreen
import com.techlink.tecsup.ui.mentoria.PerfilMentorViewModel
import com.techlink.tecsup.ui.mentoria.SerMentorScreen
import com.techlink.tecsup.ui.mentoria.SerMentorViewModel
import com.techlink.tecsup.ui.metas.MetasMentorScreen
import com.techlink.tecsup.ui.metas.MetasMentorViewModel
import com.techlink.tecsup.ui.common.contenedor
import com.techlink.tecsup.ui.common.vm
import com.techlink.tecsup.ui.foro.ForoDetalleScreen
import com.techlink.tecsup.ui.foro.ForoDetalleViewModel
import com.techlink.tecsup.ui.foro.ForoScreen
import com.techlink.tecsup.ui.foro.ForoViewModel
import com.techlink.tecsup.ui.mentores.MentorPerfilScreen
import com.techlink.tecsup.ui.mentores.MentorPerfilViewModel
import com.techlink.tecsup.ui.mentores.MentoresScreen
import com.techlink.tecsup.ui.mentores.MentoresViewModel
import com.techlink.tecsup.ui.metas.MetasScreen
import com.techlink.tecsup.ui.metas.MetasViewModel
import com.techlink.tecsup.ui.perfil.PerfilScreen
import com.techlink.tecsup.ui.perfil.PerfilViewModel
import com.techlink.tecsup.ui.recursos.RecursosScreen
import com.techlink.tecsup.ui.recursos.RecursosViewModel
import com.techlink.tecsup.ui.sesiones.CalificarDialog
import com.techlink.tecsup.ui.sesiones.PendientesViewModel
import com.techlink.tecsup.ui.sesiones.SesionesScreen
import com.techlink.tecsup.ui.sesiones.SesionesViewModel
import kotlinx.coroutines.launch

private const val RUTA_MENTOR = "mentor/{id}"
private const val RUTA_AGENDAR = "agendar/{id}?sesion={sesion}"

// Título de la barra de arriba según la pantalla en la que se está.
private fun tituloDe(ruta: String?): String = when {
    ruta == null -> "TechLink"
    ruta == RUTA_MENTOR -> "Mentor"
    ruta == RUTA_AGENDAR -> "Agendar"
    ruta.startsWith("foro/") -> "Consulta"
    ruta.startsWith("chat") -> "Chat"
    ruta.startsWith("recursos") -> "Recursos"
    else -> Seccion.entries.firstOrNull { it.ruta == ruta }?.titulo ?: "TechLink"
}

// Pantalla principal después de iniciar sesión: menú lateral con todas las secciones del rol, barra flotante con las más usadas,
// fondo de la web y la navegación entre pantallas.
@Composable
fun HomeScreen(usuario: UsuarioSesion, destinoInicial: String? = null, onCerrarSesion: () -> Unit) {
    val app = contenedor()
    val navegador = rememberNavController()
    val menu = menuDe(usuario.rol)
    val esMentor = usuario.rol == "MENTOR"
    val actual = navegador.currentBackStackEntryAsState().value?.destination?.route
    var agenteAbierto by remember { mutableStateOf(false) }
    val agente = vm("agente") { AgenteViewModel(app.mentores, app.chatsAgente, usuario.id) }
    val enLinea by app.eventos.enLinea.collectAsState()
    val miPerfil by app.perfil.mio.collectAsState()
    LaunchedEffect(Unit) { runCatching { app.perfil.obtener() } }
    val estadoMenu = rememberDrawerState(DrawerValue.Closed)
    val alcance = rememberCoroutineScope()

    fun ir(seccion: Seccion) = navegador.navigate(seccion.ruta) {
        popUpTo(Seccion.Inicio.ruta)
        launchSingleTop = true
    }

    // HU-39: avisos del sistema. Se pide el permiso para notificar, se escucha al servidor en vivo y se abre donde indica el aviso.
    val contexto = LocalContext.current
    val permisoAvisos = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {}
    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= 33 && !Avisos.puedeAvisar(contexto)) permisoAvisos.launch(Manifest.permission.POST_NOTIFICATIONS)
        app.avisos.revisar()
    }
    DisposableEffect(Unit) {
        app.eventos.iniciar()
        onDispose { app.eventos.detener() }
    }
    LaunchedEffect(destinoInicial) {
        if (destinoInicial == "sesiones") ir(Seccion.Sesiones)
    }

    // Las pantallas internas cuentan como parte de la sección desde la que se abrieron.
    val seccionActiva: Seccion? = when {
        actual == RUTA_MENTOR || actual == RUTA_AGENDAR -> if (esMentor) Seccion.Sesiones else Seccion.Mentores
        actual == "postular" -> Seccion.MisDatos
        actual != null && (actual.startsWith("foro/")) -> Seccion.Foro
        actual != null && (actual.startsWith("chat") || actual.startsWith("recursos")) -> Seccion.Sesiones
        else -> Seccion.entries.firstOrNull { it.ruta == actual }
    }

    // HU-38: al entrar, el estudiante califica las sesiones que ya terminaron.
    if (!esMentor) {
        val pendientes = vm("pendientes") { PendientesViewModel(app.sesiones) }
        val pendiente by pendientes.pendiente.collectAsState()
        pendiente?.let { p ->
            CalificarDialog(
                titulo = "¿Cómo te fue con ${p.contraparte}?",
                onCancelar = pendientes::ahoraNo,
                onEnviar = { estrellas, comentario -> pendientes.calificar(estrellas, comentario) {} },
            )
        }
    }

    // HU-33: LlamaLink, el agente de IA, solo para estudiantes. Sus recomendaciones llevan al perfil del mentor o a agendar.
    if (!esMentor && agenteAbierto) {
        AgenteChatPanel(
            viewModel = agente,
            nombre = usuario.nombres.substringBefore(' '),
            onCerrar = { agenteAbierto = false },
            onVerMentor = { agenteAbierto = false; navegador.navigate("mentor/$it") },
            onAgendar = { agenteAbierto = false; navegador.navigate("agendar/$it") },
        )
    }

    CompositionLocalProvider(LocalEnLinea provides enLinea) {
        ModalNavigationDrawer(
            drawerState = estadoMenu,
            drawerContent = {
                PanelLateral(
                    usuario = usuario,
                    tieneFoto = miPerfil?.tieneFoto ?: true,
                    versionFoto = miPerfil?.fotoActualizada,
                    secciones = menu.lateral,
                    activa = seccionActiva,
                    onElegir = { alcance.launch { estadoMenu.close() }; ir(it) },
                    onCerrarSesion = { alcance.launch { estadoMenu.close() }; onCerrarSesion() },
                )
            },
        ) {
            Box(Modifier.fillMaxSize()) {
                FondoTextura()
                Scaffold(
                    containerColor = Color.Transparent,
                    topBar = {
                        BarraSuperior(
                            titulo = tituloDe(actual),
                            usuario = usuario,
                            tieneFoto = miPerfil?.tieneFoto ?: true,
                            versionFoto = miPerfil?.fotoActualizada,
                            onMenu = { alcance.launch { estadoMenu.open() } },
                            onPerfil = { ir(Seccion.Perfil) },
                        )
                    },
                    bottomBar = { BarraFlotante(menu.barra, seccionActiva) { ir(it) } },
                ) { margen ->
                    Box(Modifier.padding(margen)) {
                        NavHost(navController = navegador, startDestination = Seccion.Inicio.ruta) {
                            composable(Seccion.Inicio.ruta) {
                                InicioScreen(vm { InicioViewModel(app.sesiones, app.metas, esMentor) }, usuario, esMentor, abrirAgente = { agenteAbierto = true }) { ir(it) }
                            }

                            // HU-33: buscar mentores
                            composable(Seccion.Mentores.ruta) {
                                MentoresScreen(vm { MentoresViewModel(app.mentores) }) { navegador.navigate("mentor/$it") }
                            }

                            // HU-34: perfil del mentor
                            composable(RUTA_MENTOR, arguments = listOf(navArgument("id") { type = NavType.IntType })) { entrada ->
                                val id = entrada.arguments?.getInt("id") ?: return@composable
                                MentorPerfilScreen(
                                    viewModel = vm("mentor$id") { MentorPerfilViewModel(app.mentores, id) },
                                    onVolver = { navegador.popBackStack() },
                                    onAgendar = { navegador.navigate("agendar/$it") },
                                )
                            }

                            // HU-35 y HU-36: agendar y reprogramar
                            composable(
                                RUTA_AGENDAR,
                                arguments = listOf(
                                    navArgument("id") { type = NavType.IntType },
                                    navArgument("sesion") { type = NavType.IntType; defaultValue = -1 },
                                ),
                            ) { entrada ->
                                val id = entrada.arguments?.getInt("id") ?: return@composable
                                val sesion = entrada.arguments?.getInt("sesion")?.takeIf { it > 0 }
                                AgendarScreen(
                                    viewModel = vm("agendar$id-$sesion") { AgendarViewModel(app.sesiones, app.mentores, id, sesion) },
                                    onVolver = { navegador.popBackStack() },
                                    onVerSesiones = { ir(Seccion.Sesiones) },
                                )
                            }

                            // HU-36 y HU-38: mis sesiones
                            composable(Seccion.Sesiones.ruta) {
                                SesionesScreen(
                                    viewModel = vm { SesionesViewModel(app.sesiones) },
                                    esMentor = esMentor,
                                    onReprogramar = { idMentor, idSesion -> navegador.navigate("agendar/$idMentor?sesion=$idSesion") },
                                    onRecursos = { navegador.navigate("recursos/$it") },
                                    onChat = { navegador.navigate("chat/$it") },
                                )
                            }

                            // HU-32: perfil
                            composable(Seccion.Perfil.ruta) {
                                PerfilScreen(vm { PerfilViewModel(app.perfil) }, onCerrarSesion)
                            }

                            // HU-40: metas semanales (estudiante) y metas que asigna el mentor
                            composable(Seccion.Metas.ruta) {
                                if (esMentor) MetasMentorScreen(vm { MetasMentorViewModel(app.metasMentor, app.mentores) }) else MetasScreen(vm { MetasViewModel(app.metas) })
                            }

                            // Calendario de sesiones y charlas
                            composable(Seccion.Calendario.ruta) { CalendarioScreen(vm { CalendarioViewModel(app.calendario) }) }

                            // Estadísticas y constancia del mentor
                            composable(Seccion.Estadisticas.ruta) { EstadisticasScreen(vm { EstadisticasViewModel(app.estadisticas) }) }

                            // Ser mentor (estudiante) y postular a más cursos (mentor)
                            composable(Seccion.SerMentor.ruta) { SerMentorScreen(vm("sermentor") { SerMentorViewModel(app.postulacion, app.mentores, false) }, false) }
                            composable("postular") { SerMentorScreen(vm("postularmas") { SerMentorViewModel(app.postulacion, app.mentores, true) }, true) }

                            // Mis datos de mentor: especialidad, fortalezas, cursos y disponibilidad
                            composable(Seccion.MisDatos.ruta) { PerfilMentorScreen(vm { PerfilMentorViewModel(app.perfilMentor) }) { navegador.navigate("postular") } }

                            // Centro de ayuda
                            composable(Seccion.Ayuda.ruta) { AyudaScreen(vm { AyudaViewModel(app.ayuda) }) }

                            // HU-41: charlas virtuales
                            composable(Seccion.Charlas.ruta) { CharlasScreen(vm { CharlasViewModel(app.charlas) }) }

                            // HU-43: foro de consultas
                            composable(Seccion.Foro.ruta) {
                                ForoScreen(vm { ForoViewModel(app.foro, app.mentores) }) { navegador.navigate("foro/$it") }
                            }
                            composable("foro/{id}", arguments = listOf(navArgument("id") { type = NavType.IntType })) { entrada ->
                                val id = entrada.arguments?.getInt("id") ?: return@composable
                                ForoDetalleScreen(vm("consulta$id") { ForoDetalleViewModel(app.foro, id) }) { navegador.popBackStack() }
                            }

                            // HU-37: chat de la sesión
                            composable("chat/{id}", arguments = listOf(navArgument("id") { type = NavType.IntType })) { entrada ->
                                val id = entrada.arguments?.getInt("id") ?: return@composable
                                ChatScreen(vm("chat$id") { ChatViewModel(app.chat, id) }) { navegador.popBackStack() }
                            }

                            // HU-44: recursos de una sesión
                            composable("recursos/{id}", arguments = listOf(navArgument("id") { type = NavType.IntType })) { entrada ->
                                val id = entrada.arguments?.getInt("id") ?: return@composable
                                RecursosScreen(vm("recursos$id") { RecursosViewModel(app.recursos, id) }, esMentor) { navegador.popBackStack() }
                            }

                        }

                        // El botón de LlamaLink flota sobre las pantallas principales del estudiante, encima de la barra de abajo.
                        val enPrincipal = actual != null && !actual.startsWith("chat") && !actual.startsWith("agendar") && !actual.startsWith("foro/") && !actual.startsWith("recursos")
                        if (!esMentor && enPrincipal) {
                            BotonLlama({ agenteAbierto = true }, Modifier.align(Alignment.BottomEnd).padding(end = 16.dp, bottom = 10.dp))
                        }
                    }
                }
            }
        }
    }
}

