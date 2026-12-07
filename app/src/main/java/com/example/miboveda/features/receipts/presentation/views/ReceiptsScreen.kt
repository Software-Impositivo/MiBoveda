package com.example.miboveda.features.receipts.presentation.views

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.miboveda.R
import com.example.miboveda.features.receipts.data.local.FacturaEntity
import com.example.miboveda.features.receipts.domain.model.CategoriaStore
import com.example.miboveda.ui.theme.bigScanButton
import com.example.miboveda.ui.theme.borderField
import com.example.miboveda.ui.theme.cardTitle
import com.example.miboveda.ui.theme.smallText
import com.example.miboveda.utils.centsToPesos
import com.example.miboveda.utils.formatPesos
import com.example.miboveda.utils.millisToDisplay
import java.time.Instant
import java.time.ZoneId
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReceiptsScreen(
    facturas: List<FacturaEntity>,
    onEdit: (FacturaEntity) -> Unit,
    modifier: Modifier = Modifier,
) {
    var query by remember { mutableStateOf("") }
    var categoriaFiltro by remember { mutableStateOf<String?>(null) }

    val filtradas = remember(facturas, query, categoriaFiltro) {
        val filtro = categoriaFiltro
        facturas.filter { f ->
            val coincideTexto = query.isBlank() ||
                f.establecimiento.contains(query, ignoreCase = true) ||
                formatPesos(centsToPesos(f.totalCents)).contains(query)
            val coincideCategoria = filtro == null || f.categoria == filtro
            coincideTexto && coincideCategoria
        }
    }

    val agrupadas = remember(filtradas) {
        filtradas.groupBy { f ->
            Instant.ofEpochMilli(f.fecha).atZone(ZoneId.systemDefault()).toLocalDate()
                .let { YearMonth.from(it) }
        }.toList().sortedByDescending { it.first }
    }

    Column(modifier = modifier.fillMaxSize()) {
        Column(modifier = Modifier.padding(horizontal = 24.dp, vertical = 16.dp)) {
            Text(
                text = stringResource(R.string.receipts_title),
                style = MaterialTheme.typography.titleLarge,
                color = cardTitle,
            )
            Text(
                text = stringResource(R.string.receipts_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = smallText,
            )
        }

        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp),
            placeholder = { Text(stringResource(R.string.receipts_search_hint)) },
            leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
            singleLine = true,
            shape = RoundedCornerShape(14.dp),
            colors = OutlinedTextFieldDefaults.colors(
                focusedContainerColor = Color.White,
                unfocusedContainerColor = Color.White,
                focusedBorderColor = borderField,
                unfocusedBorderColor = borderField,
                focusedTextColor = cardTitle,
                unfocusedTextColor = cardTitle,
                cursorColor = cardTitle,
            ),
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FilterChip(
                selected = categoriaFiltro == null,
                onClick = { categoriaFiltro = null },
                label = { Text(stringResource(R.string.receipts_filter_all)) },
            )
            CategoriaStore.todas().forEach { categoria ->
                val seleccionado = categoriaFiltro == categoria.id
                FilterChip(
                    selected = seleccionado,
                    onClick = {
                        categoriaFiltro = if (seleccionado) null else categoria.id
                    },
                    label = { Text(categoria.label) },
                )
            }
        }

        if (agrupadas.isEmpty()) {
            Box(Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                Text(
                    text = stringResource(R.string.receipts_empty),
                    color = smallText,
                )
            }
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(start = 24.dp, end = 24.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                agrupadas.forEach { (yearMonth, lista) ->
                    item(key = "header_$yearMonth") {
                        Text(
                            text = yearMonth.toMonthLabel(),
                            style = MaterialTheme.typography.titleMedium,
                            color = cardTitle,
                            modifier = Modifier.padding(top = 12.dp, bottom = 4.dp),
                        )
                    }
                    items(lista, key = { it.id }) { factura ->
                        FacturaRow(factura, onEdit = onEdit)
                    }
                }
            }
        }
    }
}

@Composable
private fun FacturaRow(
    factura: FacturaEntity,
    onEdit: (FacturaEntity) -> Unit,
) {
    val categoriaLabel = CategoriaStore.labelFor(factura.categoria)
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
    ) {
        Row(
            modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .background(MaterialTheme.colorScheme.secondaryContainer, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = CategoriaStore.labelFor(factura.categoria).take(1).uppercase(),
                    color = bigScanButton,
                    fontWeight = FontWeight.Bold,
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = factura.establecimiento,
                    style = MaterialTheme.typography.titleMedium,
                    color = cardTitle,
                    fontWeight = FontWeight.SemiBold,
                )
                Text(
                    text = "${millisToDisplay(factura.fecha)} · ${categoriaLabel}",
                    style = MaterialTheme.typography.bodySmall,
                    color = smallText,
                )
            }
            Text(
                text = formatPesos(centsToPesos(factura.totalCents)),
                style = MaterialTheme.typography.titleMedium,
                color = cardTitle,
                fontWeight = FontWeight.Bold,
            )
            IconButton(onClick = { onEdit(factura) }) {
                Icon(
                    imageVector = Icons.Outlined.Edit,
                    contentDescription = "Editar",
                    tint = bigScanButton,
                )
            }
        }
    }
}

private fun YearMonth.toMonthLabel(): String =
    format(DateTimeFormatter.ofPattern("MMMM yyyy", Locale("es")))
        .replaceFirstChar { it.uppercase() }
