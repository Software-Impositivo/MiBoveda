package com.example.miboveda.features.profile.presentation.views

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import coil3.compose.AsyncImage
import com.example.miboveda.ui.components.ScreenHeader
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.miboveda.R
import com.example.miboveda.features.login.presentation.DriveStatus
import com.example.miboveda.ui.theme.bigScanButton
import com.example.miboveda.ui.theme.cardTitle
import com.example.miboveda.ui.theme.smallText
import com.example.miboveda.ui.theme.white

@Composable
fun ProfileScreen(
    fullName: String,
    email: String,
    photoUrl: String?,
    driveStatus: DriveStatus,
    onConnectDrive: () -> Unit,
    onDisconnectDrive: () -> Unit,
    onExportData: () -> Unit,
    onImportZip: () -> Unit,
    onRestoreFromDrive: () -> Unit,
    isRestoring: Boolean,
    onEditCategories: () -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp),
    ) {
        ScreenHeader(
            title = stringResource(R.string.profile_title),
            subtitle = stringResource(R.string.profile_subtitle),
        )

        // Banner con el nombre del usuario: fondo verde, letras blancas, alineado a la izquierda.
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(20.dp),
            color = bigScanButton,
        ) {
            Row(
                modifier = Modifier.padding(20.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // Foto de la cuenta de Google. Debajo va la inicial del nombre: se ve mientras
                // carga la foto o si no hay foto / no hay conexión.
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(CircleShape)
                        .background(white),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = fullName.take(1).uppercase(),
                        style = MaterialTheme.typography.headlineMedium,
                        color = bigScanButton,
                    )
                    if (photoUrl != null) {
                        AsyncImage(
                            model = photoUrl,
                            contentDescription = null,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                    }
                }
                Spacer(Modifier.size(16.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = fullName,
                        style = MaterialTheme.typography.headlineSmall,
                        color = white,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = email,
                        style = MaterialTheme.typography.bodyMedium,
                        color = white.copy(alpha = 0.85f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }

        Spacer(Modifier.height(32.dp))

        // Sección: Tu cuenta
        SectionTitle(stringResource(R.string.profile_account_section))

        Spacer(Modifier.height(12.dp))

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Text(
                    text = when (driveStatus) {
                        DriveStatus.CONNECTED -> stringResource(R.string.drive_status_connected)
                        DriveStatus.NOT_CONNECTED -> stringResource(R.string.drive_status_not_connected)
                        DriveStatus.UNKNOWN -> stringResource(R.string.drive_status_unknown)
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = cardTitle,
                )
                Spacer(Modifier.height(12.dp))
                if (driveStatus == DriveStatus.CONNECTED) {
                    OutlinedButton(
                        onClick = onDisconnectDrive,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = cardTitle),
                    ) {
                        Text(stringResource(R.string.drive_disconnect))
                    }
                } else {
                    Button(
                        onClick = onConnectDrive,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = bigScanButton,
                            contentColor = white,
                        ),
                    ) {
                        Text(stringResource(R.string.drive_connect))
                    }
                }
            }
        }

        Spacer(Modifier.height(24.dp))

        // Sección: Tu bóveda
        SectionTitle(stringResource(R.string.profile_vault_section))

        Spacer(Modifier.height(12.dp))

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
        ) {
            Column {
                VaultRow(
                    title = stringResource(R.string.profile_export_data),
                    subtitle = stringResource(R.string.profile_export_data_sub),
                    onClick = onExportData,
                )
                HorizontalDivider(color = Color(0x1A000000))
                VaultRow(
                    title = stringResource(R.string.profile_import_zip),
                    subtitle = stringResource(R.string.profile_import_zip_sub),
                    onClick = onImportZip,
                )
                HorizontalDivider(color = Color(0x1A000000))
                VaultRow(
                    title = stringResource(R.string.profile_restore_drive),
                    subtitle = stringResource(
                        if (isRestoring) R.string.profile_restore_drive_running else R.string.profile_restore_drive_sub,
                    ),
                    onClick = onRestoreFromDrive,
                    enabled = !isRestoring,
                )
                HorizontalDivider(color = Color(0x1A000000))
                VaultRow(
                    title = stringResource(R.string.profile_edit_categories),
                    subtitle = stringResource(R.string.profile_edit_categories_sub),
                    onClick = onEditCategories,
                )
            }
        }

        Spacer(Modifier.height(32.dp))

        OutlinedButton(
            onClick = onSignOut,
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.outlinedButtonColors(contentColor = cardTitle),
        ) {
            Text(stringResource(R.string.authenticated_sign_out))
        }

        Spacer(Modifier.height(32.dp))
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleMedium,
        color = cardTitle,
        fontWeight = FontWeight.Bold,
    )
}

@Composable
private fun VaultRow(
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    enabled: Boolean = true,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled, onClick = onClick)
            .padding(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = cardTitle,
                fontWeight = FontWeight.Medium,
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = smallText,
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = smallText,
        )
    }
}
