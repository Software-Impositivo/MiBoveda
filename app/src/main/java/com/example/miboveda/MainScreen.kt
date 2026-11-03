package com.example.miboveda

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.miboveda.ui.theme.NavInactive
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import com.example.miboveda.features.home.presentation.states.SampleHomeState
import com.example.miboveda.features.home.presentation.views.HomeScreen
import com.example.miboveda.features.login.presentation.LoginRoute
import com.example.miboveda.features.login.presentation.LoginViewModel
import com.example.miboveda.features.ocr.ReceiptPreviewScreen
import com.example.miboveda.features.scan.presentation.views.ScanScreen
import com.example.miboveda.features.scan.presentation.views.ScanViewModel
import com.example.miboveda.ui.theme.cardTitle
import com.example.miboveda.utils.Home
import com.example.miboveda.utils.Login
import com.example.miboveda.utils.ReceiptPreview
import com.example.miboveda.utils.Scan
import com.example.miboveda.utils.topLevelRoutes

@Composable
fun MainScreen(loginViewModelFactory:  ViewModelProvider.Factory) {
    val activeColor = cardTitle
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination
    val hideBarRoutes = listOf(Scan::class, ReceiptPreview::class, Login::class)
    val loginViewModel: LoginViewModel = viewModel(factory = loginViewModelFactory)
    val loginState by loginViewModel.uiState.collectAsStateWithLifecycle()
    val showBottomBar = !loginState.isRestoringSession &&
            loginState.user != null &&
            currentDestination != null &&
            hideBarRoutes.none { route -> currentDestination.hasRoute(route) }
    val scanViewModel: ScanViewModel = viewModel()
    val context = LocalContext.current
    val captureResult by scanViewModel.captureResult.collectAsStateWithLifecycle()

    LaunchedEffect(loginState.user, loginState.isRestoringSession, currentDestination) {
        if (loginState.isRestoringSession) return@LaunchedEffect

        // Si el NavHost aún no existe, no hay destino: sale y reintenta cuando cambie currentDestination
        val current = currentDestination ?: return@LaunchedEffect
        val onLogin = current.hasRoute(Login::class)

        when {
            loginState.user == null && !onLogin -> navController.navigate(Login) {
                popUpTo(navController.graph.id) { inclusive = true }
            }
            loginState.user != null && onLogin -> navController.navigate(Home) {
                popUpTo<Login> { inclusive = true }
            }
        }
    }

    LaunchedEffect(captureResult) {
        captureResult?.let { result ->
            result.onSuccess { file ->
                // Aquí va lo que quieras hacer con la foto, por ejemplo:
                // onPhotoCaptured(file.absolutePath)
                navController.navigate((ReceiptPreview((file.absolutePath))))
            }
            result.onFailure {
                Toast.makeText(context, "No se pudo tomar la foto", Toast.LENGTH_SHORT).show()
            }
            scanViewModel.consumeCaptureResult()
        }
    }

    Scaffold(
        bottomBar = {
            AnimatedVisibility(
                visible = showBottomBar,
                enter = slideInVertically(initialOffsetY = { it }) + fadeIn(),
                exit = slideOutVertically(targetOffsetY = { it }) + fadeOut()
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
                                    contentDescription =
                                        stringResource
                                            (item.name)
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
                            onClick = {
                                navController.navigate(item.route) {
                                    popUpTo<Home> { saveState = true }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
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
        }
    ) { innerPadding ->
        val navHostModifier = Modifier.padding(
            top = innerPadding.calculateTopPadding(),
            bottom = if (showBottomBar) innerPadding.calculateBottomPadding() else 0.dp,
        )
        if (loginState.isRestoringSession) {
            Box(
                navHostModifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
            )
        } else {
            NavHost(
                navController = navController,
                startDestination = if (loginState.user != null) Home else Login,
                modifier = Modifier.padding(
                    top = innerPadding.calculateTopPadding(),
                    bottom = if (showBottomBar) innerPadding.calculateBottomPadding() else 0.dp,
                )
            ) {
                composable<Login> {
                    LoginRoute(
                        viewModel = loginViewModel,
                    )
                }
                composable<Home> { HomeScreen(state = SampleHomeState) }
                composable<Scan> {
                    ScanScreen(
                        onBack = { navController.popBackStack() },
                        onToggleFlash = {},
                        onCapture = { scanViewModel.takePhoto(context.filesDir) },
                        onOpenGallery = {},
                        onHelp = {},
                        viewModel = scanViewModel
                    )
                }
                composable<ReceiptPreview> { entry ->
                    val args = entry.toRoute<ReceiptPreview>()
                    ReceiptPreviewScreen(
                        imagePath = args.path,
                        onBack = { navController.popBackStack() },
                    )
                }

                // composable<Scan> { ScanScreen2(viewModel) }
                // composable<Profile> { ProfileScreen() }
            }
        }
    }
}