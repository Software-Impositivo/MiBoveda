package com.example.miboveda.features.sync

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.Data
import androidx.work.WorkerParameters
import com.example.miboveda.BuildConfig
import com.example.miboveda.features.backup.DriveRestore
import com.example.miboveda.features.login.data.GoogleDriveAuthorizationRepository
import com.example.miboveda.features.login.domain.model.DriveAccess
import com.example.miboveda.features.receipts.presentation.CategoriaStore
import kotlinx.coroutines.CancellationException

/**
 * Restauración pedida por el usuario desde Perfil ("Restaurar desde Google Drive").
 * Va en la misma cola que la sincronización, así nunca corren las dos a la vez.
 * Resultado: [KEY_RESTORED] (cantidad agregada) o [KEY_ERROR] con un mensaje para mostrar.
 */
class RestoreWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val ownerEmail = inputData.getString(UploadWorker.KEY_OWNER) ?: return Result.failure()
        CategoriaStore.init(applicationContext)

        val token = when (val access = GoogleDriveAuthorizationRepository().authorize(applicationContext, ownerEmail)) {
            is DriveAccess.Granted -> access.accessToken
            is DriveAccess.ConsentRequired, DriveAccess.Denied ->
                return failure("Conecta Google Drive en Perfil para restaurar.")
            is DriveAccess.Failed ->
                return failure("No hay conexión con Google Drive. Intenta más tarde.")
        }
        return try {
            val restored = DriveRestore.restore(applicationContext, ownerEmail, token)
            DriveRestore.markChecked(applicationContext, ownerEmail)
            Result.success(Data.Builder().putInt(KEY_RESTORED, restored).build())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (BuildConfig.DEBUG) Log.w("RestoreWorker", "Fallo al restaurar", e)
            failure("No se pudo leer el respaldo de Google Drive.")
        }
    }

    private fun failure(message: String): Result =
        Result.failure(Data.Builder().putString(KEY_ERROR, message).build())

    companion object {
        const val KEY_RESTORED = "restored"
        const val KEY_ERROR = "error"
    }
}
