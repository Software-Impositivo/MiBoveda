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
import kotlinx.coroutines.flow.Flow
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json

sealed interface SaveResult {
    data class Success(val id: Long) : SaveResult
    data object Duplicate : SaveResult
    data class Error(val message: String) : SaveResult
}

class FacturaRepository(private val dao: FacturaDao) {

    private val json = Json { ignoreUnknownKeys = true }

    fun observeAll(ownerEmail: String): Flow<List<FacturaEntity>> = dao.observeAll(ownerEmail)

    suspend fun byId(id: Long): FacturaEntity? = dao.byId(id)

    suspend fun allOnce(ownerEmail: String): List<FacturaEntity> = dao.allOnce(ownerEmail)

    suspend fun pending(ownerEmail: String): List<FacturaEntity> =
        dao.pendingByOwner(ownerEmail, SyncStatus.PENDIENTE_SUBIR.name)

    suspend fun save(draft: ReceiptDraft, ownerEmail: String, imagenLocalPath: String): SaveResult {
        val totalCents = parsePesosToCents(draft.total) ?: return SaveResult.Error("Total inválido")
        val fecha = parseDateToMillis(draft.fecha) ?: return SaveResult.Error("Fecha inválida")
        val nit = draft.nit.trim()
        val prefijo = draft.prefijo.trim().uppercase()
        val numero = prefijo + draft.numeroFactura.trim()
        val cufe = draft.cufe.trim().lowercase()

        // Duplicados: por CUFE si existe; si no, por NIT + número + total.
        val isDuplicate = if (cufe.length == CufeExtractor.LENGTH) {
            dao.findByCufe(ownerEmail, cufe) != null
        } else {
            dao.findDuplicates(ownerEmail, nit, numero, totalCents).isNotEmpty()
        }
        if (isDuplicate) return SaveResult.Duplicate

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
     * Actualiza una factura existente conservando su id, imagen y datos de Drive.
     * La marca como pendiente de subir para que la sincronización refleje el cambio.
     */
    suspend fun update(id: Long, draft: ReceiptDraft): SaveResult {
        val existing = dao.byId(id) ?: return SaveResult.Error("No se encontró la factura")
        val totalCents = parsePesosToCents(draft.total) ?: return SaveResult.Error("Total inválido")
        val fecha = parseDateToMillis(draft.fecha) ?: return SaveResult.Error("Fecha inválida")
        val nit = draft.nit.trim()
        val prefijo = draft.prefijo.trim().uppercase()
        val numero = prefijo + draft.numeroFactura.trim()
        val deduction = draft.evaluateDeduction()

        val updated = existing.copy(
            establecimiento = draft.establecimiento.trim(),
            nit = nit,
            fecha = fecha,
            numeroFactura = numero,
            subtotalCents = parsePesosToCents(draft.subtotal) ?: 0L,
            ivaCents = parsePesosToCents(draft.iva) ?: 0L,
            totalCents = totalCents,
            categoria = draft.categoria,
            estadoSincronizacion = SyncStatus.PENDIENTE_SUBIR.name,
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
            cufe = draft.cufe.trim().lowercase().ifEmpty { null },
            urlDian = draft.urlDian.ifEmpty { null },
            resolucion = draft.resolucion,
            software = draft.software,
            deduccion1pct = deduction.status.name,
            motivoDeduccion = deduction.reasons.joinToString("; "),
            advertencias = draft.advertencias.joinToString("; "),
        )

        return try {
            dao.update(updated)
            SaveResult.Success(id)
        } catch (e: Exception) {
            SaveResult.Error(e.message ?: "Error al actualizar")
        }
    }

    suspend fun markUploaded(id: Long, fileId: String, folderId: String) {
        dao.updateDrive(id, fileId, folderId, SyncStatus.SINCRONIZADA.name)
    }

    suspend fun markError(id: Long) {
        dao.updateSyncStatus(id, SyncStatus.ERROR.name)
    }

    suspend fun delete(id: Long) = dao.delete(id)
}
