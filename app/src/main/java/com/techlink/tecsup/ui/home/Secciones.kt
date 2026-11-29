package com.techlink.tecsup.ui.home

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.BarChart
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
    Sesiones("sesiones", "Mis sesiones", Icons.Outlined.EventNote),
    Mentores("mentores", "Mentores", Icons.Outlined.People),
    Charlas("charlas", "Charlas", Icons.Outlined.Videocam),
    Calendario("calendario", "Calendario", Icons.Outlined.CalendarMonth),
    Metas("metas", "Metas", Icons.Outlined.Flag),
    Estadisticas("estadisticas", "Estadísticas", Icons.Outlined.BarChart),
    Foro("foro", "Foro", Icons.Outlined.ChatBubbleOutline),
    Asistente("asistente", "LlamaLink", Icons.Outlined.AutoAwesome),
    Perfil("perfil", "Perfil", Icons.Outlined.Person),
}

// Menú inferior (lo principal) y menú "Más" (el resto), según el rol. El agente LlamaLink es solo de estudiantes.
data class MenuPorRol(val principales: List<Seccion>, val mas: List<Seccion>)

fun menuDe(rol: String): MenuPorRol = when (rol) {
    "MENTOR" -> MenuPorRol(
        principales = listOf(Seccion.Inicio, Seccion.Sesiones, Seccion.Foro, Seccion.Perfil),
        mas = listOf(Seccion.Charlas, Seccion.Calendario, Seccion.Metas, Seccion.Estadisticas),
    )
    else -> MenuPorRol(
        principales = listOf(Seccion.Inicio, Seccion.Mentores, Seccion.Sesiones, Seccion.Perfil),
        mas = listOf(Seccion.Asistente, Seccion.Charlas, Seccion.Calendario, Seccion.Metas, Seccion.Foro),
    )
}
