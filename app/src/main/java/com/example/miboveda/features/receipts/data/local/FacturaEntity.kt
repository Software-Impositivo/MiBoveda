package com.example.miboveda.features.receipts.data.local

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.PrimaryKey

/**
 * Factura guardada en el teléfono. Los montos van en centavos (Long).
 *
 * Versión 2 de la base: las columnas nuevas de texto son opcionales (null en las
 * facturas antiguas) y las numéricas tienen valor por defecto 0, para que la
 * migración 1 -> 2 sea un ALTER TABLE simple sin perder datos.
 */
@Entity(tableName = "facturas")
data class FacturaEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val ownerEmail: String,
    val establecimiento: String,
    /** NIT del vendedor con DV ("900276962-1"). */
    val nit: String,
    val fecha: Long,               // epoch millis de la fecha de la factura
    /** Prefijo + consecutivo ("G4P7172855"). */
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
    // ---- Versión 2 ----
    val tipoDocumento: String? = null,     // nombre de DocumentType
    val prefijo: String? = null,
    val hora: String? = null,
    val fechaValidacion: String? = null,
    val calidadTributaria: String? = null,
    val compradorNombre: String? = null,
    val compradorDocumento: String? = null,
    val formaPago: String? = null,         // nombre de PaymentForm
    val plazoDias: Int? = null,
    val medioPago: String? = null,         // nombre de PaymentMethod
    @ColumnInfo(defaultValue = "0") val incCents: Long = 0,
    @ColumnInfo(defaultValue = "0") val bolsasCents: Long = 0,
    @ColumnInfo(defaultValue = "0") val otrosImpuestosCents: Long = 0,
    val impuestosJson: String? = null,
    val itemsJson: String? = null,
    val cufe: String? = null,
    val urlDian: String? = null,
    val resolucion: String? = null,
    val software: String? = null,
    val deduccion1pct: String? = null,     // nombre de DeductionStatus
    val motivoDeduccion: String? = null,
    val advertencias: String? = null,
    /**
     * true cuando la fila de esta factura en la hoja de Google del año está al día. Se vuelve
     * false al guardar, editar o subir la foto, para que la sincronización actualice la fila.
     */
    @ColumnInfo(defaultValue = "0") val hojaSincronizada: Boolean = false,
)
