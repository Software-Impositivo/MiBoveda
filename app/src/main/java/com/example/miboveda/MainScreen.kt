package com.example.miboveda

import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.example.miboveda.features.home.presentation.states.buildHomeUiState
import com.example.miboveda.features.home.presentation.views.HomeScreen
import com.example.miboveda.features.login.domain.model.AuthUser
import com.example.miboveda.features.login.presentation.DriveStatus
import com.example.miboveda.features.export.DataExporter
import com.example.miboveda.features.export.ExportFormat
import com.example.miboveda.features.ocr.ReceiptReviewScreen
import com.example.miboveda.features.profile.presentation.views.CategoryEditorScreen
import com.example.miboveda.features.profile.presentation.views.ProfileScreen
import com.example.miboveda.features.receipts.data.FacturaRepository
import com.example.miboveda.features.receipts.data.toDraft
import com.example.miboveda.features.receipts.presentation.ReceiptsViewModel
import com.example.miboveda.features.receipts.presentation.SaveUiState
import com.example.miboveda.features.receipts.presentation.views.ReceiptsScreen
import com.example.miboveda.features.reports.presentation.views.ReportsScreen
import com.example.miboveda.features.scan.presentation.views.ScanScreen
import com.example.miboveda.features.scan.presentation.views.ScanViewModel
import com.example.miboveda.features.sync.SyncScheduler
import com.example.miboveda.ui.theme.NavInactive
import com.example.miboveda.ui.theme.cardTitle
import com.example.miboveda.utils.CategoryEditor
import com.example.miboveda.utils.Home
import com.example.miboveda.utils.Profile
import com.example.miboveda.utils.ReceiptEdit
import com.example.miboveda.utils.ReceiptReview
import com.example.miboveda.utils.Receipts
import com.example.miboveda.utils.Reports
import com.example.miboveda.utils.Scan
import com.example.miboveda.utils.topLevelRoutes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Navega a una pestaña de primer nivel con el patrón oficial de bottom-nav:
 * popUpTo la raíz (guardando estado), single-top y restauración de estado.
 * Usar esto en TODOS los accesos a pestañas evita que el back stack quede
 * inconsistente y que la selección de la barra se rompa.
 */
private inline fun <reified T : Any> NavHostController.navigateToTab(route: T) {
    navigate(route) {
        popUpTo(graph.findStartDestination().id) {
            saveState = true
        }
        launchSingleTop = true
        restoreState = true
    }
}

