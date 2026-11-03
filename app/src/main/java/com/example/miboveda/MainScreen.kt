package com.example.miboveda

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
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
import com.example.miboveda.features.ocr.ReceiptReviewScreen
import com.example.miboveda.features.profile.presentation.views.ProfileScreen
import com.example.miboveda.features.receipts.data.FacturaRepository
import com.example.miboveda.features.receipts.presentation.ReceiptsViewModel
import com.example.miboveda.features.receipts.presentation.SaveUiState
import com.example.miboveda.features.receipts.presentation.views.ReceiptsScreen
import com.example.miboveda.features.reports.presentation.views.ReportsScreen
import com.example.miboveda.features.scan.presentation.views.ScanScreen
import com.example.miboveda.features.scan.presentation.views.ScanViewModel
import com.example.miboveda.features.sync.SyncScheduler
import com.example.miboveda.ui.theme.NavInactive
import com.example.miboveda.ui.theme.cardTitle
import com.example.miboveda.utils.Home
import com.example.miboveda.utils.Profile
import com.example.miboveda.utils.ReceiptReview
import com.example.miboveda.utils.Receipts
import com.example.miboveda.utils.Reports
import com.example.miboveda.utils.Scan
import com.example.miboveda.utils.topLevelRoutes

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

    // Sin barra inferior en escaneo ni en la revisión del recibo.
    val hideBarRoutes = listOf(Scan::class, ReceiptReview::class)
    val showBottomBar = hideBarRoutes.none { route ->
        currentDestination?.hasRoute(route) == true
    }

    val scanViewModel = remember { ScanViewModel() }
    val context = LocalContext.current
    val captureResult by scanViewModel.captureResult.collectAsStateWithLifecycle()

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
                navController.navigate(Home) {
                    popUpTo(navController.graph.findStartDestination().id) { saveState = true }
                    launchSingleTop = true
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
                ReceiptsScreen(facturas = facturas)
            }
            composable<Scan> {
                ScanScreen(
                    viewModel = scanViewModel,
                    onBack = { navController.popBackStack() },
                    onToggleFlash = {},
                    onCapture = { scanViewModel.takePhoto(context.filesDir) },
                    onOpenGallery = {},
                    onHelp = {},
                )
            }
            composable<Reports> {
                ReportsScreen(facturas = facturas)
            }
            composable<Profile> {
                ProfileScreen(
                    userName = userName,
                    email = user.email,
                    driveStatus = driveStatus,
                    onConnectDrive = onConnectDrive,
                    onDisconnectDrive = onDisconnectDrive,
                    onSignOut = onSignOut,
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
        }
    }
}
