package com.example.miboveda.features.ocr.parser

/** Datos del vendedor (facturador) leídos del texto. */
data class IssuerInfo(
    val name: String,
    val nit: String,
    val dv: String,
    val nitRowIndex: Int,
    val nameIsGuess: Boolean,
    val taxQualities: List<String>,
    val softwareInfo: String,
)

/** NIT encontrado en una fila, con su rol. */
internal data class NitCandidate(
    val rowIndex: Int,
    val base: String,
    val dv: String,
    val labelStart: Int,
    val labeled: Boolean,
) {
    val hasValidDv: Boolean get() = dv.isNotEmpty() && Nit.isValid(base, dv)
}

object IssuerExtractor {

    /** "NIT900276962-1", "NIT: 899999063-3", "Nit 890.930.534", "NIT:860.028.580-2". "NIT/Cédula" es del comprador. */
    private val NIT_LABEL = Regex("""(?<![A-Z])N\.?I\.?T\.?(?!\s*/)\s*[:.#]?\s*(\d[\d.]{4,14}\d)(?:\s*-\s*(\d))?""")
    private val GLUED_NIT_AT_START = Regex("""^(\d{10})\b""")

    private val SOFTWARE_ROW = Regex("""SISTEMA POS|FACTURADOR ELECTRONICO|PROVEEDOR TECNOLOGICO|SOFTWARE|FABRICANTE|DESARROLLADO POR""")
    private val BUYER_ROW = Regex("""CLIENTE|ADQUIR|COMPRADOR|CEDULA|C\.\s?C\b|NIT\s*/|SENOR(ES)?\b""")
    private val COMPANY_SUFFIX = Regex("""\b(S\.?\s?A\.?\s?S\.?|S\.?\s?A\.?|LTDA\.?|E\.?\s?U\.?|S\.?\s?EN\s?C\.?|& CIA|UNIVERSIDAD|FUNDACION|CORPORACION|COOPERATIVA|EPS|IPS|E\.?S\.?P\.?)(?=\s|$|[.,])""")
    private val NON_NAME_ROW = Regex("""^(CL|CLL|CALLE|CR|CRA|KR|CARRERA|AV|AVENIDA|TV|TRANSVERSAL|DG|DIAGONAL)\b|#|\bTEL\b|TELEFONO|E-?MAIL|@|WWW\.|HTTP|FACTURA|DOCUMENTO|RESOLUCION|SEDE|COLOMBIA$""")

    private val QUALITY_PATTERNS = listOf(
        Regex("""GRAN(DES)?\s+CO[A-Z]*RIB""") to "Gran contribuyente",
        Regex("""AUTO\s?RRETENEDOR""") to "Autorretenedor",
        Regex("""AGENTES?\s+RETENEDOR(ES)?\s+DE\s+IVA""") to "Agente retenedor de IVA",
        Regex("""REGIMEN\s+SIMPLE""") to "Régimen SIMPLE",
        Regex("""NO\s+(SOMOS\s+)?RESPONSABLES?\s+DE(L)?\s+IVA""") to "No responsable de IVA",
    )

    fun extract(rows: List<TextRow>): IssuerInfo {
        val candidates = nitCandidates(rows)
        val headerLimit = headerEnd(rows)
        val chosen = chooseIssuerNit(rows, candidates, headerLimit)
        val (name, guessed) = chosen?.let { issuerName(rows, it) } ?: ("" to true)
        return IssuerInfo(
            name = name,
            nit = chosen?.base.orEmpty(),
            dv = chosen?.dv.orEmpty(),
            nitRowIndex = chosen?.rowIndex ?: -1,
            nameIsGuess = guessed,
            taxQualities = taxQualities(rows),
            softwareInfo = rows.filter { SOFTWARE_ROW.containsMatchIn(it.norm) }
                .joinToString(" | ") { it.original },
        )
    }

    internal fun nitCandidates(rows: List<TextRow>): List<NitCandidate> =
        rows.flatMapIndexed { index, row ->
            NIT_LABEL.findAll(row.norm).map { m ->
                NitCandidate(
                    rowIndex = index,
                    base = m.groupValues[1].filter(Char::isDigit),
                    dv = m.groupValues[2],
                    labelStart = m.range.first,
                    labeled = true,
                )
            }.toList()
        }

    /** Primera fila del cuerpo (ítems o cliente): lo anterior es el encabezado. */
    private fun headerEnd(rows: List<TextRow>): Int {
        val index = rows.indexOfFirst {
            it.norm.contains("DESCRIPCION") || it.norm.startsWith("CLIENTE") || it.norm.contains("CODIGO")
        }
        return if (index < 0) rows.size else index
    }

    private fun chooseIssuerNit(
        rows: List<TextRow>,
        candidates: List<NitCandidate>,
        headerLimit: Int,
    ): NitCandidate? {
        val eligible = candidates.filter { c ->
            val row = rows[c.rowIndex].norm
            !SOFTWARE_ROW.containsMatchIn(row) && !BUYER_ROW.containsMatchIn(row.substring(0, c.labelStart))
        }
        eligible.firstOrNull { it.hasValidDv }?.let { return it }

        // NIT sin etiqueta con el DV pegado, al inicio de una fila del encabezado (formato OXXO).
        rows.take(headerLimit.coerceAtMost(8)).forEachIndexed { index, row ->
            val digits = GLUED_NIT_AT_START.find(row.norm)?.groupValues?.get(1) ?: return@forEachIndexed
            Nit.splitGluedDv(digits)?.let { (base, dv) ->
                return NitCandidate(index, base, dv, labelStart = 0, labeled = false)
            }
        }
        return eligible.firstOrNull()
    }

    /** Devuelve el nombre y si fue adivinado (sin sufijo societario ni texto en la misma fila). */
    private fun issuerName(rows: List<TextRow>, nit: NitCandidate): Pair<String, Boolean> {
        val row = rows[nit.rowIndex]
        if (nit.labeled) {
            val sameRow = row.originalRange(0, nit.labelStart).trimEnd(':', '-', ' ')
            if (sameRow.length >= 2 && sameRow.any(Char::isLetter)) return sameRow to false
        }
        val above = (nit.rowIndex - 1 downTo (nit.rowIndex - 4).coerceAtLeast(0)).map { rows[it] }
        above.firstOrNull { COMPANY_SUFFIX.containsMatchIn(it.norm) }?.let { return it.original to false }
        above.firstOrNull { looksLikeName(it) }?.let { return it.original to true }
        return "" to true
    }

    private fun looksLikeName(row: TextRow): Boolean =
        row.norm.length >= 3 &&
            row.norm.count(Char::isLetter) >= row.norm.length / 2 &&
            !NON_NAME_ROW.containsMatchIn(row.norm)

    private fun taxQualities(rows: List<TextRow>): List<String> {
        val text = rows.joinToString(" ") { it.norm }
        return QUALITY_PATTERNS.filter { (regex, _) -> regex.containsMatchIn(text) }.map { it.second }
    }
}
