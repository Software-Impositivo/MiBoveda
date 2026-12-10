package com.example.miboveda.features.receipts.domain.model

/** Categorías de gasto de Mi Bóveda (el usuario puede renombrarlas o agregar más). */
enum class Categoria(val label: String) {
    ALIMENTACION("Alimentación"),
    SALUD("Salud"),
    EDUCACION("Educación"),
    TRANSPORTE("Transporte"),
    VIVIENDA("Vivienda"),
    SERVICIOS("Servicios"),
    OCIO("Ocio"),
    OTROS("Otros"),
}

/**
 * Borrador de una factura, tal y como se edita en la pantalla "Revisa tu recibo".
 * Los montos van como texto en formato colombiano ("27.899,99") para que los campos
 * sean editables sin fricción; se convierten a centavos al guardar.
 *
 * [categoria] es el id de la categoría (nombre de enum base o nombre de categoría
 * personalizada); así se mantiene la edición de categorías dinámica.
 */
data class ReceiptDraft(
    val tipoDocumento: DocumentType = DocumentType.NO_IDENTIFICADO,
    val establecimiento: String = "",
    /** NIT del vendedor con DV: "900276962-1". */
    val nit: String = "",
    val calidadTributaria: String = "",
    val prefijo: String = "",
    /** Consecutivo sin prefijo: "172855". */
    val numeroFactura: String = "",
    /** Fecha de generación en formato ISO: "2026-11-22". */
    val fecha: String = "",
    val hora: String = "",
    val fechaValidacion: String = "",
    val compradorNombre: String = "",
    val compradorDocumento: String = "",
    val formaPago: PaymentForm = PaymentForm.DESCONOCIDA,
    val plazoDias: String = "",
    val medioPago: PaymentMethod = PaymentMethod.DESCONOCIDO,
    val subtotal: String = "",
    val iva: String = "",
    val inc: String = "",
    val impuestoBolsas: String = "",
    val otrosImpuestos: String = "",
    val total: String = "",
    val cufe: String = "",
    val urlDian: String = "",
    val resolucion: String = "",
    val software: String = "",
    val impuestos: List<TaxLine> = emptyList(),
    val items: List<InvoiceItem> = emptyList(),
    val advertencias: List<String> = emptyList(),
    val camposRevisar: Set<InvoiceField> = emptySet(),
    val categoria: String = Categoria.OTROS.name,
)

/** Estado de sincronización con Google Drive de una factura guardada. */
enum class SyncStatus { PENDIENTE_SUBIR, SUBIENDO, SINCRONIZADA, ERROR }
