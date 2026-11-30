package com.techlink.tecsup.ui.home

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Scaffold
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.lifecycle.repeatOnLifecycle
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
import com.techlink.tecsup.ui.foro.PerfilUsuarioScreen
import com.techlink.tecsup.ui.foro.PerfilUsuarioViewModel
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
import com.techlink.tecsup.ui.sesiones.CalificacionObligatoria
import com.techlink.tecsup.ui.sesiones.CalificacionObligatoriaViewModel
import com.techlink.tecsup.ui.sesiones.SesionesScreen
import com.techlink.tecsup.ui.sesiones.SesionesViewModel
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.launch

private const val RUTA_MENTOR = "mentor/{id}?curso={curso}"
private const val RUTA_AGENDAR = "agendar/{id}?sesion={sesion}&curso={curso}&nombreCurso={nombreCurso}"

// Título de la barra de arriba según la pantalla en la que se está.
private fun tituloDe(ruta: String?): String = when {
    ruta == null -> "TechLink"
    ruta == RUTA_MENTOR -> "Mentor"
    ruta == RUTA_AGENDAR -> "Agendar"
    ruta.startsWith("foro/") -> "Consulta"
    ruta.startsWith("usuario/") -> "Perfil"
    ruta.startsWith("chat") -> "Chat"
    ruta.startsWith("recursos") -> "Recursos"
    else -> Seccion.entries.firstOrNull { it.ruta == ruta }?.titulo ?: "TechLink"
}

