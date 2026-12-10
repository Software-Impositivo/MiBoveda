package com.example.miboveda.features.receipts.presentation.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.miboveda.R
import com.example.miboveda.features.receipts.data.local.FacturaEntity
import com.example.miboveda.features.receipts.domain.model.SyncStatus
import com.example.miboveda.features.receipts.presentation.CategoriaStore
import com.example.miboveda.ui.theme.bigScanButton
import com.example.miboveda.ui.theme.cardTitle
import com.example.miboveda.ui.theme.smallText
import com.example.miboveda.utils.centsToPesos
import com.example.miboveda.utils.formatPesos
import com.example.miboveda.utils.millisToDisplay

/**
 * Fila de una factura: inicial de la categoría, comercio, fecha y categoría, total y un
 * ícono con el estado de la copia en Google Drive. Toda la fila es tocable.
 */
@Composable
fun FacturaRow(
    factura: FacturaEntity,
    onClick: (FacturaEntity) -> Unit,
    modifier: Modifier = Modifier,
) {
    val categoriaLabel = CategoriaStore.labelFor(factura.categoria)
    Surface(
        onClick = { onClick(factura) },
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .background(MaterialTheme.colorScheme.secondaryContainer, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = categoriaLabel.take(1).uppercase(),
                    style = MaterialTheme.typography.titleMedium,
                    color = bigScanButton,
                )
            }
            Spacer(Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = factura.establecimiento,
                    style = MaterialTheme.typography.titleMedium,
                    color = cardTitle,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = "${millisToDisplay(factura.fecha)} · $categoriaLabel",
                    style = MaterialTheme.typography.bodySmall,
                    color = smallText,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(8.dp))
            Column(
                horizontalAlignment = Alignment.End,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = formatPesos(centsToPesos(factura.totalCents)),
                    style = MaterialTheme.typography.titleMedium,
                    color = cardTitle,
                    maxLines = 1,
                )
                SyncStatusIcon(factura.estadoSincronizacion)
            }
        }
    }
}

private data class SyncBadge(val icon: ImageVector, val tint: Color, val description: Int)

@Composable
private fun SyncStatusIcon(status: String) {
    val badge = when (status) {
        SyncStatus.SINCRONIZADA.name ->
            SyncBadge(Icons.Outlined.CloudDone, bigScanButton, R.string.sync_status_synced)
        SyncStatus.ERROR.name ->
            SyncBadge(Icons.Outlined.CloudOff, MaterialTheme.colorScheme.error, R.string.sync_status_error)
        else ->
            SyncBadge(Icons.Outlined.CloudUpload, smallText, R.string.sync_status_pending)
    }
    Icon(
        imageVector = badge.icon,
        contentDescription = stringResource(badge.description),
        tint = badge.tint,
        modifier = Modifier.size(16.dp),
    )
}
