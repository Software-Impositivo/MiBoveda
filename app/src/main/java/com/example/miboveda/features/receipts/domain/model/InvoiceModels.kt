package com.example.miboveda.features.receipts.domain.model

import kotlinx.serialization.Serializable

/** Tipo de soporte según lo que se lee en la factura. */
enum class DocumentType(val label: String) {
    FACTURA_ELECTRONICA("Factura electrónica de venta"),
    DOCUMENTO_EQUIVALENTE_ELECTRONICO("Documento equivalente electrónico"),
    FACTURA_PAPEL("Factura en papel (talonario o contingencia)"),
    DOCUMENTO_EQUIVALENTE("Documento equivalente (no electrónico)"),
    NO_IDENTIFICADO("No identificado"),
}

enum class PaymentForm(val label: String) {
    CONTADO("Contado"),
    CREDITO("Crédito"),
    DESCONOCIDA("Sin dato"),
}

/** [isElectronic] es null cuando no se puede saber. */
enum class PaymentMethod(val label: String, val isElectronic: Boolean?) {
    EFECTIVO("Efectivo", false),
    TARJETA("Tarjeta débito/crédito", true),
    TRANSFERENCIA("Transferencia / PSE / billetera", true),
    MIXTO("Mixto", null),
    NO_DEFINIDO("No definido en la factura", null),
    DESCONOCIDO("Sin dato", null),
}

enum class TaxKind(val label: String) {
    IVA("IVA"),
    INC("Impuesto nacional al consumo"),
    BOLSAS("Impuesto a las bolsas plásticas"),
    EXCLUIDO("Excluido de IVA"),
    EXENTO("Exento de IVA"),
    OTRO("Otro impuesto"),
}

/** Resultado de revisar los requisitos de la deducción del 1 % (art. 336 num. 5 E.T.). */
enum class DeductionStatus(val label: String) {
    CUMPLE("Sí"),
    NO_CUMPLE("No"),
    REVISAR("Revisar"),
}

/** Campos que la pantalla de revisión puede marcar para que el usuario los verifique. */
enum class InvoiceField {
    TIPO, EMISOR, NIT, COMPRADOR, DOC_COMPRADOR, NUMERO, FECHA,
    FORMA_PAGO, MEDIO_PAGO, SUBTOTAL, IVA, TOTAL, CUFE,
}

@Serializable
data class TaxLine(
    val kind: TaxKind,
    val ratePercent: String? = null,
    val baseCents: Long? = null,
    val amountCents: Long,
)

@Serializable
data class InvoiceItem(
    val quantity: String,
    val unit: String = "",
    val description: String,
    val code: String = "",
    val unitPriceCents: Long? = null,
    val totalCents: Long,
    val taxId: String = "",
)
