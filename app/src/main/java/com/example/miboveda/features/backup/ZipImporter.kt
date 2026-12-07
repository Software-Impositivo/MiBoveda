package com.example.miboveda.features.backup

import android.content.Context
import android.net.Uri
import com.example.miboveda.features.export.DataExporter
import com.example.miboveda.features.receipts.data.FacturaRepository
import com.example.miboveda.features.receipts.presentation.CategoriaStore
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.time.LocalDate
import java.time.ZoneId
import java.util.zip.ZipInputStream
import kotlinx.coroutines.CancellationException

/**
 * Importa un ZIP exportado por "Exportar datos" (de este teléfono, de otro o de otra cuenta).
 * Lee `facturas.json` y las fotos de `imagenes/`; el Excel del ZIP es solo para consulta.
 * Las facturas que ya están en el teléfono se omiten.
 */
class ZipImporter(
    private val context: Context,
    private val repository: FacturaRepository,
) {

    sealed interface Result {
        data class Imported(val added: Int, val skipped: Int) : Result
        data class Error(val message: String) : Result
    }

    suspend fun import(uri: Uri, ownerEmail: String): Result {
        val workDir = File(context.cacheDir, "import_${System.currentTimeMillis()}").apply { mkdirs() }
        try {
            val json = readZip(uri, workDir)
                ?: return Result.Error("El archivo no es un respaldo de Mi Bóveda (falta facturas.json).")
            val backups = parse(json)
            if (backups.isEmpty()) return Result.Error("El respaldo no tiene facturas.")

            val added = repository.importBackups(ownerEmail, backups) { backup ->
                // La foto se mueve de la carpeta temporal a la de la app solo si la factura se agrega.
                val dest = File(context.filesDir, "recibo_importado_${backup.creadoEl}.jpg")
                val src = backup.imagen?.let { File(workDir, safeName(it)) }
                if (src != null && src.exists() && !src.renameTo(dest)) {
                    src.copyTo(dest, overwrite = true)
                }
                dest.absolutePath
            }
            return Result.Imported(added = added, skipped = backups.size - added)
        } catch (e: CancellationException) {
            throw e
        } catch (e: IOException) {
            return Result.Error("No se pudo leer el archivo ZIP.")
        } catch (e: Exception) {
            return Result.Error("El respaldo está dañado o tiene un formato desconocido.")
        } finally {
            workDir.deleteRecursively()
        }
    }

    /**
     * Extrae `facturas.json` (devuelve su texto) y las fotos de `imagenes/` a [workDir].
     * Solo se aceptan nombres simples: nunca se usa la ruta del ZIP para escribir fuera de [workDir].
     */
    private fun readZip(uri: Uri, workDir: File): String? {
        var json: String? = null
        val input = context.contentResolver.openInputStream(uri) ?: throw IOException("No se pudo abrir")
        ZipInputStream(input.buffered()).use { zip ->
            var entry = zip.nextEntry
            while (entry != null) {
                val name = entry.name
                when {
                    entry.isDirectory -> Unit
                    name == DataExporter.JSON_ENTRY -> {
                        val bytes = zip.readBytes()
                        if (bytes.size > MAX_JSON_BYTES) throw IOException("facturas.json demasiado grande")
                        json = bytes.toString(Charsets.UTF_8)
                    }
                    name.startsWith(DataExporter.IMAGES_DIR) && IMAGE_NAME.matches(name.removePrefix(DataExporter.IMAGES_DIR)) -> {
                        File(workDir, safeName(name)).outputStream().use { zip.copyTo(it) }
                    }
                }
                zip.closeEntry()
                entry = zip.nextEntry
            }
        }
        return json
    }

    private fun safeName(zipPath: String): String = zipPath.substringAfterLast('/')

    /** Formato actual (`{"version": 2, "facturas": [...]}`) o el de versiones anteriores (una lista). */
    private fun parse(text: String): List<FacturaBackup> {
        val trimmed = text.trimStart()
        return if (trimmed.startsWith("{")) {
            BackupJson.decodeFromString(BackupFile.serializer(), trimmed).facturas
        } else {
            parseLegacy(JSONArray(trimmed))
        }
    }

    /**
     * Exportaciones antiguas: una lista con los datos básicos. Según la versión, la fecha viene en
     * milisegundos (y los montos en centavos) o como "AAAA-MM-DD" (y los montos en pesos).
     */
    private fun parseLegacy(array: JSONArray): List<FacturaBackup> {
        val base = System.currentTimeMillis()
        return (0 until array.length()).mapNotNull { i ->
            val o = array.optJSONObject(i) ?: return@mapNotNull null
            val fechaValue = o.opt("fecha")
            val fechaEsTexto = fechaValue is String
            val fecha = if (fechaEsTexto) {
                runCatching {
                    LocalDate.parse(fechaValue as String).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
                }.getOrNull()
            } else {
                o.optLong("fecha", -1).takeIf { it > 0 }
            } ?: return@mapNotNull null

            fun cents(key: String): Long =
                if (fechaEsTexto) Math.round(o.optDouble(key, 0.0) * 100) else o.optLong(key, 0)

            FacturaBackup(
                // Sin fecha de creación: se inventa una única para esta importación.
                creadoEl = base + i,
                propietario = "",
                establecimiento = o.optString("establecimiento"),
                nit = o.optString("nit"),
                fecha = fecha,
                numeroFactura = o.optString("numeroFactura"),
                subtotalCents = cents("subtotal"),
                ivaCents = cents("iva"),
                totalCents = cents("total"),
                categoria = categoriaId(o.optString("categoria")),
                cufe = o.optString("cufe").takeIf { it.isNotBlank() && it != "null" },
                imagen = o.optString("imagen").takeIf { it.isNotBlank() && it != "null" }
                    ?: "${DataExporter.IMAGES_DIR}factura_${i + 1}.jpg",
            )
        }
    }

    /** Las exportaciones antiguas guardaban a veces la etiqueta ("Salud") en vez del id ("SALUD"). */
    private fun categoriaId(value: String): String =
        CategoriaStore.todas().firstOrNull { it.id == value || it.label.equals(value, ignoreCase = true) }?.id
            ?: value.ifBlank { "OTROS" }

    private companion object {
        const val MAX_JSON_BYTES = 20 * 1024 * 1024
        val IMAGE_NAME = Regex("""[A-Za-z0-9_\-]+\.(jpg|jpeg|png|webp)""", RegexOption.IGNORE_CASE)
    }
}
