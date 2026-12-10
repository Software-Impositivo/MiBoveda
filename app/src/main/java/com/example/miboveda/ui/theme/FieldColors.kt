package com.example.miboveda.ui.theme

import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/** Gris oscuro para el texto de los campos de edición. */
private val FieldTextColor = Color(0xFF424242)

/** Fondo blanco de las cajas de edición (nunca el fondo verde general). */
private val FieldContainerColor = Color(0xFFFFFFFF)

/**
 * Colores estándar de los campos de texto de la app: fondo blanco, texto gris
 * oscuro y borde verde claro. Usar SIEMPRE en OutlinedTextField de entrada de
 * datos para evitar que hereden el fondo general de la aplicación.
 */
@Composable
fun miBovedaFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedTextColor = FieldTextColor,
    unfocusedTextColor = FieldTextColor,
    focusedLabelColor = FieldTextColor,
    unfocusedLabelColor = FieldTextColor,
    focusedContainerColor = FieldContainerColor,
    unfocusedContainerColor = FieldContainerColor,
    focusedBorderColor = borderField,
    unfocusedBorderColor = borderField,
    cursorColor = FieldTextColor,
)
