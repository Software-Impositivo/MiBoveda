package com.example.miboveda.features.sheets

import com.example.miboveda.features.backup.rowKey
import com.example.miboveda.features.backup.toBackup
import com.example.miboveda.features.backup.toJsonString
import com.example.miboveda.features.receipts.data.local.FacturaEntity
import com.example.miboveda.features.receipts.presentation.CategoriaStore
import java.time.Instant
import java.time.ZoneId

/**
 * Estructura de la hoja de cálculo anual. La comparten la hoja de Google que se sincroniza
 * con Drive y el Excel (.xlsx) que va dentro del ZIP exportado, así ambos se ven igual.
 *
 * - Una hoja por año: "Mi Bóveda AAAA".
 * - Pestaña "Resumen" con el total de cada mes (fórmulas) y 12 pestañas "01 - Enero" … "12 - Diciembre".
 * - Una fila por factura. La columna "Id" la identifica y la última ("Respaldo") guarda la
 *   factura completa en JSON: es lo que se usa para restaurar. No hay que editarla a mano.
 */
object SheetLayout {

    const val SUMMARY_TAB = "Resumen"

    val MONTH_TABS = listOf(
        "01 - Enero", "02 - Febrero", "03 - Marzo", "04 - Abril",
        "05 - Mayo", "06 - Junio", "07 - Julio", "08 - Agosto",
        "09 - Septiembre", "10 - Octubre", "11 - Noviembre", "12 - Diciembre",
    )

    val HEADERS = listOf(
        "Id", "Fecha", "Hora", "Tipo de documento", "Vendedor", "NIT",
        "Calidad tributaria", "Prefijo", "Número", "Comprador", "Doc. comprador",
        "Forma de pago", "Plazo (días)", "Medio de pago", "Categoría",
        "Subtotal", "IVA", "INC", "Imp. bolsas", "Otros imp.", "Total",
        "Deducción 1%", "Motivo deducción", "CUFE/CUDE", "Foto en Drive", "Actualizado el",
        "Respaldo (no editar)",
    )

    /** Columnas con montos en pesos (índices desde 0): Subtotal … Total. */
    val MONEY_COLUMNS: Set<Int> = (HEADERS.indexOf("Subtotal")..HEADERS.indexOf("Total")).toSet()

    /** En "Resumen": Subtotal, IVA y Total. */
    val SUMMARY_MONEY_COLUMNS: Set<Int> = setOf(2, 3, 4)

    /** Letra de la última columna ("AA"), que es la del respaldo en JSON. */
    val LAST_COLUMN: String = columnLetter(HEADERS.size)
    val BACKUP_COLUMN: String = LAST_COLUMN

    private val COL_SUBTOTAL = columnLetter(HEADERS.indexOf("Subtotal") + 1)
    private val COL_IVA = columnLetter(HEADERS.indexOf("IVA") + 1)
    private val COL_TOTAL = columnLetter(HEADERS.indexOf("Total") + 1)

    private val NAME_REGEX = Regex("""^Mi Bóveda (\d{4})$""")

    fun spreadsheetName(year: Int): String = "Mi Bóveda $year"

    fun yearFromName(name: String): Int? = NAME_REGEX.find(name.trim())?.groupValues?.get(1)?.toIntOrNull()

    fun monthTab(month: Int): String = MONTH_TABS[month - 1]

    /** Rango en notación A1 con el nombre de la pestaña entre comillas: 'Mes'!A1:B2. */
    fun range(tab: String, cells: String): String = "'${tab.replace("'", "''")}'!$cells"

    /** 1 → A, 26 → Z, 27 → AA. */
    fun columnLetter(index: Int): String {
        var n = index
        val sb = StringBuilder()
        while (n > 0) {
            val rem = (n - 1) % 26
            sb.append('A' + rem)
            n = (n - 1) / 26
        }
        return sb.reverse().toString()
    }

    fun yearOf(f: FacturaEntity): Int = Instant.ofEpochMilli(f.fecha).atZone(ZoneId.systemDefault()).year
    fun monthOf(f: FacturaEntity): Int = Instant.ofEpochMilli(f.fecha).atZone(ZoneId.systemDefault()).monthValue

    /** Valores de la fila de [f]: textos o números (Double/Int). El orden es el de [HEADERS]. */
    fun row(f: FacturaEntity, updatedAt: String): List<Any> = listOf(
        f.rowKey,
        Instant.ofEpochMilli(f.fecha).atZone(ZoneId.systemDefault()).toLocalDate().toString(),
        f.hora.orEmpty(),
        f.tipoDocumento.orEmpty(),
        f.establecimiento,
        f.nit,
        f.calidadTributaria.orEmpty(),
        f.prefijo.orEmpty(),
        f.numeroFactura,
        f.compradorNombre.orEmpty(),
        f.compradorDocumento.orEmpty(),
        f.formaPago.orEmpty(),
        f.plazoDias ?: "",
        f.medioPago.orEmpty(),
        CategoriaStore.labelFor(f.categoria),
        f.subtotalCents / 100.0,
        f.ivaCents / 100.0,
        f.incCents / 100.0,
        f.bolsasCents / 100.0,
        f.otrosImpuestosCents / 100.0,
        f.totalCents / 100.0,
        f.deduccion1pct.orEmpty(),
        f.motivoDeduccion.orEmpty(),
        f.cufe.orEmpty(),
        f.driveFileId?.let { "https://drive.google.com/file/d/$it/view" }.orEmpty(),
        updatedAt,
        f.toBackup().toJsonString(),
    )

    /**
     * Contenido de la pestaña "Resumen": encabezado, una fila por mes y el total del año.
     * Las celdas que empiezan con "=" son fórmulas. [lastRow] es la última fila que cubren
     * los rangos ("" = columna abierta, para Google Sheets; "1048576" para Excel).
     */
    fun summaryRows(lastRow: String): List<List<Any>> {
        val header = listOf<Any>("Mes", "Recibos", "Subtotal", "IVA", "Total")
        val months = MONTH_TABS.map { tab ->
            listOf<Any>(
                tab.substringAfter(" - "),
                "=COUNTA(${range(tab, "A2:A$lastRow")})",
                "=SUM(${range(tab, "${COL_SUBTOTAL}2:$COL_SUBTOTAL$lastRow")})",
                "=SUM(${range(tab, "${COL_IVA}2:$COL_IVA$lastRow")})",
                "=SUM(${range(tab, "${COL_TOTAL}2:$COL_TOTAL$lastRow")})",
            )
        }
        val totalRow = MONTH_TABS.size + 1 // fila 13 = diciembre
        val total = listOf<Any>(
            "Total del año",
            "=SUM(B2:B$totalRow)",
            "=SUM(C2:C$totalRow)",
            "=SUM(D2:D$totalRow)",
            "=SUM(E2:E$totalRow)",
        )
        return listOf(header) + months + listOf(total)
    }
}
