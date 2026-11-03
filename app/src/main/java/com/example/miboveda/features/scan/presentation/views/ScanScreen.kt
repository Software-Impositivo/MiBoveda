package com.example.miboveda.features.scan.presentation.views

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier

/**
 * Pantalla "Escanear recibo".
 *
 * [cameraContent] es el slot donde va la vista previa de CameraX
 * (por ejemplo un PreviewView dentro de AndroidView). Por defecto muestra
 * un recibo de ejemplo para previews.
 */
@Composable
fun ScanScreen(
    viewModel: ScanViewModel,
    onBack: () -> Unit,
    onToggleFlash: () -> Unit,
    onCapture: () -> Unit,
    onOpenGallery: () -> Unit,
    onHelp: () -> Unit,
    modifier: Modifier = Modifier,
    flashOn: Boolean = false,
    statusText: String = "Recibo detectado · Mantén el pulso",
) {
    ScanPermission(
        viewModel = viewModel,
        onBack = onBack,
        onToggleFlash = onToggleFlash,
        onCapture = onCapture,
        onOpenGallery = onOpenGallery,
        onHelp = onHelp
    )
}



// @Preview(showBackground = true, showSystemUi = true)
// @Composable
// private fun ScanReceiptScreenPreview() {
//     MiBovedaTheme {
//         ScanScreen(
//             onBack = {},
//             onToggleFlash = {},
//             onCapture = {},
//             onOpenGallery = {},
//             onHelp = {},
//         )
//     }
// }