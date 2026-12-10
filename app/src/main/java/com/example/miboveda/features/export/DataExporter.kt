package com.example.miboveda.features.export

import android.content.ContentValues
import android.content.Context
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.example.miboveda.features.backup.BackupFile
import com.example.miboveda.features.backup.BackupJson
import com.example.miboveda.features.backup.toBackup
import com.example.miboveda.features.receipts.data.local.FacturaEntity
import com.example.miboveda.features.sheets.SheetLayout
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/**
 * Exporta todas las facturas en un ZIP guardado en Descargas:
 * - `excel/Mi Bóveda AAAA.xlsx`: un Excel por año, igual a la hoja de Google (Resumen + 12 meses).
 * - `imagenes/factura_<id>.jpg`: la foto de cada factura.
 * - `facturas.json`: copia completa de los datos. Es lo que lee "Importar ZIP".
 *
 * Cada exportación lleva la fecha y hora en el nombre, así no se acumulan copias "(1)", "(2)"….
 */
object DataExporter {

    private const val MIME_ZIP = "application/zip"
    const val JSON_ENTRY = "facturas.json"
    const val IMAGES_DIR = "imagenes/"

    /** Devuelve el nombre del archivo guardado, o null si falló. */
    fun exportZip(context: Context, facturas: List<FacturaEntity>): String? {
        val stamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd_HHmmss"))
        return writeToDownloads(context, "miboveda_respaldo_$stamp.zip", MIME_ZIP) { os ->
            buildZip(facturas, os)
        }
    }

    private fun buildZip(facturas: List<FacturaEntity>, os: OutputStream) {
        ZipOutputStream(os).use { zip ->
            // Datos completos para volver a importar.
            val backup = BackupFile(
                exportedAt = System.currentTimeMillis(),
                facturas = facturas.map { it.toBackup(imagen = zipImageName(it)) },
            )
            zip.putNextEntry(ZipEntry(JSON_ENTRY))
            zip.write(BackupJson.encodeToString(BackupFile.serializer(), backup).toByteArray(Charsets.UTF_8))
            zip.closeEntry()

            // Un Excel por año.
            val updatedAt = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm"))
            facturas.groupBy { SheetLayout.yearOf(it) }.toSortedMap().forEach { (year, delAnio) ->
                val bytes = ByteArrayOutputStream()
                XlsxWriter.write(bytes, yearWorkbook(delAnio, updatedAt))
                zip.putNextEntry(ZipEntry("excel/${SheetLayout.spreadsheetName(year)}.xlsx"))
                zip.write(bytes.toByteArray())
                zip.closeEntry()
            }

            // Fotos.
            facturas.forEach { f ->
                val name = zipImageName(f) ?: return@forEach
                zip.putNextEntry(ZipEntry(name))
                File(f.imagenLocalPath).inputStream().use { it.copyTo(zip) }
                zip.closeEntry()
            }
        }
    }

    /** "Resumen" + una pestaña por mes, con las mismas columnas que la hoja de Google. */
    private fun yearWorkbook(facturas: List<FacturaEntity>, updatedAt: String): List<XlsxWriter.Sheet> {
        val porMes = facturas.sortedBy { it.fecha }.groupBy { SheetLayout.monthOf(it) }
        val summary = XlsxWriter.Sheet(
            name = SheetLayout.SUMMARY_TAB,
            rows = SheetLayout.summaryRows(lastRow = "1048576"),
            formulas = true,
            moneyColumns = SheetLayout.SUMMARY_MONEY_COLUMNS,
        )
        val months = SheetLayout.MONTH_TABS.mapIndexed { i, tab ->
            val rows = porMes[i + 1].orEmpty().map { SheetLayout.row(it, updatedAt) }
            XlsxWriter.Sheet(
                name = tab,
                rows = listOf<List<Any>>(SheetLayout.HEADERS) + rows,
                moneyColumns = SheetLayout.MONEY_COLUMNS,
            )
        }
        return listOf(summary) + months
    }

    /** Ruta de la foto de [f] dentro del ZIP; null si la foto ya no existe en el teléfono. */
    private fun zipImageName(f: FacturaEntity): String? {
        val image = File(f.imagenLocalPath)
        if (!image.exists()) return null
        val ext = image.extension.ifBlank { "jpg" }
        return "${IMAGES_DIR}factura_${f.id}.$ext"
    }

    /** Escribe el archivo en Descargas. Devuelve [name] si se guardó, o null si falló. */
    private fun writeToDownloads(
        context: Context,
        name: String,
        mime: String,
        write: (OutputStream) -> Unit,
    ): String? {
        return try {
            // API 29+: MediaStore.Downloads sin permisos. Antes: carpeta de descargas de la app.
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val resolver = context.contentResolver
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, name)
                    put(MediaStore.Downloads.MIME_TYPE, mime)
                    put(MediaStore.Downloads.IS_PENDING, 1)
                }
                val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                    ?: return null
                try {
                    val stream = resolver.openOutputStream(uri) ?: error("No se pudo abrir el archivo")
                    stream.use(write)
                    resolver.update(uri, ContentValues().apply { put(MediaStore.Downloads.IS_PENDING, 0) }, null, null)
                } catch (e: Exception) {
                    resolver.delete(uri, null, null) // no dejar un archivo vacío o a medias
                    throw e
                }
            } else {
                val dir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
                    ?: context.filesDir
                FileOutputStream(File(dir, name)).use(write)
            }
            name
        } catch (e: Exception) {
            null
        }
    }
}
