package com.example.miboveda.features.receipts.domain.model

/** Categorías de gasto de Mi Bóveda. */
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
 * Los montos van como texto para que los campos sean editables sin fricción;
 * se convierten a números al guardar.
 */
data class ReceiptDraft(
    val establecimiento: String = "",
    val nit: String = "",
    val fecha: String = "",
    val numeroFactura: String = "",
    val subtotal: String = "",
    val iva: String = "",
    val total: String = "",
    val categoria: Categoria = Categoria.OTROS,
)

/** Estado de sincronización con Google Drive de una factura guardada. */
enum class SyncStatus { PENDIENTE_SUBIR, SUBIENDO, SINCRONIZADA, ERROR }
