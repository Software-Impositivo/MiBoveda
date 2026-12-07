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

    /** Posibles duplicados por NIT + número + total. [excludeId] ignora la propia factura al editar (-1 si es nueva). */
    @Query(
        """
        SELECT * FROM facturas
        WHERE ownerEmail = :ownerEmail
          AND nit = :nit
          AND numeroFactura = :numeroFactura
          AND totalCents = :totalCents
          AND id != :excludeId
        """
    )
    suspend fun findDuplicates(
        ownerEmail: String,
        nit: String,
        numeroFactura: String,
        totalCents: Long,
        excludeId: Long,
    ): List<FacturaEntity>

    /** El CUFE identifica una factura electrónica de forma única. */
    @Query("SELECT * FROM facturas WHERE ownerEmail = :ownerEmail AND cufe = :cufe AND id != :excludeId LIMIT 1")
    suspend fun findByCufe(ownerEmail: String, cufe: String, excludeId: Long): FacturaEntity?

    @Query("UPDATE facturas SET estadoSincronizacion = :estado WHERE id = :id")
    suspend fun updateSyncStatus(id: Long, estado: String)

    /** Al subir la foto se marca la fila de la hoja como pendiente: así se agrega el enlace a la foto. */
    @Query("UPDATE facturas SET driveFileId = :fileId, driveFolderId = :folderId, estadoSincronizacion = :estado, hojaSincronizada = 0 WHERE id = :id")
    suspend fun updateDrive(id: Long, fileId: String, folderId: String, estado: String)

    @Query("DELETE FROM facturas WHERE id = :id")
    suspend fun delete(id: Long)

    /** Facturas cuyo estado está en [estados] (p. ej. pendientes y con error, para reintentar). */
    @Query("SELECT * FROM facturas WHERE ownerEmail = :ownerEmail AND estadoSincronizacion IN (:estados) ORDER BY createdAt ASC")
    suspend fun byOwnerAndStatus(ownerEmail: String, estados: List<String>): List<FacturaEntity>

    /** Facturas cuya fila en la hoja de Google falta o está desactualizada. */
    @Query("SELECT * FROM facturas WHERE ownerEmail = :ownerEmail AND hojaSincronizada = 0 ORDER BY fecha ASC")
    suspend fun pendingSheetRows(ownerEmail: String): List<FacturaEntity>

    @Query("UPDATE facturas SET hojaSincronizada = 1 WHERE id = :id")
    suspend fun markSheetSynced(id: Long)

    @Query("SELECT COUNT(*) FROM facturas WHERE ownerEmail = :ownerEmail")
    suspend fun countByOwner(ownerEmail: String): Int

    /** Fechas de creación de las facturas del usuario: identifican cada factura en los respaldos. */
    @Query("SELECT createdAt FROM facturas WHERE ownerEmail = :ownerEmail")
    suspend fun createdAtsByOwner(ownerEmail: String): List<Long>

    /** Rutas de todas las imágenes referenciadas por alguna factura (de cualquier usuario). */
    @Query("SELECT imagenLocalPath FROM facturas")
    suspend fun allImagePaths(): List<String>
}