@Composable
fun MainScreen(
    user: AuthUser,
    facturaRepository: FacturaRepository,
    driveStatus: DriveStatus,
    onConnectDrive: () -> Unit,
    onDisconnectDrive: () -> Unit,
    onSignOut: () -> Unit,
) {
    val activeColor = cardTitle
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination

    val receiptsViewModel: ReceiptsViewModel = viewModel(
        key = user.email,
        factory = viewModelFactory {
            initializer { ReceiptsViewModel(facturaRepository, user.email) }
        },
    )
    val saveUiState by receiptsViewModel.saveState.collectAsStateWithLifecycle()
    val facturas by receiptsViewModel.facturas.collectAsStateWithLifecycle()

    // Sin barra inferior en escaneo, revisión/edición de recibo y editor de categorías.
    val hideBarRoutes = listOf(Scan::class, ReceiptReview::class, ReceiptEdit::class, CategoryEditor::class)
    val showBottomBar = hideBarRoutes.none { route ->
        currentDestination?.hasRoute(route) == true
    }

    // Id de la factura que se está editando, o -1 si no hay edición activa.
    var editingId by remember { mutableLongStateOf(-1L) }

    // Diálogo de exportación de datos.
    var showExportDialog by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()

    val scanViewModel = remember { ScanViewModel() }
    val context = LocalContext.current
    val captureResult by scanViewModel.captureResult.collectAsStateWithLifecycle()

    // Selector de imágenes de la galería (photo picker de Android).
    var showHelpDialog by remember { mutableStateOf(false) }
    val galleryLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia(),
    ) { uri ->
        uri?.let { copyUriToInternalFile(context, it)?.let { file ->
            navController.navigate(ReceiptReview(file.absolutePath))
        } }
    }

    if (showHelpDialog) {
        AlertDialog(
            onDismissRequest = { showHelpDialog = false },
            title = { Text("Ayuda para escanear") },
            text = {
                Text(
                    "Coloca el recibo completo dentro del marco y evita sombras o reflejos. " +
                        "Mantén el pulso hasta que se tome la foto. También puedes elegir una " +
                        "foto ya guardada con el botón de la galería.",
                )
            },
            confirmButton = {
                TextButton(onClick = { showHelpDialog = false }) { Text("Entendido") }
            },
        )
    }

    if (showExportDialog) {
        AlertDialog(
            onDismissRequest = { showExportDialog = false },
            title = { Text("Exportar datos") },
            text = {
                Column {
                    Text("Elige el formato de exportación de tus facturas.")
                    Spacer(Modifier.height(12.dp))
                    ExportFormat.entries.forEach { format ->
                        Text(
                            text = format.label,
                            color = cardTitle,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    showExportDialog = false
                                    scope.launch {
                                        withContext(Dispatchers.IO) {
                                            DataExporter.export(context, facturas, format)
                                        }
                                        Toast.makeText(
                                            context,
                                            "Exportación ${format.label} guardada en Descargas",
                                            Toast.LENGTH_LONG,
                                        ).show()
                                    }
                                }
                                .padding(vertical = 10.dp),
                        )
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showExportDialog = false }) { Text("Cerrar") }
            },
        )
    }

    LaunchedEffect(captureResult) {
        captureResult?.let { result ->
            result.onSuccess { file ->
                navController.navigate(ReceiptReview(file.absolutePath))
            }
            result.onFailure {
                Toast.makeText(context, "No se pudo tomar la foto", Toast.LENGTH_SHORT).show()
            }
            scanViewModel.consumeCaptureResult()
        }
    }

    LaunchedEffect(saveUiState) {
        when (val s = saveUiState) {
            is SaveUiState.Saved -> {
                Toast.makeText(context, "Factura guardada", Toast.LENGTH_SHORT).show()
                receiptsViewModel.resetSaveState()
                SyncScheduler.enqueue(context, user.email)
                if (editingId >= 0L) {
                    // Volvemos a la lista de Recibos tras editar.
                    editingId = -1L
                    navController.popBackStack()
                } else {
                    // Tras guardar un recibo nuevo volvemos al inicio SIN guardar el
                    // estado del flujo de escaneo: así, al pulsar "Escanear" de nuevo
                    // se abre la cámara y no la pantalla de revisión del recibo anterior.
                    navController.navigate(Home) {
                        popUpTo(navController.graph.findStartDestination().id) { saveState = false }
                        launchSingleTop = true
                    }
                }
            }
            SaveUiState.Duplicate -> {
                Toast.makeText(context, "Esta factura ya existe", Toast.LENGTH_SHORT).show()
                receiptsViewModel.resetSaveState()
            }
            is SaveUiState.Error -> {
                Toast.makeText(context, s.message, Toast.LENGTH_SHORT).show()
                receiptsViewModel.resetSaveState()
            }
            else -> Unit
        }
    }

    val userName = user.displayName?.substringBefore(" ")?.ifBlank { null }
        ?: user.displayName
        ?: user.email.substringBefore("@")

    Scaffold(
        bottomBar = {
            AnimatedVisibility(
                visible = showBottomBar,
                enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
                exit = slideOutVertically(targetOffsetY = { it }) + fadeOut(),
            ) {
                NavigationBar(
                    containerColor = MaterialTheme.colorScheme.surface,
                    tonalElevation = 0.dp,
                ) {
                    topLevelRoutes.forEach { item ->
                        val selected = currentDestination?.hierarchy?.any {
                            it.hasRoute(item.route::class)
                        } == true
                        NavigationBarItem(
                            icon = {
                                Icon(
                                    imageVector = ImageVector.vectorResource(item.icon),
                                    contentDescription = stringResource(item.name),
                                )
                            },
                            label = {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text(
                                        text = stringResource(item.name),
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Spacer(
                                        Modifier
                                            .width(48.dp)
                                            .height(2.dp)
                                            .background(if (selected) activeColor else Color.Transparent),
                                    )
                                }
                            },
                            selected = selected,
                            onClick = { navController.navigateToTab(item.route) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = activeColor,
                                selectedTextColor = activeColor,
                                indicatorColor = Color.Transparent,
                                unselectedIconColor = NavInactive,
                                unselectedTextColor = NavInactive,
                            ),
                        )
                    }
                }
            }
        },
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = Home,
            modifier = Modifier.padding(
                top = innerPadding.calculateTopPadding(),
                bottom = if (showBottomBar) innerPadding.calculateBottomPadding() else 0.dp,
            ),
        ) {
            composable<Home> {
                HomeScreen(
                    state = buildHomeUiState(userName, facturas),
                    onScanClick = { navController.navigateToTab(Scan) },
                    onSeeAllClick = { navController.navigateToTab(Receipts) },
                )
            }
            composable<Receipts> {
                ReceiptsScreen(
                    facturas = facturas,
                    onEdit = { factura ->
                        editingId = factura.id
                        navController.navigate(ReceiptEdit(factura.id))
                    },
                )
            }
            composable<Scan> {
                ScanScreen(
                    viewModel = scanViewModel,
                    onBack = { navController.popBackStack() },
                    onToggleFlash = { scanViewModel.toggleFlash() },
                    onCapture = { scanViewModel.takePhoto(context.filesDir) },
                    onOpenGallery = {
                        galleryLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly),
                        )
                    },
                    onHelp = { showHelpDialog = true },
                )
            }
            composable<Reports> {
                ReportsScreen(facturas = facturas)
            }
            composable<Profile> {
                ProfileScreen(
                    fullName = user.displayName ?: user.email.substringBefore("@"),
                    email = user.email,
                    photoUrl = user.photoUrl,
                    driveStatus = driveStatus,
                    onConnectDrive = onConnectDrive,
                    onDisconnectDrive = onDisconnectDrive,
                    onExportData = { showExportDialog = true },
                    onEditCategories = { navController.navigate(CategoryEditor) },
                    onSignOut = onSignOut,
                )
            }
            composable<CategoryEditor> {
                CategoryEditorScreen(
                    onBack = { navController.popBackStack() },
                )
            }
            composable<ReceiptReview> { entry ->
                val args = entry.toRoute<ReceiptReview>()
                ReceiptReviewScreen(
                    imagePath = args.path,
                    onBack = { navController.popBackStack() },
                    onSave = { draft ->
                        receiptsViewModel.save(draft, args.path)
                    },
                )
            }
            composable<ReceiptEdit> { entry ->
                val args = entry.toRoute<ReceiptEdit>()
                val factura = facturas.firstOrNull { it.id == args.id }
                if (factura != null) {
                    ReceiptReviewScreen(
                        imagePath = factura.imagenLocalPath,
                        editDraft = factura.toDraft(),
                        onBack = {
                            editingId = -1L
                            navController.popBackStack()
                        },
                        onSave = { draft ->
                            receiptsViewModel.update(factura.id, draft)
                        },
                    )
                } else {
                    // La factura ya no existe (p. ej. borrada): volvemos.
                    LaunchedEffect(Unit) {
                        editingId = -1L
                        navController.popBackStack()
                    }
                }
            }
        }
    }
}

/**
 * Copia una imagen elegida desde la galería (uri) a un archivo interno temporal
 * para que el OCR pueda leerla igual que una foto tomada con la cámara.
 */
private fun copyUriToInternalFile(context: Context, uri: Uri): java.io.File? {
    return try {
        val file = java.io.File(
            context.filesDir,
            "recibo_galeria_${System.currentTimeMillis()}.jpg",
        )
        context.contentResolver.openInputStream(uri)?.use { input ->
            file.outputStream().use { output -> input.copyTo(output) }
        }
        file
    } catch (e: Exception) {
        null
    }
}
