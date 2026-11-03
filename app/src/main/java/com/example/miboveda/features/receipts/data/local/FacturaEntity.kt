package com.example.miboveda.features.receipts.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

/** Factura guardada en el teléfono. Los montos van en centavos (Long). */
@Entity(tableName = "facturas")
data class FacturaEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val ownerEmail: String,
    val establecimiento: String,
    val nit: String,
    val fecha: Long,               // epoch millis
    val numeroFactura: String,
    val subtotalCents: Long,
    val ivaCents: Long,
    val totalCents: Long,
    val categoria: String,         // nombre de Categoria
    val estadoSincronizacion: String, // nombre de SyncStatus
    val imagenLocalPath: String,
    val driveFileId: String? = null,
    val driveFolderId: String? = null,
    val createdAt: Long = System.currentTimeMillis(),
)
