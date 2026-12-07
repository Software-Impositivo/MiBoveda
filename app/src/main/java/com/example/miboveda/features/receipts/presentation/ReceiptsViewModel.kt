package com.example.miboveda.features.receipts.presentation

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.miboveda.features.receipts.data.FacturaRepository
import com.example.miboveda.features.receipts.data.SaveResult
import com.example.miboveda.features.receipts.data.local.FacturaEntity
import com.example.miboveda.features.receipts.domain.model.ReceiptDraft
import java.io.File
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface SaveUiState {
    data object Idle : SaveUiState
    data object Saving : SaveUiState
    data object Saved : SaveUiState
    data object Duplicate : SaveUiState
    data class Error(val message: String) : SaveUiState
}

class ReceiptsViewModel(
    private val repository: FacturaRepository,
    private val ownerEmail: String,
) : ViewModel() {

    val facturas: StateFlow<List<FacturaEntity>> = repository.observeAll(ownerEmail)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _saveState = MutableStateFlow<SaveUiState>(SaveUiState.Idle)
    val saveState: StateFlow<SaveUiState> = _saveState.asStateFlow()

    fun save(draft: ReceiptDraft, imagenLocalPath: String) {
        if (_saveState.value == SaveUiState.Saving) return
        _saveState.value = SaveUiState.Saving
        viewModelScope.launch {
            _saveState.value = when (val result = repository.save(draft, ownerEmail, imagenLocalPath)) {
                is SaveResult.Success -> SaveUiState.Saved
                SaveResult.Duplicate -> SaveUiState.Duplicate
                is SaveResult.Error -> SaveUiState.Error(result.message)
            }
        }
    }

    fun update(id: Long, draft: ReceiptDraft) {
        if (_saveState.value == SaveUiState.Saving) return
        _saveState.value = SaveUiState.Saving
        viewModelScope.launch {
            _saveState.value = when (val result = repository.update(id, draft)) {
                is SaveResult.Success -> SaveUiState.Saved
                SaveResult.Duplicate -> SaveUiState.Duplicate
                is SaveResult.Error -> SaveUiState.Error(result.message)
            }
        }
    }

    fun resetSaveState() {
        _saveState.value = SaveUiState.Idle
    }

    /** Borra la factura y luego llama a [onDeleted] (p. ej. para sincronizar la hoja). */
    fun delete(id: Long, onDeleted: () -> Unit = {}) {
        viewModelScope.launch {
            repository.delete(id)
            onDeleted()
        }
    }

    private var orphansCleaned = false

    /**
     * Borra las fotos de recibos que quedaron sin factura. Se hace una sola vez por ViewModel
     * (no en cada rotación de pantalla).
     */
    fun cleanOrphanImages(dir: File) {
        if (orphansCleaned) return
        orphansCleaned = true
        viewModelScope.launch { repository.deleteOrphanImages(dir) }
    }
}
