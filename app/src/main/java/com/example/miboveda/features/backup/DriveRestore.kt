package com.example.miboveda.features.backup

import android.content.Context
import com.example.miboveda.features.drive.DriveUploader
import com.example.miboveda.features.receipts.data.FacturaRepository
import com.example.miboveda.features.receipts.data.local.AppDatabase
import com.example.miboveda.features.sheets.SheetDeletionQueue
import com.example.miboveda.features.sheets.SheetSync
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Restaura las facturas del usuario a partir de sus hojas "Mi Bóveda AAAA" en Google Drive
 * (columna "Respaldo") y descarga las fotos. Se usa en un teléfono nuevo o tras reinstalar.
 */
object DriveRestore {

    private const val PREFS_NAME = "drive_restore"

    /** Devuelve cuántas facturas se agregaron (0 si ya estaban todas en el teléfono). */
    suspend fun restore(
        context: Context,
        ownerEmail: String,
        accessToken: String,
        sheetSync: SheetSync = SheetSync(accessToken),
    ): Int = withContext(Dispatchers.IO) {
        val dao = AppDatabase.get(context).facturaDao()
        val repository = FacturaRepository(dao, SheetDeletionQueue(context))

        val existing = dao.createdAtsByOwner(ownerEmail).toSet()
        val candidates = sheetSync.readAllBackups()
            .filter { it.creadoEl !in existing }
            .distinctBy { it.creadoEl }
        if (candidates.isEmpty()) return@withContext 0

        // Fotos: se descargan de Drive. Si alguna falla, la factura se restaura igual (sin foto).
        val drive = DriveUploader()
        val paths = candidates.associate { backup ->
            val file = File(context.filesDir, "recibo_restaurado_${backup.creadoEl}.jpg")
            val fileId = backup.driveFileId
            if (fileId != null && !file.exists()) {
                runCatching { drive.downloadFile(accessToken, fileId, file) }
            }
            backup.creadoEl to file.absolutePath
        }
        repository.importBackups(ownerEmail, candidates, alreadyInSheet = true) { paths.getValue(it.creadoEl) }
    }

    /** true si ya se buscó un respaldo para este usuario en este teléfono (búsqueda automática). */
    fun wasChecked(context: Context, ownerEmail: String): Boolean =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(ownerEmail.lowercase(), false)

    fun markChecked(context: Context, ownerEmail: String) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putBoolean(ownerEmail.lowercase(), true).apply()
    }
}
