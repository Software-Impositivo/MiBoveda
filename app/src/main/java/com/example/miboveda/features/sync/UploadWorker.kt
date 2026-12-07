package com.example.miboveda.features.sync

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.example.miboveda.features.drive.DriveUploader
import com.example.miboveda.features.login.data.GoogleDriveAuthorizationRepository
import com.example.miboveda.features.login.domain.model.DriveAccess
import com.example.miboveda.features.receipts.data.local.AppDatabase
import com.example.miboveda.features.receipts.domain.model.SyncStatus
import java.io.File
import java.time.Instant
import java.time.ZoneId

/**
 * Sube a Google Drive las facturas pendientes del usuario [ownerEmail].
 * Se ejecuta con la restricción de red CONNECTED; WorkManager lo reintenta
 * cuando vuelve la conexión.
 */
class UploadWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val ownerEmail = inputData.getString(KEY_OWNER) ?: return Result.failure()
        val dao = AppDatabase.get(applicationContext).facturaDao()
        val driveAuth = GoogleDriveAuthorizationRepository()
        val uploader = DriveUploader()

        val pending = dao.pendingByOwner(ownerEmail, SyncStatus.PENDIENTE_SUBIR.name)
        if (pending.isEmpty()) return Result.success()

        // El permiso ya debe estar concedido (si no, no se puede mostrar pantalla aquí).
        return when (val access = driveAuth.authorize(applicationContext, ownerEmail)) {
            is DriveAccess.Granted -> {
                var anyFailed = false
                for (factura in pending) {
                    try {
                        val file = File(factura.imagenLocalPath)
                        if (!file.exists()) {
                            dao.updateSyncStatus(factura.id, SyncStatus.ERROR.name)
                            continue
                        }
                        // Si ya está en Drive, sobrescribimos el archivo (no se crea uno nuevo).
                        if (factura.driveFileId != null) {
                            uploader.updateFile(access.accessToken, factura.driveFileId, file)
                            dao.updateSyncStatus(factura.id, SyncStatus.SINCRONIZADA.name)
                        } else {
                            val date = Instant.ofEpochMilli(factura.fecha)
                                .atZone(ZoneId.systemDefault())
                            val target = uploader.uploadReceiptImage(
                                accessToken = access.accessToken,
                                file = file,
                                year = date.year,
                                month = date.monthValue,
                            )
                            dao.updateDrive(
                                factura.id,
                                target.fileId,
                                target.folderId,
                                SyncStatus.SINCRONIZADA.name,
                            )
                        }
                    } catch (e: Exception) {
                        anyFailed = true
                        dao.updateSyncStatus(factura.id, SyncStatus.ERROR.name)
                    }
                }
                if (anyFailed) Result.success() else Result.success()
            }

            is DriveAccess.ConsentRequired,
            DriveAccess.Denied -> Result.success() // sin permiso: queda pendiente hasta que el usuario lo conceda

            is DriveAccess.Failed -> Result.retry() // sin red o servicio no disponible: reintentar
        }
    }

    companion object {
        const val KEY_OWNER = "ownerEmail"
        const val NAME = "upload_receipts_worker"
    }
}
