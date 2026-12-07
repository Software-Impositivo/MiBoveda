package com.example.miboveda.features.drive

import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * Sube archivos a Google Drive usando la API REST v3 con el access token que
 * entrega [com.example.miboveda.features.login.data.GoogleDriveAuthorizationRepository].
 * Organiza las imágenes en "Mi Bóveda / AAAA / MM".
 */
class DriveUploader(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(30, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .build(),
) {

    private val jsonMedia = "application/json; charset=utf-8".toMediaType()
    private val jpegMedia = "image/jpeg".toMediaType()

    data class UploadTarget(val fileId: String, val folderId: String)

    /**
     * Sube [file] a la carpeta "Mi Bóveda/AAAA/MM" (creándola si hace falta) y
     * devuelve el id del archivo y de la carpeta donde quedó.
     */
    fun uploadReceiptImage(accessToken: String, file: File, year: Int, month: Int): UploadTarget {
        val rootId = findOrCreateFolder(accessToken, FOLDER_NAME, parentId = null)
        val yearId = findOrCreateFolder(accessToken, year.toString(), parentId = rootId)
        val monthName = month.toString().padStart(2, '0')
        val monthId = findOrCreateFolder(accessToken, monthName, parentId = yearId)

        val fileId = uploadFile(accessToken, parentId = monthId, file = file)
        return UploadTarget(fileId = fileId, folderId = monthId)
    }

    /**
     * Sobrescribe el contenido de un archivo existente (mismo id) sin crear una
     * entrada nueva. Se usa al editar una factura ya sincronizada.
     */
    fun updateFile(accessToken: String, fileId: String, file: File) {
        val req = Request.Builder()
            .url("$UPLOAD_BASE/files/$fileId?uploadType=media")
            .header("Authorization", "Bearer $accessToken")
            .patch(file.readBytes().toRequestBody(jpegMedia))
            .build()

        client.newCall(req).execute().use { resp ->
            check(resp.isSuccessful) { "No se pudo actualizar el archivo (${resp.code})" }
        }
    }

    /** Busca la carpeta por nombre y padre; si no existe, la crea. */
    private fun findOrCreateFolder(accessToken: String, name: String, parentId: String?): String {
        val query = "name = '$name' and mimeType = '$FOLDER_MIME' and trashed = false" +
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
        parentId?.let { meta.put("parents", org.json.JSONArray().put(it)) }
        val createReq = Request.Builder()
            .url("$API_BASE/files?fields=id")
            .header("Authorization", "Bearer $accessToken")
            .post(meta.toString().toRequestBody(jsonMedia))
            .build()
        client.newCall(createReq).execute().use { resp ->
            check(resp.isSuccessful) { "No se pudo crear la carpeta $name (${resp.code})" }
            return JSONObject(resp.body!!.string()).getString("id")
        }
    }

    private fun uploadFile(accessToken: String, parentId: String, file: File): String {
        val metadata = JSONObject()
            .put("name", file.name)
            .put("mimeType", "image/jpeg")
            .put("parents", org.json.JSONArray().put(parentId))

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
                file.readBytes().toRequestBody("image/jpeg".toMediaType()),
            )
            .build()

        val req = Request.Builder()
            .url("$UPLOAD_BASE/files?uploadType=multipart&fields=id")
            .header("Authorization", "Bearer $accessToken")
            .post(multipartBody)
            .build()

        client.newCall(req).execute().use { resp ->
            check(resp.isSuccessful) { "No se pudo subir el archivo (${resp.code})" }
            return JSONObject(resp.body!!.string()).getString("id")
        }
    }

    private fun String.encodeUrl(): String =
        java.net.URLEncoder.encode(this, "UTF-8").replace("+", "%20")

    companion object {
        private const val API_BASE = "https://www.googleapis.com/drive/v3"
        private const val UPLOAD_BASE = "https://www.googleapis.com/upload/drive/v3"
        private const val FOLDER_MIME = "application/vnd.google-apps.folder"
        const val FOLDER_NAME = "Mi Bóveda"
    }
}
