package com.example.miboveda.features.ocr

import android.content.Context
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.miboveda.features.receipts.domain.model.Categoria
import com.example.miboveda.features.receipts.domain.model.ReceiptDraft
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

sealed interface OcrState {
    data object Loading : OcrState
    data object Ready : OcrState
    data class Error(val message: String) : OcrState
}

class ReceiptReviewViewModel : ViewModel() {

    private val _uiState = MutableStateFlow(ReceiptReviewUiState())
    val uiState: StateFlow<ReceiptReviewUiState> = _uiState.asStateFlow()

    private val recognizer =
        TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)

    /** Corre OCR sobre la imagen y rellena el borrador con lo detectado. */
    fun recognize(context: Context, imagePath: String) {
        val file = File(imagePath)
        if (!file.exists()) {
            _uiState.update { it.copy(ocr = OcrState.Error("No se encontró la imagen")) }
            return
        }
        _uiState.update { it.copy(ocr = OcrState.Loading) }
        viewModelScope.launch {
            try {
                val image = InputImage.fromFilePath(context, Uri.fromFile(file))
                recognizer.process(image)
                    .addOnSuccessListener { result ->
                        val draft = ReceiptParser.parse(result.text)
                        _uiState.update { it.copy(ocr = OcrState.Ready, draft = draft) }
                    }
                    .addOnFailureListener { e ->
                        _uiState.update { it.copy(ocr = OcrState.Error(e.message ?: "Error en el OCR")) }
                    }
            } catch (e: Exception) {
                _uiState.update { it.copy(ocr = OcrState.Error("No se pudo leer la imagen")) }
            }
        }
    }

    fun updateField(transform: (ReceiptDraft) -> ReceiptDraft) {
        _uiState.update { it.copy(draft = transform(it.draft)) }
    }

    fun setDraft(draft: ReceiptDraft) {
        _uiState.update { it.copy(draft = draft) }
    }

    fun selectCategoria(categoria: Categoria) {
        _uiState.update { it.copy(draft = it.draft.copy(categoria = categoria)) }
    }

    /** true si el borrador es válido para guardar (total y establecimiento presentes). */
    fun isDraftValid(draft: ReceiptDraft): Boolean =
        draft.total.isNotBlank() && draft.establecimiento.isNotBlank()

    override fun onCleared() {
        recognizer.close()
    }
}

data class ReceiptReviewUiState(
    val ocr: OcrState = OcrState.Loading,
    val draft: ReceiptDraft = ReceiptDraft(),
)
