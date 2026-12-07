package com.example.miboveda.features.receipts.data

import com.example.miboveda.features.ocr.evaluateDeduction
import com.example.miboveda.features.ocr.parser.CufeExtractor
import com.example.miboveda.features.receipts.data.local.FacturaDao
import com.example.miboveda.features.receipts.data.local.FacturaEntity
import com.example.miboveda.features.receipts.domain.model.InvoiceItem
import com.example.miboveda.features.receipts.domain.model.ReceiptDraft
import com.example.miboveda.features.receipts.domain.model.SyncStatus
import com.example.miboveda.features.receipts.domain.model.TaxLine
import com.example.miboveda.utils.parseDateToMillis
import com.example.miboveda.utils.parsePesosToCents
import com.example.miboveda.features.backup.FacturaBackup
import com.example.miboveda.features.backup.rowKey
import com.example.miboveda.features.backup.toEntity
import com.example.miboveda.features.sheets.SheetDeletionQueue
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.withContext
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

sealed interface SaveResult {
    data class Success(val id: Long) : SaveResult
    data object Duplicate : SaveResult
    data class Error(val message: String) : SaveResult
}

class FacturaRepository(
    private val dao: FacturaDao,
    private val sheetDeletions: SheetDeletionQueue,
) {

    private val json = Json { ignoreUnknownKeys = true }

    fun observeAll(ownerEmail: String): Flow<List<FacturaEntity>> = dao.observeAll(ownerEmail)

    suspend fun byId(id: Long): FacturaEntity? = dao.byId(id)

    /**
     * Duplicados: por CUFE si existe; si no, por NIT + número + total.
     * [excludeId] es la propia factura cuando se está editando.
     */
    private suspend fun isDuplicate(
        ownerEmail: String,
        cufe: String,
        nit: String,
        numero: String,
        totalCents: Long,
        excludeId: Long = -1,
    ): Boolean = if (cufe.length == CufeExtractor.LENGTH) {
        dao.findByCufe(ownerEmail, cufe, excludeId) != null
    } else {
        dao.findDuplicates(ownerEmail, nit, numero, totalCents, excludeId).isNotEmpty()
    }

    suspend fun save(draft: ReceiptDraft, ownerEmail: String, imagenLocalPath: String): SaveResult {
        val totalCents = parsePesosToCents(draft.total) ?: return SaveResult.Error("Total inválido")
        val fecha = parseDateToMillis(draft.fecha) ?: return SaveResult.Error("Fecha inválida")
        val nit = draft.nit.trim()
        val prefijo = draft.prefijo.trim().uppercase()
        val numero = prefijo + draft.numeroFactura.trim()
        val cufe = draft.cufe.trim().lowercase()

        if (isDuplicate(ownerEmail, cufe, nit, numero, totalCents)) return SaveResult.Duplicate

        val deduction = draft.evaluateDeduction()
        val entity = FacturaEntity(
            ownerEmail = ownerEmail,
            establecimiento = draft.establecimiento.trim(),
            nit = nit,
            fecha = fecha,
            numeroFactura = numero,
            subtotalCents = parsePesosToCents(draft.subtotal) ?: 0L,
            ivaCents = parsePesosToCents(draft.iva) ?: 0L,
            totalCents = totalCents,
            categoria = draft.categoria,
            estadoSincronizacion = SyncStatus.PENDIENTE_SUBIR.name,
            imagenLocalPath = imagenLocalPath,
            tipoDocumento = draft.tipoDocumento.name,
            prefijo = prefijo,
            hora = draft.hora.trim(),
            fechaValidacion = draft.fechaValidacion,
            calidadTributaria = draft.calidadTributaria,
            compradorNombre = draft.compradorNombre.trim(),
            compradorDocumento = draft.compradorDocumento.trim(),
            formaPago = draft.formaPago.name,
            plazoDias = draft.plazoDias.toIntOrNull(),
            medioPago = draft.medioPago.name,
            incCents = parsePesosToCents(draft.inc) ?: 0L,
            bolsasCents = parsePesosToCents(draft.impuestoBolsas) ?: 0L,
            otrosImpuestosCents = parsePesosToCents(draft.otrosImpuestos) ?: 0L,
            impuestosJson = json.encodeToString(ListSerializer(TaxLine.serializer()), draft.impuestos),
            itemsJson = json.encodeToString(ListSerializer(InvoiceItem.serializer()), draft.items),
            cufe = cufe.ifEmpty { null },
            urlDian = draft.urlDian.ifEmpty { null },
            resolucion = draft.resolucion,
            software = draft.software,
            deduccion1pct = deduction.status.name,
            motivoDeduccion = deduction.reasons.joinToString("; "),
            advertencias = draft.advertencias.joinToString("; "),
        )
        return try {
            SaveResult.Success(dao.insert(entity))
        } catch (e: Exception) {
            SaveResult.Error(e.message ?: "Error al guardar")
        }
    }

    /**
     * Actualiza una factura existente conservando su id, imagen, datos de Drive y estado de
     * sincronización: a Drive solo se sube la imagen, y editar los datos no la cambia, así que
     * no hace falta volver a subirla.
     */
    suspend fun update(id: Long, draft: ReceiptDraft): SaveResult {
        val existing = dao.byId(id) ?: return SaveResult.Error("No se encontró la factura")
        val totalCents = parsePesosToCents(draft.total) ?: return SaveResult.Error("Total inválido")
        val fecha = parseDateToMillis(draft.fecha) ?: return SaveResult.Error("Fecha inválida")
        val nit = draft.nit.trim()
        val prefijo = draft.prefijo.trim().uppercase()
        val numero = prefijo + draft.numeroFactura.trim()
        val cufe = draft.cufe.trim().lowercase()
        val deduction = draft.evaluateDeduction()

        if (isDuplicate(existing.ownerEmail, cufe, nit, numero, totalCents, excludeId = id)) {
            return SaveResult.Duplicate
        }

        val updated = existing.copy(
            establecimiento = draft.establecimiento.trim(),
            nit = nit,
            fecha = fecha,
            numeroFactura = numero,
            subtotalCents = parsePesosToCents(draft.subtotal) ?: 0L,
            ivaCents = parsePesosToCents(draft.iva) ?: 0L,
            totalCents = totalCents,
            categoria = draft.categoria,
            tipoDocumento = draft.tipoDocumento.name,
            prefijo = prefijo,
            hora = draft.hora.trim(),
            fechaValidacion = draft.fechaValidacion,
            calidadTributaria = draft.calidadTributaria,
            compradorNombre = draft.compradorNombre.trim(),
            compradorDocumento = draft.compradorDocumento.trim(),
            formaPago = draft.formaPago.name,
            plazoDias = draft.plazoDias.toIntOrNull(),
            medioPago = draft.medioPago.name,
            incCents = parsePesosToCents(draft.inc) ?: 0L,
            bolsasCents = parsePesosToCents(draft.impuestoBolsas) ?: 0L,
            otrosImpuestosCents = parsePesosToCents(draft.otrosImpuestos) ?: 0L,
            impuestosJson = json.encodeToString(ListSerializer(TaxLine.serializer()), draft.impuestos),
            itemsJson = json.encodeToString(ListSerializer(InvoiceItem.serializer()), draft.items),
            cufe = cufe.ifEmpty { null },
            urlDian = draft.urlDian.ifEmpty { null },
            resolucion = draft.resolucion,
            software = draft.software,
            deduccion1pct = deduction.status.name,
            motivoDeduccion = deduction.reasons.joinToString("; "),
            advertencias = draft.advertencias.joinToString("; "),
            hojaSincronizada = false, // la fila de la hoja debe reflejar la edición
        )

        return try {
            dao.update(updated)
            SaveResult.Success(id)
        } catch (e: Exception) {
            SaveResult.Error(e.message ?: "Error al actualizar")
        }
    }

    /**
     * Borra la factura del teléfono junto con su imagen local, y deja en cola el borrado de su
     * fila en la hoja de Google. La foto en Google Drive se conserva.
     */
    suspend fun delete(id: Long) {
        val existing = dao.byId(id) ?: return
        dao.delete(id)
        sheetDeletions.add(existing.ownerEmail, existing.rowKey)
        withContext(Dispatchers.IO) { File(existing.imagenLocalPath).delete() }
    }

    /**
     * Guarda facturas que vienen de un respaldo (ZIP importado o restauración desde Drive).
     * Omite las que ya están en el teléfono: misma fecha de creación (es la misma factura) o
     * duplicada por CUFE / NIT + número + total. Devuelve cuántas se agregaron.
     *
     * [imagePathFor] da la ruta local donde quedó (o quedará) la foto de cada respaldo.
     * [alreadyInSheet] = true cuando vienen de la propia hoja de Google (restauración): su fila
     * ya está al día y no hay que reescribirla.
     */
    suspend fun importBackups(
        ownerEmail: String,
        backups: List<FacturaBackup>,
        alreadyInSheet: Boolean = false,
        imagePathFor: (FacturaBackup) -> String,
    ): Int {
        val existing = dao.createdAtsByOwner(ownerEmail).toMutableSet()
        var added = 0
        for (backup in backups) {
            if (backup.creadoEl in existing) continue
            val cufe = backup.cufe.orEmpty()
            if (isDuplicate(ownerEmail, cufe, backup.nit, backup.numeroFactura, backup.totalCents)) continue
            try {
                val entity = backup.toEntity(ownerEmail, imagePathFor(backup))
                dao.insert(if (alreadyInSheet) entity.copy(hojaSincronizada = true) else entity)
                existing += backup.creadoEl
                added++
            } catch (e: Exception) {
                // Un registro dañado no debe impedir importar el resto.
            }
        }
        return added
    }

    /**
     * Borra las fotos de recibos que quedaron en [dir] sin ninguna factura asociada (p. ej. si el
     * usuario tomó la foto y canceló la revisión). Solo toca archivos con más de [minAgeMillis] de
     * antigüedad, para no borrar la foto de un recibo que se está revisando en este momento.
     */
    suspend fun deleteOrphanImages(dir: File, minAgeMillis: Long = ORPHAN_MIN_AGE_MILLIS) {
        val referenced = dao.allImagePaths().toSet()
        val limit = System.currentTimeMillis() - minAgeMillis
        withContext(Dispatchers.IO) {
            dir.listFiles { f -> f.isFile && f.name.startsWith(RECEIPT_FILE_PREFIX) && f.extension == "jpg" }
                ?.filter { it.absolutePath !in referenced && it.lastModified() < limit }
                ?.forEach { it.delete() }
        }
    }

    companion object {
        /** Prefijo de las fotos de recibos (cámara: "recibo_…", galería: "recibo_galeria_…"). */
        const val RECEIPT_FILE_PREFIX = "recibo_"
        private const val ORPHAN_MIN_AGE_MILLIS = 60 * 60 * 1000L // 1 hora
    }
}
