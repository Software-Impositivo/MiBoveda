package com.example.miboveda.features.ocr

import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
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
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil3.compose.AsyncImage
import com.example.miboveda.R
import com.example.miboveda.features.ocr.parser.DeductionResult
import com.example.miboveda.features.receipts.presentation.CategoriaStore
import com.example.miboveda.features.receipts.domain.model.DeductionStatus
import com.example.miboveda.features.receipts.domain.model.DocumentType
import com.example.miboveda.features.receipts.domain.model.InvoiceField
import com.example.miboveda.features.receipts.domain.model.PaymentForm
import com.example.miboveda.features.receipts.domain.model.PaymentMethod
import com.example.miboveda.features.receipts.domain.model.ReceiptDraft
import com.example.miboveda.ui.theme.bigScanButton
import com.example.miboveda.ui.theme.cardTitle
import com.example.miboveda.ui.theme.miBovedaFieldColors
import com.example.miboveda.ui.theme.smallText
import com.example.miboveda.ui.theme.white
import java.io.File
import java.time.Instant
import java.time.ZoneOffset
import androidx.compose.material3.ExposedDropdownMenuAnchorType

@Composable
fun ReceiptReviewScreen(
    imagePath: String,
    onBack: () -> Unit,
    onSave: (ReceiptDraft) -> Unit,
    modifier: Modifier = Modifier,
    editDraft: ReceiptDraft? = null,
    /** Solo en modo edición: borra la factura. Si es null se muestra "Volver a escanear". */
    onDelete: (() -> Unit)? = null,
    viewModel: ReceiptReviewViewModel = viewModel(),
) {
    val context = LocalContext.current
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var showDeleteDialog by remember { mutableStateOf(false) }

    if (showDeleteDialog && onDelete != null) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text(stringResource(R.string.review_delete_title)) },
            text = { Text(stringResource(R.string.review_delete_message)) },
            confirmButton = {
                TextButton(onClick = {
                    showDeleteDialog = false
                    onDelete()
                }) {
                    Text(stringResource(R.string.review_delete_confirm), color = MaterialTheme.colorScheme.error)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteDialog = false }) {
                    Text(stringResource(R.string.review_delete_cancel))
                }
            },
        )
    }

    LaunchedEffect(imagePath, editDraft) {
        if (editDraft != null) {
            viewModel.loadExisting(editDraft)
        } else {
            viewModel.recognize(context.applicationContext, imagePath)
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            IconButton(onClick = onBack) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = stringResource(R.string.review_back),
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
            AsyncImage(
                model = File(imagePath),
                contentDescription = stringResource(R.string.review_photo),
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
                    CircularProgressIndicator(modifier = Modifier.size(24.dp))
                    Text(stringResource(R.string.review_processing), color = smallText)
                }

                is OcrState.Error -> Text(ocr.message, color = MaterialTheme.colorScheme.error)

                is OcrState.Ready -> {
                    OcrDoneBanner(qrRead = state.qrRead, warnings = state.draft.advertencias)
                    ReceiptFieldsEditor(draft = state.draft, onDraftChange = viewModel::setDraft)
                    DeductionCard(state.deduction)
                    SaveButton(
                        enabled = viewModel.isDraftValid(state.draft),
                        onSave = { onSave(state.draft) },
                    )
                    if (onDelete != null) {
                        TextButton(onClick = { showDeleteDialog = true }, modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = stringResource(R.string.review_delete),
                                color = MaterialTheme.colorScheme.error,
                            )
                        }
                    } else {
                        TextButton(onClick = onBack, modifier = Modifier.fillMaxWidth()) {
                            Text(text = stringResource(R.string.review_rescan), color = bigScanButton)
                        }
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun OcrDoneBanner(qrRead: Boolean, warnings: List<String>) {
    Surface(
        color = MaterialTheme.colorScheme.secondaryContainer,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = stringResource(R.string.review_ocr_done),
                style = MaterialTheme.typography.titleMedium,
                color = cardTitle,
                fontWeight = FontWeight.Bold,
            )
            Text(
                text = stringResource(if (qrRead) R.string.review_qr_ok else R.string.review_qr_missing),
                style = MaterialTheme.typography.bodySmall,
                color = smallText,
            )
            warnings.forEach { warning ->
                Text(
                    text = "• $warning",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }
    }
}

@Composable
private fun ReceiptFieldsEditor(
    draft: ReceiptDraft,
    onDraftChange: (ReceiptDraft) -> Unit,
) {
    val review = draft.camposRevisar
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SectionTitle(R.string.review_section_document)
        OptionSelector(
            label = stringResource(R.string.review_label_tipo),
            selected = draft.tipoDocumento,
            options = DocumentType.entries,
            optionLabel = { it.label },
            needsReview = InvoiceField.TIPO in review,
            onSelect = { onDraftChange(draft.copy(tipoDocumento = it)) },
        )
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Field(
                label = stringResource(R.string.review_label_prefijo),
                value = draft.prefijo,
                onChange = { onDraftChange(draft.copy(prefijo = it.uppercase())) },
                modifier = Modifier.width(110.dp),
            )
            Field(
                label = stringResource(R.string.review_label_numero),
                value = draft.numeroFactura,
                needsReview = InvoiceField.NUMERO in review,
                onChange = { onDraftChange(draft.copy(numeroFactura = it)) },
                modifier = Modifier.weight(1f),
            )
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            DateField(
                label = stringResource(R.string.review_label_fecha),
                value = draft.fecha,
                needsReview = InvoiceField.FECHA in review,
                onChange = { onDraftChange(draft.copy(fecha = it)) },
                modifier = Modifier.weight(1f),
            )
            Field(
                label = stringResource(R.string.review_label_hora),
                value = draft.hora,
                onChange = { onDraftChange(draft.copy(hora = it)) },
                modifier = Modifier.width(120.dp),
            )
        }

        SectionTitle(R.string.review_section_seller)
        Field(
            label = stringResource(R.string.review_label_establecimiento),
            value = draft.establecimiento,
            needsReview = InvoiceField.EMISOR in review,
            onChange = { onDraftChange(draft.copy(establecimiento = it)) },
        )
        Field(
            label = stringResource(R.string.review_label_nit),
            value = draft.nit,
            needsReview = InvoiceField.NIT in review,
            keyboardType = KeyboardType.Number,
            onChange = { onDraftChange(draft.copy(nit = it)) },
        )
        if (draft.calidadTributaria.isNotBlank()) {
            ReadOnlyInfo(stringResource(R.string.review_label_calidad), draft.calidadTributaria)
        }

        SectionTitle(R.string.review_section_buyer)
        Field(
            label = stringResource(R.string.review_label_comprador),
            value = draft.compradorNombre,
            needsReview = InvoiceField.COMPRADOR in review,
            onChange = { onDraftChange(draft.copy(compradorNombre = it)) },
        )
        Field(
            label = stringResource(R.string.review_label_doc_comprador),
            value = draft.compradorDocumento,
            needsReview = InvoiceField.DOC_COMPRADOR in review,
            keyboardType = KeyboardType.Number,
            onChange = { onDraftChange(draft.copy(compradorDocumento = it.filter(Char::isLetterOrDigit))) },
        )

        SectionTitle(R.string.review_section_payment)
        OptionSelector(
            label = stringResource(R.string.review_label_forma_pago),
            selected = draft.formaPago,
            options = PaymentForm.entries,
            optionLabel = { it.label },
            needsReview = InvoiceField.FORMA_PAGO in review,
            onSelect = { onDraftChange(draft.copy(formaPago = it)) },
        )
        if (draft.formaPago == PaymentForm.CREDITO) {
            Field(
                label = stringResource(R.string.review_label_plazo),
                value = draft.plazoDias,
                keyboardType = KeyboardType.Number,
                onChange = { onDraftChange(draft.copy(plazoDias = it.filter(Char::isDigit))) },
            )
        }
        OptionSelector(
            label = stringResource(R.string.review_label_medio_pago),
            selected = draft.medioPago,
            options = PaymentMethod.entries,
            optionLabel = { it.label },
            needsReview = InvoiceField.MEDIO_PAGO in review,
            onSelect = { onDraftChange(draft.copy(medioPago = it)) },
        )

        SectionTitle(R.string.review_section_values)
        AmountField(R.string.review_label_subtotal, draft.subtotal, InvoiceField.SUBTOTAL in review) {
            onDraftChange(draft.copy(subtotal = it))
        }
        AmountField(R.string.review_label_iva, draft.iva, InvoiceField.IVA in review) {
            onDraftChange(draft.copy(iva = it))
        }
        if (draft.inc.isNotBlank()) {
            AmountField(R.string.review_label_inc, draft.inc, false) { onDraftChange(draft.copy(inc = it)) }
        }
        if (draft.impuestoBolsas.isNotBlank()) {
            AmountField(R.string.review_label_bolsas, draft.impuestoBolsas, false) {
                onDraftChange(draft.copy(impuestoBolsas = it))
            }
        }
        if (draft.otrosImpuestos.isNotBlank()) {
            AmountField(R.string.review_label_otros, draft.otrosImpuestos, false) {
                onDraftChange(draft.copy(otrosImpuestos = it))
            }
        }
        AmountField(R.string.review_label_total, draft.total, InvoiceField.TOTAL in review) {
            onDraftChange(draft.copy(total = it))
        }
        CategorySelector(
            selected = draft.categoria,
            onSelect = { onDraftChange(draft.copy(categoria = it)) },
        )

        SectionTitle(R.string.review_section_validation)
        ReadOnlyInfo(
            label = stringResource(R.string.review_label_cufe),
            value = draft.cufe.ifBlank { stringResource(R.string.review_cufe_missing) },
            isWarning = InvoiceField.CUFE in review,
        )
        if (draft.items.isNotEmpty()) {
            ReadOnlyInfo(
                label = stringResource(R.string.review_label_items),
                value = draft.items.joinToString("\n") { "${it.quantity} × ${it.description}" },
            )
        }
    }
}

@Composable
private fun SectionTitle(@StringRes textRes: Int) {
    Text(
        text = stringResource(textRes),
        style = MaterialTheme.typography.titleSmall,
        color = cardTitle,
        fontWeight = FontWeight.SemiBold,
        modifier = Modifier.padding(top = 8.dp),
    )
}

@Composable
private fun Field(
    label: String,
    value: String,
    onChange: (String) -> Unit,
    modifier: Modifier = Modifier.fillMaxWidth(),
    needsReview: Boolean = false,
    keyboardType: KeyboardType = KeyboardType.Text,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        label = { Text(label) },
        isError = needsReview,
        supportingText = if (needsReview) {
            { Text(stringResource(R.string.review_check_field)) }
        } else {
            null
        },
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        modifier = modifier,
        singleLine = true,
        colors = miBovedaFieldColors(),
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DateField(
    label: String,
    value: String,
    onChange: (String) -> Unit,
    modifier: Modifier = Modifier.fillMaxWidth(),
    needsReview: Boolean = false,
) {
    var showPicker by remember { mutableStateOf(false) }
    val initialMillis = remember(value) { parseIsoToUtcMillis(value) }
    val datePickerState = rememberDatePickerState(
        initialSelectedDateMillis = initialMillis ?: System.currentTimeMillis(),
    )

    Box {
        OutlinedTextField(
            value = value,
            onValueChange = {},
            readOnly = true,
            label = { Text(label) },
            isError = needsReview,
            supportingText = if (needsReview) {
                { Text(stringResource(R.string.review_check_field)) }
            } else {
                null
            },
            trailingIcon = {
                Icon(
                    imageVector = Icons.Outlined.DateRange,
                    contentDescription = "Elegir fecha",
                    tint = smallText,
                )
            },
            modifier = modifier,
            singleLine = true,
            colors = miBovedaFieldColors(),
        )
        Box(
            modifier = Modifier
                .matchParentSize()
                .clickable { showPicker = true },
        )
    }

    if (showPicker) {
        DatePickerDialog(
            onDismissRequest = { showPicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            onChange(Instant.ofEpochMilli(millis).atZone(ZoneOffset.UTC).toLocalDate().toString())
                        }
                        showPicker = false
                    },
                ) { Text("Aceptar") }
            },
            dismissButton = {
                TextButton(onClick = { showPicker = false }) { Text("Cancelar") }
            },
        ) {
            DatePicker(state = datePickerState)
        }
    }
}

