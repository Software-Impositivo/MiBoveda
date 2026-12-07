package com.example.miboveda.features.backup

import com.example.miboveda.features.receipts.data.local.FacturaEntity
import com.example.miboveda.features.receipts.domain.model.SyncStatus
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/**
 * Copia completa de una factura, independiente del teléfono (sin id local ni ruta de la foto).
 * Es el mismo formato en los tres respaldos:
 * - la columna "Respaldo" de la hoja de Google,
 * - `facturas.json` dentro del ZIP exportado,
 * - y lo que se lee al restaurar o al importar un ZIP.
 *
 * [creadoEl] (momento en que se guardó la factura) es su identificador estable: no cambia al
 * restaurar en otro teléfono, así que sirve para no duplicar facturas ni filas de la hoja.
 */
@Serializable
data class FacturaBackup(
    val creadoEl: Long,
    val propietario: String,
    val establecimiento: String,
    val nit: String,
    val fecha: Long,
    val numeroFactura: String,
    val subtotalCents: Long,
    val ivaCents: Long,
    val totalCents: Long,
    val categoria: String,
    val driveFileId: String? = null,
    val driveFolderId: String? = null,
    val tipoDocumento: String? = null,
    val prefijo: String? = null,
    val hora: String? = null,
    val fechaValidacion: String? = null,
    val calidadTributaria: String? = null,
    val compradorNombre: String? = null,
    val compradorDocumento: String? = null,
    val formaPago: String? = null,
    val plazoDias: Int? = null,
    val medioPago: String? = null,
    val incCents: Long = 0,
    val bolsasCents: Long = 0,
    val otrosImpuestosCents: Long = 0,
    val impuestosJson: String? = null,
    val itemsJson: String? = null,
    val cufe: String? = null,
    val urlDian: String? = null,
    val resolucion: String? = null,
    val software: String? = null,
    val deduccion1pct: String? = null,
    val motivoDeduccion: String? = null,
    val advertencias: String? = null,
    /** Ruta de la foto dentro del ZIP ("imagenes/factura_12.jpg"); solo en el ZIP. */
    val imagen: String? = null,
)

/** Contenido de `facturas.json` en el ZIP exportado. */
@Serializable
data class BackupFile(
    val version: Int = VERSION,
    @SerialName("exportadoEl") val exportedAt: Long,
    val facturas: List<FacturaBackup>,
) {
    companion object {
        const val VERSION = 2
    }
}

val BackupJson = Json {
    ignoreUnknownKeys = true
    encodeDefaults = true
    explicitNulls = false
}

/** Clave estable de la factura en la hoja de cálculo (columna "Id"). */
fun rowKey(creadoEl: Long): String = "MB-$creadoEl"

val FacturaEntity.rowKey: String get() = rowKey(createdAt)

fun FacturaEntity.toBackup(imagen: String? = null): FacturaBackup = FacturaBackup(
    creadoEl = createdAt,
    propietario = ownerEmail,
    establecimiento = establecimiento,
    nit = nit,
    fecha = fecha,
    numeroFactura = numeroFactura,
    subtotalCents = subtotalCents,
    ivaCents = ivaCents,
    totalCents = totalCents,
    categoria = categoria,
    driveFileId = driveFileId,
    driveFolderId = driveFolderId,
    tipoDocumento = tipoDocumento,
    prefijo = prefijo,
    hora = hora,
    fechaValidacion = fechaValidacion,
    calidadTributaria = calidadTributaria,
    compradorNombre = compradorNombre,
    compradorDocumento = compradorDocumento,
    formaPago = formaPago,
    plazoDias = plazoDias,
    medioPago = medioPago,
    incCents = incCents,
    bolsasCents = bolsasCents,
    otrosImpuestosCents = otrosImpuestosCents,
    impuestosJson = impuestosJson,
    itemsJson = itemsJson,
    cufe = cufe,
    urlDian = urlDian,
    resolucion = resolucion,
    software = software,
    deduccion1pct = deduccion1pct,
    motivoDeduccion = motivoDeduccion,
    advertencias = advertencias,
    imagen = imagen,
)

fun FacturaBackup.toJsonString(): String = BackupJson.encodeToString(FacturaBackup.serializer(), this)

/**
 * Crea la factura local a partir del respaldo.
 * - Si la foto ya está en el Drive de este mismo usuario ([driveFileId] y mismo [propietario]),
 *   queda como SINCRONIZADA y no se vuelve a subir.
 * - Si no (p. ej. un ZIP de otra cuenta), queda PENDIENTE_SUBIR para subirla al Drive propio.
 * La fila de la hoja se marca como pendiente para que la sincronización la cree o la actualice.
 */
fun FacturaBackup.toEntity(ownerEmail: String, imagenLocalPath: String): FacturaEntity {
    val sameOwner = propietario.equals(ownerEmail, ignoreCase = true)
    val keepDrive = sameOwner && driveFileId != null
    return FacturaEntity(
        ownerEmail = ownerEmail,
        establecimiento = establecimiento,
        nit = nit,
        fecha = fecha,
        numeroFactura = numeroFactura,
        subtotalCents = subtotalCents,
        ivaCents = ivaCents,
        totalCents = totalCents,
        categoria = categoria,
        estadoSincronizacion = if (keepDrive) SyncStatus.SINCRONIZADA.name else SyncStatus.PENDIENTE_SUBIR.name,
        imagenLocalPath = imagenLocalPath,
        driveFileId = if (keepDrive) driveFileId else null,
        driveFolderId = if (keepDrive) driveFolderId else null,
        createdAt = creadoEl,
        tipoDocumento = tipoDocumento,
        prefijo = prefijo,
        hora = hora,
        fechaValidacion = fechaValidacion,
        calidadTributaria = calidadTributaria,
        compradorNombre = compradorNombre,
        compradorDocumento = compradorDocumento,
        formaPago = formaPago,
        plazoDias = plazoDias,
        medioPago = medioPago,
        incCents = incCents,
        bolsasCents = bolsasCents,
        otrosImpuestosCents = otrosImpuestosCents,
        impuestosJson = impuestosJson,
        itemsJson = itemsJson,
        cufe = cufe,
        urlDian = urlDian,
        resolucion = resolucion,
        software = software,
        deduccion1pct = deduccion1pct,
        motivoDeduccion = motivoDeduccion,
        advertencias = advertencias,
        hojaSincronizada = false,
    )
}
