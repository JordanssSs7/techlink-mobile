package com.techlink.tecsup.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.techlink.tecsup.R

// La tipografía de la web (JetBrains Mono), incluida en la app para que se vea igual en cualquier teléfono.
val JetBrainsMono = FontFamily(
    Font(R.font.jetbrains_mono_regular, FontWeight.Normal),
    Font(R.font.jetbrains_mono_medium, FontWeight.Medium),
    Font(R.font.jetbrains_mono_medium, FontWeight.SemiBold),
    Font(R.font.jetbrains_mono_bold, FontWeight.Bold),
    Font(R.font.jetbrains_mono_bold, FontWeight.ExtraBold),
)

private val Base = Typography()

// Todos los estilos de Material usan la misma fuente.
val Typography = Typography(
    displayLarge = Base.displayLarge.copy(fontFamily = JetBrainsMono),
    displayMedium = Base.displayMedium.copy(fontFamily = JetBrainsMono),
    displaySmall = Base.displaySmall.copy(fontFamily = JetBrainsMono),
    headlineLarge = Base.headlineLarge.copy(fontFamily = JetBrainsMono),
    headlineMedium = Base.headlineMedium.copy(fontFamily = JetBrainsMono),
    headlineSmall = Base.headlineSmall.copy(fontFamily = JetBrainsMono),
    titleLarge = Base.titleLarge.copy(fontFamily = JetBrainsMono),
    titleMedium = Base.titleMedium.copy(fontFamily = JetBrainsMono),
    titleSmall = Base.titleSmall.copy(fontFamily = JetBrainsMono),
    bodyLarge = Base.bodyLarge.copy(fontFamily = JetBrainsMono),
    bodyMedium = Base.bodyMedium.copy(fontFamily = JetBrainsMono),
    bodySmall = Base.bodySmall.copy(fontFamily = JetBrainsMono),
    labelLarge = Base.labelLarge.copy(fontFamily = JetBrainsMono),
    labelMedium = Base.labelMedium.copy(fontFamily = JetBrainsMono),
    labelSmall = Base.labelSmall.copy(fontFamily = JetBrainsMono),
)
