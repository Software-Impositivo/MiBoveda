package com.example.miboveda.features.drive

import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * Acceso a Google Drive con la API REST v3 y el access token que entrega
 * [com.example.miboveda.features.login.data.GoogleDriveAuthorizationRepository].
 *
 * Con el permiso `drive.file` la app solo ve los archivos y carpetas que ella misma creó
 * (también los creados desde otro teléfono con la misma cuenta), que es justo lo que necesita.
 *
 * Organización en Drive:
 * - `Mi Bóveda/AAAA/MM/` → fotos de las facturas.
 * - `Mi Bóveda/Mi Bóveda AAAA` → hoja de cálculo del año (ver [com.example.miboveda.features.sheets.SheetSync]).
 */
class DriveUploader(
    private val client: OkHttpClient = defaultClient,
) {

    private val jsonMedia = "application/json; charset=utf-8".toMediaType()
    private val jpegMedia = "image/jpeg".toMediaType()

    data class UploadTarget(val fileId: String, val folderId: String)

    data class DriveFile(val id: String, val name: String)

    /**
     * Sube [file] a la carpeta "Mi Bóveda/AAAA/MM" (creándola si hace falta) y
     * devuelve el id del archivo y de la carpeta donde quedó.
     */
    fun uploadReceiptImage(accessToken: String, file: File, year: Int, month: Int): UploadTarget {
        val rootId = rootFolderId(accessToken)
        val yearId = findOrCreateFolder(accessToken, year.toString(), parentId = rootId)
        val monthName = month.toString().padStart(2, '0')
        val monthId = findOrCreateFolder(accessToken, monthName, parentId = yearId)

        val fileId = uploadFile(accessToken, parentId = monthId, file = file)
        return UploadTarget(fileId = fileId, folderId = monthId)
    }

    /** Id de la carpeta raíz "Mi Bóveda" (la crea si no existe). */
    fun rootFolderId(accessToken: String): String =
        findOrCreateFolder(accessToken, FOLDER_NAME, parentId = null)

    /** Hojas de cálculo que hay directamente dentro de [parentId]. */
    fun listSpreadsheets(accessToken: String, parentId: String): List<DriveFile> {
        val query = "'$parentId' in parents and mimeType = '$SPREADSHEET_MIME' and trashed = false"
        val req = Request.Builder()
            .url("$API_BASE/files?q=${query.encodeUrl()}&fields=files(id,name)&pageSize=100")
            .header("Authorization", "Bearer $accessToken")
            .get()
            .build()
        val body = executeForBody(req, "No se pudieron listar las hojas de cálculo")
        val files = JSONObject(body).optJSONArray("files") ?: return emptyList()
        return (0 until files.length()).map { i ->
            val f = files.getJSONObject(i)
            DriveFile(id = f.getString("id"), name = f.getString("name"))
        }
    }

    /** Crea una hoja de cálculo de Google vacía llamada [name] dentro de [parentId]. */
    fun createSpreadsheet(accessToken: String, name: String, parentId: String): String {
        val meta = JSONObject()
            .put("name", name)
            .put("mimeType", SPREADSHEET_MIME)
            .put("parents", JSONArray().put(parentId))
        val req = Request.Builder()
            .url("$API_BASE/files?fields=id")
            .header("Authorization", "Bearer $accessToken")
            .post(meta.toString().toRequestBody(jsonMedia))
            .build()
        return JSONObject(executeForBody(req, "No se pudo crear la hoja $name")).getString("id")
    }

    /** Descarga el contenido del archivo [fileId] en [dest]. */
    fun downloadFile(accessToken: String, fileId: String, dest: File) {
        val req = Request.Builder()
            .url("$API_BASE/files/$fileId?alt=media")
            .header("Authorization", "Bearer $accessToken")
            .get()
            .build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) throw IOException("No se pudo descargar el archivo (${resp.code})")
            val body = resp.body ?: throw IOException("Respuesta vacía al descargar")
            val tmp = File(dest.parentFile, dest.name + ".part")
            try {
                tmp.outputStream().use { out -> body.byteStream().use { it.copyTo(out) } }
                if (!tmp.renameTo(dest)) throw IOException("No se pudo guardar la foto")
            } finally {
                tmp.delete()
            }
        }
    }

    /** Busca la carpeta por nombre y padre; si no existe, la crea. */
    fun findOrCreateFolder(accessToken: String, name: String, parentId: String?): String {
        val query = "name = '${name.escapeQuery()}' and mimeType = '$FOLDER_MIME' and trashed = false" +
            (parentId?.let { " and '$it' in parents" } ?: "")
        val listReq = Request.Builder()
            .url("$API_BASE/files?q=${query.encodeUrl()}&fields=files(id)&pageSize=1")
            .header("Authorization", "Bearer $accessToken")
            .get()
            .build()
        client.newCall(listReq).execute().use { resp ->
            if (resp.isSuccessful) {
                val body = resp.body?.string().orEmpty()
                val ids = JSONObject(body).optJSONArray("files")
                if (ids != null && ids.length() > 0) {
                    return ids.getJSONObject(0).getString("id")
                }
            }
        }

        val meta = JSONObject().put("name", name).put("mimeType", FOLDER_MIME)
        parentId?.let { meta.put("parents", JSONArray().put(it)) }
        val createReq = Request.Builder()
            .url("$API_BASE/files?fields=id")
            .header("Authorization", "Bearer $accessToken")
            .post(meta.toString().toRequestBody(jsonMedia))
            .build()
        return JSONObject(executeForBody(createReq, "No se pudo crear la carpeta $name")).getString("id")
    }

    private fun uploadFile(accessToken: String, parentId: String, file: File): String {
        val metadata = JSONObject()
            .put("name", file.name)
            .put("mimeType", "image/jpeg")
            .put("parents", JSONArray().put(parentId))

        val multipartBody = okhttp3.MultipartBody.Builder()
            .setType(okhttp3.MultipartBody.FORM)
            .addFormDataPart(
                "metadata",
                null,
                metadata.toString().toRequestBody(jsonMedia),
            )
            .addFormDataPart(
                "file",
                file.name,
                file.readBytes().toRequestBody(jpegMedia),
            )
            .build()

        val req = Request.Builder()
            .url("$UPLOAD_BASE/files?uploadType=multipart&fields=id")
            .header("Authorization", "Bearer $accessToken")
            .post(multipartBody)
            .build()

        return JSONObject(executeForBody(req, "No se pudo subir el archivo")).getString("id")
    }

    private fun executeForBody(req: Request, errorMessage: String): String =
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) throw IOException("$errorMessage (${resp.code})")
            resp.body?.string().orEmpty()
        }

    private fun String.encodeUrl(): String =
        java.net.URLEncoder.encode(this, "UTF-8").replace("+", "%20")

    private fun String.escapeQuery(): String = replace("\\", "\\\\").replace("'", "\\'")

    companion object {
        private const val API_BASE = "https://www.googleapis.com/drive/v3"
        private const val UPLOAD_BASE = "https://www.googleapis.com/upload/drive/v3"
        private const val FOLDER_MIME = "application/vnd.google-apps.folder"
        private const val SPREADSHEET_MIME = "application/vnd.google-apps.spreadsheet"
        const val FOLDER_NAME = "Mi Bóveda"

        /** Un solo cliente HTTP para toda la app (comparte conexiones e hilos). */
        val defaultClient: OkHttpClient by lazy {
            OkHttpClient.Builder()
                .connectTimeout(30, TimeUnit.SECONDS)
                .readTimeout(60, TimeUnit.SECONDS)
                .writeTimeout(60, TimeUnit.SECONDS)
                .build()
        }
    }
}
