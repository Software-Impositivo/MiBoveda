package com.example.miboveda.features.home.presentation.views

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.miboveda.R
import com.example.miboveda.features.home.presentation.components.MonthlyChartCard
import com.example.miboveda.features.home.presentation.components.RecentReceiptsHeader
import com.example.miboveda.features.home.presentation.components.ScanReceiptCard
import com.example.miboveda.features.home.presentation.components.VaultCard
import com.example.miboveda.features.home.presentation.states.HomeUiState
import com.example.miboveda.features.home.presentation.states.SampleHomeState
import com.example.miboveda.features.receipts.data.local.FacturaEntity
import com.example.miboveda.features.receipts.presentation.components.FacturaRow
import com.example.miboveda.ui.theme.MiBovedaTheme
import com.example.miboveda.ui.theme.smallText

private val ScreenHorizontalPadding = 24.dp
private val SectionSpacing = 24.dp

/**
 * Pantalla de inicio. No usa un Scaffold propio: MainScreen ya aplica los márgenes de la
 * barra de estado y de la barra inferior (un segundo Scaffold los duplicaba).
 */
@Composable
fun HomeScreen(
    state: HomeUiState,
    recentReceipts: List<FacturaEntity>,
    modifier: Modifier = Modifier,
    onScanClick: () -> Unit = {},
    onSeeAllClick: () -> Unit = {},
    onReceiptClick: (FacturaEntity) -> Unit = {},
) {
    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(
            start = ScreenHorizontalPadding,
            end = ScreenHorizontalPadding,
            top = 16.dp,
            bottom = 24.dp,
        ),
        verticalArrangement = Arrangement.spacedBy(SectionSpacing),
    ) {
        item(key = "scan", contentType = "card") {
            ScanReceiptCard(onScanClick = onScanClick)
        }
        item(key = "vault", contentType = "card") {
            VaultCard(state = state)
        }
        item(key = "chart", contentType = "card") {
            MonthlyChartCard(months = state.months)
        }
        item(key = "recent", contentType = "recent") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                RecentReceiptsHeader(
                    showSeeAll = recentReceipts.isNotEmpty(),
                    onSeeAllClick = onSeeAllClick,
                )
                if (recentReceipts.isEmpty()) {
                    Text(
                        text = stringResource(R.string.recent_empty),
                        style = MaterialTheme.typography.bodyMedium,
                        color = smallText,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 16.dp),
                    )
                } else {
                    recentReceipts.forEach { factura ->
                        FacturaRow(factura = factura, onClick = onReceiptClick)
                    }
                }
            }
        }
    }
}

@Preview(showBackground = true, device = "spec:width=390dp,height=844dp")
@Composable
private fun HomeScreenPreview() {
    MiBovedaTheme { HomeScreen(state = SampleHomeState, recentReceipts = emptyList()) }
}
