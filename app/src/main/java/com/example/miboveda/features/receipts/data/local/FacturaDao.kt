package com.example.miboveda.features.receipts.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface FacturaDao {

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insert(factura: FacturaEntity): Long

    @Update
    suspend fun update(factura: FacturaEntity)

    @Query("SELECT * FROM facturas WHERE ownerEmail = :ownerEmail ORDER BY fecha DESC")
    fun observeAll(ownerEmail: String): Flow<List<FacturaEntity>>

    @Query("SELECT * FROM facturas WHERE id = :id")
    suspend fun byId(id: Long): FacturaEntity?

    @Query(
        """
        SELECT * FROM facturas
        WHERE ownerEmail = :ownerEmail
          AND nit = :nit
          AND numeroFactura = :numeroFactura
          AND totalCents = :totalCents
        """
    )
    suspend fun findDuplicates(
        ownerEmail: String,
        nit: String,
        numeroFactura: String,
        totalCents: Long,
    ): List<FacturaEntity>

    /** El CUFE identifica una factura electrónica de forma única. */
    @Query("SELECT * FROM facturas WHERE ownerEmail = :ownerEmail AND cufe = :cufe LIMIT 1")
    suspend fun findByCufe(ownerEmail: String, cufe: String): FacturaEntity?

    @Query("UPDATE facturas SET estadoSincronizacion = :estado WHERE id = :id")
    suspend fun updateSyncStatus(id: Long, estado: String)

    @Query("UPDATE facturas SET driveFileId = :fileId, driveFolderId = :folderId, estadoSincronizacion = :estado WHERE id = :id")
    suspend fun updateDrive(id: Long, fileId: String, folderId: String, estado: String)

    @Query("DELETE FROM facturas WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("SELECT * FROM facturas WHERE ownerEmail = :ownerEmail AND estadoSincronizacion = :estado ORDER BY createdAt ASC")
    suspend fun pendingByOwner(ownerEmail: String, estado: String): List<FacturaEntity>

    /** Facturas con la foto ya en Drive que aún no tienen fila en la hoja de cálculo. */
    @Query(
        """
        SELECT * FROM facturas
        WHERE ownerEmail = :ownerEmail
          AND estadoSincronizacion = :estadoSincronizada
          AND hojaSincronizada = 0
        ORDER BY fecha ASC
        """
    )
    suspend fun pendingSheetRows(ownerEmail: String, estadoSincronizada: String): List<FacturaEntity>

    @Query("UPDATE facturas SET hojaSincronizada = 1 WHERE id = :id")
    suspend fun markSheetSynced(id: Long)

    @Query("SELECT * FROM facturas WHERE ownerEmail = :ownerEmail")
    suspend fun allOnce(ownerEmail: String): List<FacturaEntity>
}
