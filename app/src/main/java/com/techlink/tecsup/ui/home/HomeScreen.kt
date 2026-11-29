package com.techlink.tecsup.ui.home

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

import android.Manifest
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.techlink.tecsup.data.avisos.Avisos
import com.techlink.tecsup.data.remote.UsuarioSesion
import com.techlink.tecsup.ui.chat.ChatScreen
import com.techlink.tecsup.ui.chat.ChatViewModel
import com.techlink.tecsup.ui.agendar.AgendarScreen
import com.techlink.tecsup.ui.agente.AgenteChatPanel
import com.techlink.tecsup.ui.agente.AgenteViewModel
import com.techlink.tecsup.ui.agente.BotonLlama
import com.techlink.tecsup.ui.agendar.AgendarViewModel
import com.techlink.tecsup.ui.charlas.CharlasScreen
import com.techlink.tecsup.ui.charlas.CharlasViewModel
import com.techlink.tecsup.ui.common.Encabezado
import com.techlink.tecsup.ui.foro.ForoDetalleScreen
import com.techlink.tecsup.ui.foro.ForoDetalleViewModel
import com.techlink.tecsup.ui.foro.ForoScreen
import com.techlink.tecsup.ui.foro.ForoViewModel
import com.techlink.tecsup.ui.metas.MetasScreen
import com.techlink.tecsup.ui.metas.MetasViewModel
import com.techlink.tecsup.ui.recursos.RecursosScreen
import com.techlink.tecsup.ui.recursos.RecursosViewModel
import com.techlink.tecsup.ui.common.Tarjeta
import com.techlink.tecsup.ui.common.contenedor
import com.techlink.tecsup.ui.common.vm
import com.techlink.tecsup.ui.mentores.MentorPerfilScreen
import com.techlink.tecsup.ui.mentores.MentorPerfilViewModel
import com.techlink.tecsup.ui.mentores.MentoresScreen
import com.techlink.tecsup.ui.mentores.MentoresViewModel
import com.techlink.tecsup.ui.perfil.PerfilScreen
import com.techlink.tecsup.ui.perfil.PerfilViewModel
import com.techlink.tecsup.ui.sesiones.CalificarDialog
import com.techlink.tecsup.ui.sesiones.PendientesViewModel
import com.techlink.tecsup.ui.sesiones.SesionesScreen
import com.techlink.tecsup.ui.sesiones.SesionesViewModel
import com.techlink.tecsup.ui.theme.Plomo600

private const val RUTA_MENTOR = "mentor/{id}"
private const val RUTA_AGENDAR = "agendar/{id}?sesion={sesion}"

