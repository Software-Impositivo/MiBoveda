package com.example.miboveda.features.ocr.parser

import com.example.miboveda.features.receipts.domain.model.TaxKind
import com.example.miboveda.features.receipts.domain.model.TaxLine

data class AmountsInfo(
    val totalCents: Long?,
    val subtotalCents: Long?,
    val paidCents: Long?,
    val taxLines: List<TaxLine>,
) {
    fun taxSum(kind: TaxKind): Long? =
        taxLines.filter { it.kind == kind }.takeIf { it.isNotEmpty() }?.sumOf { it.amountCents }

    /** Suma de las bases del resumen de impuestos (gravado + excluido + exento). */
    val basesSum: Long?
        get() = taxLines.mapNotNull { it.baseCents }.takeIf { it.isNotEmpty() }?.sum()
}

/** Total, subtotal y resumen de impuestos. */
object AmountsExtractor {

    private const val ROUNDING_TOLERANCE_CENTS = 200L

    /** Etiquetas de total, de la más confiable a la menos. */
    private val TOTAL_LABELS = listOf(
        Regex("""\b(TOTAL\s+A\s+PAGAR|NETO\s+A\s+PAGAR|VALOR\s+TOTAL|TOTAL\s+FACTURA|TOTAL\s+DE\s+(LA\s+)?VENTA|TOTAL\s+VENTA)\b"""),
        Regex("""(?<!SUB)(?<!SUB\s)\bTOTAL\b(?!\s*(DE\s+)?(ARTICULOS|ITEMS|UNIDADES|PRODUCTOS|IVA|BASE|IMPUESTOS?|DESCUENTOS?|AHORRO|BOLSAS))"""),
    )
    private val PAID_LABEL = Regex("""VALOR\s+PAGADO|\bPAGADO\b|TOTAL\s+PAGADO""")
    private val SUBTOTAL_LABEL = Regex("""\bSUB\s?TOTAL\b|IMPORTE\s+BASE|BASE\s+GRAVABLE|VALOR\s+(ANTES\s+DE\s+IVA|BRUTO)|TOTAL\s+BRUTO""")

    private val RATE_PERCENT = Regex("""(?<![\d.,])(\d{1,2}(?:[.,]\d{1,2})?)\s*%""")
    private val RATE_IVA_CODE = Regex("""\bIVA[_\s-]?(\d{1,2})\b""")
    private val EXCLUDED = Regex("""EXCLUID""")
    private val EXEMPT = Regex("""EXENT""")
    private val BAG_TAX = Regex("""BOLSA""")
    private val BAG_TAX_CONTEXT = Regex("""\bIMP|IMPUESTO|\bICB|\bINC\b|CONS""")
    private val CONSUMPTION_TAX = Regex("""\bINC\b|IMPOCONSUMO|IMPUESTO\s+(NACIONAL\s+)?(AL\s+)?CONSUMO|\bI\.?N\.?C\.?\b""")
    private val HEALTHY_TAX = Regex("""\bICUI\b|\bIBUA\b|ULTRAPROCESAD|AZUCARAD|SALUDABLE""")
    private val IVA_WORD = Regex("""\bIVA\b|I\.V\.A""")
    /** Identificador de tarifa al inicio de la fila: "6 = EXCLUIDO", "A = 19%", "S=IVA_19". */
    private val TAX_ID_PREFIX = Regex("""^\s*[A-Z0-9]\s*=\s*""")

    fun extract(rows: List<TextRow>, itemRows: Set<Int>): AmountsInfo {
        val taxLines = rows.withIndex()
            .filter { it.index !in itemRows }
            .mapNotNull { (_, row) -> taxLine(row) }
        return AmountsInfo(
            totalCents = labeledAmount(rows, TOTAL_LABELS),
            subtotalCents = labeledAmount(rows, listOf(SUBTOTAL_LABEL)),
            paidCents = labeledAmount(rows, listOf(PAID_LABEL)),
            taxLines = taxLines,
        )
    }

