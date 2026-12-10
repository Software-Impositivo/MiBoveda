package com.example.miboveda.features.ocr.parser

import com.example.miboveda.features.receipts.domain.model.DocumentType
import com.example.miboveda.features.receipts.domain.model.InvoiceField
import com.example.miboveda.features.receipts.domain.model.InvoiceItem
import com.example.miboveda.features.receipts.domain.model.PaymentForm
import com.example.miboveda.features.receipts.domain.model.PaymentMethod
import com.example.miboveda.features.receipts.domain.model.TaxKind
import com.example.miboveda.features.receipts.domain.model.TaxLine
import java.time.LocalDate
import kotlin.math.abs

data class ParsedInvoice(
    val documentType: DocumentType,
    val issuerName: String,
    val issuerNit: String,
    val issuerDv: String,
    val taxQualities: List<String>,
    val buyerName: String,
    val buyerId: String,
    val isFinalConsumer: Boolean,
    val prefix: String,
    val number: String,
    val issueDate: LocalDate?,
    val issueTime: String,
    val validationDateTime: String,
    val paymentForm: PaymentForm,
    val creditDays: Int?,
    val paymentMethod: PaymentMethod,
    val subtotalCents: Long?,
    val ivaCents: Long?,
    val incCents: Long?,
    val bagTaxCents: Long?,
    val otherTaxesCents: Long?,
    val totalCents: Long?,
    val taxLines: List<TaxLine>,
    val items: List<InvoiceItem>,
    val cufe: String,
    val cufeComplete: Boolean,
    val dianUrl: String,
    val resolution: String,
    val softwareInfo: String,
    val qrRead: Boolean,
    val warnings: List<String>,
    val lowConfidence: Set<InvoiceField>,
    val deduction: DeductionResult,
)

/**
 * Orquesta la extracción: QR primero (datos exactos validados por la DIAN),
 * luego el texto, y al final validaciones cruzadas que generan advertencias.
 * Es Kotlin puro (sin Android) para poder probarlo con JUnit.
 */
class InvoiceParser(private val today: () -> LocalDate = { LocalDate.now() }) {

