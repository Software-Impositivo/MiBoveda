package com.example.miboveda.features.ocr.parser

import com.example.miboveda.features.receipts.domain.model.PaymentForm
import com.example.miboveda.features.receipts.domain.model.PaymentMethod

data class PaymentInfo(
    val form: PaymentForm,
    val creditDays: Int?,
    val method: PaymentMethod,
    val formInferred: Boolean,
)

/** Forma de pago (contado/crédito) y medio de pago (efectivo, tarjeta, transferencia…). */
object PaymentExtractor {

    private val FORM_ROW = Regex("""FORMAS?\s+DE\s+PAGO|PLAZO\s+DE\s+PAGO|CONDICION(ES)?\s+DE\s+PAGO""")
    private val CASH_FORM = Regex("""CONTADO""")
    private val CREDIT_FORM = Regex("""(?<!TARJ\s)(?<!TARJETA\s)(?<!NOTA\s)\bCREDITO\b(?!\s*/)""")
    private val CREDIT_DAYS = Regex("""(\d{1,3})\s*DIAS""")

    private val CARD = Regex("""\bTARJ(ETA)?\b|CRE\s*/\s*DEB|DEBITO|DATAFONO|\bVISA\b|MASTERCARD|REDEBAN|CREDIBANCO""")
    private val TRANSFER = Regex("""TRANSFERENCIA|\bPSE\b|NEQUI|DAVIPLATA|CONSIGNACION|\bQR\s+BANCARIO|BRE-?B""")
    private val CASH = Regex("""\bEFECTIVO\b""")
    private val UNDEFINED = Regex("""INSTRUMENTO\s+NO\s+DEFINIDO|MEDIO\s+DE\s+PAGO\s*:?\s*NO\s+DEFINIDO""")

    fun extract(rows: List<TextRow>): PaymentInfo {
        val formRows = rows.filter { FORM_ROW.containsMatchIn(it.norm) }
        val formText = formRows.joinToString(" ") { it.norm }
        val explicitForm = when {
            CREDIT_FORM.containsMatchIn(formText) -> PaymentForm.CREDITO
            CASH_FORM.containsMatchIn(formText) -> PaymentForm.CONTADO
            else -> null
        }
        val creditDays = if (explicitForm == PaymentForm.CREDITO) {
            CREDIT_DAYS.find(formText)?.groupValues?.get(1)?.toIntOrNull()
        } else {
            null
        }

        val method = paymentMethod(rows)
        val inferredForm = when {
            explicitForm != null -> explicitForm
            method == PaymentMethod.EFECTIVO || method == PaymentMethod.TARJETA ||
                method == PaymentMethod.TRANSFERENCIA || method == PaymentMethod.MIXTO -> PaymentForm.CONTADO
            else -> PaymentForm.DESCONOCIDA
        }
        return PaymentInfo(
            form = inferredForm,
            creditDays = creditDays,
            method = method,
            formInferred = explicitForm == null && inferredForm != PaymentForm.DESCONOCIDA,
        )
    }

    private fun paymentMethod(rows: List<TextRow>): PaymentMethod {
        val relevant = rows.filterNot { row ->
            row.norm.contains("RESOLUCION") || row.norm.contains("SISTEMA POS") || row.norm.contains("FACTURADOR")
        }
        val text = relevant.joinToString(" ") { it.norm }
        if (UNDEFINED.containsMatchIn(text)) return PaymentMethod.NO_DEFINIDO
        val card = CARD.containsMatchIn(text)
        val transfer = TRANSFER.containsMatchIn(text)
        val cash = relevant.any { row -> CASH.containsMatchIn(row.norm) && Money.findAll(row.norm).any { it.cents > 0 } }
        val electronic = listOf(card, transfer).count { it }
        return when {
            cash && electronic > 0 -> PaymentMethod.MIXTO
            card -> PaymentMethod.TARJETA
            transfer -> PaymentMethod.TRANSFERENCIA
            cash -> PaymentMethod.EFECTIVO
            else -> PaymentMethod.DESCONOCIDO
        }
    }
}
