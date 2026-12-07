package com.example.miboveda.features.receipts.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(entities = [FacturaEntity::class], version = 2, exportSchema = false)
abstract class AppDatabase : RoomDatabase() {
    abstract fun facturaDao(): FacturaDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun get(context: Context): AppDatabase =
            INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "mi_boveda.db",
                ).addMigrations(MIGRATION_1_2)
                    .build()
                    .also { INSTANCE = it }
            }

        /** v1 -> v2: datos DIAN de la factura y marca de exportación a la hoja de cálculo. */
        val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                val textColumns = listOf(
                    "tipoDocumento", "prefijo", "hora", "fechaValidacion", "calidadTributaria",
                    "compradorNombre", "compradorDocumento", "formaPago", "medioPago",
                    "impuestosJson", "itemsJson", "cufe", "urlDian", "resolucion", "software",
                    "deduccion1pct", "motivoDeduccion", "advertencias",
                )
                textColumns.forEach { db.execSQL("ALTER TABLE facturas ADD COLUMN `$it` TEXT") }
                db.execSQL("ALTER TABLE facturas ADD COLUMN `plazoDias` INTEGER")
                listOf("incCents", "bolsasCents", "otrosImpuestosCents", "hojaSincronizada").forEach {
                    db.execSQL("ALTER TABLE facturas ADD COLUMN `$it` INTEGER NOT NULL DEFAULT 0")
                }
            }
        }
    }
}
