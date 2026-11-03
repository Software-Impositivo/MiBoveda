package com.example.miboveda.features.ocr

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil3.compose.AsyncImage
import com.example.miboveda.R
import com.example.miboveda.features.receipts.domain.model.Categoria
import com.example.miboveda.features.receipts.domain.model.ReceiptDraft
import com.example.miboveda.ui.theme.bigScanButton
import com.example.miboveda.ui.theme.cardTitle
import com.example.miboveda.ui.theme.smallText
import com.example.miboveda.ui.theme.white
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReceiptReviewScreen(
    imagePath: String,
    onBack: () -> Unit,
    onSave: (ReceiptDraft) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ReceiptReviewViewModel = viewModel(),
) {
    val context = LocalContext.current
    val state by viewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(imagePath) {
        viewModel.recognize(context.applicationContext, imagePath)
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        // Barra superior
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Volver",
                    tint = cardTitle,
                )
            }
            Text(
                text = stringResource(R.string.review_title),
                style = MaterialTheme.typography.titleLarge,
                color = cardTitle,
                modifier = Modifier.weight(1f),
            )
        }

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Imagen
            AsyncImage(
                model = File(imagePath),
                contentDescription = "Foto del recibo",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 220.dp)
                    .clip(RoundedCornerShape(16.dp)),
            )

            when (val ocr = state.ocr) {
                is OcrState.Loading -> Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    CircularProgressIndicator(modifier = Modifier.height(24.dp))
                    Text("Procesando OCR…", color = smallText)
                }

                is OcrState.Error -> Text(ocr.message, color = MaterialTheme.colorScheme.error)

                is OcrState.Ready -> {
                    OcrDoneBanner()
                    ReceiptFieldsEditor(
                        draft = state.draft,
                        onDraftChange = viewModel::setDraft,
                    )
                    SaveButton(
                        enabled = viewModel.isDraftValid(state.draft),
                        onSave = { onSave(state.draft) },
                    )
                    TextButton(
                        onClick = onBack,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = stringResource(R.string.review_rescan),
                            color = bigScanButton,
                        )
                    }
                }
            }

            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun OcrDoneBanner() {
    Surface(
        color = MaterialTheme.colorScheme.secondaryContainer,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Column {
                Text(
                    text = stringResource(R.string.review_ocr_done),
                    style = MaterialTheme.typography.titleMedium,
                    color = cardTitle,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = stringResource(R.string.review_ocr_done_desc),
                    style = MaterialTheme.typography.bodySmall,
                    color = smallText,
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ReceiptFieldsEditor(
    draft: ReceiptDraft,
    onDraftChange: (ReceiptDraft) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Field(
            label = stringResource(R.string.review_label_establecimiento),
            value = draft.establecimiento,
            onChange = { onDraftChange(draft.copy(establecimiento = it)) },
        )
        Field(
            label = stringResource(R.string.review_label_nit),
            value = draft.nit,
            onChange = { onDraftChange(draft.copy(nit = it)) },
        )
        Field(
            label = stringResource(R.string.review_label_fecha),
            value = draft.fecha,
            onChange = { onDraftChange(draft.copy(fecha = it)) },
        )
        Field(
            label = stringResource(R.string.review_label_numero),
            value = draft.numeroFactura,
            onChange = { onDraftChange(draft.copy(numeroFactura = it)) },
        )
        Field(
            label = stringResource(R.string.review_label_subtotal),
            value = draft.subtotal,
            onChange = { onDraftChange(draft.copy(subtotal = it)) },
        )
        Field(
            label = stringResource(R.string.review_label_iva),
            value = draft.iva,
            onChange = { onDraftChange(draft.copy(iva = it)) },
        )
        Field(
            label = stringResource(R.string.review_label_total),
            value = draft.total,
            onChange = { onDraftChange(draft.copy(total = it)) },
        )
        CategorySelector(
            selected = draft.categoria,
            onSelect = { onDraftChange(draft.copy(categoria = it)) },
        )
    }
}

@Composable
private fun Field(
    label: String,
    value: String,
    onChange: (String) -> Unit,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        modifier = Modifier.fillMaxWidth(),
        singleLine = true,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CategorySelector(
    selected: Categoria,
    onSelect: (Categoria) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(
        expanded = expanded,
        onExpandedChange = { expanded = it },
    ) {
        OutlinedTextField(
            value = selected.label,
            onValueChange = {},
            readOnly = true,
            label = { Text(stringResource(R.string.review_label_categoria)) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            modifier = Modifier
                .fillMaxWidth()
                .menuAnchor(),
        )
        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
        ) {
            Categoria.entries.forEach { categoria ->
                DropdownMenuItem(
                    text = { Text(categoria.label) },
                    onClick = {
                        onSelect(categoria)
                        expanded = false
                    },
                )
            }
        }
    }
}

@Composable
private fun SaveButton(
    enabled: Boolean,
    onSave: () -> Unit,
) {
    Button(
        onClick = onSave,
        enabled = enabled,
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp),
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = bigScanButton,
            contentColor = white,
        ),
    ) {
        Text(
            text = stringResource(R.string.review_save),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Medium,
        )
    }
}
