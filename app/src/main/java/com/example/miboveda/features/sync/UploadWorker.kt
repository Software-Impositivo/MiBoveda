package com.example.miboveda.features.sync

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.miboveda.BuildConfig
import com.example.miboveda.features.backup.DriveRestore
import com.example.miboveda.features.drive.DriveUploader
import com.example.miboveda.features.login.data.GoogleDriveAuthorizationRepository
import com.example.miboveda.features.login.domain.model.DriveAccess
import com.example.miboveda.features.receipts.data.local.AppDatabase
import com.example.miboveda.features.receipts.data.local.FacturaDao
import com.example.miboveda.features.receipts.domain.model.SyncStatus
import com.example.miboveda.features.receipts.presentation.CategoriaStore
import com.example.miboveda.features.sheets.SheetDeletionQueue
import com.example.miboveda.features.sheets.SheetSync
import java.io.File
import java.time.Instant
import java.time.ZoneId
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Sincroniza con Google Drive las facturas del usuario [KEY_OWNER], en este orden:
 * 1. Si el teléfono no tiene facturas de este usuario y nunca se buscó un respaldo, restaura
 *    las de sus hojas "Mi Bóveda AAAA" (teléfono nuevo o app reinstalada).
 * 2. Sube las fotos pendientes (y las que fallaron antes) a "Mi Bóveda/AAAA/MM".
 * 3. Actualiza la hoja de cálculo del año: filas nuevas, editadas y borradas.
 *
 * Corre solo con conexión. Si algo falla, WorkManager reintenta con espera exponencial hasta
 * [MAX_ATTEMPTS] veces; lo que quede pendiente se reintenta en la próxima sincronización.
 */
class UploadWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val ownerEmail = inputData.getString(KEY_OWNER) ?: return@withContext Result.failure()
        CategoriaStore.init(applicationContext)
        val dao = AppDatabase.get(applicationContext).facturaDao()
        val deletions = SheetDeletionQueue(applicationContext)

        val needsRestore = !DriveRestore.wasChecked(applicationContext, ownerEmail) &&
            dao.countByOwner(ownerEmail) == 0
        val pendingPhotos = dao.byOwnerAndStatus(
            ownerEmail,
            listOf(SyncStatus.PENDIENTE_SUBIR.name, SyncStatus.ERROR.name),
        )
        val hasSheetWork = dao.pendingSheetRows(ownerEmail).isNotEmpty() || deletions.pending(ownerEmail).isNotEmpty()
        if (!needsRestore && pendingPhotos.isEmpty() && !hasSheetWork) return@withContext Result.success()

        // El permiso ya debe estar concedido (aquí no se puede mostrar la pantalla de consentimiento).
        val access = GoogleDriveAuthorizationRepository().authorize(applicationContext, ownerEmail)
        val token = when (access) {
            is DriveAccess.Granted -> access.accessToken
            // Sin permiso: queda pendiente hasta que el usuario conecte Drive (eso vuelve a encolar).
            is DriveAccess.ConsentRequired, DriveAccess.Denied -> return@withContext Result.success()
            // Sin red o servicio no disponible: reintentar más tarde.
            is DriveAccess.Failed -> return@withContext Result.retry()
        }

        var anyFailed = false
        val sheetSync = SheetSync(token)

        if (needsRestore) {
            try {
                DriveRestore.restore(applicationContext, ownerEmail, token, sheetSync)
                DriveRestore.markChecked(applicationContext, ownerEmail)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                anyFailed = true
                logWarning("No se pudo restaurar desde Drive", e)
            }
        }

        if (!uploadPhotos(dao, token, pendingPhotos)) anyFailed = true
        if (!syncSheets(dao, deletions, sheetSync, ownerEmail)) anyFailed = true

        if (anyFailed && runAttemptCount + 1 < MAX_ATTEMPTS) Result.retry() else Result.success()
    }

    /** Sube las fotos. Devuelve false si alguna falló. */
    private suspend fun uploadPhotos(
        dao: FacturaDao,
        token: String,
        pending: List<com.example.miboveda.features.receipts.data.local.FacturaEntity>,
    ): Boolean {
        val uploader = DriveUploader()
        var ok = true
        for (factura in pending) {
            // La imagen ya está en Drive (solo cambiaron los datos): nada que subir.
            if (factura.driveFileId != null) {
                dao.updateSyncStatus(factura.id, SyncStatus.SINCRONIZADA.name)
                continue
            }
            val file = File(factura.imagenLocalPath)
            if (!file.exists()) {
                // Sin imagen no hay nada que subir; no tiene sentido reintentar.
                dao.updateSyncStatus(factura.id, SyncStatus.ERROR.name)
                continue
            }
            try {
                val date = Instant.ofEpochMilli(factura.fecha).atZone(ZoneId.systemDefault())
                val target = uploader.uploadReceiptImage(
                    accessToken = token,
                    file = file,
                    year = date.year,
                    month = date.monthValue,
                )
                dao.updateDrive(factura.id, target.fileId, target.folderId, SyncStatus.SINCRONIZADA.name)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                ok = false
                dao.updateSyncStatus(factura.id, SyncStatus.ERROR.name)
                logWarning("No se pudo subir la foto de la factura ${factura.id}", e)
            }
        }
        return ok
    }

    /** Aplica en la hoja los borrados y las filas nuevas o editadas. Devuelve false si algo falló. */
    private suspend fun syncSheets(
        dao: FacturaDao,
        deletions: SheetDeletionQueue,
        sheetSync: SheetSync,
        ownerEmail: String,
    ): Boolean {
        var ok = true
        for (key in deletions.pending(ownerEmail)) {
            try {
                sheetSync.delete(key)
                deletions.remove(ownerEmail, key)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                ok = false
                logWarning("No se pudo borrar la fila $key de la hoja", e)
            }
        }
        for (factura in dao.pendingSheetRows(ownerEmail)) {
            try {
                sheetSync.upsert(factura)
                // Solo se marca si nadie la editó mientras tanto (si cambió, queda pendiente).
                if (dao.byId(factura.id) == factura) dao.markSheetSynced(factura.id)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                ok = false
                logWarning("No se pudo escribir la factura ${factura.id} en la hoja", e)
                // Si falla una (p. ej. falta habilitar la Sheets API), fallarán todas: no insistir.
                break
            }
        }
        return ok
    }

    private fun logWarning(message: String, e: Exception) {
        if (BuildConfig.DEBUG) Log.w(TAG, message, e)
    }

    companion object {
        const val KEY_OWNER = "ownerEmail"
        const val NAME = "upload_receipts_worker"
        private const val MAX_ATTEMPTS = 5
        private const val TAG = "UploadWorker"
    }
}
