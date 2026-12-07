package com.example.miboveda

import android.content.Context
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.work.WorkInfo
import androidx.work.WorkManager
import com.example.miboveda.features.backup.ZipImporter
import com.example.miboveda.features.sync.RestoreWorker
import java.util.UUID
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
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
import java.io.File

/** Cantidad de facturas que se muestran en "Recibos recientes" del inicio. */
private const val RECENT_RECEIPTS = 5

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

    val scope = rememberCoroutineScope()

    // ViewModel real (no `remember`): sobrevive a la rotación y libera su hilo de cámara en onCleared().
    val scanViewModel: ScanViewModel = viewModel()
    val context = LocalContext.current
    val captureResult by scanViewModel.captureResult.collectAsStateWithLifecycle()

    // Sube lo pendiente (o lo que falló antes) al abrir la app y cada vez que cambia el permiso de Drive.
    LaunchedEffect(user.email, driveStatus) {
        SyncScheduler.enqueue(context, user.email)
    }

    // Limpia fotos de recibos que quedaron sin factura (p. ej. si se cerró la app en plena revisión).
    LaunchedEffect(Unit) {
        receiptsViewModel.cleanOrphanImages(context.filesDir)
    }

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
                    "Coloca el recibo completo dentro del recuadro y evita sombras o reflejos. " +
                        "Toca el botón de captura y mantén el teléfono quieto. También puedes " +
                        "elegir una foto ya guardada con el botón de la galería.",
                )
            },
            confirmButton = {
                TextButton(onClick = { showHelpDialog = false }) { Text("Entendido") }
            },
        )
    }

    // Exporta a Descargas un ZIP con un Excel por año, las fotos y facturas.json.
    var isExporting by remember { mutableStateOf(false) }
    val exportData: () -> Unit = exportData@{
        if (isExporting) return@exportData
        if (facturas.isEmpty()) {
            Toast.makeText(context, "No hay facturas para exportar", Toast.LENGTH_SHORT).show()
            return@exportData
        }
        isExporting = true
        Toast.makeText(context, "Preparando la exportación…", Toast.LENGTH_SHORT).show()
        scope.launch {
            val savedName = withContext(Dispatchers.IO) { DataExporter.exportZip(context, facturas) }
            isExporting = false
            val message = if (savedName != null) {
                "Guardado en Descargas: $savedName"
            } else {
                "No se pudo exportar. Intenta de nuevo."
            }
            Toast.makeText(context, message, Toast.LENGTH_LONG).show()
        }
    }

    // Importar ZIP: el usuario elige un respaldo exportado antes (de este u otro teléfono).
    var isImporting by remember { mutableStateOf(false) }
    val zipImporter = remember(facturaRepository) { ZipImporter(context.applicationContext, facturaRepository) }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri == null) return@rememberLauncherForActivityResult
        isImporting = true
        Toast.makeText(context, "Importando respaldo…", Toast.LENGTH_SHORT).show()
        scope.launch {
            val result = withContext(Dispatchers.IO) { zipImporter.import(uri, user.email) }
            isImporting = false
            val message = when (result) {
                is ZipImporter.Result.Error -> result.message
                is ZipImporter.Result.Imported -> {
                    if (result.added > 0) SyncScheduler.enqueue(context, user.email)
                    when {
                        result.added == 0 -> "Todas las facturas del ZIP ya estaban en el teléfono."
                        result.skipped == 0 -> "Se importaron ${result.added} facturas."
                        else -> "Se importaron ${result.added} facturas (${result.skipped} ya estaban)."
                    }
                }
            }
            Toast.makeText(context, message, Toast.LENGTH_LONG).show()
        }
    }
    val importZip: () -> Unit = {
        if (!isImporting) {
            // Algunos exploradores de archivos marcan los ZIP como "octet-stream".
            importLauncher.launch(arrayOf("application/zip", "application/x-zip-compressed", "application/octet-stream"))
        }
    }

    // Restaurar desde Drive: lee las hojas "Mi Bóveda AAAA" y descarga las fotos.
    var restoreWorkId by rememberSaveable { mutableStateOf<String?>(null) }
    val restoreFromDrive: () -> Unit = {
        if (restoreWorkId == null) {
            Toast.makeText(context, "Buscando tu respaldo en Google Drive…", Toast.LENGTH_SHORT).show()
            restoreWorkId = SyncScheduler.enqueueRestore(context, user.email).toString()
        }
    }
    restoreWorkId?.let { id ->
        LaunchedEffect(id) {
            WorkManager.getInstance(context).getWorkInfoByIdFlow(UUID.fromString(id))
                .filterNotNull()
                .first { it.state.isFinished }
                .let { info ->
                    val message = when (info.state) {
                        WorkInfo.State.SUCCEEDED -> {
                            val restored = info.outputData.getInt(RestoreWorker.KEY_RESTORED, 0)
                            if (restored == 0) "No había facturas nuevas para restaurar."
                            else "Se restauraron $restored facturas desde Google Drive."
                        }
                        WorkInfo.State.FAILED -> info.outputData.getString(RestoreWorker.KEY_ERROR)
                            ?: "No se pudo restaurar desde Google Drive."
                        else -> null
                    }
                    message?.let { Toast.makeText(context, it, Toast.LENGTH_LONG).show() }
                }
            restoreWorkId = null
        }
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
        // Las pestañas reciben los márgenes del Scaffold. Las pantallas de pantalla completa
        // (escáner, revisión, editor de categorías) aplican sus propios márgenes de sistema,
        // así que aquí no se suman otra vez (antes quedaba doble espacio arriba).
        NavHost(
            navController = navController,
            startDestination = Home,
            modifier = Modifier.padding(
                top = if (showBottomBar) innerPadding.calculateTopPadding() else 0.dp,
                bottom = if (showBottomBar) innerPadding.calculateBottomPadding() else 0.dp,
            ),
        ) {
            composable<Home> {
                val recent = remember(facturas) {
                    facturas.sortedByDescending { it.createdAt }.take(RECENT_RECEIPTS)
                }
                HomeScreen(
                    state = buildHomeUiState(userName, facturas),
                    recentReceipts = recent,
                    onScanClick = { navController.navigateToTab(Scan) },
                    onSeeAllClick = { navController.navigateToTab(Receipts) },
                    onReceiptClick = { factura ->
                        editingId = factura.id
                        navController.navigate(ReceiptEdit(factura.id))
                    },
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
                    onExportData = exportData,
                    onImportZip = importZip,
                    onRestoreFromDrive = restoreFromDrive,
                    isRestoring = restoreWorkId != null,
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
                // Si el usuario sale sin guardar, la foto ya no sirve: se borra.
                val discardAndBack = {
                    File(args.path).delete()
                    navController.popBackStack()
                    Unit
                }
                BackHandler(onBack = discardAndBack)
                ReceiptReviewScreen(
                    imagePath = args.path,
                    onBack = discardAndBack,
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
                        onDelete = {
                            // Primero salimos de la pantalla y luego borramos, para no quedarnos
                            // mostrando una factura que ya no existe.
                            editingId = -1L
                            navController.popBackStack()
                            // Al terminar, sincroniza para quitar también su fila de la hoja de Google.
                            val appContext = context.applicationContext
                            receiptsViewModel.delete(factura.id) { SyncScheduler.enqueue(appContext, user.email) }
                            Toast.makeText(context, "Factura eliminada", Toast.LENGTH_SHORT).show()
                        },
                    )
                } else {
                    // La factura ya no existe (p. ej. borrada): volvemos, solo si esta pantalla
                    // sigue siendo la actual (durante la animación de salida no hay que hacer pop otra vez).
                    LaunchedEffect(Unit) {
                        if (navController.currentBackStackEntry?.id == entry.id) {
                            editingId = -1L
                            navController.popBackStack()
                        }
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
private fun copyUriToInternalFile(context: Context, uri: Uri): File? {
    val file = File(
        context.filesDir,
        "${FacturaRepository.RECEIPT_FILE_PREFIX}galeria_${System.currentTimeMillis()}.jpg",
    )
    return try {
        val input = context.contentResolver.openInputStream(uri) ?: return null
        input.use { file.outputStream().use { output -> it.copyTo(output) } }
        file
    } catch (e: Exception) {
        file.delete() // no dejar una copia a medias
        null
    }
}
