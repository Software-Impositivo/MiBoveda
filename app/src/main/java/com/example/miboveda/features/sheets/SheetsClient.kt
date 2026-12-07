package com.example.miboveda.features.sheets

import com.example.miboveda.features.drive.DriveUploader
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException

/**
 * Cliente mínimo de la API REST de Google Sheets v4. Funciona con el permiso `drive.file`
 * porque solo toca hojas creadas por la app. Requiere habilitar "Google Sheets API" en el
 * proyecto de Google Cloud.
 */
class SheetsClient(
    private val accessToken: String,
    private val client: OkHttpClient = DriveUploader.defaultClient,
) {
    private val jsonMedia = "application/json; charset=utf-8".toMediaType()
    private val base = "https://sheets.googleapis.com/v4/spreadsheets".toHttpUrl()

    /** Pestañas de la hoja: título → sheetId numérico. */
    fun sheetIds(spreadsheetId: String): Map<String, Int> {
        val url = spreadsheetUrl(spreadsheetId)
            .addQueryParameter("fields", "sheets.properties(sheetId,title)")
            .build()
        val body = JSONObject(execute(get(url), "No se pudo leer la hoja"))
        val sheets = body.optJSONArray("sheets") ?: return emptyMap()
        return (0 until sheets.length()).associate { i ->
            val p = sheets.getJSONObject(i).getJSONObject("properties")
            p.getString("title") to p.getInt("sheetId")
        }
    }

    /** spreadsheets.batchUpdate (crear pestañas, borrar filas…). */
    fun batchUpdate(spreadsheetId: String, requests: JSONArray) {
        if (requests.length() == 0) return
        val url = base.newBuilder().addPathSegment("$spreadsheetId:batchUpdate").build()
        execute(post(url, JSONObject().put("requests", requests)), "No se pudo modificar la hoja")
    }

    /** Lee varios rangos a la vez. Devuelve, por cada rango, sus filas (listas de celdas). */
    fun batchGet(spreadsheetId: String, ranges: List<String>): List<List<List<String>>> {
        val builder = spreadsheetUrl(spreadsheetId).addPathSegment("values:batchGet")
        ranges.forEach { builder.addQueryParameter("ranges", it) }
        builder.addQueryParameter("valueRenderOption", "UNFORMATTED_VALUE")
        val body = JSONObject(execute(get(builder.build()), "No se pudo leer la hoja"))
        val valueRanges = body.optJSONArray("valueRanges") ?: JSONArray()
        return ranges.indices.map { i ->
            val values = valueRanges.optJSONObject(i)?.optJSONArray("values") ?: JSONArray()
            (0 until values.length()).map { r ->
                val row = values.getJSONArray(r)
                (0 until row.length()).map { c -> row.opt(c)?.toString().orEmpty() }
            }
        }
    }

    /** Escribe varios rangos a la vez. Con [userEntered] las celdas "=…" se toman como fórmulas. */
    fun batchUpdateValues(spreadsheetId: String, data: List<Pair<String, List<List<Any>>>>, userEntered: Boolean) {
        if (data.isEmpty()) return
        val url = spreadsheetUrl(spreadsheetId).addPathSegment("values:batchUpdate").build()
        val payload = JSONObject()
            .put("valueInputOption", if (userEntered) "USER_ENTERED" else "RAW")
            .put("data", JSONArray().apply {
                data.forEach { (range, rows) ->
                    put(JSONObject().put("range", range).put("values", rows.toJson()))
                }
            })
        execute(post(url, payload), "No se pudo escribir en la hoja")
    }

    /** Agrega filas al final de la tabla de [range]. */
    fun append(spreadsheetId: String, range: String, rows: List<List<Any>>) {
        val url = valuesUrl(spreadsheetId, "$range:append")
            .addQueryParameter("valueInputOption", "RAW")
            .addQueryParameter("insertDataOption", "INSERT_ROWS")
            .build()
        execute(post(url, JSONObject().put("values", rows.toJson())), "No se pudo agregar la fila")
    }

    /** Sobrescribe las celdas de [range]. */
    fun update(spreadsheetId: String, range: String, rows: List<List<Any>>) {
        val url = valuesUrl(spreadsheetId, range)
            .addQueryParameter("valueInputOption", "RAW")
            .build()
        val req = Request.Builder()
            .url(url)
            .header("Authorization", "Bearer $accessToken")
            .put(JSONObject().put("values", rows.toJson()).toString().toRequestBody(jsonMedia))
            .build()
        execute(req, "No se pudo actualizar la fila")
    }

    private fun spreadsheetUrl(spreadsheetId: String): HttpUrl.Builder =
        base.newBuilder().addPathSegment(spreadsheetId)

    /** values/{rango}: OkHttp codifica el rango (comillas, espacios, "!") como segmento de la ruta. */
    private fun valuesUrl(spreadsheetId: String, rangeSegment: String): HttpUrl.Builder =
        spreadsheetUrl(spreadsheetId)
            .addPathSegment("values")
            .addPathSegment(rangeSegment)

    private fun get(url: HttpUrl): Request = Request.Builder()
        .url(url)
        .header("Authorization", "Bearer $accessToken")
        .get()
        .build()

    private fun post(url: HttpUrl, body: JSONObject): Request = Request.Builder()
        .url(url)
        .header("Authorization", "Bearer $accessToken")
        .post(body.toString().toRequestBody(jsonMedia))
        .build()

    private fun execute(req: Request, errorMessage: String): String =
        client.newCall(req).execute().use { resp ->
            val body = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                // 403 con "SERVICE_DISABLED" = falta habilitar Google Sheets API en Google Cloud.
                throw IOException("$errorMessage (${resp.code}): ${body.take(300)}")
            }
            body
        }

    private fun List<List<Any>>.toJson(): JSONArray = JSONArray().apply {
        this@toJson.forEach { row ->
            put(JSONArray().apply { row.forEach { cell -> put(cell) } })
        }
    }
}
