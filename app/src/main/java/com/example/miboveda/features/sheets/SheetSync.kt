package com.example.miboveda.features.sheets

import com.example.miboveda.features.backup.BackupJson
import com.example.miboveda.features.backup.FacturaBackup
import com.example.miboveda.features.backup.rowKey
import com.example.miboveda.features.drive.DriveUploader
import com.example.miboveda.features.receipts.data.local.FacturaEntity
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

/**
 * Mantiene las hojas de cálculo anuales "Mi Bóveda AAAA" (dentro de la carpeta "Mi Bóveda"
 * de Drive) al día con las facturas del teléfono, y las lee para restaurar.
 *
 * Una instancia vive durante una sola ejecución de la sincronización: guarda en memoria qué
 * hojas existen y dónde está cada fila, para no repetir lecturas.
 */
class SheetSync(
    accessToken: String,
    private val drive: DriveUploader = DriveUploader(),
    private val sheets: SheetsClient = SheetsClient(accessToken),
) {
    private val token = accessToken
    private val rootId: String by lazy { drive.rootFolderId(token) }

    /** año → id de la hoja. */
    private val spreadsheets: MutableMap<Int, String> by lazy {
        drive.listSpreadsheets(token, rootId)
            .mapNotNull { f -> SheetLayout.yearFromName(f.name)?.let { it to f.id } }
            .toMap()
            .toMutableMap()
    }

    /** Hojas cuya estructura (pestañas y encabezados) ya se verificó en esta ejecución. */
    private val layoutChecked = mutableSetOf<String>()

    /** id de hoja → (clave de fila → ubicación). Se invalida al borrar filas. */
    private val rowIndex = mutableMapOf<String, Map<String, RowRef>>()

    private data class RowRef(val tab: String, val row: Int)

    private val now: String
        get() = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"))

    // ─────────────────────────── Escritura ───────────────────────────

    /**
     * Crea o actualiza la fila de [factura] en la pestaña de su mes. Si la factura cambió de
     * mes o de año (se editó la fecha), borra la fila vieja y la agrega donde corresponde.
     */
    fun upsert(factura: FacturaEntity) {
        val key = factura.rowKey
        val targetSheet = spreadsheetFor(SheetLayout.yearOf(factura))
        val targetTab = SheetLayout.monthTab(SheetLayout.monthOf(factura))
        val values = listOf(SheetLayout.row(factura, now))

        val found = findRow(key)
        if (found != null && found.first == targetSheet && found.second.tab == targetTab) {
            val row = found.second.row
            sheets.update(targetSheet, SheetLayout.range(targetTab, "A$row:${SheetLayout.LAST_COLUMN}$row"), values)
            return
        }
        if (found != null) deleteRow(found.first, found.second)
        sheets.append(targetSheet, SheetLayout.range(targetTab, "A1:${SheetLayout.LAST_COLUMN}1"), values)
        rowIndex.remove(targetSheet) // la nueva fila cambia el índice
    }

    /** Borra la fila con la clave [key] (si existe en alguna hoja). */
    fun delete(key: String) {
        val found = findRow(key) ?: return
        deleteRow(found.first, found.second)
    }

    // ─────────────────────────── Lectura ───────────────────────────

    /** Todas las facturas guardadas en las hojas de todos los años (columna "Respaldo"). */
    fun readAllBackups(): List<FacturaBackup> {
        val result = mutableListOf<FacturaBackup>()
        for (spreadsheetId in spreadsheets.values) {
            val tabs = sheets.sheetIds(spreadsheetId).keys.filter { it in SheetLayout.MONTH_TABS }
            if (tabs.isEmpty()) continue
            val col = SheetLayout.BACKUP_COLUMN
            val ranges = tabs.map { SheetLayout.range(it, "${col}2:$col") }
            sheets.batchGet(spreadsheetId, ranges).flatten().forEach { row ->
                val cell = row.firstOrNull()?.takeIf { it.isNotBlank() } ?: return@forEach
                runCatching { BackupJson.decodeFromString(FacturaBackup.serializer(), cell) }
                    .getOrNull()
                    ?.let(result::add)
            }
        }
        return result
    }

    // ─────────────────────────── Internos ───────────────────────────

    /** Id de la hoja del año [year]; la crea (con su estructura) si no existe. */
    private fun spreadsheetFor(year: Int): String {
        val id = spreadsheets[year] ?: drive.createSpreadsheet(token, SheetLayout.spreadsheetName(year), rootId)
            .also { spreadsheets[year] = it }
        ensureLayout(id)
        return id
    }

    /**
     * Deja la hoja con la pestaña "Resumen" y las 12 pestañas de meses con encabezados. Es
     * idempotente: si una ejecución anterior se cortó a medias, completa lo que falte.
     */
    private fun ensureLayout(spreadsheetId: String) {
        if (spreadsheetId in layoutChecked) return
        val existing = sheets.sheetIds(spreadsheetId)
        val requests = JSONArray()
        val newSummary = SheetLayout.SUMMARY_TAB !in existing
        if (newSummary) {
            // La hoja nueva trae una pestaña vacía ("Hoja 1"): se renombra a "Resumen".
            val firstId = existing.values.firstOrNull()
            if (firstId != null && existing.size == 1) {
                requests.put(
                    JSONObject().put(
                        "updateSheetProperties",
                        JSONObject()
                            .put("properties", JSONObject().put("sheetId", firstId).put("title", SheetLayout.SUMMARY_TAB))
                            .put("fields", "title"),
                    ),
                )
            } else {
                requests.put(addSheetRequest(SheetLayout.SUMMARY_TAB))
            }
        }
        val missingMonths = SheetLayout.MONTH_TABS.filter { it !in existing }
        missingMonths.forEach { requests.put(addSheetRequest(it)) }
        sheets.batchUpdate(spreadsheetId, requests)

        val headers = listOf<Any>() + SheetLayout.HEADERS
        sheets.batchUpdateValues(
            spreadsheetId,
            missingMonths.map { SheetLayout.range(it, "A1:${SheetLayout.LAST_COLUMN}1") to listOf(headers) },
            userEntered = false,
        )
        if (newSummary) {
            val rows = SheetLayout.summaryRows(lastRow = "")
            sheets.batchUpdateValues(
                spreadsheetId,
                listOf(SheetLayout.range(SheetLayout.SUMMARY_TAB, "A1:E${rows.size}") to rows),
                userEntered = true,
            )
        }
        layoutChecked += spreadsheetId
    }

    private fun addSheetRequest(title: String): JSONObject = JSONObject().put(
        "addSheet",
        JSONObject().put(
            "properties",
            JSONObject()
                .put("title", title)
                .put("gridProperties", JSONObject().put("frozenRowCount", 1)),
        ),
    )

    /** Busca la fila [key] en las hojas de todos los años. Devuelve (id de hoja, ubicación). */
    private fun findRow(key: String): Pair<String, RowRef>? {
        for (spreadsheetId in spreadsheets.values) {
            val ref = indexOf(spreadsheetId)[key]
            if (ref != null) return spreadsheetId to ref
        }
        return null
    }

    private fun indexOf(spreadsheetId: String): Map<String, RowRef> = rowIndex.getOrPut(spreadsheetId) {
        val tabs = sheets.sheetIds(spreadsheetId).keys.filter { it in SheetLayout.MONTH_TABS }
        if (tabs.isEmpty()) return@getOrPut emptyMap()
        val columns = sheets.batchGet(spreadsheetId, tabs.map { SheetLayout.range(it, "A2:A") })
        buildMap {
            tabs.zip(columns).forEach { (tab, rows) ->
                rows.forEachIndexed { i, row ->
                    val key = row.firstOrNull()?.takeIf { it.isNotBlank() } ?: return@forEachIndexed
                    put(key, RowRef(tab, row = i + 2)) // fila 1 = encabezados
                }
            }
        }
    }

    private fun deleteRow(spreadsheetId: String, ref: RowRef) {
        val sheetId = sheets.sheetIds(spreadsheetId)[ref.tab] ?: return
        val request = JSONObject().put(
            "deleteDimension",
            JSONObject().put(
                "range",
                JSONObject()
                    .put("sheetId", sheetId)
                    .put("dimension", "ROWS")
                    .put("startIndex", ref.row - 1)
                    .put("endIndex", ref.row),
            ),
        )
        sheets.batchUpdate(spreadsheetId, JSONArray().put(request))
        rowIndex.remove(spreadsheetId) // las filas de abajo cambiaron de número
    }
}