    fun parse(rows: List<TextRow>, qrPayloads: List<String> = emptyList()): ParsedInvoice {
        val qr = qrPayloads.firstNotNullOfOrNull(DianQrParser::parse)
        val issuer = IssuerExtractor.extract(rows)
        val otherNits = IssuerExtractor.nitCandidates(rows)
            .filter { it.rowIndex != issuer.nitRowIndex && it.base != issuer.nit && !isSoftwareRow(rows[it.rowIndex]) }
            .map { it.rowIndex to it.base }
        val buyer = BuyerExtractor.extract(rows, issuer.nitRowIndex, otherNits)
        val document = DocumentExtractor.extract(rows)
        val dates = DateTimeExtractor.extract(rows)
        val payment = PaymentExtractor.extract(rows)
        val itemsInfo = ItemsExtractor.extract(rows)
        val amounts = AmountsExtractor.extract(rows, itemsInfo.rowIndexes)
        val textCufe = CufeExtractor.extract(rows)

        val warnings = mutableListOf<String>()
        val low = mutableSetOf<InvoiceField>()

        // --- Número de factura ---
        val (prefix, number) = if (qr?.number != null) {
            DocumentExtractor.splitPrefix(qr.number, document.resolution.prefix.ifEmpty { document.prefix })
        } else {
            document.prefix to document.number
        }
        if (number.isEmpty()) low += InvoiceField.NUMERO

        // --- NIT del emisor ---
        var nit = issuer.nit
        var dv = issuer.dv
        if (qr?.issuerNit != null && qr.issuerNit != nit) {
            if (nit.isNotEmpty()) warnings += "El NIT leído (${Nit.format(nit, dv)}) no coincide con el del QR; se usa el del QR"
            nit = qr.issuerNit
            dv = Nit.checkDigit(nit)?.toString().orEmpty()
        }
        if (nit.isEmpty()) {
            low += InvoiceField.NIT
            warnings += "No se encontró el NIT del vendedor"
        } else if (dv.isEmpty()) {
            dv = Nit.checkDigit(nit)?.toString().orEmpty()
            low += InvoiceField.NIT
        } else if (!Nit.isValid(nit, dv)) {
            low += InvoiceField.NIT
            warnings += "El dígito de verificación del NIT ${Nit.format(nit, dv)} no es válido"
        }
        if (issuer.name.isEmpty() || issuer.nameIsGuess) low += InvoiceField.EMISOR

        // --- Comprador ---
        val buyerId = buyer.id.ifEmpty { qr?.buyerId.orEmpty() }
        val finalConsumer = buyer.isFinalConsumer || buyerId.matches(Regex("""^2{9,}$"""))
        if (buyer.nameIsGuess || buyer.name.isEmpty()) low += InvoiceField.COMPRADOR
        if (buyerId.isEmpty()) low += InvoiceField.DOC_COMPRADOR
        if (qr?.buyerId != null && buyer.id.isNotEmpty() && qr.buyerId != buyer.id) {
            warnings += "El documento del comprador no coincide con el del QR"
            low += InvoiceField.DOC_COMPRADOR
        }

        // --- Fecha ---
        var issueDate = dates.issueDate
        if (qr?.issueDate != null && qr.issueDate != issueDate) {
            if (issueDate != null) warnings += "La fecha impresa ($issueDate) no coincide con la del QR (${qr.issueDate})"
            issueDate = qr.issueDate
        }
        when {
            issueDate == null -> {
                low += InvoiceField.FECHA
                warnings += "No se encontró la fecha de la factura"
            }
            issueDate.isAfter(today()) -> {
                low += InvoiceField.FECHA
                warnings += "La fecha $issueDate está en el futuro"
            }
            !dates.fromLabel && qr?.issueDate == null -> low += InvoiceField.FECHA
        }

        // --- Valores: el QR manda; el texto aporta el detalle por impuesto ---
        val textIva = amounts.taxSum(TaxKind.IVA)
        val inc = amounts.taxSum(TaxKind.INC)
        val bags = amounts.taxSum(TaxKind.BOLSAS)
        val textOther = amounts.taxSum(TaxKind.OTRO)
        val textTaxes = listOfNotNull(textIva, inc, bags, textOther).sum()

        val total = qr?.totalCents ?: amounts.totalCents
        val iva = qr?.ivaCents ?: textIva ?: if (total != null) 0L else null
        val other = when {
            textOther != null -> textOther
            qr?.otherTaxesCents != null && (inc ?: 0) + (bags ?: 0) == 0L && qr.otherTaxesCents > 0 -> qr.otherTaxesCents
            else -> null
        }
        val subtotal = qr?.subtotalCents
            ?: amounts.subtotalCents
            ?: amounts.basesSum
            ?: total?.let { it - textTaxes }

        if (qr?.totalCents != null && amounts.totalCents != null &&
            abs(qr.totalCents - amounts.totalCents) > TOLERANCE_CENTS
        ) {
            warnings += "El total impreso (${Money.format(amounts.totalCents)}) no coincide con el del QR (${Money.format(qr.totalCents)})"
        }
        if (total == null) {
            low += InvoiceField.TOTAL
            warnings += "No se encontró el total"
        }
        if (amounts.paidCents != null && total != null && abs(amounts.paidCents - total) > TOLERANCE_CENTS &&
            payment.form != PaymentForm.CREDITO
        ) {
            low += InvoiceField.TOTAL
        }
        if (total != null && subtotal != null) {
            val taxes = (iva ?: 0) + (inc ?: 0) + (bags ?: 0) + (other ?: 0)
            if (abs(subtotal + taxes - total) > TOLERANCE_CENTS * (1 + amounts.taxLines.size)) {
                low += setOf(InvoiceField.SUBTOTAL, InvoiceField.IVA, InvoiceField.TOTAL)
                warnings += "Base + impuestos (${Money.format(subtotal + taxes)}) no suma el total (${Money.format(total)})"
            }
        }
        val noTaxes = total != null && subtotal != null && abs(total - subtotal) <= TOLERANCE_CENTS
        if (textIva == null && qr?.ivaCents == null && amounts.taxLines.isEmpty() && !noTaxes) low += InvoiceField.IVA

        // --- CUFE ---
        val cufe = qr?.cufe ?: textCufe?.value.orEmpty()
        val cufeComplete = qr?.cufe != null || textCufe?.isComplete == true
        if (textCufe != null && !textCufe.isComplete && qr?.cufe == null) {
            low += InvoiceField.CUFE
            warnings += "El CUFE impreso está incompleto; escanea de nuevo enfocando el código QR"
        }

        // --- Tipo de documento ---
        val type = when {
            document.type == DocumentType.NO_IDENTIFICADO && cufeComplete -> DocumentType.FACTURA_ELECTRONICA
            else -> document.type
        }
        if (type == DocumentType.NO_IDENTIFICADO) low += InvoiceField.TIPO
        if (type == DocumentType.FACTURA_PAPEL) {
            warnings += "Factura en papel (talonario o contingencia): pide la factura electrónica para tener soporte"
        }
        if (type == DocumentType.FACTURA_ELECTRONICA && !cufeComplete) low += InvoiceField.CUFE

        // --- Pago ---
        if (payment.formInferred || payment.form == PaymentForm.DESCONOCIDA) low += InvoiceField.FORMA_PAGO
        if (payment.method == PaymentMethod.DESCONOCIDO) low += InvoiceField.MEDIO_PAGO

        val deduction = DeductionEvaluator.evaluate(type, cufeComplete, finalConsumer, buyerId, payment.method)

        return ParsedInvoice(
            documentType = type,
            issuerName = issuer.name,
            issuerNit = nit,
            issuerDv = dv,
            taxQualities = issuer.taxQualities,
            buyerName = if (finalConsumer) FINAL_CONSUMER_NAME else buyer.name,
            buyerId = buyerId,
            isFinalConsumer = finalConsumer,
            prefix = prefix,
            number = number,
            issueDate = issueDate,
            issueTime = dates.issueTime.ifEmpty { qr?.time.orEmpty() },
            validationDateTime = dates.validationDateTime,
            paymentForm = payment.form,
            creditDays = payment.creditDays,
            paymentMethod = payment.method,
            subtotalCents = subtotal,
            ivaCents = iva,
            incCents = inc,
            bagTaxCents = bags,
            otherTaxesCents = other,
            totalCents = total,
            taxLines = amounts.taxLines,
            items = itemsInfo.items,
            cufe = cufe,
            cufeComplete = cufeComplete,
            dianUrl = qr?.url ?: if (cufeComplete) DIAN_QUERY_URL + cufe else "",
            resolution = document.resolution.summary(),
            softwareInfo = issuer.softwareInfo,
            qrRead = qr != null,
            warnings = warnings,
            lowConfidence = low,
            deduction = deduction,
        )
    }

    private fun isSoftwareRow(row: TextRow): Boolean =
        row.norm.contains("SISTEMA POS") || row.norm.contains("FACTURADOR") ||
            row.norm.contains("PROVEEDOR") || row.norm.contains("SOFTWARE")

    companion object {
        /** 1 peso: los QR traen centavos y la tirilla los redondea (27.899,99 vs 27.900). */
        const val TOLERANCE_CENTS = 100L
        const val FINAL_CONSUMER_NAME = "Consumidor final"
        const val DIAN_QUERY_URL = "https://catalogo-vpfe.dian.gov.co/document/searchqr?documentkey="
    }
}
