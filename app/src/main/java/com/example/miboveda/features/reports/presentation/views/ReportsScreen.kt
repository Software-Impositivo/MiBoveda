package com.example.miboveda.features.reports.presentation.views

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.miboveda.R
import com.example.miboveda.features.receipts.data.local.FacturaEntity
import com.example.miboveda.features.receipts.presentation.expenseByCategory
import com.example.miboveda.features.receipts.presentation.expenseByMonth
import com.example.miboveda.features.receipts.presentation.expenseByWeekOfMonth
import com.example.miboveda.features.receipts.presentation.totalCents
import com.example.miboveda.features.receipts.presentation.totalIvaCents
import com.example.miboveda.ui.theme.bigScanButton
import com.example.miboveda.ui.theme.cardTitle
import com.example.miboveda.ui.theme.smallText
import com.example.miboveda.ui.theme.white
import com.example.miboveda.utils.centsToPesos
import com.example.miboveda.utils.formatPesos
import com.example.miboveda.ui.components.ScreenHeader
import java.time.Instant
import java.time.Year
import java.time.ZoneId
import java.time.format.TextStyle
import java.util.Locale
import androidx.compose.material3.ExposedDropdownMenuAnchorType

private val MES_LABELS = listOf(
    "Enero", "Febrero", "Marzo", "Abril", "Mayo", "Junio",
    "Julio", "Agosto", "Septiembre", "Octubre", "Noviembre", "Diciembre",
)

private val MES_SHORT = listOf(
    "Ene", "Feb", "Mar", "Abr", "May", "Jun",
    "Jul", "Ago", "Sep", "Oct", "Nov", "Dic",
)

@Composable
fun ReportsScreen(
    facturas: List<FacturaEntity>,
    modifier: Modifier = Modifier,
) {
    val year = remember { Year.now().value }
    // Mes seleccionado (1-12) o null = todo el año.
    var mesSeleccionado by remember { mutableStateOf<Int?>(null) }

    // "Todo el año" es el año actual: las facturas de otros años no entran en los totales.
    val delAnio = remember(facturas, year) {
        val zone = ZoneId.systemDefault()
        facturas.filter { Instant.ofEpochMilli(it.fecha).atZone(zone).year == year }
    }
    // Facturas del periodo elegido (el año o un mes).
    val delPeriodo = remember(delAnio, mesSeleccionado) {
        val mes = mesSeleccionado
        if (mes == null) {
            delAnio
        } else {
            val zone = ZoneId.systemDefault()
            delAnio.filter { Instant.ofEpochMilli(it.fecha).atZone(zone).monthValue == mes }
        }
    }
    val total = remember(delPeriodo) { delPeriodo.totalCents() }
    val ivaPeriodo = remember(delPeriodo) { delPeriodo.totalIvaCents() }
    val ivaAnio = remember(delAnio) { delAnio.totalIvaCents() }
    val porCategoria = remember(delPeriodo) { delPeriodo.expenseByCategory() }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp),
    ) {
        ScreenHeader(
            title = stringResource(R.string.reports_title),
            subtitle = stringResource(R.string.reports_subtitle),
        )

        MonthFilter(
            selectedMonth = mesSeleccionado,
            onSelect = { mesSeleccionado = it },
        )

        Spacer(Modifier.height(16.dp))

        // Tarjeta total gastado
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.primaryContainer,
            contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
        ) {
            Column(modifier = Modifier.padding(20.dp)) {
                Text(
                    text = stringResource(R.string.reports_total_spent),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = formatPesos(centsToPesos(total)),
                    style = MaterialTheme.typography.displaySmall,
                    color = white,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.vault_vat, formatPesos(centsToPesos(ivaPeriodo))),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                )
            }
        }

        Spacer(Modifier.height(24.dp))

        // Gráfica de barras
        Text(
            text = stringResource(
                if (mesSeleccionado == null) R.string.reports_chart_by_month
                else R.string.reports_chart_by_week,
            ),
            style = MaterialTheme.typography.titleMedium,
            color = cardTitle,
            fontWeight = FontWeight.Bold,
        )
        Spacer(Modifier.height(12.dp))

        if (mesSeleccionado == null) {
            BarChart(
                values = delAnio.expenseByMonth(year).let { porMes -> (1..12).map { m -> MES_SHORT[m - 1] to (porMes[m] ?: 0L) } },
            )
        } else {
            BarChart(
                values = delAnio.expenseByWeekOfMonth(year, mesSeleccionado!!).let { porSemana -> (1..5).map { w -> "S$w" to (porSemana[w] ?: 0L) } },
            )
        }

        Spacer(Modifier.height(24.dp))

        Text(
            text = stringResource(R.string.reports_by_category),
            style = MaterialTheme.typography.titleMedium,
            color = cardTitle,
            fontWeight = FontWeight.Bold,
        )

        Spacer(Modifier.height(12.dp))

        if (porCategoria.isEmpty()) {
            Text(
                text = stringResource(R.string.receipts_empty),
                style = MaterialTheme.typography.bodySmall,
                color = smallText,
            )
        } else {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    porCategoria.entries.sortedByDescending { it.value }.forEach { (categoria, monto) ->
                        CategoryRow(categoria, monto, total)
                    }
                }
            }
        }

        Spacer(Modifier.height(20.dp))

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = stringResource(
                        R.string.reports_vat,
                        year.toString(),
                    ),
                    style = MaterialTheme.typography.titleSmall,
                    color = cardTitle,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = formatPesos(centsToPesos(ivaAnio)),
                    style = MaterialTheme.typography.titleLarge,
                    color = cardTitle,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.reports_vat_note, delAnio.size.toString()),
                    style = MaterialTheme.typography.bodySmall,
                    color = smallText,
                )
            }
        }

        Spacer(Modifier.height(24.dp))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MonthFilter(
    selectedMonth: Int?,
    onSelect: (Int?) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    val label = when (selectedMonth) {
        null -> stringResource(R.string.reports_filter_all_year)
        else -> MES_LABELS[selectedMonth - 1]
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        ExposedDropdownMenuBox(
            expanded = expanded,
            onExpandedChange = { expanded = it },
            modifier = Modifier.fillMaxWidth(),
        ) {
            OutlinedTextField(
                value = label,
                onValueChange = {},
                readOnly = true,
                label = { Text(stringResource(R.string.reports_filter_month)) },
                trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
                modifier = Modifier
                    .fillMaxWidth()
                    .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable),
                shape = RoundedCornerShape(16.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = Color.Transparent,
                    unfocusedContainerColor = Color.Transparent,
                    focusedBorderColor = Color.Transparent,
                    unfocusedBorderColor = Color.Transparent,
                    focusedTextColor = cardTitle,
                    unfocusedTextColor = cardTitle,
                    cursorColor = cardTitle,
                ),
            )
            ExposedDropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
            ) {
                DropdownMenuItem(
                    text = {
                        Text(
                            text = stringResource(R.string.reports_filter_all_year),
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth(),
                        )
                    },
                    onClick = {
                        onSelect(null)
                        expanded = false
                    },
                )
                MES_LABELS.forEachIndexed { index, mes ->
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = mes,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        },
                        onClick = {
                            onSelect(index + 1)
                            expanded = false
                        },
                    )
                }
            }
        }
    }
}

