package com.example.miboveda.features.profile.presentation.views

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.miboveda.features.login.presentation.DriveStatus
import com.example.miboveda.ui.theme.bigScanButton
import com.example.miboveda.ui.theme.cardTitle
import com.example.miboveda.ui.theme.white

/** Perfil del usuario. La versión completa (Fase 8) amplía los ajustes. */
@Composable
fun ProfileScreen(
    userName: String,
    email: String,
    driveStatus: DriveStatus,
    onConnectDrive: () -> Unit,
    onDisconnectDrive: () -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text(
            text = userName,
            style = MaterialTheme.typography.titleLarge,
            color = cardTitle,
        )
        Text(
            text = email,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Spacer(Modifier.height(24.dp))

        Text(
            text = when (driveStatus) {
                DriveStatus.CONNECTED -> "Google Drive: conectado"
                DriveStatus.NOT_CONNECTED -> "Google Drive: no conectado"
                DriveStatus.UNKNOWN -> "Google Drive: sin verificar"
            },
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Spacer(Modifier.height(12.dp))

        if (driveStatus == DriveStatus.CONNECTED) {
            OutlinedButton(
                onClick = onDisconnectDrive,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Desconectar Google Drive")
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
                Text("Conectar Google Drive")
            }
        }

        Spacer(Modifier.height(16.dp))

        OutlinedButton(
            onClick = onSignOut,
            modifier = Modifier.fillMaxWidth(),
            colors = ButtonDefaults.outlinedButtonColors(
                contentColor = cardTitle,
            ),
        ) {
            Text("Cerrar sesión")
        }
    }
}
