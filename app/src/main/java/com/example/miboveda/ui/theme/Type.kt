package com.example.miboveda.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.miboveda.R

val InterFontFamily = FontFamily(
    Font(R.font.inter_regular, FontWeight.Normal),
    Font(R.font.inter_medium, FontWeight.Medium),
    Font(R.font.inter_semi_bold, FontWeight.SemiBold),
    Font(R.font.inter_bold, FontWeight.Bold),
    Font(R.font.inter_black, FontWeight.Black),
)

private fun inter(weight: FontWeight, size: Int, lineHeight: Int, letterSpacing: Double = 0.0) = TextStyle(
    fontFamily = InterFontFamily,
    fontWeight = weight,
    fontSize = size.sp,
    lineHeight = lineHeight.sp,
    letterSpacing = letterSpacing.sp,
)

/**
 * Escala tipográfica completa en Inter. Todos los estilos están definidos para que ningún
 * texto caiga en la fuente por defecto del sistema (Roboto).
 *
 * Guía de uso:
 * - displaySmall   → cifra grande (total gastado)
 * - headlineSmall  → saludo, nombre del usuario
 * - titleLarge     → título de cada pantalla
 * - titleMedium    → títulos de sección y de tarjeta, nombre del comercio
 * - titleSmall     → subtítulos dentro de tarjetas
 * - bodyLarge/Medium/Small → texto normal, descripciones y datos secundarios
 * - labelLarge     → botones
 * - labelMedium    → etiquetas de campos y de la barra inferior
 * - labelSmall     → rótulos pequeños (p. ej. "MI BÓVEDA", ejes de gráficos)
 */
val MiBovedaTypography = Typography(
    displayLarge = inter(FontWeight.Bold, 48, 56),
    displayMedium = inter(FontWeight.Bold, 40, 48),
    displaySmall = inter(FontWeight.SemiBold, 32, 40),
    headlineLarge = inter(FontWeight.Bold, 28, 36),
    headlineMedium = inter(FontWeight.Bold, 26, 32),
    headlineSmall = inter(FontWeight.SemiBold, 22, 28),
    titleLarge = inter(FontWeight.Bold, 24, 30),
    titleMedium = inter(FontWeight.SemiBold, 16, 22),
    titleSmall = inter(FontWeight.SemiBold, 14, 20),
    bodyLarge = inter(FontWeight.Normal, 16, 24),
    bodyMedium = inter(FontWeight.Normal, 14, 20),
    bodySmall = inter(FontWeight.Normal, 12, 16),
    labelLarge = inter(FontWeight.Medium, 14, 20),
    labelMedium = inter(FontWeight.Medium, 12, 16),
    labelSmall = inter(FontWeight.SemiBold, 11, 14, letterSpacing = 0.5),
)
