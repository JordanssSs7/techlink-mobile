package com.techlink.tecsup.ui.home

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.EventNote
import androidx.compose.material.icons.outlined.Flag
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.People
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.Videocam
import androidx.compose.ui.graphics.vector.ImageVector

// Cada sección de la app. Las que ve cada rol salen de las mismas que tiene la web.
enum class Seccion(val ruta: String, val titulo: String, val icono: ImageVector) {
    Inicio("inicio", "Inicio", Icons.Outlined.Home),
    Sesiones("sesiones", "Sesiones", Icons.Outlined.EventNote),
    Mentores("mentores", "Mentores", Icons.Outlined.People),
    Charlas("charlas", "Charlas", Icons.Outlined.Videocam),
    Calendario("calendario", "Calendario", Icons.Outlined.CalendarMonth),
    Metas("metas", "Metas", Icons.Outlined.Flag),
    Estadisticas("estadisticas", "Estadísticas", Icons.Outlined.BarChart),
    Foro("foro", "Foro", Icons.Outlined.ChatBubbleOutline),
    Perfil("perfil", "Perfil", Icons.Outlined.Person),
    SerMentor("ser-mentor", "Ser mentor", Icons.Outlined.School),
    MisDatos("mis-datos", "Mis datos", Icons.Outlined.Badge),
    Ayuda("ayuda", "Ayuda", Icons.AutoMirrored.Outlined.HelpOutline),
}

/**
 * Las secciones de cada rol. "barra" son las 5 de la barra de abajo (lo que más se usa) y "lateral" son todas, en el menú
 * lateral que se abre con el botón de arriba. El agente LlamaLink es solo de estudiantes (burbuja flotante, no es una sección).
 */
data class MenuPorRol(val barra: List<Seccion>, val lateral: List<Seccion>)

fun menuDe(rol: String): MenuPorRol = when (rol) {
    "MENTOR" -> MenuPorRol(
        barra = listOf(Seccion.Inicio, Seccion.Sesiones, Seccion.Charlas, Seccion.Foro, Seccion.Perfil),
        lateral = listOf(Seccion.Inicio, Seccion.Sesiones, Seccion.Charlas, Seccion.Calendario, Seccion.Metas, Seccion.Estadisticas, Seccion.Foro, Seccion.MisDatos, Seccion.Perfil, Seccion.Ayuda),
    )
    else -> MenuPorRol(
        barra = listOf(Seccion.Inicio, Seccion.Mentores, Seccion.Sesiones, Seccion.Foro, Seccion.Perfil),
        lateral = listOf(Seccion.Inicio, Seccion.Mentores, Seccion.Sesiones, Seccion.Charlas, Seccion.Calendario, Seccion.Metas, Seccion.Foro, Seccion.SerMentor, Seccion.Perfil, Seccion.Ayuda),
    )
}