/** Gráfica de barras simple: una barra por par (etiqueta, monto en centavos). */
@Composable
private fun BarChart(
    values: List<Pair<String, Long>>,
    modifier: Modifier = Modifier,
) {
    val max = values.maxOfOrNull { it.second } ?: 0L
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            if (max <= 0L) {
                Text(
                    text = stringResource(R.string.reports_chart_empty),
                    style = MaterialTheme.typography.bodySmall,
                    color = smallText,
                    modifier = Modifier.padding(vertical = 24.dp),
                )
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(160.dp),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    values.forEach { (label, value) ->
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(
                                text = if (value > 0) shortAmount(value) else "",
                                style = MaterialTheme.typography.labelSmall,
                                color = smallText,
                                maxLines = 1,
                            )
                            Spacer(Modifier.height(4.dp))
                            Box(
                                modifier = Modifier
                                    .width(14.dp)
                                    .height(
                                        if (value > 0) (value.toFloat() / max.toFloat() * 100).dp
                                        else 2.dp,
                                    )
                                    .background(bigScanButton, RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp)),
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall,
                                color = smallText,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun shortAmount(cents: Long): String {
    val pesos = centsToPesos(cents)
    return when {
        pesos >= 1_000_000 -> "${pesos / 1_000_000}M"
        pesos >= 1_000 -> "${pesos / 1_000}k"
        else -> "$pesos"
    }
}

@Composable
private fun CategoryRow(categoria: String, monto: Long, total: Long) {
    val fraction = if (total > 0) monto.toFloat() / total.toFloat() else 0f
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            modifier = Modifier
                .size(10.dp)
                .background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
        )
        Spacer(Modifier.size(8.dp))
        Text(
            text = categoria,
            style = MaterialTheme.typography.bodyMedium,
            color = cardTitle,
            modifier = Modifier.weight(1f),
        )
        Text(
            text = formatPesos(centsToPesos(monto)),
            style = MaterialTheme.typography.bodyMedium,
            color = cardTitle,
            fontWeight = FontWeight.SemiBold,
        )
        Spacer(Modifier.size(8.dp))
        Text(
            text = "${(fraction * 100).toInt()}%",
            style = MaterialTheme.typography.bodySmall,
            color = smallText,
        )
    }
}
