package com.example.miboveda.features.ocr.parser

import com.example.miboveda.features.receipts.domain.model.DocumentType

/** Autorización de numeración que imprime la factura. */
data class ResolutionInfo(
    val number: String = "",
    val date: String = "",
    val validFrom: String = "",
    val validTo: String = "",
    val prefix: String = "",
    val rangeFrom: String = "",
    val rangeTo: String = "",
    val validityMonths: String = "",
) {
    val isEmpty: Boolean get() = number.isEmpty() && prefix.isEmpty() && rangeFrom.isEmpty()

    /** Texto corto para la hoja de cálculo. */
    fun summary(): String = buildList {
        if (number.isNotEmpty()) add("Res. $number")
        if (date.isNotEmpty()) add("del $date")
        if (validFrom.isNotEmpty()) add("vigente $validFrom a $validTo")
        if (prefix.isNotEmpty()) add("prefijo $prefix")
        if (rangeFrom.isNotEmpty()) add("rango $rangeFrom-$rangeTo")
        if (validityMonths.isNotEmpty()) add("vigencia $validityMonths meses")
    }.joinToString(", ")
}

data class DocumentInfo(
    val type: DocumentType,
    val prefix: String,
    val number: String,
    val resolution: ResolutionInfo,
)

object DocumentExtractor {

    private val ELECTRONIC_INVOICE = Regex("""FACTURA\s+ELECTRONICA(?:\s+DE\s+VENTA)?""")
    private val ELECTRONIC_EQUIVALENT = Regex("""DOCUMENTO\s+EQUIVALENTE\s+ELECTRONICO|\bCUDE\b|TIQUETE\s+(DE\s+)?MAQUINA\s+REGISTRADORA\s+(CON\s+)?SISTEMA\s+P\.?O\.?S\.?\s+ELECTRONICO""")
    private val PAPER_INVOICE = Regex("""TALONARIO|CONTINGENCIA|FACTURA\s+(DE\s+VENTA\s+)?(EN\s+)?PAPEL""")
    private val EQUIVALENT = Regex("""DOCUMENTO\s+EQUIVALENTE|EQUIVALENTE\s+A\s+LA\s+FACTURA""")

    /** Etiquetas seguidas del número del documento. El grupo 1 es el número (puede venir con prefijo). */
    private val NUMBER_PATTERNS = listOf(
        Regex("""FACTURA\s+ELECTRONICA(?:\s+DE\s+VENTA)?\s*(?:N[O°º]\.?|#)?\s*:?\s*([A-Z0-9]{1,4}\s?-?\s?\d{1,12}|[A-Z0-9]{2,16})\b"""),
        Regex("""FACTURA\s+TALONARIO(?:\s+PAPEL)?\s*(?:N[O°º]\.?|#)?\s*:?\s*([A-Z0-9-]{2,16})\b"""),
        Regex("""DOCUMENTO\s+EQUIVALENTE(?:\s+ELECTRONICO)?\s*(?:N[O°º]\.?|#)\s*:?\s*([A-Z0-9-]{2,16})\b"""),
        Regex("""(?:SALES\s+INVOICE|INVOICE|FACTURA(?:\s+DE\s+VENTA)?)\s*(?:N[O°º]\.?|#)?\s*:?\s*([A-Z]{0,4}\d[A-Z0-9-]{1,15})\b"""),
    )

    private val RESOLUTION_NUMBER = Regex("""RESOLUCION(?:\s+DIAN)?(?:\s+N[O°º]\.?)?\s*:?\s*(\d{10,16})""")
    private val RESOLUTION_COMPACT_DATE = Regex("""\bDE\s+(\d{4})(\d{2})(\d{2})\b""")
    private val RESOLUTION_RANGE_DATES = Regex("""DEL?\s+(\d{1,2}/\d{1,2}/\d{4})\s+AL\s+(\d{1,2}/\d{1,2}/\d{4})""")
    private val PREFIX_LABEL = Regex("""PREFIJO\s*:?\s*([A-Z0-9]{1,4})\b""")
    private val RANGE_FROM_TO = Regex("""\bDE[L]?\s+(?:[A-Z0-9]{1,4}\s+)?(\d{1,10})\s+(?:HASTA|AL|A)\s+(?:[A-Z0-9]{1,4}\s+)?(\d{1,10})\b""")
    private val RANGE_AUT = Regex("""RANGO\s+AUT\w*\s*:?\s*([A-Z0-9]{1,4})?\s+(\d{1,10})\s*-\s*(\d{1,10})""")
    private val VALIDITY = Regex("""VIGENCIA\s*:?\s*(\d{1,2})\s*MESES""")
    private val CUFE_LABEL = Regex("""\bCUFE\b""")

