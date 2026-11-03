package com.example.miboveda.features.sync

import android.content.Context
import androidx.work.Constraints
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager

object SyncScheduler {

    /** Encola la subida de las facturas pendientes; corre solo con conexión. */
    fun enqueue(context: Context, ownerEmail: String) {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        val request = OneTimeWorkRequestBuilder<UploadWorker>()
            .setConstraints(constraints)
            .setInputData(Data.Builder().putString(UploadWorker.KEY_OWNER, ownerEmail).build())
            .build()

        WorkManager.getInstance(context).enqueueUniqueWork(
            UploadWorker.NAME,
            ExistingWorkPolicy.REPLACE,
            request,
        )
    }
}
