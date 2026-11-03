package com.example.miboveda.utils

import java.text.NumberFormat
import java.util.Locale

private val pesoFormat: NumberFormat = NumberFormat.getNumberInstance(Locale("es", "CO"))

/** Formatea un monto en pesos colombianos: `72900` -> `$ 72.900`. */
fun formatPesos(value: Long): String = "$ " + pesoFormat.format(value)

/** Convierte texto con formato monetario a centavos: `"$ 72.900"` -> `7290000`. */
fun parsePesosToCents(text: String): Long? {
    val digits = text.filter { it.isDigit() }
    if (digits.isEmpty()) return null
    return digits.toLongOrNull()?.let { it * 100 }
}

/** Convierte centavos a pesos enteros (para mostrar). */
fun centsToPesos(cents: Long): Long = cents / 100