    fun extract(rows: List<TextRow>): DocumentInfo {
        val text = rows.joinToString("\n") { it.norm }
        val resolution = resolution(rows)
        val rawNumber = documentNumber(rows)
        val (prefix, number) = splitPrefix(rawNumber, resolution.prefix)
        return DocumentInfo(
            type = documentType(text),
            prefix = prefix,
            number = number,
            resolution = resolution,
        )
    }

    /**
     * Separa prefijo y consecutivo. El prefijo tiene máximo 4 caracteres alfanuméricos
     * y al menos una letra: "G4P7172855" + prefijo "G4P7" -> ("G4P7", "172855").
     */
    fun splitPrefix(raw: String, knownPrefix: String = ""): Pair<String, String> {
        val compact = raw.replace(" ", "").replace("-", "")
        if (compact.isEmpty()) return "" to ""
        if (knownPrefix.isNotEmpty() && compact.startsWith(knownPrefix) && compact.length > knownPrefix.length) {
            return knownPrefix to compact.removePrefix(knownPrefix)
        }
        for (length in 4 downTo 1) {
            if (compact.length <= length) continue
            val prefix = compact.take(length)
            val rest = compact.drop(length)
            if (prefix.any(Char::isLetter) && rest.all(Char::isDigit)) return prefix to rest
        }
        return "" to compact
    }

    private fun documentType(text: String): DocumentType = when {
        PAPER_INVOICE.containsMatchIn(text) -> DocumentType.FACTURA_PAPEL
        ELECTRONIC_INVOICE.containsMatchIn(text) -> DocumentType.FACTURA_ELECTRONICA
        ELECTRONIC_EQUIVALENT.containsMatchIn(text) -> DocumentType.DOCUMENTO_EQUIVALENTE_ELECTRONICO
        EQUIVALENT.containsMatchIn(text) -> DocumentType.DOCUMENTO_EQUIVALENTE
        CUFE_LABEL.containsMatchIn(text) -> DocumentType.FACTURA_ELECTRONICA
        else -> DocumentType.NO_IDENTIFICADO
    }

    private fun documentNumber(rows: List<TextRow>): String {
        for (pattern in NUMBER_PATTERNS) {
            for (row in rows) {
                if (row.norm.contains("RESOLUCION") || row.norm.contains("COMUNICACION DE PAGO")) continue
                val value = pattern.find(row.norm)?.groupValues?.get(1)?.trim() ?: continue
                if (value.any(Char::isDigit)) return value
            }
        }
        return ""
    }

    private fun resolution(rows: List<TextRow>): ResolutionInfo {
        val start = rows.indexOfFirst { RESOLUTION_NUMBER.containsMatchIn(it.norm) }
        if (start < 0) return ResolutionInfo()
        val window = rows.subList(start, (start + 3).coerceAtMost(rows.size)).joinToString(" ") { it.norm }
        val compactDate = RESOLUTION_COMPACT_DATE.find(window)
        val range = RANGE_AUT.find(window)
        val fromTo = RANGE_FROM_TO.find(window.substringAfter("PREFIJO", window))
        val validity = RESOLUTION_RANGE_DATES.find(window)
        return ResolutionInfo(
            number = RESOLUTION_NUMBER.find(window)?.groupValues?.get(1).orEmpty(),
            date = compactDate?.let { "${it.groupValues[1]}-${it.groupValues[2]}-${it.groupValues[3]}" }.orEmpty(),
            validFrom = validity?.groupValues?.get(1).orEmpty(),
            validTo = validity?.groupValues?.get(2).orEmpty(),
            prefix = PREFIX_LABEL.find(window)?.groupValues?.get(1)
                ?: range?.groupValues?.get(1).orEmpty(),
            rangeFrom = range?.groupValues?.get(2) ?: fromTo?.groupValues?.get(1).orEmpty(),
            rangeTo = range?.groupValues?.get(3) ?: fromTo?.groupValues?.get(2).orEmpty(),
            validityMonths = VALIDITY.find(window)?.groupValues?.get(1).orEmpty(),
        )
    }
}
