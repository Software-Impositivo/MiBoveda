package com.example.miboveda.features.sync

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import java.util.UUID
import java.util.concurrent.TimeUnit

object SyncScheduler {

    private val networkConstraint = Constraints.Builder()
        .setRequiredNetworkType(NetworkType.CONNECTED)
        .build()

    /**
     * Encola la sincronización con Drive: fotos pendientes (y las que fallaron antes) y la hoja
     * de cálculo del año. Corre solo con conexión.
     *
     * Se usa APPEND_OR_REPLACE y no REPLACE: REPLACE cancelaría una subida en curso y podría dejar
     * una imagen subida a Drive sin que su id quede guardado en la base (y luego se subiría dos veces).
     */
    fun enqueue(context: Context, ownerEmail: String) {
        val request = OneTimeWorkRequestBuilder<UploadWorker>()
            .setConstraints(networkConstraint)
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .setInputData(ownerData(ownerEmail))
            .build()

        WorkManager.getInstance(context).enqueueUniqueWork(
            UploadWorker.NAME,
            ExistingWorkPolicy.APPEND_OR_REPLACE,
            request,
        )
    }

    /**
     * Encola una restauración desde las hojas de Drive en la misma cola que la sincronización
     * (no corren a la vez) y, después, una sincronización. Devuelve el id de la restauración
     * para seguir su resultado.
     */
    fun enqueueRestore(context: Context, ownerEmail: String): UUID {
        val request = OneTimeWorkRequestBuilder<RestoreWorker>()
            .setConstraints(networkConstraint)
            .setInputData(ownerData(ownerEmail))
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            UploadWorker.NAME,
            ExistingWorkPolicy.APPEND_OR_REPLACE,
            request,
        )
        enqueue(context, ownerEmail)
        return request.id
    }

    private fun ownerData(ownerEmail: String): Data =
        Data.Builder().putString(UploadWorker.KEY_OWNER, ownerEmail).build()
}
