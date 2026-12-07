package com.example.miboveda.features.ocr.parser

/** Datos del comprador (adquiriente). */
data class BuyerInfo(
    val name: String,
    val id: String,
    val isFinalConsumer: Boolean,
    val nameIsGuess: Boolean,
)

object BuyerExtractor {

    private val NAME_LABEL = Regex("""\b(CLIENTE|ADQUIRENTE|ADQUIRIENTE|COMPRADOR|SENOR(?:ES)?)\s*[:.]?\s*""")
    private val ID_LABEL = Regex(
        """(?<![A-Z])(NIT\s*/\s*C[A-Z.]*|C\.?\s?C\.?|CEDULA(?: DE CIUDADANIA)?|IDENTIFICACION|DOC(?:UMENTO)?(?: DE IDENTIDAD)?|C\.?\s?E\.?)\s*[:.#]?\s*(\d[\d.]{4,14}\d)""",
    )
    private val FINAL_CONSUMER = Regex("""CONSUMIDOR\s+FINAL""")
    private val ALL_TWOS = Regex("""^2{9,}$""")
    private val NAME_STOP = Regex("""\s+(C\.?\s?C\.?|NIT|CEDULA|DOC|TEL)\b.*$""")
    private val PLACE_OR_ADDRESS = Regex("""\d|#|^(CL|CLL|CALLE|CR|CRA|KR|CARRERA|AV|TV|TRANSVERSAL|DG)\b|COLOMBIA|BOGOTA|MEDELLIN|CALI\b""")

    /**
     * @param issuerNitRow fila donde está el NIT del emisor; el comprador nunca está antes.
     * @param otherNits NIT encontrados que no son del emisor ni del software (posible comprador sin etiqueta).
     */
    fun extract(rows: List<TextRow>, issuerNitRow: Int, otherNits: List<Pair<Int, String>>): BuyerInfo {
        var name = ""
        var id = ""
        var nameIsGuess = false

        rows.forEach { row ->
            if (id.isEmpty()) {
                ID_LABEL.find(row.norm)?.let { id = it.groupValues[2].filter(Char::isDigit) }
            }
            if (name.isEmpty() && !row.norm.contains("ID. CLIENTE")) {
                NAME_LABEL.find(row.norm)?.let { m ->
                    val candidate = row.originalFrom(m.range.last + 1).let { text ->
                        val normTail = text.normalizeForMatch()
                        val stop = NAME_STOP.find(normTail)?.range?.first ?: text.length
                        text.take(stop).trim().trimEnd(':', '-')
                    }
                    if (candidate.length >= 3 && candidate.any(Char::isLetter) &&
                        !candidate.normalizeForMatch().contains("UNDEFINED")
                    ) {
                        name = candidate
                    }
                }
            }
        }

        // Comprador sin etiqueta (factura carta): NIT/cédula distinto al del emisor y nombre arriba.
        if (id.isEmpty()) {
            otherNits.firstOrNull { (row, _) -> row > issuerNitRow }?.let { (row, digits) ->
                id = digits
                if (name.isEmpty()) {
                    name = guessNameAbove(rows, row, issuerNitRow)
                    nameIsGuess = name.isNotEmpty()
                }
            }
        }

        val finalConsumer = FINAL_CONSUMER.containsMatchIn(name.normalizeForMatch()) ||
            ALL_TWOS.matches(id) ||
            rows.any { FINAL_CONSUMER.containsMatchIn(it.norm) }
        return BuyerInfo(
            name = if (finalConsumer && name.isBlank()) "Consumidor final" else name,
            id = id,
            isFinalConsumer = finalConsumer,
            nameIsGuess = nameIsGuess,
        )
    }

    private fun guessNameAbove(rows: List<TextRow>, idRow: Int, floor: Int): String {
        for (index in idRow - 1 downTo (floor + 1).coerceAtLeast(idRow - 5)) {
            val row = rows[index]
            val words = row.norm.split(' ').filter { it.isNotBlank() }
            if (words.size >= 2 && !PLACE_OR_ADDRESS.containsMatchIn(row.norm)) return row.original
        }
        return ""
    }
}