@Composable
private fun AmountField(@StringRes labelRes: Int, value: String, needsReview: Boolean, onChange: (String) -> Unit) {
    Field(
        label = stringResource(labelRes),
        value = value,
        needsReview = needsReview,
        keyboardType = KeyboardType.Decimal,
        onChange = { text -> onChange(text.filter { it.isDigit() || it == '.' || it == ',' }) },
    )
}

@Composable
private fun ReadOnlyInfo(label: String, value: String, isWarning: Boolean = false) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(text = label, style = MaterialTheme.typography.labelMedium, color = smallText)
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            color = if (isWarning) MaterialTheme.colorScheme.error else cardTitle,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun <T> OptionSelector(
    label: String,
    selected: T,
    options: List<T>,
    optionLabel: (T) -> String,
    onSelect: (T) -> Unit,
    needsReview: Boolean = false,
) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
        OutlinedTextField(
            value = optionLabel(selected),
            onValueChange = {},
            readOnly = true,
            isError = needsReview,
            supportingText = if (needsReview) {
                { Text(stringResource(R.string.review_check_field)) }
            } else {
                null
            },
            label = { Text(label) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            modifier = Modifier
                .fillMaxWidth()
                .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable),
            colors = miBovedaFieldColors(),
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEach { option ->
                DropdownMenuItem(
                    text = { Text(optionLabel(option)) },
                    onClick = {
                        onSelect(option)
                        expanded = false
                    },
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CategorySelector(
    selected: String,
    onSelect: (String) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
        OutlinedTextField(
            value = CategoriaStore.labelFor(selected),
            onValueChange = {},
            readOnly = true,
            label = { Text(stringResource(R.string.review_label_categoria)) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            modifier = Modifier
                .fillMaxWidth()
                .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable),
            colors = miBovedaFieldColors(),
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            CategoriaStore.todas().forEach { categoria ->
                DropdownMenuItem(
                    text = { Text(categoria.label) },
                    onClick = {
                        onSelect(categoria.id)
                        expanded = false
                    },
                )
            }
        }
    }
}

@Composable
private fun DeductionCard(deduction: DeductionResult) {
    val (container, title) = when (deduction.status) {
        DeductionStatus.CUMPLE -> Color(0xFFE6F4EA) to R.string.review_deduction_ok
        DeductionStatus.NO_CUMPLE -> MaterialTheme.colorScheme.errorContainer to R.string.review_deduction_no
        DeductionStatus.REVISAR -> MaterialTheme.colorScheme.surfaceVariant to R.string.review_deduction_check
    }
    Surface(color = container, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = stringResource(title),
                style = MaterialTheme.typography.titleSmall,
                color = cardTitle,
                fontWeight = FontWeight.SemiBold,
            )
            deduction.reasons.forEach { reason ->
                Text(text = "• $reason", style = MaterialTheme.typography.bodySmall, color = smallText)
            }
            Text(
                text = stringResource(R.string.review_deduction_disclaimer),
                style = MaterialTheme.typography.labelSmall,
                color = smallText,
            )
        }
    }
}

@Composable
private fun SaveButton(enabled: Boolean, onSave: () -> Unit) {
    Button(
        onClick = onSave,
        enabled = enabled,
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp),
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(containerColor = bigScanButton, contentColor = white),
    ) {
        Text(
            text = stringResource(R.string.review_save),
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Medium,
        )
    }
}

/** Convierte "2026-11-22" a epoch millis en UTC (para el DatePicker); null si no es fecha ISO. */
private fun parseIsoToUtcMillis(value: String): Long? =
    value.takeIf { it.isNotBlank() }?.let {
        runCatching {
            java.time.LocalDate.parse(it).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
        }.getOrNull()
    }
