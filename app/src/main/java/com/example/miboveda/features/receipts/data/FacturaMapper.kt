package com.example.miboveda.features.receipts.data

import com.example.miboveda.features.ocr.parser.Money
import com.example.miboveda.features.receipts.data.local.FacturaEntity
import com.example.miboveda.features.receipts.domain.model.DocumentType
import com.example.miboveda.features.receipts.domain.model.InvoiceField
import com.example.miboveda.features.receipts.domain.model.InvoiceItem
import com.example.miboveda.features.receipts.domain.model.PaymentForm
import com.example.miboveda.features.receipts.domain.model.PaymentMethod
import com.example.miboveda.features.receipts.domain.model.ReceiptDraft
import com.example.miboveda.features.receipts.domain.model.TaxLine
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import java.time.Instant
import java.time.ZoneId

private val json = Json { ignoreUnknownKeys = true }

/** Convierte una factura guardada a un borrador editable para la pantalla de edición. */
fun FacturaEntity.toDraft(): ReceiptDraft {
    val fechaIso = Instant.ofEpochMilli(fecha)
        .atZone(ZoneId.systemDefault())
        .toLocalDate()
        .toString()

    val impuestos = impuestosJson?.let {
        runCatching { json.decodeFromString(ListSerializer(TaxLine.serializer()), it) }.getOrNull()
    } ?: emptyList()

    val items = itemsJson?.let {
        runCatching { json.decodeFromString(ListSerializer(InvoiceItem.serializer()), it) }.getOrNull()
    } ?: emptyList()

    // numeroFactura guarda "prefijo+consecutivo"; separamos el prefijo para editarlos por separado.
    val prefijoGuardado = prefijo.orEmpty()
    val consecutivo = if (prefijoGuardado.isNotBlank() && numeroFactura.startsWith(prefijoGuardado)) {
        numeroFactura.removePrefix(prefijoGuardado)
    } else {
        numeroFactura
    }

    return ReceiptDraft(
        tipoDocumento = tipoDocumento?.let { runCatching { DocumentType.valueOf(it) }.getOrNull() } ?: DocumentType.NO_IDENTIFICADO,
        establecimiento = establecimiento,
        nit = nit,
        prefijo = prefijoGuardado,
        numeroFactura = consecutivo,
        fecha = fechaIso,
        hora = hora.orEmpty(),
        fechaValidacion = fechaValidacion.orEmpty(),
        calidadTributaria = calidadTributaria.orEmpty(),
        compradorNombre = compradorNombre.orEmpty(),
        compradorDocumento = compradorDocumento.orEmpty(),
        formaPago = formaPago?.let { runCatching { PaymentForm.valueOf(it) }.getOrNull() } ?: PaymentForm.CONTADO,
        plazoDias = plazoDias?.toString().orEmpty(),
        medioPago = medioPago?.let { runCatching { PaymentMethod.valueOf(it) }.getOrNull() } ?: PaymentMethod.DESCONOCIDO,
        subtotal = centsToText(subtotalCents),
        iva = centsToText(ivaCents),
        inc = centsToText(incCents),
        impuestoBolsas = centsToText(bolsasCents),
        otrosImpuestos = centsToText(otrosImpuestosCents),
        total = Money.format(totalCents),
        cufe = cufe.orEmpty(),
        urlDian = urlDian.orEmpty(),
        resolucion = resolucion.orEmpty(),
        software = software.orEmpty(),
        impuestos = impuestos,
        items = items,
        categoria = categoria,
        advertencias = emptyList(),
        camposRevisar = emptySet<InvoiceField>(),
    )
}

private fun centsToText(cents: Long): String = if (cents > 0) Money.format(cents) else ""
