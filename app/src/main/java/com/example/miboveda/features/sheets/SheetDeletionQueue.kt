package com.example.miboveda.features.sheets

import android.content.Context

/**
 * Filas de la hoja de Google que hay que borrar porque el usuario eliminó la factura en el
 * teléfono. Como la factura ya no está en la base, la clave de su fila se guarda aquí hasta
 * que la sincronización la borre de la hoja.
 */
class SheetDeletionQueue(context: Context) {

    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    @Synchronized
    fun add(ownerEmail: String, rowKey: String) {
        val key = keyFor(ownerEmail)
        val current = prefs.getStringSet(key, emptySet()).orEmpty()
        prefs.edit().putStringSet(key, current + rowKey).apply()
    }

    @Synchronized
    fun pending(ownerEmail: String): Set<String> =
        prefs.getStringSet(keyFor(ownerEmail), emptySet()).orEmpty().toSet()

    @Synchronized
    fun remove(ownerEmail: String, rowKey: String) {
        val key = keyFor(ownerEmail)
        val current = prefs.getStringSet(key, emptySet()).orEmpty()
        prefs.edit().putStringSet(key, current - rowKey).apply()
    }

    private fun keyFor(ownerEmail: String) = "pending_${ownerEmail.lowercase()}"

    private companion object {
        const val PREFS_NAME = "sheet_deletions"
    }
}
