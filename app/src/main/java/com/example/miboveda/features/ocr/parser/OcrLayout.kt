package com.example.miboveda.features.ocr.parser

import java.text.Normalizer
import java.util.Locale
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

/**
 * Línea reconocida por el OCR. No depende de ML Kit para poder probar el
 * parser en la JVM. Coordenadas en píxeles de la imagen.
 */
data class OcrLine(
    val text: String,
    val left: Int,
    val top: Int,
    val right: Int,
    val bottom: Int,
    val angleDegrees: Float = 0f,
) {
    val height: Int get() = (bottom - top).coerceAtLeast(1)
    val centerX: Double get() = (left + right) / 2.0
    val centerY: Double get() = (top + bottom) / 2.0
}

/**
 * Fila visual de la factura. [original] conserva mayúsculas y tildes para
 * nombres; [norm] va en mayúsculas y sin tildes para buscar etiquetas.
 */
class TextRow(raw: String) {
    val original: String = raw.replace(WHITESPACE, " ").trim()
    val norm: String = original.normalizeForMatch()

    /** Texto original desde la posición [normIndex] de [norm], si los índices coinciden. */
    fun originalFrom(normIndex: Int): String =
        if (original.length == norm.length) original.substring(normIndex).trim()
        else norm.substring(normIndex).trim()

    fun originalRange(start: Int, end: Int): String =
        if (original.length == norm.length) original.substring(start, end).trim()
        else norm.substring(start, end).trim()

    override fun toString(): String = original

    private companion object {
        val WHITESPACE = Regex("""\s+""")
    }
}

private val COMBINING_MARKS = Regex("""\p{Mn}+""")
private val O_BETWEEN_DIGITS = Regex("""(?<=\d)[OQ]+(?=\d)""")
private val ZERO_BETWEEN_LETTERS = Regex("""(?<=[A-Z])0+(?=[A-Z])""")

/**
 * Mayúsculas y sin tildes, conservando la longitud. Corrige dos confusiones
 * frecuentes del OCR: "9OO276962" -> "900276962" y "T0TAL" -> "TOTAL".
 */
fun String.normalizeForMatch(): String =
    Normalizer.normalize(this, Normalizer.Form.NFD)
        .replace(COMBINING_MARKS, "")
        .uppercase(Locale.ROOT)
        .replace(O_BETWEEN_DIGITS) { "0".repeat(it.value.length) }
        .replace(ZERO_BETWEEN_LETTERS) { "O".repeat(it.value.length) }

/**
 * Reconstruye las filas de la factura a partir de las líneas de ML Kit.
 *
 * ML Kit suele separar en bloques distintos la etiqueta ("TOTAL") y el valor
 * alineado a la derecha ("27,900"). Aquí se corrige la inclinación de la foto
 * con el ángulo mediano de las líneas y se agrupan por su centro vertical.
 */
object RowBuilder {

    private const val SAME_ROW_FACTOR = 0.5

    fun build(lines: List<OcrLine>): List<TextRow> {
        val usable = lines.filter { it.text.isNotBlank() }
        if (usable.isEmpty()) return emptyList()

        val medianAngle = usable.map { it.angleDegrees }.sorted()[usable.size / 2]
        val radians = Math.toRadians(-medianAngle.toDouble())
        val cosA = cos(radians)
        val sinA = sin(radians)

        val points = usable.map { line ->
            Positioned(
                line = line,
                x = line.centerX * cosA - line.centerY * sinA,
                y = line.centerX * sinA + line.centerY * cosA,
            )
        }.sortedBy { it.y }

        val rows = mutableListOf<MutableList<Positioned>>()
        for (point in points) {
            val current = rows.lastOrNull()
            if (current != null && belongsTo(current, point)) current += point
            else rows += mutableListOf(point)
        }
        return rows.map { row ->
            TextRow(row.sortedBy { it.x }.joinToString(" ") { it.line.text.trim() })
        }
    }

    /** Para pruebas o cuando no hay coordenadas: cada línea de texto es una fila. */
    fun fromPlainText(text: String): List<TextRow> =
        text.lines().filter { it.isNotBlank() }.map(::TextRow)

    private fun belongsTo(row: List<Positioned>, point: Positioned): Boolean {
        val rowY = row.sumOf { it.y } / row.size
        val rowHeight = row.sumOf { it.line.height.toDouble() } / row.size
        val tolerance = minOf(rowHeight, point.line.height.toDouble()) * SAME_ROW_FACTOR
        return abs(point.y - rowY) <= tolerance
    }

    private data class Positioned(val line: OcrLine, val x: Double, val y: Double)
}