// Pantalla principal después de iniciar sesión: menú lateral con todas las secciones del rol, barra flotante con las más usadas,
// fondo de la web y la navegación entre pantallas.
@OptIn(kotlinx.coroutines.FlowPreview::class)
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
    // Pulso de actualización: cada 15 segundos (con la app a la vista) y al instante cuando el servidor avisa de algo.
    // Las pantallas lo usan para ponerse al día sin que toques nada; así lo que cambia en la web se ve aquí.
    // Mi perfil (foto incluida) se lee en cada pulso; las fotos de los demás se renuevan al volver a la app y cada 2 minutos.
    var versionFotos by remember { mutableStateOf("0") }
    var pulso by remember { mutableStateOf(0) }
    val ciclo = androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(ciclo) {
        ciclo.repeatOnLifecycle(androidx.lifecycle.Lifecycle.State.STARTED) {
            launch { app.eventos.avisosEnVivo.collect { pulso++; runCatching { app.perfil.obtener() } } }
            // Cambios hechos en la web o por otras personas: las pantallas se actualizan casi al instante (varios avisos seguidos se juntan en uno).
            launch { app.eventos.cambiosEnVivo.debounce(400).collect { pulso++ } }
            // Cambio de foto en vivo (desde la web u otro celular): se renueva al instante, sin esperar al pulso.
            launch {
                app.eventos.fotosEnVivo.collect { idDeQuien ->
                    versionFotos = System.currentTimeMillis().toString()
                    if (idDeQuien == usuario.id) runCatching { app.perfil.obtener() }
                }
            }
            var vuelta = 0
            while (true) {
                runCatching { app.perfil.obtener() }
                if (vuelta % 8 == 0) versionFotos = System.currentTimeMillis().toString()
                if (vuelta > 0) pulso++
                vuelta++
                kotlinx.coroutines.delay(15_000)
            }
        }
    }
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
        runCatching { com.techlink.tecsup.data.avisos.Push.registrar(app.api) }
    }
    DisposableEffect(Unit) {
        app.eventos.iniciar()
        onDispose { app.eventos.detener() }
    }
    LaunchedEffect(destinoInicial) {
        if (destinoInicial == "sesiones") ir(Seccion.Sesiones)
    }

    // Con el celular de lado, la barra de abajo pasa a un riel a la izquierda (si no, ocupa media pantalla).
    val horizontal = androidx.compose.ui.platform.LocalConfiguration.current.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE

    // Las pantallas internas cuentan como parte de la sección desde la que se abrieron.
    val seccionActiva: Seccion? = when {
        actual == RUTA_MENTOR || actual == RUTA_AGENDAR -> if (esMentor) Seccion.Sesiones else Seccion.Mentores
        actual == "postular" -> Seccion.MisDatos
        actual != null && (actual.startsWith("foro/") || actual.startsWith("usuario/")) -> Seccion.Foro
        actual != null && (actual.startsWith("chat") || actual.startsWith("recursos")) -> Seccion.Sesiones
        else -> Seccion.entries.firstOrNull { it.ruta == actual }
    }

    // Calificar es obligatorio al terminar una sesión: el estudiante califica a su mentor y el mentor le pone nota al estudiante.
    // La ventana no se puede cerrar; la sala de la sesión no se tapa (si la reunión se alarga, espera).
    val calificaciones = vm("calificaciones") { CalificacionObligatoriaViewModel(app.sesiones, esMentor) }
    LaunchedEffect(pulso) { calificaciones.cargar() }
    if (actual?.startsWith("chat") != true) CalificacionObligatoria(calificaciones, esMentor)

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

    CompositionLocalProvider(LocalEnLinea provides enLinea, com.techlink.tecsup.ui.common.LocalVersionFotos provides versionFotos, com.techlink.tecsup.ui.common.LocalPulso provides pulso) {
        ModalNavigationDrawer(
            drawerState = estadoMenu,
            drawerContent = {
                PanelLateral(
                    usuario = usuario,
                    tieneFoto = miPerfil?.tieneFoto ?: true,
                    versionFoto = miPerfil?.fotoActualizada,
                    secciones = menu.lateral.filter { it !in menu.barra }, // lo que ya está en la barra de abajo no se repite aquí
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
                    bottomBar = { if (!horizontal) BarraFlotante(menu.barra, seccionActiva) { ir(it) } },
                ) { margen ->
                    Row(Modifier.fillMaxSize().padding(margen)) {
                    if (horizontal) RielLateral(menu.barra, seccionActiva) { ir(it) }
                    Box(Modifier.weight(1f).fillMaxHeight()) {
                        NavHost(navController = navegador, startDestination = Seccion.Inicio.ruta) {
                            composable(Seccion.Inicio.ruta) {
                                InicioScreen(vm { InicioViewModel(app.sesiones, app.metas, esMentor) }, usuario, esMentor, abrirAgente = { agenteAbierto = true }) { ir(it) }
                            }

                            // HU-33: buscar mentores
                            composable(Seccion.Mentores.ruta) {
                                MentoresScreen(vm { MentoresViewModel(app.mentores) }) { idMentor, curso -> navegador.navigate("mentor/$idMentor?curso=${curso ?: -1}") }
                            }

                            // HU-34: perfil del mentor
                            composable(
                                RUTA_MENTOR,
                                arguments = listOf(navArgument("id") { type = NavType.IntType }, navArgument("curso") { type = NavType.IntType; defaultValue = -1 }),
                            ) { entrada ->
                                val id = entrada.arguments?.getInt("id") ?: return@composable
                                val cursoBuscado = entrada.arguments?.getInt("curso")?.takeIf { it > 0 }
                                MentorPerfilScreen(
                                    viewModel = vm("mentor$id") { MentorPerfilViewModel(app.mentores, id) },
                                    onVolver = { navegador.popBackStack() },
                                    onAgendar = { navegador.navigate("agendar/$it?curso=${cursoBuscado ?: -1}") },
                                )
                            }

                            // HU-35 y HU-36: agendar y reprogramar
                            composable(
                                RUTA_AGENDAR,
                                arguments = listOf(
                                    navArgument("id") { type = NavType.IntType },
                                    navArgument("sesion") { type = NavType.IntType; defaultValue = -1 },
                                    navArgument("curso") { type = NavType.IntType; defaultValue = -1 },
                                    navArgument("nombreCurso") { type = NavType.StringType; defaultValue = "" },
                                ),
                            ) { entrada ->
                                val id = entrada.arguments?.getInt("id") ?: return@composable
                                val sesion = entrada.arguments?.getInt("sesion")?.takeIf { it > 0 }
                                val cursoBuscado = entrada.arguments?.getInt("curso")?.takeIf { it > 0 }
                                val nombreCurso = entrada.arguments?.getString("nombreCurso")?.takeIf { it.isNotBlank() }
                                AgendarScreen(
                                    viewModel = vm("agendar$id-$sesion-$cursoBuscado-$nombreCurso") { AgendarViewModel(app.sesiones, app.mentores, id, sesion, cursoBuscado, nombreCurso) },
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
                                    onAgendarOtra = { idMentor, curso -> navegador.navigate("agendar/$idMentor?nombreCurso=${android.net.Uri.encode(curso.orEmpty())}") },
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
                            composable(Seccion.SerMentor.ruta) { SerMentorScreen(vm("sermentor") { SerMentorViewModel(app.postulacion, app.mentores, false) }, false) { ir(Seccion.Inicio) } }
                            composable("postular") { SerMentorScreen(vm("postularmas") { SerMentorViewModel(app.postulacion, app.mentores, true) }, true) { navegador.popBackStack() } }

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
                                ForoDetalleScreen(vm("consulta$id") { ForoDetalleViewModel(app.foro, id) }, { navegador.popBackStack() }) { navegador.navigate("usuario/$it") }
                            }

                            // Perfil de quien escribió en el foro
                            composable("usuario/{id}", arguments = listOf(navArgument("id") { type = NavType.IntType })) { entrada ->
                                val id = entrada.arguments?.getInt("id") ?: return@composable
                                PerfilUsuarioScreen(vm("usuario$id") { PerfilUsuarioViewModel(app.usuarios, id) }) { navegador.popBackStack() }
                            }

                            // HU-37: chat de la sesión
                            composable("chat/{id}", arguments = listOf(navArgument("id") { type = NavType.IntType })) { entrada ->
                                val id = entrada.arguments?.getInt("id") ?: return@composable
                                ChatScreen(vm("chat$id") { ChatViewModel(app.chat, id, app.contexto) }) { navegador.popBackStack() }
                            }

                            // HU-44: recursos de una sesión
                            composable("recursos/{id}", arguments = listOf(navArgument("id") { type = NavType.IntType })) { entrada ->
                                val id = entrada.arguments?.getInt("id") ?: return@composable
                                RecursosScreen(vm("recursos$id") { RecursosViewModel(app.recursos, id) }, esMentor) { navegador.popBackStack() }
                            }

                        }

                        // El botón de LlamaLink flota sobre las pantallas principales del estudiante, encima de la barra de abajo.
                        val enPrincipal = actual != null && !actual.startsWith("chat") && !actual.startsWith("agendar") && !actual.startsWith("foro/") && !actual.startsWith("usuario/") && !actual.startsWith("recursos")
                        if (!esMentor && enPrincipal) {
                            BotonLlama({ agenteAbierto = true }, Modifier.align(Alignment.BottomEnd).padding(end = 16.dp, bottom = 10.dp))
                        }
                    }
                    }
                }
            }
        }
    }
}

