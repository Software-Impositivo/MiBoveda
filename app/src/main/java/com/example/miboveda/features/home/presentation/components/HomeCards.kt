package com.example.miboveda.features.home.presentation.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.miboveda.R
import com.example.miboveda.features.home.presentation.states.HomeUiState
import com.example.miboveda.features.home.presentation.states.MonthBar
import com.example.miboveda.ui.theme.bigScanButton
import com.example.miboveda.ui.theme.cardTitle
import com.example.miboveda.ui.theme.smallText
import com.example.miboveda.ui.theme.white

private val CardShape = RoundedCornerShape(24.dp)
private val VaultShape = RoundedCornerShape(20.dp)

// ───────────────────────── Digitaliza un recibo ─────────────────────────

@Composable
internal fun ScanReceiptCard(
    modifier: Modifier = Modifier,
    onScanClick: () -> Unit = {},
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = CardShape,
        color = MaterialTheme.colorScheme.secondaryContainer,
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .background(MaterialTheme.colorScheme.onSurface, RoundedCornerShape(12.dp)),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_file_search),
                        contentDescription = null,
                        modifier = Modifier.size(24.dp),
                        tint = bigScanButton,
                    )
                }
                Column {
                    Text(
                        text = stringResource(R.string.scan_title),
                        style = MaterialTheme.typography.displayLarge,
                        color = cardTitle,
                    )
                    Text(
                        text = stringResource(R.string.scan_subtitle),
                        style = MaterialTheme.typography.bodySmall,
                        color = smallText,
                    )
                }
            }
            Button(
                onClick = onScanClick,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(56.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = bigScanButton,
                    contentColor = MaterialTheme.colorScheme.onSurface,
                ),
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_camera),
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                )
                Spacer(Modifier.width(ButtonDefaults.IconSpacing))
                Text(
                    text = stringResource(R.string.scan_action),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Medium,
                )
            }
        }
    }
}

// ───────────────────────────── Mi bóveda ─────────────────────────────

@Composable
internal fun VaultCard(
    state: HomeUiState,
    modifier: Modifier = Modifier,
    onNotificationsClick: () -> Unit = {},
) {
    val colors = MaterialTheme.colorScheme
    val shadowColor = colors.primaryContainer.copy(alpha = 0.45f)

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .shadow(
                elevation = 12.dp,
                shape = VaultShape,
                ambientColor = shadowColor,
                spotColor = shadowColor,
            ),
        shape = VaultShape,
        color = colors.primaryContainer,
        contentColor = colors.onPrimaryContainer,
    ) {
        Column(modifier = Modifier.padding(start = 12.dp, end = 12.dp, top = 12.dp, bottom = 16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.Top,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.vault_label),
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.tertiary,
                    )
                    Text(
                        text = stringResource(R.string.vault_greeting, state.userName),
                        style = MaterialTheme.typography.headlineSmall,
                    )
                }
                FilledIconButton(
                    onClick = onNotificationsClick,
                    modifier = Modifier.size(40.dp),
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = colors.surface,
                        contentColor = colors.primaryContainer,
                    ),
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_bell),
                        contentDescription = stringResource(R.string.cd_notifications),
                        modifier = Modifier.size(20.dp),
                    )
                }
            }

            Spacer(Modifier.height(20.dp))

            Text(
                text = stringResource(R.string.vault_spent_title, state.year),
                style = MaterialTheme.typography.titleSmall,
            )

            Text(
                text = state.totalSpent,
                style = MaterialTheme.typography.displaySmall,
            )

            Spacer(Modifier.height(4.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                val secondary = colors.onPrimaryContainer.copy(alpha = 0.8f)
                Text(
                    text = stringResource(R.string.vault_receipts_saved, state.receiptCount),
                    style = MaterialTheme.typography.bodySmall,
                    color = secondary,
                )
                Text(
                    text = stringResource(R.string.vault_vat, state.vat),
                    style = MaterialTheme.typography.bodySmall,
                    color = secondary,
                )
            }
        }
    }
}

// ───────────────────── Gastos mensuales ─────────────────────

private val ChartHeight = 125.dp
private val BarWidth = 16.dp
private val BarCorner = 4.dp

@Composable
internal fun MonthlyChartCard(
    months: List<MonthBar>,
    modifier: Modifier = Modifier,
) {
    val colors = MaterialTheme.colorScheme

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = CardShape,
        color = colors.surfaceContainer,
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Text(
                text = stringResource(R.string.chart_title),
                style = MaterialTheme.typography.titleSmall,
                color = cardTitle,
            )

            Spacer(Modifier.height(12.dp))

            val chartDescription = stringResource(R.string.cd_chart)
            MonthlyBars(
                months = months,
                barColor = colors.primaryContainer,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(ChartHeight)
                    .semantics { contentDescription = chartDescription },
            )

            Spacer(Modifier.height(8.dp))

            Row(modifier = Modifier.fillMaxWidth()) {
                months.forEach { month ->
                    Text(
                        text = month.label,
                        modifier = Modifier.weight(1f),
                        textAlign = TextAlign.Center,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

/** Un único nodo de dibujo: sin un composable por barra. */
@Composable
private fun MonthlyBars(
    months: List<MonthBar>,
    barColor: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier,
) {
    Canvas(modifier = modifier) {
        val groupWidth = size.width / months.size
        val barWidth = BarWidth.toPx()

        months.forEachIndexed { index, month ->
            val startX = index * groupWidth + (groupWidth - barWidth) / 2f
            drawBar(startX, barWidth, month.expense * size.height, barColor)
        }
    }
}

private fun DrawScope.drawBar(x: Float, width: Float, height: Float, color: androidx.compose.ui.graphics.Color) {
    val radius = CornerRadius(BarCorner.toPx())
    val path = Path().apply {
        addRoundRect(
            RoundRect(
                left = x,
                top = size.height - height,
                right = x + width,
                bottom = size.height,
                topLeftCornerRadius = radius,
                topRightCornerRadius = radius,
            ),
        )
    }
    drawPath(path, color)
}

// ──────────────────────────── Recibos recientes ────────────────────────────

@Composable
internal fun RecentReceiptsHeader(
    modifier: Modifier = Modifier,
    onSeeAllClick: () -> Unit = {},
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = stringResource(R.string.recent_title),
            style = MaterialTheme.typography.titleMedium,
            color = cardTitle,
        )
        TextButton(
            onClick = onSeeAllClick,
            contentPadding = PaddingValues(0.dp),
        ) {
            Text(
                text = stringResource(R.string.see_all),
                style = MaterialTheme.typography.labelMedium,
                color = bigScanButton,
            )
        }
    }
}
