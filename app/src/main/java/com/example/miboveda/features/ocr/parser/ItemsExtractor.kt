package com.example.miboveda.features.ocr.parser

import com.example.miboveda.features.receipts.domain.model.InvoiceItem

data class ItemsInfo(val items: List<InvoiceItem>, val rowIndexes: Set<Int>)

/**
 * Detalle de ítems (mejor esfuerzo). Soporta los formatos vistos:
 * - D1:   "1 1 UN 8,500 7700304498253 GALLETA SANDW 8,500 A"
 * - OXXO: "CHOCOSO 65GR 2.0 5,800 S"
 * - Carta: "1 [ADAF-5580] Adafruit MAX17048 Indicador 1,00 29.559,00 19% IVA $ 29.559,00"
 * - Dos filas: "202015 PANORAMICA ESTANDAR" + "1 30,000"
 */
object ItemsExtractor {

    private const val AMOUNT = """\$?\s?\d{1,3}(?:[.,]\d{3})*(?:[.,]\d{1,2})?|\$?\s?\d+(?:[.,]\d{1,2})?"""

    private val POS_WITH_CODE = Regex(
        """^(\d{1,3})\s+(\d+(?:[.,]\d+)?)\s+([A-Z]{1,4})\s+($AMOUNT)\s+(\d{6,14})\s+(.+?)\s+($AMOUNT)\s+([A-Z0-9])$""",
    )
    private val DESC_QTY_VALUE = Regex(
        """^([A-Z].*?)\s+(\d+[.,]\d{1,3})\s+($AMOUNT)\s+([A-Z])$""",
    )
    private val LETTER_TABLE = Regex(
        """^(\d{1,3})\s+(?:\[([^\]]+)\]\s*)?(.+?)\s+(\d+[.,]\d{2})\s+($AMOUNT)\s+(\d{1,2})\s*%\s*(?:IVA|INC)\s+($AMOUNT)$""",
    )
    private val CODE_AND_DESC = Regex("""^(\d{4,8})\s+([A-Z][A-Z0-9 .,/&-]{2,})$""")
    private val QTY_AND_TOTAL = Regex("""^(\d+(?:[.,]\d+)?)\s+($AMOUNT)$""")

    fun extract(rows: List<TextRow>): ItemsInfo {
        val items = mutableListOf<InvoiceItem>()
        val used = mutableSetOf<Int>()
        var index = 0
        while (index < rows.size) {
            val norm = rows[index].norm
            val original = rows[index].original
            val item = posWithCode(norm, original) ?: letterTable(norm, original) ?: descQtyValue(norm, original)
            if (item != null) {
                items += item
                used += index
            } else {
                twoRowItem(rows, index)?.let {
                    items += it
                    used += index
                    used += index + 1
                    index++
                }
            }
            index++
        }
        return ItemsInfo(items, used)
    }

    private fun posWithCode(norm: String, original: String): InvoiceItem? {
        val m = POS_WITH_CODE.find(norm) ?: return null
        val total = Money.parseToCents(m.groupValues[7].removePrefix("$").trim()) ?: return null
        return InvoiceItem(
            quantity = m.groupValues[2],
            unit = m.groupValues[3],
            description = sameSpan(norm, original, m.groups[6]!!.range),
            code = m.groupValues[5],
            unitPriceCents = Money.parseToCents(m.groupValues[4].removePrefix("$").trim()),
            totalCents = total,
            taxId = m.groupValues[8],
        )
    }

    private fun letterTable(norm: String, original: String): InvoiceItem? {
        val m = LETTER_TABLE.find(norm) ?: return null
        val total = Money.parseToCents(m.groupValues[7].removePrefix("$").trim()) ?: return null
        return InvoiceItem(
            quantity = m.groupValues[4],
            description = sameSpan(norm, original, m.groups[3]!!.range),
            code = m.groupValues[2],
            unitPriceCents = Money.parseToCents(m.groupValues[5].removePrefix("$").trim()),
            totalCents = total,
            taxId = "${m.groupValues[6]}%",
        )
    }

    private fun descQtyValue(norm: String, original: String): InvoiceItem? {
        if (norm.startsWith("TOTAL") || norm.contains(":")) return null
        val m = DESC_QTY_VALUE.find(norm) ?: return null
        val total = Money.parseToCents(m.groupValues[3].removePrefix("$").trim()) ?: return null
        return InvoiceItem(
            quantity = m.groupValues[2],
            description = sameSpan(norm, original, m.groups[1]!!.range),
            totalCents = total,
            taxId = m.groupValues[4],
        )
    }

    private fun twoRowItem(rows: List<TextRow>, index: Int): InvoiceItem? {
        val first = CODE_AND_DESC.find(rows[index].norm) ?: return null
        val nextRow = rows.getOrNull(index + 1) ?: return null
        val second = QTY_AND_TOTAL.find(nextRow.norm) ?: return null
        val total = Money.parseToCents(second.groupValues[2].removePrefix("$").trim()) ?: return null
        return InvoiceItem(
            quantity = second.groupValues[1],
            description = sameSpan(rows[index].norm, rows[index].original, first.groups[2]!!.range),
            code = first.groupValues[1],
            totalCents = total,
        )
    }

    private fun sameSpan(norm: String, original: String, range: IntRange): String =
        if (norm.length == original.length) original.substring(range).trim() else norm.substring(range).trim()
}
