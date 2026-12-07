package com.example.miboveda.features.ocr.parser

import java.time.DateTimeException
import java.time.LocalDate

data class DateTimeInfo(
    val issueDate: LocalDate?,
    val issueTime: String,
    val validationDateTime: String,
    val fromLabel: Boolean,
)

/**
 * Fecha y hora de generación y de validación/expedición.
 * Ignora fechas de resoluciones, vencimientos y vigencias.
 */
object DateTimeExtractor {

    private val YMD = Regex("""(?<!\d)(20\d{2})[/-](\d{1,2})[/-](\d{1,2})(?!\d)""")
    private val DMY = Regex("""(?<!\d)(\d{1,2})[/-](\d{1,2})[/-](20\d{2})(?!\d)""")
    private val TIME = Regex("""(?<![\d:])(\d{1,2}):(\d{2})(?::(\d{2}))?(?:\s*([AP])\.?\s?M\.?)?(?![\d:])""")

    private val STRONG_ISSUE_LABEL = Regex("""GENERACION|FECHA\s+(DE\s+)?(FACTURA|EMISION|VENTA)""")
    private val ISSUE_LABEL = Regex("""GENERACION|FECHA\s+(DE\s+)?(FACTURA|EMISION|EXPEDICION|VENTA)|FECHA\s*(Y\s+HORA)?\s*:|\bFECHA\b""")
    private val VALIDATION_LABEL = Regex("""VALIDACION|EXPEDICION""")
    private val IGNORED_ROW = Regex("""RESOLUCION|VIGENCIA|VENCIMIENTO|RANGO|AUTORIZ|CONTRIB|\bDEL\b.+\bAL\b""")

    fun extract(rows: List<TextRow>): DateTimeInfo {
        var issueDate: LocalDate? = null
        var issueTime = ""
        var fromLabel = false
        var validation = ""

        for ((index, row) in rows.withIndex()) {
            val norm = row.norm
            if (VALIDATION_LABEL.containsMatchIn(norm) && !norm.contains("GENERACION")) {
                val date = firstDate(norm)
                if (date != null && validation.isEmpty()) {
                    validation = listOfNotNull(date.toString(), firstTime(norm)).joinToString(" ")
                }
                continue
            }
            val labeled = STRONG_ISSUE_LABEL.containsMatchIn(norm) ||
                (ISSUE_LABEL.containsMatchIn(norm) && !IGNORED_ROW.containsMatchIn(norm))
            if (issueDate != null || !labeled) continue
            val sameRow = firstDate(norm)
            if (sameRow != null) {
                issueDate = sameRow
                issueTime = firstTime(norm).orEmpty()
                fromLabel = true
            } else {
                // Etiquetas en una fila y valores en la siguiente (factura tamaño carta).
                val next = rows.getOrNull(index + 1)?.norm ?: continue
                firstDate(next)?.let {
                    issueDate = it
                    issueTime = firstTime(next).orEmpty()
                    fromLabel = true
                }
            }
        }

        if (issueDate == null) {
            rows.firstOrNull { !IGNORED_ROW.containsMatchIn(it.norm) && firstDate(it.norm) != null }?.let {
                issueDate = firstDate(it.norm)
                issueTime = firstTime(it.norm).orEmpty()
            }
        }
        if (issueTime.isEmpty() && validation.isNotEmpty()) issueTime = validation.substringAfter(' ', "")
        return DateTimeInfo(issueDate, issueTime, validation, fromLabel)
    }

    fun firstDate(text: String): LocalDate? {
        val ymd = YMD.find(text)
        val dmy = DMY.find(text)
        val first = listOfNotNull(ymd, dmy).minByOrNull { it.range.first } ?: return null
        return try {
            if (first === ymd) {
                LocalDate.of(first.groupValues[1].toInt(), first.groupValues[2].toInt(), first.groupValues[3].toInt())
            } else {
                LocalDate.of(first.groupValues[3].toInt(), first.groupValues[2].toInt(), first.groupValues[1].toInt())
            }
        } catch (_: DateTimeException) {
            null
        }
    }

    /** "14:01:25", "10:14 am" -> "10:14", "8:05 PM" -> "20:05". */
    fun firstTime(text: String): String? {
        val m = TIME.find(text) ?: return null
        var hour = m.groupValues[1].toInt()
        val minute = m.groupValues[2].toInt()
        if (hour > 23 || minute > 59) return null
        when (m.groupValues[4]) {
            "P" -> if (hour < 12) hour += 12
            "A" -> if (hour == 12) hour = 0
        }
        val seconds = m.groupValues[3].takeIf { it.isNotEmpty() }?.let { ":$it" }.orEmpty()
        return "%02d:%02d%s".format(hour, minute, seconds)
    }
}
