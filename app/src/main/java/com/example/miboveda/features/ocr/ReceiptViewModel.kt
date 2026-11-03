package com.example.miboveda.features.ocr

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.Text
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.io.File
import java.io.IOException

sealed interface OcrState {
    data object Loading : OcrState
    data class Success(
        val nit: String? = null,      // nuevo; el default no rompe tu UI actual
        val fecha: String? = null,
        val n_factura: String? = null,
        val subtotal: Double? = null,
        val iva: Double? = null,
        val total: Double? = null,
    ) : OcrState
    data class Error(val message: String) : OcrState
}

class ReceiptViewModel : ViewModel() {

    private val _ocrState = MutableStateFlow<OcrState>(OcrState.Loading)
    val ocrState: StateFlow<OcrState> = _ocrState

    private val recognizer =
        TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)

    fun recognize(context: Context, file: File) {
        _ocrState.value = OcrState.Loading
        try {
            val image = InputImage.fromFilePath(context, Uri.fromFile(file))
            recognizer.process(image)
                .addOnSuccessListener { result ->
                    val precioRegex = Regex("""\$?\s?\d{1,3}(?:[.,]\d{3})+(?:[.,]\d{1,2})?|\d+""")
                    val fechaRegex = Regex("""\d{2,4}[-/]\d{2}[-/]\d{2,4}""")
                    val nitRegex = Regex("""\d+-\d""")
                    val nFacturaRegex = Regex("""[\da-zA-Z]+""")

                    val subTotalReg = Regex("""[sS]ubtotal""")
                    val ivaReg = Regex("""[vV]alor (IVA|iva)|(iva|IVA)""")
                    val totalReg = Regex("""[vV]alor [tT]otal|[pP]recio [tT]otal|[tT]otal""")
                    val fechaReg = Regex("""[fF]echa""")
                    val nitReg = Regex("""[nN](it|IT)\.?""")
                    val nFacturaReg = Regex("""[fF]actura [eE]lectr[óo]nica de [vV]enta|[fF]actura ([nN][úu]mero|[nN]°\.?)|([nN][úu]mero|[nN]°\.?) (de)? [fF]actura""")

                    val subtotal = buscar(result, subTotalReg, precioRegex)?.let { parsePrecio(it) }
                    val iva = buscar(result, ivaReg, precioRegex)?.let { parsePrecio(it) }
                    val total = buscar(result, totalReg, precioRegex)?.let { parsePrecio(it) }
                    val fecha = buscar(result, fechaReg, fechaRegex)
                    val nit = buscar(result, nitReg, nitRegex)
                    val nFactura = buscar(result, nFacturaReg, nFacturaRegex)

                    _ocrState.value = OcrState.Success(
                        nit = nit,
                        n_factura = nFactura,
                        fecha = fecha,
                        subtotal = subtotal,
                        iva = iva,
                        total = total)
                }
                .addOnFailureListener { e ->
                    _ocrState.value = OcrState.Error(e.message ?: "Error en el OCR")
                }
        } catch (e: IOException) {
            _ocrState.value = OcrState.Error("No se pudo leer la imagen")
        }
    }

    private fun buscar(resultado: Text, etiquetaRegex: Regex, valorRegex: Regex): String? {
        val lineas = resultado.textBlocks.flatMap { it.lines }

        val lineaEtiqueta = lineas.firstOrNull {
            etiquetaRegex.containsMatchIn(it.text)
        } ?: return null
        val etiqueta = lineaEtiqueta.boundingBox ?: return null

        // 1. Misma línea: número después de la palabra "precio"
        val coincidencia = etiquetaRegex.find(lineaEtiqueta.text)!!
        val textoDespues = lineaEtiqueta.text.substring(coincidencia.range.last + 1)
        valorRegex.find(textoDespues)?.value?.let { return it }

        // 2. Misma fila, a la derecha de la etiqueta (líneas separadas por ML Kit)
        lineas
            .filter { linea ->
                val box = linea.boundingBox ?: return@filter false
                linea !== lineaEtiqueta &&
                        box.centerX() > etiqueta.centerX() &&
                        box.centerY() in etiqueta.top..etiqueta.bottom
            }
            .sortedBy { it.boundingBox!!.left }          // de izquierda a derecha
            .firstNotNullOfOrNull { valorRegex.find(it.text)?.value }
            ?.let { return it }

        // 3. Debajo de la etiqueta, en la misma columna
        val tolerancia = etiqueta.width() / 2
        return lineas
            .filter { linea ->
                val box = linea.boundingBox ?: return@filter false
                box.top > etiqueta.bottom &&
                        box.centerX() in (etiqueta.left - tolerancia)..(etiqueta.right + tolerancia)
            }
            .sortedBy { it.boundingBox!!.top }
            .firstNotNullOfOrNull { valorRegex.find(it.text)?.value }
    }

    private fun parsePrecio(s: String): Double? {
        val limpio = s.replace(Regex("""[^\d.,]"""), "")
        val ultimaComa = limpio.lastIndexOf(',')
        val ultimoPunto = limpio.lastIndexOf('.')
        val normalizado = when {
            ultimaComa > ultimoPunto -> limpio.replace(".", "").replace(',', '.')
            ultimoPunto > ultimaComa -> limpio.replace(",", "")
            else -> limpio
        }
        return normalizado.toDoubleOrNull()
    }

    override fun onCleared() {
        recognizer.close()
    }
}