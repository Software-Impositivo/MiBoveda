package com.example.miboveda.features.ocr.parser

/** NIT colombiano y su dígito de verificación (DV), con el algoritmo de la DIAN (módulo 11). */
object Nit {

    private val WEIGHTS = intArrayOf(3, 7, 13, 17, 19, 23, 29, 37, 41, 43, 47, 53, 59, 67, 71)

    /** DV del número base (sin DV). Devuelve null si no es un número válido. */
    fun checkDigit(base: String): Int? {
        val digits = base.filter(Char::isDigit)
        if (digits.isEmpty() || digits.length > WEIGHTS.size) return null
        val sum = digits.reversed().withIndex().sumOf { (i, c) -> (c - '0') * WEIGHTS[i] }
        val remainder = sum % 11
        return if (remainder > 1) 11 - remainder else remainder
    }

    fun isValid(base: String, dv: String): Boolean =
        dv.length == 1 && dv[0].isDigit() && checkDigit(base) == dv[0] - '0'

    /** "900276962" + "1" -> "900276962-1"; sin DV devuelve solo la base. */
    fun format(base: String, dv: String): String = if (dv.isBlank()) base else "$base-$dv"

    /**
     * Si un número de 10 dígitos trae el DV pegado (p. ej. OXXO imprime "9002365207"),
     * lo separa cuando el último dígito es el DV correcto de los 9 primeros.
     */
    fun splitGluedDv(digits: String): Pair<String, String>? {
        if (digits.length != 10 || !digits.all(Char::isDigit)) return null
        val base = digits.take(9)
        val dv = digits.takeLast(1)
        return if (isValid(base, dv)) base to dv else null
    }
}
