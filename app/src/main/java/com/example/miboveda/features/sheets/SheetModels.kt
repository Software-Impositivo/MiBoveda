package com.example.miboveda.features.sheets

import com.example.miboveda.features.receipts.data.local.FacturaEntity

/** Configuración de la hoja de cálculo anual. */
object SheetConfig {
    const val FOLDER_NAME = "Mi Bóveda"
    const val SUMMARY_TAB = "Resumen"

    /** Los 12 meses con su número de 2 dígitos como pide el diseño. */
    val MONTH_TABS = listOf(
        "01 - Enero", "02 - Febrero", "03 - Marzo", "04 - Abril",
        "05 - Mayo", "06 - Junio", "07 - Julio", "08 - Agosto",
        "09 - Septiembre", "10 - Octubre", "11 - Noviembre", "12 - Diciembre",
    )

    val DETAIL_HEADERS = listOf(
        "Id", "Fecha", "Hora", "Tipo de documento", "Vendedor", "NIT",
        "Calidad tributaria", "Prefijo", "Número", "Comprador", "Doc. Comprador",
        "Forma de pago", "Plazo (días)", "Medio de pago", "Categoría",
        "Subtotal", "IVA", "INC", "Imp. Bolsas", "Otros imp.", "Total",
        "Deducción 1%", "Motivo deducción", "CUFE/CUDE", "Foto en Drive", "Sincronizado el",
    )
}

/** Prepara una fila de la pestaña de detalle a partir de una [FacturaEntity]. */
fun FacturaEntity.toSheetRow(nowIso: String): List<Any> = listOf(
    sheetRowId,
    millisToDateString(fecha),
    hora.orEmpty(),
    tipoDocumento.orEmpty(),
    establecimiento,
    nit,
    calidadTributaria.orEmpty(),
    prefijo.orEmpty(),
    numeroFactura,
    compradorNombre.orEmpty(),
    compradorDocumento.orEmpty(),
    formaPago.orEmpty(),
    plazoDias ?: "",
    medioPago.orEmpty(),
    categoria,
    centsToPesosDouble(subtotalCents),
    centsToPesosDouble(ivaCents),
    centsToPesosDouble(incCents),
    centsToPesosDouble(bolsasCents),
    centsToPesosDouble(otrosImpuestosCents),
    centsToPesosDouble(totalCents),
    deduccion1pct.orEmpty(),
    motivoDeduccion.orEmpty(),
    cufe.orEmpty(),
    driveFileId?.let { "https://drive.google.com/file/d/$it/view" }.orEmpty(),
    nowIso,
)

private fun centsToPesosDouble(cents: Long): Double = cents / 100.0

private fun millisToDateString(millis: Long): String =
    java.time.Instant.ofEpochMilli(millis)
        .atZone(java.time.ZoneOffset.UTC)
        .toLocalDate()
        .toString()
