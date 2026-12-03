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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.miboveda.R
import com.example.miboveda.features.receipts.data.local.FacturaEntity
import com.example.miboveda.features.receipts.domain.model.Categoria
import com.example.miboveda.features.receipts.presentation.expenseByCategory
import com.example.miboveda.features.receipts.presentation.totalCents
import com.example.miboveda.features.receipts.presentation.totalIvaCents
import com.example.miboveda.ui.theme.cardTitle
import com.example.miboveda.ui.theme.smallText
import com.example.miboveda.ui.theme.white
import com.example.miboveda.utils.centsToPesos
import com.example.miboveda.utils.formatPesos

@Composable
fun ReportsScreen(
    facturas: List<FacturaEntity>,
    modifier: Modifier = Modifier,
) {
    val total = remember(facturas) { facturas.totalCents() }
    val iva = remember(facturas) { facturas.totalIvaCents() }
    val porCategoria = remember(facturas) { facturas.expenseByCategory() }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp),
    ) {
        Column(modifier = Modifier.padding(vertical = 16.dp)) {
            Text(
                text = stringResource(R.string.reports_title),
                style = MaterialTheme.typography.titleLarge,
                color = cardTitle,
            )
            Text(
                text = stringResource(R.string.reports_subtitle),
                style = MaterialTheme.typography.bodySmall,
                color = smallText,
            )
        }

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
                    text = stringResource(R.string.vault_vat, formatPesos(centsToPesos(iva))),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                )
            }
        }

        Spacer(Modifier.height(20.dp))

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
                        java.time.Year.now().toString(),
                    ),
                    style = MaterialTheme.typography.titleSmall,
                    color = cardTitle,
                    fontWeight = FontWeight.Bold,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = formatPesos(centsToPesos(iva)),
                    style = MaterialTheme.typography.titleLarge,
                    color = cardTitle,
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = stringResource(R.string.reports_vat_note, facturas.size.toString()),
                    style = MaterialTheme.typography.bodySmall,
                    color = smallText,
                )
            }
        }

        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun CategoryRow(categoria: Categoria, monto: Long, total: Long) {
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
            text = categoria.label,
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
