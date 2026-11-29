package com.techlink.tecsup.ui.home

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.techlink.tecsup.data.remote.UsuarioSesion

// Pantalla principal después de iniciar sesión: barra inferior con las secciones de su rol. Cada sección se irá llenando
// con las siguientes historias de usuario (por ahora muestran su nombre).
@Composable
fun HomeScreen(usuario: UsuarioSesion, onCerrarSesion: () -> Unit) {
    val navegador = rememberNavController()
    val menu = menuDe(usuario.rol)
    val actual = navegador.currentBackStackEntryAsState().value?.destination?.route
    var masAbierto by remember { mutableStateOf(false) }

    fun ir(seccion: Seccion) = navegador.navigate(seccion.ruta) {
        popUpTo(Seccion.Inicio.ruta)
        launchSingleTop = true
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
                        selected = actual == s.ruta,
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
        NavHost(
            navController = navegador,
            startDestination = Seccion.Inicio.ruta,
            modifier = Modifier.padding(margen),
        ) {
            (menu.principales + menu.mas).forEach { s ->
                composable(s.ruta) {
                    if (s == Seccion.Perfil) PerfilTemporal(usuario, onCerrarSesion) else Marcador(s, usuario)
                }
            }
        }
    }
}

// Pantalla provisional de cada sección, hasta que se construya con su historia de usuario.
@Composable
private fun Marcador(seccion: Seccion, usuario: UsuarioSesion) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(seccion.titulo, fontSize = 26.sp, fontWeight = FontWeight.ExtraBold)
            Text(
                if (seccion == Seccion.Inicio) "Hola, ${usuario.nombres.substringBefore(' ')}" else "Próximamente",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

// Perfil mínimo: permite ver quién inició sesión y cerrar la sesión. La edición completa es la HU-32.
@Composable
private fun PerfilTemporal(usuario: UsuarioSesion, onCerrarSesion: () -> Unit) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("${usuario.nombres} ${usuario.apellidos}", fontSize = 22.sp, fontWeight = FontWeight.Bold)
            Text(usuario.correoInstitucional, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                if (usuario.rol == "MENTOR") "Mentor" else "Estudiante",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(bottom = 20.dp),
            )
            Text(
                "Cerrar sesión",
                fontWeight = FontWeight.SemiBold,
                modifier = Modifier.clickable(onClick = onCerrarSesion).padding(12.dp),
            )
        }
    }
}
