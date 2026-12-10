package com.example.miboveda.utils

import com.example.miboveda.features.ocr.parser.Money
import java.text.NumberFormat
import java.util.Locale

private val pesoFormat: NumberFormat = NumberFormat.getNumberInstance(Locale.forLanguageTag("es-CO"))

/** Formatea un monto en pesos colombianos: `72900` -> `$ 72.900`. */
fun formatPesos(value: Long): String = "$ " + pesoFormat.format(value)

/**
 * Convierte texto con formato monetario a centavos.
 * `"$ 72.900"` -> `7290000`, `"27.899,99"` -> `2789999`, `"27,900"` -> `2790000`.
 */
fun parsePesosToCents(text: String): Long? = Money.parseToCents(text.trim())

/** Convierte centavos a pesos enteros (para mostrar). */
fun centsToPesos(cents: Long): Long = cents / 100
