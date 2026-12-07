package com.example.miboveda.features.ocr.parser

import java.math.BigDecimal
import java.math.RoundingMode

/**
 * Montos en pesos colombianos, siempre en centavos (Long).
 *
 * Las facturas mezclan formatos: "27,900" (coma de miles, D1/OXXO),
 * "29.559,00" (punto de miles y coma decimal), "19878.23" (QR de la DIAN).
 */
object Money {

    private val TOKEN = Regex("""\d[\d.,]*\d|\d""")
    private val GROUP_SEPARATORS = charArrayOf('.', ',')
    private const val MAX_PLAIN_DIGITS = 7 // 8+ dígitos sin separador: código, teléfono o documento
    private const val MAX_INTEGER_DIGITS = 12

    /** Convierte un texto de monto a centavos. Devuelve null si no es un monto válido. */
    fun parseToCents(raw: String): Long? {
        val compact = raw.trim().removePrefix("$").trim().replace(" ", "")
        val negative = compact.startsWith("-")
        val text = compact.removePrefix("-").removePrefix("$")
        if (text.isEmpty() || !text.first().isDigit() || !text.last().isDigit()) return null
        if (!text.all { it.isDigit() || it == '.' || it == ',' }) return null

        val (integerPart, decimalPart) = splitDecimal(text) ?: return null
        if (!isValidGrouping(integerPart)) return null
        val integerDigits = integerPart.filter(Char::isDigit)
        if (integerDigits.length > MAX_INTEGER_DIGITS) return null

        val cents = integerDigits.toLong() * 100 + decimalPart.padEnd(2, '0').toLong()
        return if (negative) -cents else cents
    }

    /** Montos de un valor con punto decimal, como los del QR ("22970.00"). */
    fun parseDotDecimalToCents(raw: String): Long? =
        raw.trim().toBigDecimalOrNull()
            ?.movePointRight(2)
            ?.setScale(0, RoundingMode.HALF_UP)
            ?.toLong()

    /**
     * Todos los montos de una fila, de izquierda a derecha, con su posición.
     * Descarta números pegados a letras (NIT900…, G4P7), fechas, horas,
     * porcentajes y códigos largos.
     */
    fun findAll(text: String, fromIndex: Int = 0): List<Found> =
        TOKEN.findAll(text, fromIndex).mapNotNull { match ->
            val before = text.getOrNull(match.range.first - 1)
            val after = text.getOrNull(match.range.last + 1)
            if (before != null && isBlockingBefore(before)) return@mapNotNull null
            // "14:01:25": los segundos de una hora no son un monto.
            if (before == ':' && text.getOrNull(match.range.first - 2)?.isDigit() == true) return@mapNotNull null
            if (after != null && isBlockingAfter(after)) return@mapNotNull null
            if (match.value.none { it in GROUP_SEPARATORS } && match.value.length > MAX_PLAIN_DIGITS) {
                return@mapNotNull null
            }
            parseToCents(match.value)?.let { Found(it, match.range) }
        }.toList()

    /** Formato colombiano para mostrar: 2789999 -> "27.899,99"; 2790000 -> "27.900". */
    fun format(cents: Long): String {
        val negative = cents < 0
        val abs = kotlin.math.abs(cents)
        val pesos = (abs / 100).toString().reversed().chunked(3).joinToString(".").reversed()
        val decimals = abs % 100
        val body = if (decimals == 0L) pesos else "$pesos,${decimals.toString().padStart(2, '0')}"
        return if (negative) "-$body" else body
    }

    /** Valor numérico en pesos (para la hoja de cálculo). */
    fun toPesos(cents: Long): BigDecimal = BigDecimal.valueOf(cents, 2)

    data class Found(val cents: Long, val range: IntRange)

    private fun splitDecimal(text: String): Pair<String, String>? {
        val lastSep = text.indexOfLast { it in GROUP_SEPARATORS }
        if (lastSep < 0) return text to ""
        val sep = text[lastSep]
        val after = text.substring(lastSep + 1)
        val hasOtherSeparator = text.any { it in GROUP_SEPARATORS && it != sep }
        val sameCount = text.count { it == sep }
        val isDecimal = when {
            hasOtherSeparator -> after.length in 1..2
            sameCount > 1 -> false
            else -> after.length in 1..2
        }
        if (hasOtherSeparator && !isDecimal) return null
        return if (isDecimal) text.substring(0, lastSep) to after else text to ""
    }

    private fun isValidGrouping(integerPart: String): Boolean {
        if (integerPart.none { it in GROUP_SEPARATORS }) return true
        val groups = integerPart.split('.', ',')
        if (groups.first().length !in 1..3) return false
        return groups.drop(1).all { it.length == 3 }
    }

    private fun isBlockingBefore(c: Char): Boolean =
        c.isLetterOrDigit() || c in "/#_-.,"

    private fun isBlockingAfter(c: Char): Boolean =
        c.isLetterOrDigit() || c in "/%#_:-.,"
}