    /**
     * Busca la primera fila con la etiqueta de mayor prioridad y toma el mayor
     * monto que aparece DESPUÉS de la etiqueta. Si la fila no tiene monto,
     * mira la siguiente cuando esta solo trae un número.
     */
    private fun labeledAmount(rows: List<TextRow>, labels: List<Regex>): Long? {
        for (label in labels) {
            for ((index, row) in rows.withIndex()) {
                val match = label.find(row.norm) ?: continue
                val amounts = Money.findAll(row.norm, match.range.last + 1)
                if (amounts.isNotEmpty()) return amounts.maxOf { it.cents }
                val next = rows.getOrNull(index + 1)?.norm ?: continue
                val nextAmounts = Money.findAll(next)
                if (nextAmounts.size == 1 && next.count(Char::isLetter) == 0) return nextAmounts.single().cents
            }
        }
        return null
    }

    /** Interpreta una fila del resumen de impuestos. Devuelve null si no lo es. */
    internal fun taxLine(row: TextRow): TaxLine? {
        val norm = row.norm.replaceFirst(TAX_ID_PREFIX, "")
        val kind = when {
            BAG_TAX.containsMatchIn(norm) && BAG_TAX_CONTEXT.containsMatchIn(norm) -> TaxKind.BOLSAS
            EXCLUDED.containsMatchIn(norm) -> TaxKind.EXCLUIDO
            EXEMPT.containsMatchIn(norm) -> TaxKind.EXENTO
            HEALTHY_TAX.containsMatchIn(norm) -> TaxKind.OTRO
            CONSUMPTION_TAX.containsMatchIn(norm) -> TaxKind.INC
            RATE_IVA_CODE.containsMatchIn(norm) -> TaxKind.IVA
            RATE_PERCENT.containsMatchIn(norm) -> TaxKind.IVA
            else -> return null
        }
        val rate = RATE_IVA_CODE.find(norm)?.groupValues?.get(1)
            ?: RATE_PERCENT.find(norm)?.groupValues?.get(1)?.replace(',', '.')
        val rateRange = RATE_PERCENT.find(norm)?.range ?: RATE_IVA_CODE.find(norm)?.range
        val allAmounts = Money.findAll(norm)
        val amounts = allAmounts
            .filter { found -> rateRange == null || found.range.first > rateRange.last }
            .map { it.cents }
        // Si hay montos antes de la tarifa es una línea de ítem (cantidad, precio), no del resumen.
        val amountsBeforeRate = rateRange != null && allAmounts.any { it.range.first < rateRange.first }
        if (amountsBeforeRate) return null

        return when (kind) {
            TaxKind.BOLSAS, TaxKind.OTRO ->
                amounts.singleOrNull()?.let { TaxLine(kind, rate, null, it) }
            TaxKind.EXCLUIDO, TaxKind.EXENTO ->
                baseAndTax(amounts)?.let { (base, _) -> TaxLine(kind, if (kind == TaxKind.EXENTO) "0" else null, base, 0) }
            TaxKind.IVA, TaxKind.INC -> ivaLine(kind, rate, amounts, norm)
        }
    }

    private fun ivaLine(kind: TaxKind, rate: String?, amounts: List<Long>, norm: String): TaxLine? {
        if (rate == null) return null
        return when (amounts.size) {
            1 -> if (IVA_WORD.containsMatchIn(norm) || kind == TaxKind.INC) TaxLine(kind, rate, null, amounts[0]) else null
            2, 3 -> baseAndTax(amounts)?.let { (base, tax) -> TaxLine(kind, rate, base, tax) }
            else -> null
        }
    }

    /**
     * Con tres valores (total, base, impuesto) en cualquier orden: el mayor es el total y
     * los otros dos deben sumarlo. Con dos valores: [base, impuesto] si el impuesto es menor.
     */
    private fun baseAndTax(amounts: List<Long>): Pair<Long, Long>? = when (amounts.size) {
        3 -> {
            val sorted = amounts.sortedDescending()
            val (total, a, b) = sorted
            if (kotlin.math.abs(a + b - total) <= ROUNDING_TOLERANCE_CENTS) a to b else null
        }
        2 -> {
            val (x, y) = amounts
            if (x >= y) x to y else null
        }
        1 -> amounts[0] to 0L
        else -> null
    }
}
