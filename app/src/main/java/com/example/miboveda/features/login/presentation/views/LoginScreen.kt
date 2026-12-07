package com.example.miboveda.features.login.presentation.views

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.miboveda.R
import com.example.miboveda.ui.theme.MiBovedaTheme
import com.example.miboveda.ui.theme.borderField
import com.example.miboveda.ui.theme.cardTitle
import com.example.miboveda.ui.theme.smallText
import com.example.miboveda.ui.theme.white

/**
 * Inicio de sesión. La única forma de entrar es con la cuenta de Google: no hay
 * correo/contraseña propios, así que la pantalla no los muestra.
 */
@Composable
fun LoginScreen(
    isLoading: Boolean = false,
    onGoogleSignInClick: () -> Unit = {},
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .safeDrawingPadding()
            .padding(horizontal = 32.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(Modifier.weight(1f))

        Image(
            painter = painterResource(R.drawable.ic_launcher_full),
            contentDescription = null,
            modifier = Modifier
                .size(96.dp)
                .clip(RoundedCornerShape(24.dp)),
        )
        Spacer(Modifier.height(24.dp))
        Text(
            text = "Accede a tu Bóveda",
            style = MaterialTheme.typography.titleLarge,
            color = cardTitle,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = "Digitaliza tus recibos y ten tus gastos organizados en un solo lugar.",
            style = MaterialTheme.typography.bodyMedium,
            color = smallText,
            textAlign = TextAlign.Center,
        )

        Spacer(Modifier.height(40.dp))

        OutlinedButton(
            onClick = onGoogleSignInClick,
            enabled = !isLoading,
            modifier = Modifier
                .fillMaxWidth()
                .height(56.dp),
            shape = RoundedCornerShape(16.dp),
            border = BorderStroke(1.dp, borderField),
            colors = ButtonDefaults.outlinedButtonColors(
                containerColor = white,
                contentColor = cardTitle,
                disabledContainerColor = white,
            ),
        ) {
            if (isLoading) {
                CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
            } else {
                Image(
                    painter = painterResource(R.drawable.ic_google_logo),
                    contentDescription = null,
                    modifier = Modifier.size(22.dp),
                )
            }
            Spacer(Modifier.width(12.dp))
            Text(
                text = if (isLoading) "Conectando…" else "Continuar con Google",
                style = MaterialTheme.typography.titleMedium,
            )
        }

        Spacer(Modifier.weight(1f))

        Text(
            text = "Solo usamos tu nombre y correo de Google. Tus recibos se guardan en tu " +
                "teléfono y, si lo activas, en tu propio Google Drive.",
            style = MaterialTheme.typography.bodySmall,
            color = smallText,
            textAlign = TextAlign.Center,
        )
    }
}

@Preview(showBackground = true, device = "spec:width=390dp,height=844dp")
@Composable
private fun LoginScreenPreview() {
    MiBovedaTheme { LoginScreen() }
}
