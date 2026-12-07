package com.example.miboveda.features.ocr.parser

import com.example.miboveda.features.receipts.domain.model.DeductionStatus
import com.example.miboveda.features.receipts.domain.model.DocumentType
import com.example.miboveda.features.receipts.domain.model.PaymentMethod

data class DeductionResult(val status: DeductionStatus, val reasons: List<String>)

/**
 * Revisa los requisitos de la deducción del 1 % de compras con factura electrónica
 * (art. 336 num. 5 E.T.) que se pueden ver en la foto:
 * factura electrónica de venta, a nombre del comprador (no "consumidor final")
 * y pagada con un medio electrónico. No reemplaza la revisión de un contador.
 */
object DeductionEvaluator {

    fun evaluate(
        type: DocumentType,
        hasCufe: Boolean,
        isFinalConsumer: Boolean,
        buyerId: String,
        method: PaymentMethod,
    ): DeductionResult {
        val blocking = mutableListOf<String>()
        val doubts = mutableListOf<String>()

        when (type) {
            DocumentType.FACTURA_ELECTRONICA -> Unit
            DocumentType.DOCUMENTO_EQUIVALENTE_ELECTRONICO ->
                doubts += "Es un documento equivalente, no una factura electrónica de venta"
            DocumentType.FACTURA_PAPEL, DocumentType.DOCUMENTO_EQUIVALENTE ->
                blocking += "No es una factura electrónica (${type.label.lowercase()})"
            DocumentType.NO_IDENTIFICADO -> doubts += "No se pudo confirmar que sea factura electrónica"
        }
        if (type == DocumentType.FACTURA_ELECTRONICA && !hasCufe) doubts += "No se leyó el CUFE"

        when {
            isFinalConsumer -> blocking += "La factura no está a tu nombre (consumidor final)"
            buyerId.isBlank() -> doubts += "No se leyó el documento del comprador"
        }

        when (method.isElectronic) {
            true -> Unit
            false -> blocking += "Pagada en efectivo"
            null -> doubts += "Medio de pago: ${method.label.lowercase()}"
        }

        return when {
            blocking.isNotEmpty() -> DeductionResult(DeductionStatus.NO_CUMPLE, blocking + doubts)
            doubts.isNotEmpty() -> DeductionResult(DeductionStatus.REVISAR, doubts)
            else -> DeductionResult(DeductionStatus.CUMPLE, emptyList())
        }
    }
}
