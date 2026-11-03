package com.example.miboveda.features.ocr

import com.example.miboveda.features.receipts.domain.model.ReceiptDraft

/**
 * Convierte el texto crudo que devuelve ML Kit Text Recognition en un [ReceiptDraft]
 * con los campos de una factura colombiana. Es heurístico: lo que no se detecta
 * queda vacío y el usuario lo corrige en la pantalla "Revisa tu recibo".
 */
object ReceiptParser {

    private val NIT = Regex(
        """NIT[:\s]*([\d]{6,10}(?:[.\-][\d]{0,2})?)""",
        RegexOption.IGNORE_CASE,
    )
    private val DATE_SLASH = Regex("""\b(\d{1,2}[/\-]\d{1,2}[/\-]\d{2,4})\b""")
    private val DATE_TEXT = Regex(
        """\b(\d{1,2}\s+(?:ene|feb|mar|abr|may|jun|jul|ago|sep|oct|nov|dic)[a-z]*\.?\s*,?\s*\d{2,4})\b""",
        RegexOption.IGNORE_CASE,
    )
    private val NUMERO_FACTURA = Regex(
        """(?:FACTURA|FACT|FE|FV)[\s]*[Nn]?[°oO]?\.?:?\s*([A-Za-z0-9]{3,20}[-]?[A-Za-z0-9]*)""",
        RegexOption.IGNORE_CASE,
    )
    private val SUBTOTAL = Regex(
        """(?:SUBTOTAL|SUB\s*TOTAL)[:\s]*\$?\s*([\d]{1,3}(?:[.,]\d{3})*)""",
        RegexOption.IGNORE_CASE,
    )
    private val TOTAL = Regex(
        """(?:TOTAL\s*(?:A\s*PAGAR|PAGADO)?)[:\s]*\$?\s*([\d]{1,3}(?:[.,]\d{3})*)""",
        RegexOption.IGNORE_CASE,
    )
    private val IVA_AMOUNT = Regex(
        """(?:IVA|I\.V\.A\.?)[\s]*\$?\s*([\d]{1,3}(?:[.,]\d{3})*)""",
        RegexOption.IGNORE_CASE,
    )

    fun parse(rawText: String): ReceiptDraft {
        val text = rawText.trim()
        if (text.isBlank()) return ReceiptDraft()

        val lines = text.lines().map { it.trim() }.filter { it.isNotEmpty() }

        return ReceiptDraft(
            establecimiento = detectEstablecimiento(lines),
            nit = NIT.find(text)?.groupValues?.get(1)?.trim().orEmpty(),
            fecha = detectFecha(text),
            numeroFactura = NUMERO_FACTURA.find(text)?.groupValues?.get(1)?.trim().orEmpty(),
            subtotal = SUBTOTAL.find(text)?.groupValues?.get(1)?.let(::normalizeAmount).orEmpty(),
            iva = detectIva(text),
            total = TOTAL.find(text)?.groupValues?.get(1)?.let(::normalizeAmount).orEmpty(),
        )
    }

    /**
     * El IVA puede aparecer como porcentaje ("IVA 19%") o como monto ("IVA $13.851").
     * Aquí solo nos interesa el monto: si no hay símbolo de moneda, se descarta
     * (el valor sería el porcentaje, no el impuesto).
     */
    private fun detectIva(text: String): String {
        val match = Regex(
            """(?:IVA|I\.V\.A\.?)\s*\$?\s*([\d]{1,3}(?:[.,]\d{3})*)""",
            RegexOption.IGNORE_CASE,
        ).find(text) ?: return ""
        val value = normalizeAmount(match.groupValues[1])
        // Si la coincidencia iba precedida de "$" es un monto; si no, podría ser el %.
        val before = text.substring(0, match.range.first)
        val hasCurrency = before.endsWith("$")
        return if (hasCurrency) value else ""
    }

    private fun detectFecha(text: String): String {
        DATE_SLASH.find(text)?.let { return it.groupValues[1].trim() }
        DATE_TEXT.find(text)?.let { return it.groupValues[1].trim() }
        return ""
    }

    /** Primera línea "larga" que no parezca un dato estructurado. */
    private fun detectEstablecimiento(lines: List<String>): String {
        val skip = Regex("""(?i)^(nit|factura|fe|fv|fecha|total|subtotal|iva|i\.v\.a|recibo|cliente|telefono|tel|www|\.com|éxito|dian)""")
        val candidate = lines.firstOrNull { line ->
            line.length >= 4 && !skip.containsMatchIn(line) && !line.any { it.isDigit() } && line.split(" ").size <= 6
        }
        return candidate?.take(60).orEmpty()
    }

    /** Normaliza "72.900" o "72,900" a "72.900" (formato colombiano para mostrar). */
    private fun normalizeAmount(raw: String): String {
        val digits = raw.filter { it.isDigit() }
        if (digits.isEmpty()) return ""
        return digits.toLongOrNull()?.let { formatNumberCol(it) } ?: ""
    }

    private fun formatNumberCol(n: Long): String {
        val s = n.toString().reversed().chunked(3).joinToString(".").reversed()
        return s
    }
}
