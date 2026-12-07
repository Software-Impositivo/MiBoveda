package com.example.miboveda.features.export

import android.content.ContentValues
import android.content.Context
import android.graphics.pdf.PdfDocument
import android.graphics.Paint
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import com.example.miboveda.features.receipts.data.local.FacturaEntity
import com.example.miboveda.utils.centsToPesos
import com.example.miboveda.utils.millisToDisplay
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** Formatos de exportación disponibles. */
enum class ExportFormat(val label: String, val mime: String) {
    CSV("CSV", "text/csv"),
    JSON("JSON", "application/json"),
    PDF("PDF", "application/pdf"),
    ZIP("ZIP (datos + imágenes)", "application/zip"),
}

/** Genera y guarda el archivo exportado. Devuelve la ruta absoluta o null si falla. */
object DataExporter {

    fun export(context: Context, facturas: List<FacturaEntity>, format: ExportFormat): File? {
        return when (format) {
            ExportFormat.CSV -> writeFile(context, "miboveda_facturas.csv", format.mime) { os ->
                os.write(buildCsv(facturas).toByteArray(Charsets.UTF_8))
            }
            ExportFormat.JSON -> writeFile(context, "miboveda_facturas.json", format.mime) { os ->
                os.write(buildJson(facturas).toByteArray(Charsets.UTF_8))
            }
            ExportFormat.ZIP -> writeFile(context, "miboveda_respaldo.zip", format.mime) { os ->
                buildZip(context, facturas, os)
            }
            ExportFormat.PDF -> writeFile(context, "miboveda_facturas.pdf", format.mime) { os ->
                buildPdf(facturas, os)
            }
        }
    }

    // ───────────────────────────── CSV ─────────────────────────────

    private fun buildCsv(facturas: List<FacturaEntity>): String {
        val sb = StringBuilder()
        sb.append("Establecimiento,NIT,Fecha,NumeroFactura,Subtotal,IVA,Total,Categoria,Estado\n")
        facturas.forEach { f ->
            sb.append(csvField(f.establecimiento)).append(',')
            sb.append(csvField(f.nit)).append(',')
            sb.append(csvField(millisToDisplay(f.fecha))).append(',')
            sb.append(csvField(f.numeroFactura)).append(',')
            sb.append(centsToPesos(f.subtotalCents)).append(',')
            sb.append(centsToPesos(f.ivaCents)).append(',')
            sb.append(centsToPesos(f.totalCents)).append(',')
            sb.append(csvField(f.categoria)).append(',')
            sb.append(f.estadoSincronizacion).append('\n')
        }
        return sb.toString()
    }

    private fun csvField(value: String): String {
        val escaped = value.replace("\"", "\"\"")
        return "\"$escaped\""
    }

    // ───────────────────────────── JSON ─────────────────────────────

    private fun buildJson(facturas: List<FacturaEntity>): String {
        val array = JSONArray()
        facturas.forEach { f ->
            val obj = JSONObject()
            obj.put("establecimiento", f.establecimiento)
            obj.put("nit", f.nit)
            obj.put("fecha", f.fecha)
            obj.put("numeroFactura", f.numeroFactura)
            obj.put("subtotal", f.subtotalCents)
            obj.put("iva", f.ivaCents)
            obj.put("total", f.totalCents)
            obj.put("categoria", f.categoria)
            obj.put("imagenLocalPath", f.imagenLocalPath)
            obj.put("driveFileId", f.driveFileId)
            array.put(obj)
        }
        return array.toString(2)
    }

    // ───────────────────────────── ZIP ─────────────────────────────

    private fun buildZip(context: Context, facturas: List<FacturaEntity>, os: java.io.OutputStream) {
        ZipOutputStream(os).use { zip ->
            zip.putNextEntry(ZipEntry("facturas.json"))
            zip.write(buildJson(facturas).toByteArray(Charsets.UTF_8))
            zip.closeEntry()

            facturas.forEachIndexed { index, f ->
                val image = File(f.imagenLocalPath)
                if (image.exists()) {
                    val ext = image.extension.ifBlank { "jpg" }
                    zip.putNextEntry(ZipEntry("imagenes/factura_${index + 1}.$ext"))
                    image.inputStream().use { it.copyTo(zip) }
                    zip.closeEntry()
                }
            }
        }
    }

    // ───────────────────────────── PDF ─────────────────────────────

    private fun buildPdf(facturas: List<FacturaEntity>, os: java.io.OutputStream) {
        val doc = PdfDocument()
        val titlePaint = Paint().apply {
            color = android.graphics.Color.rgb(19, 37, 29)
            textSize = 20f
            isFakeBoldText = true
        }
        val bodyPaint = Paint().apply {
            color = android.graphics.Color.BLACK
            textSize = 11f
        }

        var page = doc.startPage(PdfDocument.PageInfo.Builder(595, 842, 1).create())
        var canvas = page.canvas
        var y = 60f

        fun newPage() {
            doc.finishPage(page)
            page = doc.startPage(PdfDocument.PageInfo.Builder(595, 842, 1).create())
            canvas = page.canvas
            y = 40f
        }

        canvas.drawText("Mi Bóveda — Facturas", 40f, y, titlePaint)
        y += 30f
        canvas.drawText("Exportado: ${java.time.LocalDate.now()}", 40f, y, bodyPaint)
        y += 30f

        facturas.forEach { f ->
            if (y > 800f) newPage()
            val line = "${millisToDisplay(f.fecha)} · ${f.establecimiento} — ${"$"}${centsToPesos(f.totalCents)} (${f.categoria})"
            canvas.drawText(line, 40f, y, bodyPaint)
            y += 18f
        }

        doc.finishPage(page)
        doc.writeTo(os)
        doc.close()
    }

    // ───────────────────────────── Escritura ─────────────────────────────

    private fun writeFile(
        context: Context,
        name: String,
        mime: String,
        write: (java.io.OutputStream) -> Unit,
    ): File? {
        return try {
            // API 29+: MediaStore.Downloads sin permisos. Antes: archivos de la app.
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, name)
                    put(MediaStore.Downloads.MIME_TYPE, mime)
                }
                val uri = context.contentResolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                    ?: return null
                context.contentResolver.openOutputStream(uri)?.use(write)
                null // la ruta real no está disponible vía content resolver; devolvemos nombre
            } else {
                val dir = context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)
                    ?: context.filesDir
                val file = File(dir, name)
                FileOutputStream(file).use(write)
                file
            }
        } catch (e: Exception) {
            null
        }
    }
}
