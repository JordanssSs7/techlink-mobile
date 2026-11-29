package com.techlink.tecsup.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

private val Esquema = lightColorScheme(
    primary = Tinta,
    onPrimary = Blanco,
    secondary = Marino,
    onSecondary = Blanco,
    background = Lienzo,
    onBackground = Tinta,
    surface = Blanco,
    onSurface = Tinta,
    surfaceVariant = Plomo100,
    onSurfaceVariant = Plomo600,
    outline = Plomo200,
    error = Rojo,
)

// Tema único y sobrio (sin color dinámico del sistema, para que se vea igual que la web).
@Composable
fun TechLinkTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = Esquema, typography = Typography, content = content)
}
