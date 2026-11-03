package com.example.miboveda.features.receipts.data

import com.example.miboveda.features.receipts.data.local.FacturaDao
import com.example.miboveda.features.receipts.data.local.FacturaEntity
import com.example.miboveda.features.receipts.domain.model.ReceiptDraft
import com.example.miboveda.features.receipts.domain.model.SyncStatus
import com.example.miboveda.utils.parseDateToMillis
import com.example.miboveda.utils.parsePesosToCents
import kotlinx.coroutines.flow.Flow

sealed interface SaveResult {
    data class Success(val id: Long) : SaveResult
    data object Duplicate : SaveResult
    data class Error(val message: String) : SaveResult
}

class FacturaRepository(private val dao: FacturaDao) {

    fun observeAll(ownerEmail: String): Flow<List<FacturaEntity>> = dao.observeAll(ownerEmail)

    suspend fun allOnce(ownerEmail: String): List<FacturaEntity> = dao.allOnce(ownerEmail)

    suspend fun pending(ownerEmail: String): List<FacturaEntity> =
        dao.pendingByOwner(ownerEmail, SyncStatus.PENDIENTE_SUBIR.name)

    suspend fun save(draft: ReceiptDraft, ownerEmail: String, imagenLocalPath: String): SaveResult {
        val totalCents = parsePesosToCents(draft.total) ?: return SaveResult.Error("Total inválido")
        val nit = draft.nit.trim()
        val numero = draft.numeroFactura.trim()

        // Detección de duplicados: NIT + número + total.
        val duplicates = dao.findDuplicates(ownerEmail, nit, numero, totalCents)
        if (duplicates.isNotEmpty()) return SaveResult.Duplicate

        val entity = FacturaEntity(
            ownerEmail = ownerEmail,
            establecimiento = draft.establecimiento.trim(),
            nit = nit,
            fecha = parseDateToMillis(draft.fecha) ?: System.currentTimeMillis(),
            numeroFactura = numero,
            subtotalCents = parsePesosToCents(draft.subtotal) ?: 0L,
            ivaCents = parsePesosToCents(draft.iva) ?: 0L,
            totalCents = totalCents,
            categoria = draft.categoria.name,
            estadoSincronizacion = SyncStatus.PENDIENTE_SUBIR.name,
            imagenLocalPath = imagenLocalPath,
        )
        return try {
            val id = dao.insert(entity)
            SaveResult.Success(id)
        } catch (e: Exception) {
            SaveResult.Error(e.message ?: "Error al guardar")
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
