package com.example.miboveda.features.ocr

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.miboveda.BuildConfig
import com.example.miboveda.features.ocr.parser.DeductionResult
import com.example.miboveda.features.ocr.parser.InvoiceParser
import com.example.miboveda.features.ocr.parser.RowBuilder
import com.example.miboveda.features.ocr.scanner.InvoiceImageAnalyzer
import com.example.miboveda.features.receipts.domain.model.DeductionStatus
import com.example.miboveda.features.receipts.domain.model.ReceiptDraft
import com.example.miboveda.utils.parsePesosToCents
import java.io.File
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

sealed interface OcrState {
    data object Loading : OcrState
    data object Ready : OcrState
    data class Error(val message: String) : OcrState
}

data class ReceiptReviewUiState(
    val ocr: OcrState = OcrState.Loading,
    val draft: ReceiptDraft = ReceiptDraft(),
    val deduction: DeductionResult = DeductionResult(DeductionStatus.REVISAR, emptyList()),
    val qrRead: Boolean = false,
)

class ReceiptReviewViewModel(
    private val analyzer: InvoiceImageAnalyzer = InvoiceImageAnalyzer(),
    private val parser: InvoiceParser = InvoiceParser(),
) : ViewModel() {

    private val _uiState = MutableStateFlow(ReceiptReviewUiState())
    val uiState: StateFlow<ReceiptReviewUiState> = _uiState.asStateFlow()

    /** Evita repetir el OCR (y borrar lo que el usuario editó) al rotar la pantalla. */
    private var processedPath: String? = null

    /** Corre QR + OCR sobre la imagen y rellena el borrador con lo detectado. */
    fun recognize(context: Context, imagePath: String) {
        if (processedPath == imagePath) return
        processedPath = imagePath
        val file = File(imagePath)
        if (!file.exists()) {
            _uiState.update { it.copy(ocr = OcrState.Error("No se encontró la imagen")) }
            return
        }
        _uiState.update { it.copy(ocr = OcrState.Loading) }
        viewModelScope.launch {
            try {
                val analysis = analyzer.analyze(context, file)
                val parsed = withContext(Dispatchers.Default) {
                    val rows = RowBuilder.build(analysis.lines)
                    if (BuildConfig.DEBUG) {
                        // Solo en debug: sirve para crear nuevos casos de prueba. Contiene datos personales.
                        Log.d(TAG, "QR: ${analysis.qrPayloads}\n" + rows.joinToString("\n"))
                    }
                    parser.parse(rows, analysis.qrPayloads)
                }
                val draft = parsed.toDraft()
                _uiState.update {
                    it.copy(
                        ocr = OcrState.Ready,
                        draft = draft,
                        deduction = draft.evaluateDeduction(),
                        qrRead = parsed.qrRead,
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (BuildConfig.DEBUG) Log.w(TAG, "Fallo en el OCR", e)
                processedPath = null
                _uiState.update { it.copy(ocr = OcrState.Error("No se pudo leer la imagen. Intenta otra foto.")) }
            }
        }
    }

    fun setDraft(draft: ReceiptDraft) {
        _uiState.update { it.copy(draft = draft, deduction = draft.evaluateDeduction()) }
    }

    /** Precarga un borrador ya guardado para editarlo, sin correr OCR. */
    fun loadExisting(draft: ReceiptDraft) {
        _uiState.update {
            it.copy(
                ocr = OcrState.Ready,
                draft = draft,
                deduction = draft.evaluateDeduction(),
                qrRead = false,
            )
        }
    }

    /** Para guardar se exige vendedor, fecha y un total válido. */
    fun isDraftValid(draft: ReceiptDraft): Boolean =
        draft.establecimiento.isNotBlank() &&
            draft.fecha.isNotBlank() &&
            parsePesosToCents(draft.total)?.let { it > 0 } == true

    override fun onCleared() {
        analyzer.close()
    }

    private companion object {
        const val TAG = "ReceiptReview"
    }
}
