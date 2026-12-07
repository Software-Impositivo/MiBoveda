package com.example.miboveda.features.ocr.parser

import java.time.LocalDate
import java.time.format.DateTimeParseException

/** Datos que trae el código QR de una factura electrónica. */
data class DianQrData(
    val number: String?,
    val issueDate: LocalDate?,
    val time: String?,
    val issuerNit: String?,
    val buyerId: String?,
    val subtotalCents: Long?,
    val ivaCents: Long?,
    val otherTaxesCents: Long?,
    val totalCents: Long?,
    val cufe: String?,
    val url: String?,
)

/**
 * Lee el contenido del QR. Hay dos formatos en la práctica:
 * 1) Clave=valor por líneas (D1):  "NumFac=G4P6216713\nFecFac=2026-11-22\n…\nValTotalFac=22970.00\nCUFE=…"
 *    (otros proveedores usan "Clave: valor" y "ValTolFac").
 * 2) Solo la URL de consulta (OXXO): "https://catalogo-vpfe.dian.gov.co/document/searchqr?documentkey=<CUFE>"
 */
object DianQrParser {

    private val KEY_VALUE = Regex(
        """\b(NumFac|FecFac|HorFac|NitFac|DocAdq|ValFac|ValIva|ValOtroIm|ValTolFac|ValTotalFac|ValTotFac|CUFE|CUDE|QRCode)\s*[=:]\s*(\S+)""",
        RegexOption.IGNORE_CASE,
    )
    private val DOCUMENT_KEY = Regex("""documentkey=([0-9a-fA-F]{96})""")
    private val URL = Regex("""https?://\S+""")
    private val HEX_96 = Regex("""^[0-9a-fA-F]{96}$""")

    fun parse(raw: String?): DianQrData? {
        if (raw.isNullOrBlank()) return null
        val values = KEY_VALUE.findAll(raw)
            .associate { it.groupValues[1].lowercase() to it.groupValues[2].trim() }
        val url = values["qrcode"] ?: URL.find(raw)?.value
        val cufe = (values["cufe"] ?: values["cude"])?.takeIf { HEX_96.matches(it) }?.lowercase()
            ?: url?.let { DOCUMENT_KEY.find(it)?.groupValues?.get(1)?.lowercase() }

        if (values.isEmpty() && cufe == null) return null

        return DianQrData(
            number = values["numfac"],
            issueDate = values["fecfac"]?.let(::parseIsoDate),
            time = values["horfac"]?.take(8),
            issuerNit = values["nitfac"]?.filter(Char::isDigit)?.ifBlank { null },
            buyerId = values["docadq"]?.filter(Char::isLetterOrDigit)?.ifBlank { null },
            subtotalCents = values["valfac"]?.let(Money::parseDotDecimalToCents),
            ivaCents = values["valiva"]?.let(Money::parseDotDecimalToCents),
            otherTaxesCents = values["valotroim"]?.let(Money::parseDotDecimalToCents),
            totalCents = (values["valtotalfac"] ?: values["valtolfac"] ?: values["valtotfac"])
                ?.let(Money::parseDotDecimalToCents),
            cufe = cufe,
            url = url,
        )
    }

    private fun parseIsoDate(value: String): LocalDate? = try {
        LocalDate.parse(value.take(10))
    } catch (_: DateTimeParseException) {
        null
    }
}
