package com.example.miboveda.features.ocr

import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.snapping.SnapPosition
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import java.io.File
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import coil3.compose.AsyncImage
import com.example.miboveda.components.TextFieldNormal
import com.example.miboveda.features.login.presentation.components.Input
import com.example.miboveda.ui.theme.bigScanButton
import org.intellij.lang.annotations.JdkConstants

@Composable
fun ReceiptPreviewScreen(
    imagePath: String,
    onBack: () -> Unit,
    modifier: Modifier = Modifier,
    viewModel: ReceiptViewModel = viewModel(),
) {
    val context = LocalContext.current
    val file = remember(imagePath) { File(imagePath) }
    val state by viewModel.ocrState.collectAsStateWithLifecycle()

    LaunchedEffect(file) {
        viewModel.recognize(context.applicationContext, file)
    }

    Column(
        modifier = modifier
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
            .fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        AsyncImage(
            model = file,
            contentDescription = "Foto del recibo",
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 400.dp)
                .clip(RoundedCornerShape(16.dp)),
        )

        Spacer(Modifier.height(16.dp))

        when (val s = state) {
            is OcrState.Loading -> CircularProgressIndicator()
            is OcrState.Error -> Text(s.message, color = MaterialTheme.colorScheme.error)
            is OcrState.Success -> {
                Text(
                    text = "Texto detectado",
                    style = MaterialTheme.typography.displayLarge,
                )
                Spacer(Modifier.height(8.dp))
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    TextFieldNormal(s.nit, "Nit")
                    Spacer(Modifier.height(10.dp))
                    TextFieldNormal(s.fecha, "Fecha")
                    Spacer(Modifier.height(10.dp))
                    TextFieldNormal(s.n_factura, "Número de factura")
                    Spacer(Modifier.height(10.dp))
                    TextFieldNormal(s.subtotal.toString() as String?, "Subtotal")
                    Spacer(Modifier.height(10.dp))
                    TextFieldNormal(s.iva.toString() as String?, "IVA")
                    Spacer(Modifier.height(10.dp))
                    TextFieldNormal(s.total.toString() as String?, "Total")
                }
                // SelectionContainer {
                //     Text(
                //         text = s.text.ifBlank { "No se detectó texto" },
                //         style = MaterialTheme.typography.bodyMedium,
                //     )
            }
        }
    }

        Spacer(Modifier.height(24.dp))

        Button(
            onClick = onBack,
            colors = ButtonDefaults.buttonColors(
                containerColor = bigScanButton,
                contentColor = MaterialTheme.colorScheme.onSurface,
            ),
            modifier = Modifier.padding(horizontal = 16.dp)
        ) {
            Text(
                "Volver a escanear",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Medium,
            )
        }
}