// Pantalla principal después de iniciar sesión: barra inferior con las secciones de su rol y la navegación entre pantallas.
@Composable
fun HomeScreen(usuario: UsuarioSesion, destinoInicial: String? = null, onCerrarSesion: () -> Unit) {
    val app = contenedor()
    val navegador = rememberNavController()
    val menu = menuDe(usuario.rol)
    val esMentor = usuario.rol == "MENTOR"
    val actual = navegador.currentBackStackEntryAsState().value?.destination?.route
    var masAbierto by remember { mutableStateOf(false) }
    var agenteAbierto by remember { mutableStateOf(false) }
    val agente = vm("agente") { AgenteViewModel(app.mentores) }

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
    fun seleccionada(s: Seccion) = actual == s.ruta ||
        (s == Seccion.Mentores && (actual == RUTA_MENTOR || actual == RUTA_AGENDAR)) ||
        (s == Seccion.Sesiones && actual == RUTA_AGENDAR && esMentor)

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

    Scaffold(
        bottomBar = {
            NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                val colores = NavigationBarItemDefaults.colors(
                    selectedIconColor = MaterialTheme.colorScheme.onPrimary,
                    selectedTextColor = MaterialTheme.colorScheme.onSurface,
                    indicatorColor = MaterialTheme.colorScheme.primary,
                )
                menu.principales.forEach { s ->
                    NavigationBarItem(
                        selected = seleccionada(s),
                        onClick = { ir(s) },
                        icon = { Icon(s.icono, contentDescription = s.titulo) },
                        label = { Text(s.titulo, fontSize = 11.sp, maxLines = 1) },
                        colors = colores,
                    )
                }
                NavigationBarItem(
                    selected = menu.mas.any { it.ruta == actual },
                    onClick = { masAbierto = true },
                    icon = {
                        Box {
                            Icon(Icons.Outlined.MoreHoriz, contentDescription = "Más secciones")
                            DropdownMenu(expanded = masAbierto, onDismissRequest = { masAbierto = false }) {
                                menu.mas.forEach { s ->
                                    DropdownMenuItem(
                                        text = { Text(s.titulo) },
                                        leadingIcon = { Icon(s.icono, contentDescription = null) },
                                        onClick = { masAbierto = false; ir(s) },
                                    )
                                }
                            }
                        }
                    },
                    label = { Text("Más", fontSize = 11.sp) },
                    colors = colores,
                )
            }
        },
    ) { margen ->
        Box(Modifier.padding(margen)) {
        NavHost(
            navController = navegador,
            startDestination = Seccion.Inicio.ruta,
        ) {
            composable(Seccion.Inicio.ruta) {
                InicioScreen(usuario, esMentor, abrirAgente = { agenteAbierto = true }) { ir(it) }
            }

            // HU-33: buscar mentores y recomendaciones de la IA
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

            // HU-40: metas semanales (del estudiante)
            composable(Seccion.Metas.ruta) {
                if (esMentor) Proximamente(Seccion.Metas) else MetasScreen(vm { MetasViewModel(app.metas) })
            }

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
                RecursosScreen(vm("recursos$id") { RecursosViewModel(app.recursos, id) }) { navegador.popBackStack() }
            }

            // El resto de secciones se construyen con las siguientes historias de usuario.
            listOf(Seccion.Calendario, Seccion.Estadisticas).forEach { s ->
                composable(s.ruta) { Proximamente(s) }
            }
        }

        // El botón de LlamaLink flota sobre las pantallas principales del estudiante.
        val enPrincipal = actual != null && !actual.startsWith("chat") && !actual.startsWith("agendar") && !actual.startsWith("foro/") && !actual.startsWith("recursos")
        if (!esMentor && enPrincipal) {
            BotonLlama({ agenteAbierto = true }, Modifier.align(Alignment.BottomEnd).padding(end = 16.dp, bottom = 16.dp))
        }
        }
    }
}

// Inicio: saludo y accesos rápidos a lo más usado de cada rol.
@Composable
private fun InicioScreen(usuario: UsuarioSesion, esMentor: Boolean, abrirAgente: () -> Unit, irA: (Seccion) -> Unit) {
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 24.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Encabezado("Hola, ${usuario.nombres.substringBefore(' ')}", if (esMentor) "Portal del mentor" else "Portal del estudiante")
        if (esMentor) {
            Atajo("Mis sesiones", "Acepta solicitudes y revisa tus mentorías.") { irA(Seccion.Sesiones) }
            Atajo("Mi perfil", "Cuenta quién eres a los estudiantes.") { irA(Seccion.Perfil) }
        } else {
            Atajo("Buscar un mentor", "Filtra por curso y calificación.") { irA(Seccion.Mentores) }
            Atajo("LlamaLink", "Cuéntame qué necesitas y te recomiendo al mejor mentor.") { abrirAgente() }
            Atajo("Mis sesiones", "Reprograma, cancela o califica tus mentorías.") { irA(Seccion.Sesiones) }
            Atajo("Metas", "Marca tus metas de la semana y mira tu avance.") { irA(Seccion.Metas) }
            Atajo("Charlas", "Inscríbete y agrégalas al calendario de tu celular.") { irA(Seccion.Charlas) }
            Atajo("Foro", "Pregunta y responde por curso.") { irA(Seccion.Foro) }
        }
    }
}

@Composable
private fun Atajo(titulo: String, texto: String, onClick: () -> Unit) {
    Tarjeta(onClick = onClick) {
        Text(titulo, fontWeight = FontWeight.Bold, fontSize = 15.sp)
        Text(texto, fontSize = 12.sp, color = Plomo600, modifier = Modifier.padding(top = 4.dp))
    }
}

@Composable
private fun Proximamente(seccion: Seccion) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(seccion.titulo, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold)
            Text("Próximamente", color = Plomo600)
        }
    }
}
